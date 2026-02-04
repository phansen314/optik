package tech.codingzen.optik.core

/**
 * Interface for builders that can produce immutable values.
 * Manual builders for value classes (like BirdStateBuilder) implement this
 * to enable integration with the @Builder annotation processor.
 */
interface BuilderOf<T> {
    fun build(): T
}

/**
 * Factory interface for creating builders from existing values.
 * Implement this in builder companion objects to enable nested DSL generation.
 *
 * Example:
 * ```
 * class PlayerFoodStateBuilder private constructor(...) : BuilderOf<PlayerFoodState> {
 *     companion object : BuilderFactory<PlayerFoodState, PlayerFoodStateBuilder> {
 *         override fun from(source: PlayerFoodState) = PlayerFoodStateBuilder(source)
 *     }
 * }
 * ```
 */
interface BuilderFactory<T, B : BuilderOf<T>> {
    fun from(source: T): B
}
