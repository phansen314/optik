package tech.codingzen.optik.core

interface Lens<S, V> {
  operator fun get(source: S): V
  fun set(source: S, newValue: V): S

  companion object {
    operator fun <S, V> invoke(getter: (S) -> V, setter: (S, V) -> S): Lens<S, V> =
      Impl(getter = getter, setter = setter)
  }

  data class Impl<S, V>(val getter: (S) -> V, val setter: (S, V) -> S) : Lens<S, V> {
    override fun get(source: S): V = getter(source)
    override fun set(source: S, newValue: V): S = setter(source, newValue)
  }
}

infix operator fun <S, V, W> Lens<S, V>.plus(next: Lens<V, W>): Lens<S, W> =
  Lens(
    getter = { s -> next[this@plus[s]] },
    setter = { s, w -> this@plus.set(s, next.set(this@plus[s], w)) }
  )

fun <S, V> Lens<S, V>.mod(source: S, fn: (V) -> V): S = set(source, fn(get(source)))

interface OptionalLens<S, V> {
  operator fun get(source: S): V?
  fun set(source: S, newValue: V): S

  companion object {
    operator fun <S, V> invoke(getter: (S) -> V?, setter: (S, V) -> S): OptionalLens<S, V> =
      Impl(getter = getter, setter = setter)
  }

  data class Impl<S, V>(val getter: (S) -> V?, val setter: (S, V) -> S) : OptionalLens<S, V> {
    override fun get(source: S): V? = getter(source)
    override fun set(source: S, newValue: V): S = setter(source, newValue)
  }
}

// Modify an optional value if present, no-op if absent
fun <S, V> OptionalLens<S, V>.mod(source: S, fn: (V) -> V): S =
  get(source)?.let { set(source, fn(it)) } ?: source

// Get with default fallback
fun <S, V> OptionalLens<S, V>.getOrElse(source: S, default: V): V =
  get(source) ?: default

/**
 * Converts this [OptionalLens] to a [Lens] by providing a default value when the optional is absent.
 *
 * The returned Lens will:
 * - **Get**: Return the value if present, otherwise return the default
 * - **Set**: Delegate to the OptionalLens setter
 *
 * This is useful when you want to treat an optional value as always present with a sensible fallback,
 * while still being able to compose it with other lenses.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(...))
 * val firstPlayerLens = GameState.players.first().required(Player.EMPTY)
 * val player = firstPlayerLens[state] // Never null, returns Player.EMPTY if list is empty
 *
 * // Can compose with other lenses
 * val firstPlayerNameLens = GameState.players.first().required(Player.EMPTY) + Player.name
 * ```
 *
 * @param default The default value to return when the optional is absent
 * @return A [Lens] that never returns null
 */
fun <S, V> OptionalLens<S, V>.required(default: V): Lens<S, V> =
  Lens(
    getter = { s -> this[s] ?: default },
    setter = { s, v -> this.set(s, v) }
  )

/**
 * Converts this [OptionalLens] to a [Lens] by throwing an exception when the optional is absent.
 *
 * The returned Lens will:
 * - **Get**: Return the value if present, otherwise throw the exception created by the block
 * - **Set**: Delegate to the OptionalLens setter
 *
 * The block receives the source state, allowing for contextual error messages.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(...))
 * val firstPlayerLens = GameState.players.first().requiredOrThrow { s ->
 *   IllegalStateException("Game state has no players: $s")
 * }
 * val player = firstPlayerLens[state] // Throws if list is empty
 *
 * // Can compose with other lenses
 * val firstPlayerHealthLens = GameState.players.first().requiredOrThrow { s ->
 *   NoSuchElementException("Cannot access player health in state: $s")
 * } + Player.health
 * ```
 *
 * @param block Function that receives the source state and creates an exception to throw
 * @return A [Lens] that throws when the value is absent
 */
fun <S, V> OptionalLens<S, V>.requiredOrThrow(block: (S) -> Exception): Lens<S, V> =
  Lens(
    getter = { s -> this[s] ?: throw block(s) },
    setter = { s, v -> this.set(s, v) }
  )

// OptionalLens + Lens = OptionalLens
// Example: players.at(0) + PlayerStateLenses.food
infix operator fun <S, V, W> OptionalLens<S, V>.plus(next: Lens<V, W>): OptionalLens<S, W> =
  OptionalLens(
    getter = { s -> this[s]?.let { next[it] } },
    setter = { s, w ->
      this[s]?.let { v -> this.set(s, next.set(v, w)) } ?: s
    }
  )

// Lens + OptionalLens = OptionalLens
// Example: GameStateLenses.players + players.find { it.id == targetId }
infix operator fun <S, V, W> Lens<S, V>.plus(next: OptionalLens<V, W>): OptionalLens<S, W> =
  OptionalLens(
    getter = { s -> next[this[s]] },
    setter = { s, w -> this.set(s, next.set(this[s], w)) }
  )

// OptionalLens + OptionalLens = OptionalLens
// Example: GameStateLenses.player(0) + PlayerBoardLenses.habitat(Habitat.FOREST)
infix operator fun <S, V, W> OptionalLens<S, V>.plus(next: OptionalLens<V, W>): OptionalLens<S, W> =
  OptionalLens(
    getter = { s -> this[s]?.let { next[it] } },
    setter = { s, w ->
      this[s]?.let { v -> this.set(s, next.set(v, w)) } ?: s
    }
  )
