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
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Modifier

class LensesProcessor(
  private val codeGenerator: CodeGenerator,
  private val logger: KSPLogger
) : SymbolProcessor {

  // Track which types have @Lenses for nested lens generation
  private val lensedTypes = mutableSetOf<String>()

  override fun process(resolver: Resolver): List<KSAnnotated> {
    // Find all classes annotated with @Lenses
    val annotatedClasses = resolver
      .getSymbolsWithAnnotation("tech.codingzen.optik.core.Lenses")
      .filterIsInstance<KSClassDeclaration>()
      .toList()

    if (annotatedClasses.isEmpty()) {
      return emptyList()
    }

    // First pass: collect all @Lenses type names
    annotatedClasses.forEach { classDecl ->
      classDecl.qualifiedName?.asString()?.let { lensedTypes.add(it) }
    }

    // Second pass: generate code with knowledge of all @Lenses types
    annotatedClasses.forEach { classDecl ->
      try {
        processClass(classDecl, resolver)
      } catch (e: Exception) {
        logger.error("Error processing ${classDecl.simpleName.asString()}: ${e.message}", classDecl)
      }
    }

    return emptyList()
  }

  private fun processClass(classDecl: KSClassDeclaration, resolver: Resolver) {
    // Validation
    if (!validateClass(classDecl)) {
      return
    }

    val properties = extractProperties(classDecl, resolver)
    val hasCompanion = hasCompanionObject(classDecl)
    val generatedCode = generateLensFile(classDecl, properties, hasCompanion)

    // Write to file
    val packageName = classDecl.packageName.asString()
    val className = classDecl.simpleName.asString()
    val fileName = "${className}.lenses"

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
      logger.error("@Lenses requires a data class", classDecl)
      return false
    }

    // Must have a primary constructor
    val primaryConstructor = classDecl.primaryConstructor
    if (primaryConstructor == null) {
      logger.error("@Lenses requires a primary constructor", classDecl)
      return false
    }

    // Check properties for var (mutable) declarations
    val properties = classDecl.getAllProperties().filter { prop ->
      primaryConstructor.parameters.any { it.name == prop.simpleName }
    }.toList()

    val mutableProps = properties.filter { it.isMutable }
    if (mutableProps.isNotEmpty()) {
      mutableProps.forEach { prop ->
        logger.error(
          "@Lenses requires all constructor parameters to be val (found: var ${prop.simpleName.asString()})",
          prop
        )
      }
      return false
    }

    return true
  }

  private fun extractProperties(
    classDecl: KSClassDeclaration,
    resolver: Resolver
  ): List<PropertyInfo> {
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
      PropertyInfo(
        name = paramName,
        type = type,
        isNullable = type.isMarkedNullable,
        hasLensAnnotation = hasLensAnnotation(type)
      )
    }
  }

  private fun hasLensAnnotation(type: KSType): Boolean {
    val qualifiedName = type.declaration.qualifiedName?.asString() ?: return false
    return qualifiedName in lensedTypes
  }

  private fun hasCompanionObject(classDecl: KSClassDeclaration): Boolean {
    return classDecl.declarations
      .filterIsInstance<KSClassDeclaration>()
      .any { it.isCompanionObject }
  }

  private fun generateLensFile(
    classDecl: KSClassDeclaration,
    properties: List<PropertyInfo>,
    hasCompanion: Boolean
  ): String {
    val packageName = classDecl.packageName.asString()
    val requiredImports = collectRequiredImports(properties, packageName)

    return buildString {
      appendLine("package $packageName")
      appendLine()
      appendLine("import tech.codingzen.optik.core.Lens")
      appendLine("import tech.codingzen.optik.core.plus")

      // Add imports for kotlinx collections and other types
      requiredImports.forEach { import ->
        appendLine("import $import")
      }

      appendLine()

      // Generate nested lens class (for property chaining)
      append(generateNestedLensClass(classDecl, properties))
      appendLine()

      // Generate implementation object
      append(generateImplementationObject(classDecl, properties))
      appendLine()

      // Generate companion extensions if companion exists
      if (hasCompanion) {
        append(generateCompanionExtensions(classDecl, properties))
      }
    }
  }

  private fun collectRequiredImports(properties: List<PropertyInfo>, currentPackage: String): Set<String> {
    val imports = mutableSetOf<String>()

    properties.forEach { prop ->
      collectTypeImports(prop.type, imports, currentPackage)

      // Import generated NestedLens classes for properties with @Lenses from different packages
      if (prop.hasLensAnnotation) {
        val typePackage = prop.type.declaration.packageName.asString()
        val typeName = prop.type.declaration.simpleName.asString()
        if (typePackage.isNotEmpty() && typePackage != currentPackage) {
          // Import the generated NestedLens class (e.g., GameStateNestedLens)
          imports.add("$typePackage.${typeName}NestedLens")
        }
      }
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

    // Recursively check type arguments
    type.arguments.forEach { arg ->
      arg.type?.resolve()?.let { argType ->
        collectTypeImports(argType, imports, currentPackage)
      }
    }
  }

  private fun generateNestedLensClass(
    classDecl: KSClassDeclaration,
    properties: List<PropertyInfo>
  ): String {
    val className = classDecl.simpleName.asString()

    return buildString {
      appendLine("class ${className}NestedLens<S>(")
      appendLine("  private val parent: Lens<S, $className>")
      appendLine(") : Lens<S, $className> by parent {")
      appendLine()

      properties.forEach { prop ->
        val propName = prop.name

        if (prop.hasLensAnnotation) {
          // Property is also @Lenses type - return nested lens
          val nestedTypeName = prop.type.declaration.simpleName.asString()
          appendLine("  val $propName: ${nestedTypeName}NestedLens<S>")
          appendLine("    get() = ${nestedTypeName}NestedLens(")
          appendLine("      parent + ${className}LensesImpl.$propName")
          appendLine("    )")
        } else {
          // Leaf property - return regular lens
          val typeString = prop.type.toTypeName()
          appendLine("  val $propName: Lens<S, $typeString>")
          appendLine("    get() = parent + ${className}LensesImpl.$propName")
        }
        appendLine()
      }

      appendLine("}")
    }
  }

  private fun generateImplementationObject(
    classDecl: KSClassDeclaration,
    properties: List<PropertyInfo>
  ): String {
    val className = classDecl.simpleName.asString()

    return buildString {
      appendLine("internal object ${className}LensesImpl {")

      properties.forEach { prop ->
        val propName = prop.name
        val baseLens = """
          Lens(
            getter = { it.$propName },
            setter = { s, v -> s.copy($propName = v) }
          )
        """.trimIndent()

        if (prop.hasLensAnnotation) {
          // Wrap in nested lens for chaining
          val nestedTypeName = prop.type.declaration.simpleName.asString()
          appendLine("  val $propName: ${nestedTypeName}NestedLens<$className> =")
          appendLine("    ${nestedTypeName}NestedLens(")
          appendLine("      $baseLens")
          appendLine("    )")
        } else {
          // Regular lens
          val typeString = prop.type.toTypeName()
          appendLine("  val $propName: Lens<$className, $typeString> =")
          appendLine("    $baseLens")
        }
        appendLine()
      }

      appendLine("}")
    }
  }

  private fun generateCompanionExtensions(
    classDecl: KSClassDeclaration,
    properties: List<PropertyInfo>
  ): String {
    val className = classDecl.simpleName.asString()

    return buildString {
      properties.forEach { prop ->
        val propName = prop.name

        if (prop.hasLensAnnotation) {
          val nestedTypeName = prop.type.declaration.simpleName.asString()
          appendLine("val $className.Companion.$propName: ${nestedTypeName}NestedLens<$className>")
        } else {
          val typeString = prop.type.toTypeName()
          appendLine("val $className.Companion.$propName: Lens<$className, $typeString>")
        }

        appendLine("  get() = ${className}LensesImpl.$propName")
        appendLine()
      }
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

data class PropertyInfo(
  val name: String,
  val type: KSType,
  val isNullable: Boolean,
  val hasLensAnnotation: Boolean
)
