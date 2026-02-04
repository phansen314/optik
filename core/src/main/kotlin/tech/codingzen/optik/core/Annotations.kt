package tech.codingzen.optik.core

import kotlin.reflect.KClass

/**
 * Marks a data class for lens generation.
 *
 * The annotation processor will generate:
 * - A `*NestedLens` class for property chaining
 * - Extension properties on the companion object for each property
 *
 * Requirements:
 * - Must be a data class
 * - Must have a primary constructor
 * - All constructor parameters must be val (immutable)
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class Lenses

/**
 * Marks a data class for builder generation.
 *
 * The annotation processor will generate:
 * - A `*Builder` class with mutable properties
 * - A `mutate` extension function for fluent updates
 *
 * Requirements:
 * - Must be a data class
 * - Must have a primary constructor
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class Builder

/**
 * Marks a class that has a manually-written builder.
 *
 * This allows the builder processor to generate nested builder DSL
 * for properties of this type, using the specified builder class.
 *
 * The builder class must implement:
 * - A companion object with `fun from(source: T): Builder`
 * - A `fun build(): T` method
 *
 * @param builderClass The KClass of the manual builder
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class ManualBuilder(val builderClass: KClass<*>)
