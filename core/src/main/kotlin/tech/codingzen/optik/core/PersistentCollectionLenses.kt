package tech.codingzen.optik.core

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet

// ==================== PersistentList Extensions ====================

/**
 * Creates an [OptionalLens] that focuses on an element at a specific index in a [PersistentList].
 *
 * **Get behavior:**
 * - Returns the element if the index is valid (0 <= index < size)
 * - Returns null if the index is out of bounds
 *
 * **Set behavior:**
 * - If 0 <= index < size: Updates the element at that index
 * - If index == size: Appends the new value to the end of the list (special case)
 * - Otherwise: No-op, returns the original state unchanged
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2, player3))
 * val firstPlayerLens = GameState.players.at(0)
 *
 * firstPlayerLens[state] // Returns player1
 * firstPlayerLens.set(state, newPlayer) // Updates player1
 *
 * val appendLens = GameState.players.at(state.players.size)
 * appendLens.set(state, player4) // Appends player4 to the end
 * ```
 *
 * @param index The index of the element to focus on
 * @return An [OptionalLens] focused on the element at the given index
 */
fun <S, T> Lens<S, PersistentList<T>>.at(index: Int): OptionalLens<S, T> =
  OptionalLens(
    getter = { s ->
      val list = this[s]
      if (index >= 0 && index < list.size) list[index] else null
    },
    setter = { s, newValue ->
      val list = this[s]
      when {
        index >= 0 && index < list.size ->
          this.set(s, list.set(index, newValue))
        index == list.size ->
          this.set(s, list.add(newValue))  // Append at end
        else ->
          s  // Invalid index, no-op
      }
    }
  )

/**
 * Creates an [OptionalLens] that focuses on the first element of a [PersistentList].
 *
 * Returns null if the list is empty. Setting a value when the list is empty is a no-op.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2))
 * val firstLens = GameState.players.first()
 * firstLens[state] // Returns player1
 * ```
 */
fun <S, T> Lens<S, PersistentList<T>>.first(): OptionalLens<S, T> =
  OptionalLens(
    getter = { s ->
      val list = this[s]
      if (list.isEmpty()) null else list[0]
    },
    setter = { s, newValue ->
      val list = this[s]
      if (list.isEmpty()) s else this.set(s, list.set(0, newValue))
    }
  )

/**
 * Creates an [OptionalLens] that focuses on the last element of a [PersistentList].
 *
 * Returns null if the list is empty. Setting a value when the list is empty is a no-op.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2))
 * val lastLens = GameState.players.last()
 * lastLens[state] // Returns player2
 * ```
 */
fun <S, T> Lens<S, PersistentList<T>>.last(): OptionalLens<S, T> =
  OptionalLens(
    getter = { s ->
      val list = this[s]
      if (list.isEmpty()) null else list[list.size - 1]
    },
    setter = { s, newValue ->
      val list = this[s]
      if (list.isEmpty()) s else this.set(s, list.set(list.size - 1, newValue))
    }
  )

/**
 * Creates an [OptionalLens] that focuses on the first element matching a predicate in a [PersistentList].
 *
 * Returns null if no element matches. Setting a value when no element matches is a no-op.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2, player3))
 * val johnLens = GameState.players.find { it.name == "John" }
 * johnLens[state] // Returns the first player named "John", or null
 * johnLens.set(state, updatedJohn) // Updates the first player named "John"
 * ```
 *
 * @param predicate Function to test each element
 * @return An [OptionalLens] focused on the first matching element
 */
@JvmName("findInPersistentList")
fun <S, T> Lens<S, PersistentList<T>>.find(predicate: (T) -> Boolean): OptionalLens<S, T> =
  OptionalLens(
    getter = { s ->
      this[s].firstOrNull(predicate)
    },
    setter = { s, newValue ->
      val list = this[s]
      val index = list.indexOfFirst(predicate)
      if (index >= 0) this.set(s, list.set(index, newValue)) else s
    }
  )

/**
 * Creates a function that appends a value to the end of a [PersistentList].
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2))
 * val updater = GameState.players.append(player3)
 * val newState = updater(state) // State with player3 appended
 * ```
 *
 * @param value The value to append
 * @return A function that transforms the state by appending the value
 */
fun <S, T> Lens<S, PersistentList<T>>.append(value: T): (S) -> S =
  { s -> this.set(s, this[s].add(value)) }

/**
 * Creates a function that prepends a value to the beginning of a [PersistentList].
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2))
 * val updater = GameState.players.prepend(player0)
 * val newState = updater(state) // State with player0 at the beginning
 * ```
 *
 * @param value The value to prepend
 * @return A function that transforms the state by prepending the value
 */
fun <S, T> Lens<S, PersistentList<T>>.prepend(value: T): (S) -> S =
  { s -> this.set(s, this[s].add(0, value)) }

/**
 * Creates a function that removes an element at a specific index from a [PersistentList].
 *
 * If the index is out of bounds, returns the original state unchanged.
 *
 * Example:
 * ```
 * val state = GameState(players = persistentListOf(player1, player2, player3))
 * val updater = GameState.players.removeAt(1)
 * val newState = updater(state) // State with player2 removed
 * ```
 *
 * @param index The index of the element to remove
 * @return A function that transforms the state by removing the element
 */
fun <S, T> Lens<S, PersistentList<T>>.removeAt(index: Int): (S) -> S =
  { s ->
    val list = this[s]
    if (index >= 0 && index < list.size) this.set(s, list.removeAt(index)) else s
  }

// ==================== PersistentMap Extensions ====================

/**
 * Creates an [OptionalLens] that focuses on a value associated with a key in a [PersistentMap].
 *
 * **Get behavior:**
 * - Returns the value if the key exists
 * - Returns null if the key does not exist
 *
 * **Set behavior:**
 * - Always succeeds: updates the value if the key exists, or adds a new key-value pair if it doesn't
 *
 * This permissive set behavior makes sense for maps, as it's common to add keys dynamically.
 *
 * Example:
 * ```
 * val state = GameState(scores = persistentMapOf("Alice" to 100, "Bob" to 200))
 * val aliceScoreLens = GameState.scores.at("Alice")
 *
 * aliceScoreLens[state] // Returns 100
 * aliceScoreLens.set(state, 150) // Updates Alice's score to 150
 *
 * val charlieScoreLens = GameState.scores.at("Charlie")
 * charlieScoreLens[state] // Returns null
 * charlieScoreLens.set(state, 300) // Adds Charlie with score 300
 * ```
 *
 * @param key The key to focus on
 * @return An [OptionalLens] focused on the value associated with the key
 */
fun <S, K, V> Lens<S, PersistentMap<K, V>>.at(key: K): OptionalLens<S, V> =
  OptionalLens(
    getter = { s -> this[s][key] },
    setter = { s, newValue ->
      this.set(s, this[s].put(key, newValue))
    }
  )

/**
 * Creates a [Lens] that focuses on a value associated with a key, using a default value if the key doesn't exist.
 *
 * Unlike [at], this returns a regular [Lens] (not optional) because the getter always returns a value.
 * Setting a value always succeeds (adds or updates the key).
 *
 * Example:
 * ```
 * val state = GameState(scores = persistentMapOf("Alice" to 100))
 * val bobScoreLens = GameState.scores.atOrDefault("Bob", 0)
 *
 * bobScoreLens[state] // Returns 0 (default value)
 * bobScoreLens.set(state, 50) // Adds Bob with score 50
 * ```
 *
 * @param key The key to focus on
 * @param default The default value to return if the key doesn't exist
 * @return A [Lens] focused on the value associated with the key
 */
fun <S, K, V> Lens<S, PersistentMap<K, V>>.atOrDefault(key: K, default: V): Lens<S, V> =
  Lens(
    getter = { s -> this[s][key] ?: default },
    setter = { s, newValue -> this.set(s, this[s].put(key, newValue)) }
  )

/**
 * Creates an [OptionalLens] that focuses on the value of the first entry matching a predicate in a [PersistentMap].
 *
 * Returns null if no entry matches. Setting a value when no entry matches is a no-op.
 *
 * Example:
 * ```
 * val state = GameState(scores = persistentMapOf("Alice" to 100, "Bob" to 200))
 * val highScoreLens = GameState.scores.find { it.value > 150 }
 * highScoreLens[state] // Returns 200 (Bob's score)
 * highScoreLens.set(state, 250) // Updates Bob's score to 250
 * ```
 *
 * @param predicate Function to test each entry
 * @return An [OptionalLens] focused on the value of the first matching entry
 */
@JvmName("findInPersistentMap")
fun <S, K, V> Lens<S, PersistentMap<K, V>>.find(predicate: (Map.Entry<K, V>) -> Boolean): OptionalLens<S, V> =
  OptionalLens(
    getter = { s ->
      this[s].entries.firstOrNull(predicate)?.value
    },
    setter = { s, newValue ->
      val map = this[s]
      val entry = map.entries.firstOrNull(predicate)
      if (entry != null) this.set(s, map.put(entry.key, newValue)) else s
    }
  )

/**
 * Creates a function that removes a key-value pair from a [PersistentMap].
 *
 * If the key doesn't exist, returns the original state unchanged.
 *
 * Example:
 * ```
 * val state = GameState(scores = persistentMapOf("Alice" to 100, "Bob" to 200))
 * val updater = GameState.scores.removeKey("Alice")
 * val newState = updater(state) // State with Alice's score removed
 * ```
 *
 * @param key The key to remove
 * @return A function that transforms the state by removing the key
 */
fun <S, K, V> Lens<S, PersistentMap<K, V>>.removeKey(key: K): (S) -> S =
  { s -> this.set(s, this[s].remove(key)) }

// ==================== PersistentSet Extensions ====================

/**
 * Creates a function that checks if a [PersistentSet] contains a specific element.
 *
 * Example:
 * ```
 * val state = GameState(activePlayers = persistentSetOf("Alice", "Bob"))
 * val checker = GameState.activePlayers.contains("Alice")
 * checker(state) // Returns true
 * ```
 *
 * @param element The element to check for
 * @return A function that returns true if the set contains the element
 */
fun <S, T> Lens<S, PersistentSet<T>>.contains(element: T): (S) -> Boolean =
  { s -> this[s].contains(element) }

/**
 * Creates an [OptionalLens] that focuses on the first element matching a predicate in a [PersistentSet].
 *
 * Returns null if no element matches. Setting a value when no element matches is a no-op.
 * Note: Setting replaces the matching element by removing the old one and adding the new one.
 *
 * Example:
 * ```
 * val state = GameState(activePlayers = persistentSetOf("Alice", "Bob", "Charlie"))
 * val aNameLens = GameState.activePlayers.find { it.startsWith("A") }
 * aNameLens[state] // Returns "Alice"
 * aNameLens.set(state, "Andrew") // Removes "Alice" and adds "Andrew"
 * ```
 *
 * @param predicate Function to test each element
 * @return An [OptionalLens] focused on the first matching element
 */
@JvmName("findInPersistentSet")
fun <S, T> Lens<S, PersistentSet<T>>.find(predicate: (T) -> Boolean): OptionalLens<S, T> =
  OptionalLens(
    getter = { s ->
      this[s].firstOrNull(predicate)
    },
    setter = { s, newValue ->
      val set = this[s]
      val existing = set.firstOrNull(predicate)
      if (existing != null) {
        this.set(s, set.remove(existing).add(newValue))
      } else {
        s
      }
    }
  )

/**
 * Creates a function that adds an element to a [PersistentSet].
 *
 * If the element already exists, returns the original state unchanged (set semantics).
 *
 * Example:
 * ```
 * val state = GameState(activePlayers = persistentSetOf("Alice", "Bob"))
 * val updater = GameState.activePlayers.add("Charlie")
 * val newState = updater(state) // State with Charlie added
 * ```
 *
 * @param element The element to add
 * @return A function that transforms the state by adding the element
 */
fun <S, T> Lens<S, PersistentSet<T>>.add(element: T): (S) -> S =
  { s -> this.set(s, this[s].add(element)) }

/**
 * Creates a function that removes an element from a [PersistentSet].
 *
 * If the element doesn't exist, returns the original state unchanged.
 *
 * Example:
 * ```
 * val state = GameState(activePlayers = persistentSetOf("Alice", "Bob", "Charlie"))
 * val updater = GameState.activePlayers.remove("Bob")
 * val newState = updater(state) // State with Bob removed
 * ```
 *
 * @param element The element to remove
 * @return A function that transforms the state by removing the element
 */
fun <S, T> Lens<S, PersistentSet<T>>.remove(element: T): (S) -> S =
  { s -> this.set(s, this[s].remove(element)) }
