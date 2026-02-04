package tech.codingzen.optik.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Modifier

class BuilderProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger
) : SymbolProcessor {

    // Track which types have @Builder for nested builder generation
    private lateinit var builderAnnotatedTypes: Set<String>

    override fun process(resolver: Resolver): List<KSAnnotated> {
        // Find all classes annotated with @Builder
        val annotatedClasses = resolver
            .getSymbolsWithAnnotation("tech.codingzen.optik.core.Builder")
            .filterIsInstance<KSClassDeclaration>()
            .toList()

        if (annotatedClasses.isEmpty()) {
            return emptyList()
        }

        // Pass 1: Collect all @Builder type names
        builderAnnotatedTypes = annotatedClasses
            .mapNotNull { it.qualifiedName?.asString() }
            .toSet()

        // Pass 2: Generate code with knowledge of all @Builder types
        annotatedClasses.forEach { classDecl ->
            try {
                processClass(classDecl, resolver)
            } catch (e: Exception) {
                logger.error("Error processing ${classDecl.simpleName.asString()}: ${e.message}", classDecl)
            }
        }

        return emptyList()
    }

    private fun isBuilderType(type: KSType): Boolean {
        val qualifiedName = type.declaration.qualifiedName?.asString()
        return qualifiedName in builderAnnotatedTypes
    }

    private fun processClass(classDecl: KSClassDeclaration, resolver: Resolver) {
        // Validation
        if (!validateClass(classDecl)) {
            return
        }

        val properties = extractProperties(classDecl, resolver)
        val hasCompanion = hasCompanionObject(classDecl)
        val generatedCode = generateBuilderFile(classDecl, properties, hasCompanion)

        // Write to file
        val packageName = classDecl.packageName.asString()
        val className = classDecl.simpleName.asString()
        val fileName = "${className}.builder"

        writeGeneratedFile(
            packageName = packageName,
            fileName = fileName,
            content = generatedCode,
            originatingFile = classDecl.containingFile!!
        )
    }

    private fun validateClass(classDecl: KSClassDeclaration): Boolean {
        // Must be a data class
        if (!classDecl.modifiers.contains(Modifier.DATA)) {
            logger.error("@Builder requires a data class", classDecl)
            return false
        }

        // Must have a primary constructor
        val primaryConstructor = classDecl.primaryConstructor
        if (primaryConstructor == null) {
            logger.error("@Builder requires a primary constructor", classDecl)
            return false
        }

        return true
    }

    private fun extractProperties(
        classDecl: KSClassDeclaration,
        resolver: Resolver
    ): List<BuilderPropertyInfo> {
        // Get all properties from the class
        val classProperties = classDecl.getAllProperties().associateBy { it.simpleName.asString() }

        return classDecl.primaryConstructor!!.parameters.mapNotNull { param ->
            val paramName = param.name!!.asString()
            val property = classProperties[paramName]

            // Skip private properties - they can't be accessed from generated code
            if (property != null && property.modifiers.contains(Modifier.PRIVATE)) {
                return@mapNotNull null
            }

            val type = param.type.resolve()
            val (isCollection, collectionType) = classifyCollectionType(type)

            // Check if the type itself is @Builder annotated (for nested fusion)
            val isNestedBuilder = isBuilderType(type)

            // Check if the type has @ManualBuilder annotation
            val manualBuilderClass = extractManualBuilderClass(type)

            // Check if collection element/value type is @Builder annotated
            val elementHasBuilder = when (collectionType) {
                CollectionType.LIST -> {
                    type.arguments.firstOrNull()?.type?.resolve()?.let { isBuilderType(it) } ?: false
                }
                CollectionType.MAP -> {
                    // For maps, check the value type (second type argument)
                    type.arguments.getOrNull(1)?.type?.resolve()?.let { isBuilderType(it) } ?: false
                }
                CollectionType.SET -> false // Sets not supported for sparse builders
                CollectionType.KIMERA_MAP -> false // PersistentKimeraMap has no type params, no sparse builders
                null -> false
            }

            // Check if collection element/value type has @ManualBuilder
            val elementManualBuilder = when (collectionType) {
                CollectionType.LIST -> {
                    type.arguments.firstOrNull()?.type?.resolve()?.let { extractManualBuilderClass(it) }
                }
                CollectionType.MAP -> {
                    type.arguments.getOrNull(1)?.type?.resolve()?.let { extractManualBuilderClass(it) }
                }
                CollectionType.SET -> null // Sets not supported for sparse builders
                CollectionType.KIMERA_MAP -> null // PersistentKimeraMap has no type params
                null -> null
            }

            // Extract element type info for sparse builders
            val elementType = when (collectionType) {
                CollectionType.LIST -> type.arguments.firstOrNull()?.type?.resolve()
                CollectionType.MAP -> type.arguments.getOrNull(1)?.type?.resolve()
                else -> null
            }

            // Extract key type for maps
            val keyType = if (collectionType == CollectionType.MAP) {
                type.arguments.firstOrNull()?.type?.resolve()
            } else null

            // Check for nested collections: PersistentMap<K, PersistentList<V>> or PersistentMap<K, PersistentMap<K2, V>>
            // Generate outer DSL if value type IS a collection (inner sparse DSL only if element has builder)
            val nestedCollectionValue = if (collectionType == CollectionType.MAP &&
                                            !elementHasBuilder &&
                                            elementManualBuilder == null) {
                val valueType = type.arguments.getOrNull(1)?.type?.resolve()
                if (valueType != null) {
                    val (valueIsCollection, valueCollType) = classifyCollectionType(valueType)

                    if (valueIsCollection && valueCollType != null) {
                        when (valueCollType) {
                            CollectionType.LIST -> {
                                val innerElementType = valueType.arguments.firstOrNull()?.type?.resolve()
                                if (innerElementType != null) {
                                    val innerHasBuilder = isBuilderType(innerElementType)
                                    val innerManualBuilder = extractManualBuilderClass(innerElementType)
                                    NestedCollectionValueInfo(
                                        valueCollectionType = CollectionType.LIST,
                                        innerKeyType = null,
                                        innerElementType = innerElementType,
                                        innerElementHasBuilder = innerHasBuilder,
                                        innerElementManualBuilder = innerManualBuilder
                                    )
                                } else null
                            }
                            CollectionType.MAP -> {
                                val innerKeyType = valueType.arguments.firstOrNull()?.type?.resolve()
                                val innerElementType = valueType.arguments.getOrNull(1)?.type?.resolve()
                                if (innerElementType != null) {
                                    val innerHasBuilder = isBuilderType(innerElementType)
                                    val innerManualBuilder = extractManualBuilderClass(innerElementType)
                                    NestedCollectionValueInfo(
                                        valueCollectionType = CollectionType.MAP,
                                        innerKeyType = innerKeyType,
                                        innerElementType = innerElementType,
                                        innerElementHasBuilder = innerHasBuilder,
                                        innerElementManualBuilder = innerManualBuilder
                                    )
                                } else null
                            }
                            else -> null
                        }
                    } else null
                } else null
            } else null

            BuilderPropertyInfo(
                name = paramName,
                type = type,
                isCollection = isCollection,
                collectionType = collectionType,
                isNestedBuilder = isNestedBuilder,
                elementHasBuilder = elementHasBuilder,
                elementType = elementType,
                keyType = keyType,
                manualBuilderClass = manualBuilderClass,
                elementManualBuilder = elementManualBuilder,
                nestedCollectionValue = nestedCollectionValue
            )
        }
    }

    /**
     * Extracts the builder class name from @ManualBuilder annotation if present.
     */
    private fun extractManualBuilderClass(type: KSType): String? {
        val declaration = type.declaration as? KSClassDeclaration ?: return null
        val annotation = declaration.annotations.find {
            it.shortName.asString() == "ManualBuilder"
        } ?: return null

        val builderClassArg = annotation.arguments.find {
            it.name?.asString() == "builderClass"
        } ?: return null

        val builderType = builderClassArg.value as? KSType ?: return null
        return builderType.declaration.qualifiedName?.asString()
    }

    private fun classifyCollectionType(type: KSType): Pair<Boolean, CollectionType?> {
        val qualifiedName = type.declaration.qualifiedName?.asString()

        return when (qualifiedName) {
            "kotlinx.collections.immutable.PersistentList" -> true to CollectionType.LIST
            "kotlinx.collections.immutable.PersistentMap" -> true to CollectionType.MAP
            "kotlinx.collections.immutable.PersistentSet" -> true to CollectionType.SET
            "tech.codingzen.kimera.PersistentKimeraMap" -> true to CollectionType.KIMERA_MAP
            else -> false to null
        }
    }

    private fun hasCompanionObject(classDecl: KSClassDeclaration): Boolean {
        return classDecl.declarations
            .filterIsInstance<KSClassDeclaration>()
            .any { it.isCompanionObject }
    }

    private fun generateBuilderFile(
        classDecl: KSClassDeclaration,
        properties: List<BuilderPropertyInfo>,
        hasCompanion: Boolean
    ): String {
        val packageName = classDecl.packageName.asString()
        val className = classDecl.simpleName.asString()
        val requiredImports = collectRequiredImports(properties, packageName)

        return buildString {
            appendLine("package $packageName")
            appendLine()

            // Add imports for kotlinx collections and other types
            requiredImports.forEach { import ->
                appendLine("import $import")
            }

            if (requiredImports.isNotEmpty()) {
                appendLine()
            }

            // Generate builder class
            append(generateBuilderClass(className, properties))
            appendLine()

            // Generate mutate() extension function
            append(generateMutateFunction(className, properties))
        }
    }

    private fun collectRequiredImports(properties: List<BuilderPropertyInfo>, currentPackage: String): Set<String> {
        val imports = mutableSetOf<String>()

        properties.forEach { prop ->
            if (prop.isCollection) {
                when (prop.collectionType) {
                    CollectionType.LIST -> imports.add("kotlinx.collections.immutable.PersistentList")
                    CollectionType.MAP -> imports.add("kotlinx.collections.immutable.PersistentMap")
                    CollectionType.SET -> imports.add("kotlinx.collections.immutable.PersistentSet")
                    CollectionType.KIMERA_MAP -> imports.add("tech.codingzen.kimera.PersistentKimeraMap")
                    null -> {}
                }
            }

            // Import manual builder classes from different packages
            prop.manualBuilderClass?.let { builderClass ->
                val builderPackage = builderClass.substringBeforeLast('.', "")
                if (builderPackage.isNotEmpty() && builderPackage != currentPackage) {
                    imports.add(builderClass)
                }
            }

            // Import manual builder classes for collection elements
            prop.elementManualBuilder?.let { builderClass ->
                val builderPackage = builderClass.substringBeforeLast('.', "")
                if (builderPackage.isNotEmpty() && builderPackage != currentPackage) {
                    imports.add(builderClass)
                }
            }

            // Import generated builder classes for nested @Builder types
            if (prop.isNestedBuilder && !prop.isCollection) {
                val typePackage = prop.type.declaration.packageName.asString()
                val typeName = prop.type.declaration.simpleName.asString()
                if (typePackage.isNotEmpty() && typePackage != currentPackage) {
                    // Import the generated builder class (e.g., GameStateBuilder)
                    imports.add("$typePackage.${typeName}Builder")
                }
            }

            // Import generated builder classes for collection element @Builder types
            if (prop.elementHasBuilder && prop.elementType != null) {
                val typePackage = prop.elementType.declaration.packageName.asString()
                val typeName = prop.elementType.declaration.simpleName.asString()
                if (typePackage.isNotEmpty() && typePackage != currentPackage) {
                    imports.add("$typePackage.${typeName}Builder")
                }
            }

            // Import nested collection types and builders
            prop.nestedCollectionValue?.let { nestedInfo ->
                // Import the inner collection type
                when (nestedInfo.valueCollectionType) {
                    CollectionType.LIST -> imports.add("kotlinx.collections.immutable.PersistentList")
                    CollectionType.MAP -> imports.add("kotlinx.collections.immutable.PersistentMap")
                    else -> {}
                }

                // Import manual builder classes for inner element type
                nestedInfo.innerElementManualBuilder?.let { builderClass ->
                    val builderPackage = builderClass.substringBeforeLast('.', "")
                    if (builderPackage.isNotEmpty() && builderPackage != currentPackage) {
                        imports.add(builderClass)
                    }
                }

                // Import generated builder classes for inner @Builder types
                if (nestedInfo.innerElementHasBuilder) {
                    val typePackage = nestedInfo.innerElementType.declaration.packageName.asString()
                    val typeName = nestedInfo.innerElementType.declaration.simpleName.asString()
                    if (typePackage.isNotEmpty() && typePackage != currentPackage) {
                        imports.add("$typePackage.${typeName}Builder")
                    }
                }

                // Import inner element type
                collectTypeImports(nestedInfo.innerElementType, imports, currentPackage)

                // Import inner key type if nested map
                nestedInfo.innerKeyType?.let { collectTypeImports(it, imports, currentPackage) }
            }

            // Recursively collect imports for type arguments
            collectTypeImports(prop.type, imports, currentPackage)
        }

        return imports
    }

    private fun collectTypeImports(type: KSType, imports: MutableSet<String>, currentPackage: String) {
        val qualifiedName = type.declaration.qualifiedName?.asString()
        val packageName = type.declaration.packageName.asString()

        // Import types from different packages
        if (qualifiedName != null && packageName.isNotEmpty() && packageName != currentPackage) {
            // Skip kotlin.* standard library types (they're auto-imported)
            // but include kotlinx.* types (they need explicit import)
            val isAutoImported = packageName == "kotlin" ||
                                 packageName.startsWith("kotlin.") && !packageName.startsWith("kotlinx")
            if (!isAutoImported) {
                imports.add(qualifiedName)
            }
        }

        // Recursively process type arguments
        type.arguments.forEach { arg ->
            arg.type?.resolve()?.let { collectTypeImports(it, imports, currentPackage) }
        }
    }

    private fun generateBuilderClass(
        className: String,
        properties: List<BuilderPropertyInfo>
    ): String = buildString {
        appendLine("/**")
        appendLine(" * Mutable builder for [$className].")
        appendLine(" *")
        appendLine(" * Simple properties (String, Int, etc.) are exposed as var fields.")
        appendLine(" * Collection properties (PersistentList/Map/Set) are exposed as transient builders.")
        appendLine(" * Nested @Builder properties can be updated via DSL functions.")
        appendLine(" *")
        appendLine(" * Prefer using [$className.mutate] over constructing this directly.")
        appendLine(" */")
        appendLine("class ${className}Builder internal constructor(")

        // Generate constructor parameters
        properties.forEachIndexed { index, prop ->
            val comma = if (index < properties.size - 1) "," else ""

            when {
                prop.isCollection -> {
                    // Collection properties: store the base value
                    val typeStr = prop.type.toTypeName()
                    appendLine("    _${prop.name}Base: $typeStr$comma")
                }
                prop.isNestedBuilder -> {
                    // Nested builder properties (@Builder): store the base value
                    val typeStr = prop.type.toTypeName()
                    appendLine("    _${prop.name}Base: $typeStr$comma")
                }
                prop.manualBuilderClass != null -> {
                    // Nested builder properties (@ManualBuilder): store the base value
                    val typeStr = prop.type.toTypeName()
                    appendLine("    _${prop.name}Base: $typeStr$comma")
                }
                else -> {
                    // Simple properties: direct var
                    val typeStr = prop.type.toTypeName()
                    appendLine("    var ${prop.name}: $typeStr$comma")
                }
            }
        }

        appendLine(") {")

        // Generate backing fields and accessors for nested builders and collections
        properties.forEach { prop ->
            when {
                prop.isNestedBuilder && !prop.isCollection -> {
                    // Nested builder fusion for non-collection properties with @Builder
                    append(generateNestedBuilderFields(prop))
                }
                prop.manualBuilderClass != null && !prop.isCollection -> {
                    // Nested builder fusion for non-collection properties with @ManualBuilder
                    append(generateManualBuilderFields(prop))
                }
                prop.isCollection && prop.elementHasBuilder -> {
                    // Sparse collection builders for @Builder elements
                    append(generateSparseCollectionFields(prop))
                }
                prop.isCollection && prop.elementManualBuilder != null -> {
                    // Sparse collection builders for @ManualBuilder elements
                    append(generateSparseManualBuilderCollectionFields(prop))
                }
                prop.isCollection && prop.collectionType == CollectionType.MAP && prop.nestedCollectionValue != null -> {
                    // Two-level nested DSL for Map<K, PersistentList<V>> or Map<K, PersistentMap<K2, V>>
                    append(generateNestedMapCollectionFields(prop, className))
                }
                prop.isCollection && !prop.elementHasBuilder && prop.elementManualBuilder == null -> {
                    // Regular collection builders (no sparse support)
                    append(generateRegularCollectionFields(prop))
                }
            }
        }
        appendLine()

        // Generate from() factory in companion object
        appendLine("    companion object {")
        appendLine("        /**")
        appendLine("         * Creates a builder from an existing [$className] instance.")
        appendLine("         */")
        appendLine("        fun from(source: $className): ${className}Builder = ${className}Builder(")
        properties.forEachIndexed { index, prop ->
            val comma = if (index < properties.size - 1) "," else ""
            when {
                prop.isCollection || prop.isNestedBuilder || prop.manualBuilderClass != null -> {
                    appendLine("            _${prop.name}Base = source.${prop.name}$comma")
                }
                else -> {
                    appendLine("            ${prop.name} = source.${prop.name}$comma")
                }
            }
        }
        appendLine("        )")
        appendLine("    }")
        appendLine()

        // Generate build() method
        appendLine("    /**")
        appendLine("     * Builds the immutable [$className] from this builder's current state.")
        appendLine("     */")
        appendLine("    fun build(): $className = $className(")

        properties.forEachIndexed { index, prop ->
            val comma = if (index < properties.size - 1) "," else ""
            val value = when {
                prop.isNestedBuilder && !prop.isCollection -> {
                    "_${prop.name}Builder?.build() ?: _${prop.name}Base"
                }
                prop.manualBuilderClass != null && !prop.isCollection -> {
                    "_${prop.name}Builder?.build() ?: _${prop.name}Base"
                }
                prop.isCollection && prop.elementHasBuilder -> {
                    buildSparseCollectionBuildExpression(prop)
                }
                prop.isCollection && prop.elementManualBuilder != null -> {
                    buildSparseCollectionBuildExpression(prop)
                }
                prop.isCollection && prop.collectionType == CollectionType.MAP && prop.nestedCollectionValue != null -> {
                    buildNestedMapCollectionBuildExpression(prop)
                }
                prop.isCollection -> {
                    "_${prop.name}Builder?.build() ?: _${prop.name}Base"
                }
                else -> {
                    prop.name
                }
            }
            appendLine("        ${prop.name} = $value$comma")
        }

        appendLine("    )")
        appendLine("}")
    }

    private fun generateNestedBuilderFields(prop: BuilderPropertyInfo): String = buildString {
        val typeName = prop.type.declaration.simpleName.asString()
        val typeStr = prop.type.toTypeName()

        appendLine()
        appendLine("    // Nested builder fusion for ${prop.name}")
        appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
        appendLine("    @PublishedApi internal var _${prop.name}Builder: ${typeName}Builder? = null")
        appendLine()
        appendLine("    /** Get or set the ${prop.name} property. Setting clears any pending nested builder. */")
        appendLine("    var ${prop.name}: $typeStr")
        appendLine("        get() = _${prop.name}Builder?.build() ?: _${prop.name}Base")
        appendLine("        set(value) {")
        appendLine("            _${prop.name}Base = value")
        appendLine("            _${prop.name}Builder = null")
        appendLine("        }")
        appendLine()
        appendLine("    /** Apply mutations to ${prop.name} via nested builder DSL. */")
        appendLine("    inline fun ${prop.name}(block: ${typeName}Builder.() -> Unit) {")
        appendLine("        if (_${prop.name}Builder == null) {")
        appendLine("            _${prop.name}Builder = ${typeName}Builder.from(_${prop.name}Base)")
        appendLine("        }")
        appendLine("        _${prop.name}Builder!!.block()")
        appendLine("    }")
    }

    private fun generateManualBuilderFields(prop: BuilderPropertyInfo): String = buildString {
        val typeStr = prop.type.toTypeName()
        val builderClass = prop.manualBuilderClass!!
        val builderSimpleName = builderClass.substringAfterLast('.')

        appendLine()
        appendLine("    // Manual builder fusion for ${prop.name} (via @ManualBuilder)")
        appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
        appendLine("    @PublishedApi internal var _${prop.name}Builder: $builderSimpleName? = null")
        appendLine()
        appendLine("    /** Get or set the ${prop.name} property. Setting clears any pending nested builder. */")
        appendLine("    var ${prop.name}: $typeStr")
        appendLine("        get() = _${prop.name}Builder?.build() ?: _${prop.name}Base")
        appendLine("        set(value) {")
        appendLine("            _${prop.name}Base = value")
        appendLine("            _${prop.name}Builder = null")
        appendLine("        }")
        appendLine()
        appendLine("    /** Apply mutations to ${prop.name} via nested builder DSL. */")
        appendLine("    inline fun ${prop.name}(block: $builderSimpleName.() -> Unit) {")
        appendLine("        if (_${prop.name}Builder == null) {")
        appendLine("            _${prop.name}Builder = $builderSimpleName.from(_${prop.name}Base)")
        appendLine("        }")
        appendLine("        _${prop.name}Builder!!.block()")
        appendLine("    }")
    }

    private fun generateSparseCollectionFields(prop: BuilderPropertyInfo): String = buildString {
        val typeStr = prop.type.toTypeName()
        val elementTypeName = prop.elementType!!.declaration.simpleName.asString()
        val elementTypeStr = prop.elementType.toTypeName()
        val singularName = singularize(prop.name)

        when (prop.collectionType) {
            CollectionType.LIST -> {
                appendLine()
                appendLine("    // Sparse list builder for ${prop.name}")
                appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
                appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentList.Builder<$elementTypeStr>? = null")
                appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<Int, ${elementTypeName}Builder>()")
                appendLine()
                appendLine("    /**")
                appendLine("     * Direct access to the ${prop.name} list builder.")
                appendLine("     * Accessing this flushes any pending sparse builders.")
                appendLine("     */")
                appendLine("    val ${prop.name}: PersistentList.Builder<$elementTypeStr>")
                appendLine("        get() {")
                appendLine("            if (_${prop.name}Builder == null) {")
                appendLine("                var flushed = _${prop.name}Base")
                appendLine("                for ((index, builder) in _${prop.name}SparseBuilders) {")
                appendLine("                    flushed = flushed.set(index, builder.build())")
                appendLine("                }")
                appendLine("                _${prop.name}SparseBuilders.clear()")
                appendLine("                _${prop.name}Builder = flushed.builder()")
                appendLine("            }")
                appendLine("            return _${prop.name}Builder!!")
                appendLine("        }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to a single element at [index] via nested builder DSL.")
                appendLine("     * @throws IndexOutOfBoundsException if index is out of bounds")
                appendLine("     */")
                appendLine("    inline fun $singularName(index: Int, block: ${elementTypeName}Builder.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            _${prop.name}Builder!![index] = _${prop.name}Builder!![index].mutate(block)")
                appendLine("        } else {")
                appendLine("            if (index < 0 || index >= _${prop.name}Base.size) {")
                appendLine("                throw IndexOutOfBoundsException(\"Index \$index out of bounds for size \${_${prop.name}Base.size}\")")
                appendLine("            }")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(index) {")
                appendLine("                ${elementTypeName}Builder.from(_${prop.name}Base[index])")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
            }
            CollectionType.MAP -> {
                val keyTypeStr = prop.keyType!!.toTypeName()

                appendLine()
                appendLine("    // Sparse map builder for ${prop.name}")
                appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
                appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentMap.Builder<$keyTypeStr, $elementTypeStr>? = null")
                appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<$keyTypeStr, ${elementTypeName}Builder>()")
                appendLine()
                appendLine("    /**")
                appendLine("     * Direct access to the ${prop.name} map builder.")
                appendLine("     * Accessing this flushes any pending sparse builders.")
                appendLine("     */")
                appendLine("    val ${prop.name}: PersistentMap.Builder<$keyTypeStr, $elementTypeStr>")
                appendLine("        get() {")
                appendLine("            if (_${prop.name}Builder == null) {")
                appendLine("                var flushed = _${prop.name}Base")
                appendLine("                for ((key, builder) in _${prop.name}SparseBuilders) {")
                appendLine("                    flushed = flushed.put(key, builder.build())")
                appendLine("                }")
                appendLine("                _${prop.name}SparseBuilders.clear()")
                appendLine("                _${prop.name}Builder = flushed.builder()")
                appendLine("            }")
                appendLine("            return _${prop.name}Builder!!")
                appendLine("        }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key] via nested builder DSL.")
                appendLine("     * @throws NoSuchElementException if key is not found")
                appendLine("     */")
                appendLine("    inline fun $singularName(key: $keyTypeStr, block: ${elementTypeName}Builder.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            _${prop.name}Builder!![key] = _${prop.name}Builder!![key]!!.mutate(block)")
                appendLine("        } else {")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                val existing = _${prop.name}Base[key]")
                appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
                appendLine("                ${elementTypeName}Builder.from(existing)")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key], creating with [default] if absent.")
                appendLine("     */")
                appendLine("    inline fun ${singularName}OrCreate(")
                appendLine("        key: $keyTypeStr,")
                appendLine("        default: () -> $elementTypeStr,")
                appendLine("        block: ${elementTypeName}Builder.() -> Unit")
                appendLine("    ) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            val current = _${prop.name}Builder!![key] ?: default()")
                appendLine("            _${prop.name}Builder!![key] = current.mutate(block)")
                appendLine("        } else {")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                val existing = _${prop.name}Base[key] ?: default()")
                appendLine("                ${elementTypeName}Builder.from(existing)")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key] if present, no-op if absent.")
                appendLine("     */")
                appendLine("    inline fun ${singularName}OrNull(key: $keyTypeStr, block: ${elementTypeName}Builder.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            _${prop.name}Builder!![key]?.let { current ->")
                appendLine("                _${prop.name}Builder!![key] = current.mutate(block)")
                appendLine("            }")
                appendLine("        } else {")
                appendLine("            if (key in _${prop.name}Base || key in _${prop.name}SparseBuilders) {")
                appendLine("                val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                    ${elementTypeName}Builder.from(_${prop.name}Base[key]!!)")
                appendLine("                }")
                appendLine("                builder.block()")
                appendLine("            }")
                appendLine("        }")
                appendLine("    }")
            }
            else -> {}
        }
    }

    private fun generateSparseManualBuilderCollectionFields(prop: BuilderPropertyInfo): String = buildString {
        val typeStr = prop.type.toTypeName()
        val elementTypeStr = prop.elementType!!.toTypeName()
        val builderClass = prop.elementManualBuilder!!
        val builderSimpleName = builderClass.substringAfterLast('.')
        val singularName = singularize(prop.name)

        when (prop.collectionType) {
            CollectionType.LIST -> {
                appendLine()
                appendLine("    // Sparse list builder for ${prop.name} (via @ManualBuilder)")
                appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
                appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentList.Builder<$elementTypeStr>? = null")
                appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<Int, $builderSimpleName>()")
                appendLine()
                appendLine("    /**")
                appendLine("     * Direct access to the ${prop.name} list builder.")
                appendLine("     * Accessing this flushes any pending sparse builders.")
                appendLine("     */")
                appendLine("    val ${prop.name}: PersistentList.Builder<$elementTypeStr>")
                appendLine("        get() {")
                appendLine("            if (_${prop.name}Builder == null) {")
                appendLine("                var flushed = _${prop.name}Base")
                appendLine("                for ((index, builder) in _${prop.name}SparseBuilders) {")
                appendLine("                    flushed = flushed.set(index, builder.build())")
                appendLine("                }")
                appendLine("                _${prop.name}SparseBuilders.clear()")
                appendLine("                _${prop.name}Builder = flushed.builder()")
                appendLine("            }")
                appendLine("            return _${prop.name}Builder!!")
                appendLine("        }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to a single element at [index] via nested builder DSL.")
                appendLine("     * @throws IndexOutOfBoundsException if index is out of bounds")
                appendLine("     */")
                appendLine("    inline fun $singularName(index: Int, block: $builderSimpleName.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            val current = _${prop.name}Builder!![index]")
                appendLine("            val builder = $builderSimpleName.from(current)")
                appendLine("            builder.block()")
                appendLine("            _${prop.name}Builder!![index] = builder.build()")
                appendLine("        } else {")
                appendLine("            if (index < 0 || index >= _${prop.name}Base.size) {")
                appendLine("                throw IndexOutOfBoundsException(\"Index \$index out of bounds for size \${_${prop.name}Base.size}\")")
                appendLine("            }")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(index) {")
                appendLine("                $builderSimpleName.from(_${prop.name}Base[index])")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
            }
            CollectionType.MAP -> {
                val keyTypeStr = prop.keyType!!.toTypeName()

                appendLine()
                appendLine("    // Sparse map builder for ${prop.name} (via @ManualBuilder)")
                appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
                appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentMap.Builder<$keyTypeStr, $elementTypeStr>? = null")
                appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<$keyTypeStr, $builderSimpleName>()")
                appendLine()
                appendLine("    /**")
                appendLine("     * Direct access to the ${prop.name} map builder.")
                appendLine("     * Accessing this flushes any pending sparse builders.")
                appendLine("     */")
                appendLine("    val ${prop.name}: PersistentMap.Builder<$keyTypeStr, $elementTypeStr>")
                appendLine("        get() {")
                appendLine("            if (_${prop.name}Builder == null) {")
                appendLine("                var flushed = _${prop.name}Base")
                appendLine("                for ((key, builder) in _${prop.name}SparseBuilders) {")
                appendLine("                    flushed = flushed.put(key, builder.build())")
                appendLine("                }")
                appendLine("                _${prop.name}SparseBuilders.clear()")
                appendLine("                _${prop.name}Builder = flushed.builder()")
                appendLine("            }")
                appendLine("            return _${prop.name}Builder!!")
                appendLine("        }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key] via nested builder DSL.")
                appendLine("     * @throws NoSuchElementException if key is not found")
                appendLine("     */")
                appendLine("    inline fun $singularName(key: $keyTypeStr, block: $builderSimpleName.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            val current = _${prop.name}Builder!![key]")
                appendLine("                ?: throw NoSuchElementException(\"Key not found: \$key\")")
                appendLine("            val builder = $builderSimpleName.from(current)")
                appendLine("            builder.block()")
                appendLine("            _${prop.name}Builder!![key] = builder.build()")
                appendLine("        } else {")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                val existing = _${prop.name}Base[key]")
                appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
                appendLine("                $builderSimpleName.from(existing)")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key], creating with [default] if absent.")
                appendLine("     */")
                appendLine("    inline fun ${singularName}OrCreate(")
                appendLine("        key: $keyTypeStr,")
                appendLine("        default: () -> $elementTypeStr,")
                appendLine("        block: $builderSimpleName.() -> Unit")
                appendLine("    ) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            val current = _${prop.name}Builder!![key] ?: default()")
                appendLine("            val builder = $builderSimpleName.from(current)")
                appendLine("            builder.block()")
                appendLine("            _${prop.name}Builder!![key] = builder.build()")
                appendLine("        } else {")
                appendLine("            val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                val existing = _${prop.name}Base[key] ?: default()")
                appendLine("                $builderSimpleName.from(existing)")
                appendLine("            }")
                appendLine("            builder.block()")
                appendLine("        }")
                appendLine("    }")
                appendLine()
                appendLine("    /**")
                appendLine("     * Apply mutations to the value at [key] if present, no-op if absent.")
                appendLine("     */")
                appendLine("    inline fun ${singularName}OrNull(key: $keyTypeStr, block: $builderSimpleName.() -> Unit) {")
                appendLine("        if (_${prop.name}Builder != null) {")
                appendLine("            _${prop.name}Builder!![key]?.let { current ->")
                appendLine("                val builder = $builderSimpleName.from(current)")
                appendLine("                builder.block()")
                appendLine("                _${prop.name}Builder!![key] = builder.build()")
                appendLine("            }")
                appendLine("        } else {")
                appendLine("            if (key in _${prop.name}Base || key in _${prop.name}SparseBuilders) {")
                appendLine("                val builder = _${prop.name}SparseBuilders.getOrPut(key) {")
                appendLine("                    $builderSimpleName.from(_${prop.name}Base[key]!!)")
                appendLine("                }")
                appendLine("                builder.block()")
                appendLine("            }")
                appendLine("        }")
                appendLine("    }")
            }
            else -> {}
        }
    }

    private fun generateRegularCollectionFields(prop: BuilderPropertyInfo): String = buildString {
        val typeStr = prop.type.toTypeName()
        val builderType = buildCollectionBuilderType(prop)

        appendLine()
        appendLine("    // Regular collection builder for ${prop.name}")
        appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
        appendLine("    @PublishedApi internal var _${prop.name}Builder: $builderType? = null")
        appendLine()
        appendLine("    /** Access the ${prop.name} collection builder. */")
        appendLine("    val ${prop.name}: $builderType")
        appendLine("        get() {")
        appendLine("            if (_${prop.name}Builder == null) {")
        appendLine("                _${prop.name}Builder = _${prop.name}Base.builder()")
        appendLine("            }")
        appendLine("            return _${prop.name}Builder!!")
        appendLine("        }")
    }

    private fun buildSparseCollectionBuildExpression(prop: BuilderPropertyInfo): String {
        return when (prop.collectionType) {
            CollectionType.LIST -> """
                if (_${prop.name}Builder != null) {
                    _${prop.name}Builder!!.build()
                } else {
                    var result = _${prop.name}Base
                    for ((index, builder) in _${prop.name}SparseBuilders) {
                        result = result.set(index, builder.build())
                    }
                    result
                }
            """.trimIndent().prependIndent("            ").let {
                // Return as single expression using run block
                "run {\n$it\n        }"
            }
            CollectionType.MAP -> """
                if (_${prop.name}Builder != null) {
                    _${prop.name}Builder!!.build()
                } else {
                    var result = _${prop.name}Base
                    for ((key, builder) in _${prop.name}SparseBuilders) {
                        result = result.put(key, builder.build())
                    }
                    result
                }
            """.trimIndent().prependIndent("            ").let {
                "run {\n$it\n        }"
            }
            else -> "_${prop.name}Builder?.build() ?: _${prop.name}Base"
        }
    }

    private fun buildCollectionBuilderType(prop: BuilderPropertyInfo): String {
        val typeArgs = prop.type.arguments.map { it.type?.resolve()?.toTypeName() ?: "*" }

        return when (prop.collectionType) {
            CollectionType.LIST -> "PersistentList.Builder<${typeArgs[0]}>"
            CollectionType.MAP -> "PersistentMap.Builder<${typeArgs[0]}, ${typeArgs[1]}>"
            CollectionType.SET -> "PersistentSet.Builder<${typeArgs[0]}>"
            CollectionType.KIMERA_MAP -> "PersistentKimeraMap.Builder"  // No type params
            null -> error("Not a collection")
        }
    }

    private fun generateMutateFunction(
        className: String,
        properties: List<BuilderPropertyInfo>
    ): String = buildString {
        appendLine("/**")
        appendLine(" * Creates a mutated copy of this [$className] by applying [block] to a builder.")
        appendLine(" *")
        appendLine(" * Example:")
        appendLine(" * ```")
        appendLine(" * val updated = obj.mutate {")
        appendLine(" *     // Modify properties here")
        appendLine(" * }")
        appendLine(" * ```")
        appendLine(" */")
        appendLine("inline fun $className.mutate(block: ${className}Builder.() -> Unit): $className {")
        appendLine("    val builder = ${className}Builder.from(this)")
        appendLine("    builder.block()")
        appendLine("    return builder.build()")
        appendLine("}")
    }

    /**
     * Generates code for two-level nested DSL for PersistentMap<K, PersistentList<V>> or PersistentMap<K, PersistentMap<K2, V>>.
     * For `habitats: PersistentMap<Habitat, PersistentList<BirdState>>`, generates:
     * - `habitat(key) { bird(index) { ... } }` DSL
     */
    private fun generateNestedMapCollectionFields(prop: BuilderPropertyInfo, className: String): String = buildString {
        val typeStr = prop.type.toTypeName()
        val outerKeyTypeStr = prop.keyType!!.toTypeName()
        val nestedInfo = prop.nestedCollectionValue!!
        val innerElementTypeStr = nestedInfo.innerElementType.toTypeName()
        val singularName = singularize(prop.name)  // "habitats" -> "habitat"
        val contextClassName = "${singularName.replaceFirstChar { it.uppercase() }}ListContext"

        // Determine inner builder class if inner element has builder support
        val innerBuilderClass = when {
            nestedInfo.innerElementManualBuilder != null -> nestedInfo.innerElementManualBuilder.substringAfterLast('.')
            nestedInfo.innerElementHasBuilder -> nestedInfo.innerElementType.declaration.simpleName.asString() + "Builder"
            else -> null
        }

        // Derive inner singular name from element type name
        val innerSingular = when {
            innerBuilderClass != null -> {
                val elementTypeName = nestedInfo.innerElementType.declaration.simpleName.asString()
                // Convert "BirdState" -> "bird", "PlayerState" -> "player"
                elementTypeName.removeSuffix("State").replaceFirstChar { it.lowercase() }
            }
            else -> "item"
        }

        when (nestedInfo.valueCollectionType) {
            CollectionType.LIST -> generateMapOfListFields(
                prop, className, outerKeyTypeStr, innerElementTypeStr, innerBuilderClass,
                singularName, contextClassName, innerSingular, typeStr
            )
            CollectionType.MAP -> {
                val innerKeyTypeStr = nestedInfo.innerKeyType!!.toTypeName()
                generateMapOfMapFields(
                    prop, className, outerKeyTypeStr, innerKeyTypeStr, innerElementTypeStr, innerBuilderClass,
                    singularName, contextClassName, innerSingular, typeStr
                )
            }
            else -> {}
        }
    }

    private fun StringBuilder.generateMapOfListFields(
        prop: BuilderPropertyInfo,
        className: String,
        outerKeyTypeStr: String,
        innerElementTypeStr: String,
        innerBuilderClass: String?,
        singularName: String,
        contextClassName: String,
        innerSingular: String,
        typeStr: String
    ) {
        appendLine()
        appendLine("    // Two-level nested builder for ${prop.name}: Map<$outerKeyTypeStr, PersistentList<$innerElementTypeStr>>")
        appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
        appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentMap.Builder<$outerKeyTypeStr, PersistentList<$innerElementTypeStr>>? = null")

        // Only track sparse builders if inner element has builder
        if (innerBuilderClass != null) {
            appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<$outerKeyTypeStr, MutableMap<Int, $innerBuilderClass>>()")
        }
        appendLine()

        // Direct accessor - flushes sparse builders
        appendLine("    /**")
        appendLine("     * Direct access to the ${prop.name} map builder.")
        appendLine("     * Accessing this flushes any pending sparse builders.")
        appendLine("     */")
        appendLine("    val ${prop.name}: PersistentMap.Builder<$outerKeyTypeStr, PersistentList<$innerElementTypeStr>>")
        appendLine("        get() {")
        appendLine("            if (_${prop.name}Builder == null) {")
        if (innerBuilderClass != null) {
            appendLine("                var flushed = _${prop.name}Base")
            appendLine("                for ((key, indexBuilders) in _${prop.name}SparseBuilders) {")
            appendLine("                    var list = flushed[key] ?: continue")
            appendLine("                    for ((index, builder) in indexBuilders) {")
            appendLine("                        list = list.set(index, builder.build())")
            appendLine("                    }")
            appendLine("                    flushed = flushed.put(key, list)")
            appendLine("                }")
            appendLine("                _${prop.name}SparseBuilders.clear()")
            appendLine("                _${prop.name}Builder = flushed.builder()")
        } else {
            appendLine("                _${prop.name}Builder = _${prop.name}Base.builder()")
        }
        appendLine("            }")
        appendLine("            return _${prop.name}Builder!!")
        appendLine("        }")
        appendLine()

        // Nested DSL function
        appendLine("    /**")
        appendLine("     * Access elements in the list at [key] via nested builder DSL.")
        appendLine("     * @throws NoSuchElementException if key is not found")
        appendLine("     */")
        appendLine("    inline fun $singularName(key: $outerKeyTypeStr, block: $contextClassName.() -> Unit) {")
        appendLine("        val context = $contextClassName(this, key)")
        appendLine("        context.block()")
        appendLine("    }")
        appendLine()

        // OrNull variant
        appendLine("    /**")
        appendLine("     * Access elements in the list at [key] via nested builder DSL, or no-op if key is absent.")
        appendLine("     */")
        appendLine("    inline fun ${singularName}OrNull(key: $outerKeyTypeStr, block: $contextClassName.() -> Unit) {")
        appendLine("        val exists = if (_${prop.name}Builder != null) key in _${prop.name}Builder!! else key in _${prop.name}Base")
        appendLine("        if (exists) {")
        appendLine("            val context = $contextClassName(this, key)")
        appendLine("            context.block()")
        appendLine("        }")
        appendLine("    }")
        appendLine()

        // Generate inner context class
        appendLine("    /**")
        appendLine("     * Context for accessing list elements at a specific key in ${prop.name}.")
        appendLine("     */")
        appendLine("    inner class $contextClassName(")
        appendLine("        @PublishedApi internal val builder: ${className}Builder,")
        appendLine("        @PublishedApi internal val key: $outerKeyTypeStr")
        appendLine("    ) {")

        if (innerBuilderClass != null) {
            // Generate sparse element DSL
            appendLine()
            appendLine("        /**")
            appendLine("         * Apply mutations to a single element at [index] via nested builder DSL.")
            appendLine("         * @throws IndexOutOfBoundsException if index is out of bounds")
            appendLine("         */")
            appendLine("        inline fun $innerSingular(index: Int, block: $innerBuilderClass.() -> Unit) {")
            appendLine("            if (builder._${prop.name}Builder != null) {")
            appendLine("                val list = builder._${prop.name}Builder!![key]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
            appendLine("                if (index < 0 || index >= list.size) {")
            appendLine("                    throw IndexOutOfBoundsException(\"Index \$index out of bounds for size \${list.size}\")")
            appendLine("                }")
            appendLine("                val elementBuilder = $innerBuilderClass.from(list[index])")
            appendLine("                elementBuilder.block()")
            appendLine("                builder._${prop.name}Builder!![key] = list.set(index, elementBuilder.build())")
            appendLine("            } else {")
            appendLine("                val list = builder._${prop.name}Base[key]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
            appendLine("                if (index < 0 || index >= list.size) {")
            appendLine("                    throw IndexOutOfBoundsException(\"Index \$index out of bounds for size \${list.size}\")")
            appendLine("                }")
            appendLine("                val sparseForKey = builder._${prop.name}SparseBuilders.getOrPut(key) { mutableMapOf() }")
            appendLine("                val elementBuilder = sparseForKey.getOrPut(index) {")
            appendLine("                    $innerBuilderClass.from(list[index])")
            appendLine("                }")
            appendLine("                elementBuilder.block()")
            appendLine("            }")
            appendLine("        }")
            appendLine()
            appendLine("        /**")
            appendLine("         * Apply mutations to a single element at [index] if in bounds, no-op otherwise.")
            appendLine("         */")
            appendLine("        inline fun ${innerSingular}OrNull(index: Int, block: $innerBuilderClass.() -> Unit) {")
            appendLine("            val list = if (builder._${prop.name}Builder != null) {")
            appendLine("                builder._${prop.name}Builder!![key]")
            appendLine("            } else {")
            appendLine("                builder._${prop.name}Base[key]")
            appendLine("            }")
            appendLine("            if (list != null && index in list.indices) {")
            appendLine("                $innerSingular(index, block)")
            appendLine("            }")
            appendLine("        }")
        } else {
            // No sparse element DSL, just provide list access
            appendLine()
            appendLine("        /**")
            appendLine("         * Direct access to the list at this key.")
            appendLine("         * Note: The list elements do not have builder support.")
            appendLine("         */")
            appendLine("        val list: PersistentList<$innerElementTypeStr>")
            appendLine("            get() = if (builder._${prop.name}Builder != null) {")
            appendLine("                builder._${prop.name}Builder!![key]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
            appendLine("            } else {")
            appendLine("                builder._${prop.name}Base[key]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$key\")")
            appendLine("            }")
        }

        appendLine("    }")
    }

    private fun StringBuilder.generateMapOfMapFields(
        prop: BuilderPropertyInfo,
        className: String,
        outerKeyTypeStr: String,
        innerKeyTypeStr: String,
        innerElementTypeStr: String,
        innerBuilderClass: String?,
        singularName: String,
        contextClassName: String,
        innerSingular: String,
        typeStr: String
    ) {
        appendLine()
        appendLine("    // Two-level nested builder for ${prop.name}: Map<$outerKeyTypeStr, PersistentMap<$innerKeyTypeStr, $innerElementTypeStr>>")
        appendLine("    @PublishedApi internal var _${prop.name}Base: $typeStr = _${prop.name}Base")
        appendLine("    @PublishedApi internal var _${prop.name}Builder: PersistentMap.Builder<$outerKeyTypeStr, PersistentMap<$innerKeyTypeStr, $innerElementTypeStr>>? = null")

        // Only track sparse builders if inner element has builder
        if (innerBuilderClass != null) {
            appendLine("    @PublishedApi internal val _${prop.name}SparseBuilders = mutableMapOf<$outerKeyTypeStr, MutableMap<$innerKeyTypeStr, $innerBuilderClass>>()")
        }
        appendLine()

        // Direct accessor
        appendLine("    /**")
        appendLine("     * Direct access to the ${prop.name} map builder.")
        appendLine("     * Accessing this flushes any pending sparse builders.")
        appendLine("     */")
        appendLine("    val ${prop.name}: PersistentMap.Builder<$outerKeyTypeStr, PersistentMap<$innerKeyTypeStr, $innerElementTypeStr>>")
        appendLine("        get() {")
        appendLine("            if (_${prop.name}Builder == null) {")
        if (innerBuilderClass != null) {
            appendLine("                var flushed = _${prop.name}Base")
            appendLine("                for ((outerKey, innerBuilders) in _${prop.name}SparseBuilders) {")
            appendLine("                    var innerMap = flushed[outerKey] ?: continue")
            appendLine("                    for ((innerKey, builder) in innerBuilders) {")
            appendLine("                        innerMap = innerMap.put(innerKey, builder.build())")
            appendLine("                    }")
            appendLine("                    flushed = flushed.put(outerKey, innerMap)")
            appendLine("                }")
            appendLine("                _${prop.name}SparseBuilders.clear()")
            appendLine("                _${prop.name}Builder = flushed.builder()")
        } else {
            appendLine("                _${prop.name}Builder = _${prop.name}Base.builder()")
        }
        appendLine("            }")
        appendLine("            return _${prop.name}Builder!!")
        appendLine("        }")
        appendLine()

        // Nested DSL function
        appendLine("    /**")
        appendLine("     * Access elements in the inner map at [key] via nested builder DSL.")
        appendLine("     * @throws NoSuchElementException if key is not found")
        appendLine("     */")
        appendLine("    inline fun $singularName(key: $outerKeyTypeStr, block: $contextClassName.() -> Unit) {")
        appendLine("        val context = $contextClassName(this, key)")
        appendLine("        context.block()")
        appendLine("    }")
        appendLine()

        // Generate inner context class
        appendLine("    /**")
        appendLine("     * Context for accessing inner map elements at a specific key in ${prop.name}.")
        appendLine("     */")
        appendLine("    inner class $contextClassName(")
        appendLine("        @PublishedApi internal val builder: ${className}Builder,")
        appendLine("        @PublishedApi internal val outerKey: $outerKeyTypeStr")
        appendLine("    ) {")

        if (innerBuilderClass != null) {
            // Generate sparse element DSL for inner map
            appendLine()
            appendLine("        /**")
            appendLine("         * Apply mutations to the value at [innerKey] via nested builder DSL.")
            appendLine("         * @throws NoSuchElementException if innerKey is not found")
            appendLine("         */")
            appendLine("        inline fun $innerSingular(innerKey: $innerKeyTypeStr, block: $innerBuilderClass.() -> Unit) {")
            appendLine("            if (builder._${prop.name}Builder != null) {")
            appendLine("                val innerMap = builder._${prop.name}Builder!![outerKey]")
            appendLine("                    ?: throw NoSuchElementException(\"Outer key not found: \$outerKey\")")
            appendLine("                val existing = innerMap[innerKey]")
            appendLine("                    ?: throw NoSuchElementException(\"Inner key not found: \$innerKey\")")
            appendLine("                val elementBuilder = $innerBuilderClass.from(existing)")
            appendLine("                elementBuilder.block()")
            appendLine("                builder._${prop.name}Builder!![outerKey] = innerMap.put(innerKey, elementBuilder.build())")
            appendLine("            } else {")
            appendLine("                val innerMap = builder._${prop.name}Base[outerKey]")
            appendLine("                    ?: throw NoSuchElementException(\"Outer key not found: \$outerKey\")")
            appendLine("                val sparseForKey = builder._${prop.name}SparseBuilders.getOrPut(outerKey) { mutableMapOf() }")
            appendLine("                val elementBuilder = sparseForKey.getOrPut(innerKey) {")
            appendLine("                    val existing = innerMap[innerKey]")
            appendLine("                        ?: throw NoSuchElementException(\"Inner key not found: \$innerKey\")")
            appendLine("                    $innerBuilderClass.from(existing)")
            appendLine("                }")
            appendLine("                elementBuilder.block()")
            appendLine("            }")
            appendLine("        }")
            appendLine()
            appendLine("        /**")
            appendLine("         * Apply mutations to the value at [innerKey] if present, no-op otherwise.")
            appendLine("         */")
            appendLine("        inline fun ${innerSingular}OrNull(innerKey: $innerKeyTypeStr, block: $innerBuilderClass.() -> Unit) {")
            appendLine("            val innerMap = if (builder._${prop.name}Builder != null) {")
            appendLine("                builder._${prop.name}Builder!![outerKey]")
            appendLine("            } else {")
            appendLine("                builder._${prop.name}Base[outerKey]")
            appendLine("            }")
            appendLine("            if (innerMap != null && innerKey in innerMap) {")
            appendLine("                $innerSingular(innerKey, block)")
            appendLine("            }")
            appendLine("        }")
        } else {
            // No sparse element DSL
            appendLine()
            appendLine("        /**")
            appendLine("         * Direct access to the inner map at this key.")
            appendLine("         * Note: The map values do not have builder support.")
            appendLine("         */")
            appendLine("        val map: PersistentMap<$innerKeyTypeStr, $innerElementTypeStr>")
            appendLine("            get() = if (builder._${prop.name}Builder != null) {")
            appendLine("                builder._${prop.name}Builder!![outerKey]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$outerKey\")")
            appendLine("            } else {")
            appendLine("                builder._${prop.name}Base[outerKey]")
            appendLine("                    ?: throw NoSuchElementException(\"Key not found: \$outerKey\")")
            appendLine("            }")
        }

        appendLine("    }")
    }

    /**
     * Generates the build expression for nested map collections.
     */
    private fun buildNestedMapCollectionBuildExpression(prop: BuilderPropertyInfo): String {
        val nestedInfo = prop.nestedCollectionValue!!
        val hasInnerBuilder = nestedInfo.innerElementHasBuilder || nestedInfo.innerElementManualBuilder != null

        return if (hasInnerBuilder) {
            when (nestedInfo.valueCollectionType) {
                CollectionType.LIST -> """
                    run {
                        if (_${prop.name}Builder != null) {
                            _${prop.name}Builder!!.build()
                        } else {
                            var result = _${prop.name}Base
                            for ((key, indexBuilders) in _${prop.name}SparseBuilders) {
                                var list = result[key] ?: continue
                                for ((index, builder) in indexBuilders) {
                                    list = list.set(index, builder.build())
                                }
                                result = result.put(key, list)
                            }
                            result
                        }
                    }
                """.trimIndent().prependIndent("        ")
                CollectionType.MAP -> """
                    run {
                        if (_${prop.name}Builder != null) {
                            _${prop.name}Builder!!.build()
                        } else {
                            var result = _${prop.name}Base
                            for ((outerKey, innerBuilders) in _${prop.name}SparseBuilders) {
                                var innerMap = result[outerKey] ?: continue
                                for ((innerKey, builder) in innerBuilders) {
                                    innerMap = innerMap.put(innerKey, builder.build())
                                }
                                result = result.put(outerKey, innerMap)
                            }
                            result
                        }
                    }
                """.trimIndent().prependIndent("        ")
                else -> "_${prop.name}Builder?.build() ?: _${prop.name}Base"
            }
        } else {
            "_${prop.name}Builder?.build() ?: _${prop.name}Base"
        }
    }

    private fun singularize(plural: String): String {
        return when {
            plural.endsWith("ies") -> plural.dropLast(3) + "y"
            plural.endsWith("ses") -> plural.dropLast(2) // addresses -> addres (not ideal, but handles classes -> clas)
            plural.endsWith("es") -> plural.dropLast(2)
            plural.endsWith("s") -> plural.dropLast(1)
            else -> "${plural}Item"
        }
    }

    private fun writeGeneratedFile(
        packageName: String,
        fileName: String,
        content: String,
        originatingFile: KSFile
    ) {
        codeGenerator.createNewFile(
            dependencies = Dependencies(true, originatingFile),
            packageName = packageName,
            fileName = fileName,
            extensionName = "kt"
        ).bufferedWriter().use { writer ->
            writer.write(content)
        }
    }

    private fun KSType.toTypeName(): String {
        val baseType = declaration.simpleName.asString()
        val typeArgs = arguments

        if (typeArgs.isEmpty()) {
            return if (isMarkedNullable) "$baseType?" else baseType
        }

        val typeArgsString = typeArgs.joinToString(", ") { arg ->
            arg.type?.resolve()?.toTypeName() ?: "*"
        }

        val fullType = "$baseType<$typeArgsString>"
        return if (isMarkedNullable) "$fullType?" else fullType
    }
}

data class BuilderPropertyInfo(
    val name: String,
    val type: KSType,
    val isCollection: Boolean,
    val collectionType: CollectionType?,
    val isNestedBuilder: Boolean = false,
    val elementHasBuilder: Boolean = false,
    val elementType: KSType? = null,
    val keyType: KSType? = null,
    /** Qualified name of the manual builder class, if property type has @ManualBuilder */
    val manualBuilderClass: String? = null,
    /** Qualified name of the manual builder for collection element type, if applicable */
    val elementManualBuilder: String? = null,
    /** Info about nested collections when map value is PersistentList or PersistentMap */
    val nestedCollectionValue: NestedCollectionValueInfo? = null
)

/**
 * Information about nested collections when a map's value type is itself a collection.
 * Used to generate two-level nested DSL like `habitat(key) { bird(index) { ... } }`.
 */
data class NestedCollectionValueInfo(
    /** The collection type of the value (LIST or MAP) */
    val valueCollectionType: CollectionType,
    /** For nested MAP only: the inner key type */
    val innerKeyType: KSType?,
    /** The innermost element type (e.g., BirdState for PersistentMap<Habitat, PersistentList<BirdState>>) */
    val innerElementType: KSType,
    /** Whether the inner element type has @Builder annotation */
    val innerElementHasBuilder: Boolean,
    /** Qualified name of the manual builder class for inner element, if applicable */
    val innerElementManualBuilder: String?
)

enum class CollectionType {
    LIST,        // PersistentList<T>
    MAP,         // PersistentMap<K, V>
    SET,         // PersistentSet<T>
    KIMERA_MAP   // PersistentKimeraMap (no type params)
}
