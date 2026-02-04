package tech.codingzen.optik.core

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * Examples demonstrating the usage of persistent collection lenses.
 * These are not tests, but rather documentation examples.
 */
object PersistentCollectionExamples {

  // Example data
  val initialState = GameState(
    players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    ),
    scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150),
    activePlayers = persistentSetOf("Alice", "Bob")
  )

  // ==================== PersistentList Examples ====================

  fun listAccessByIndex() {
    // Access player at index 1 (Bob)
    val bobLens = GameState.players.at(1)
    val bob = bobLens[initialState] // Player("p2", "Bob", 90)

    // Update Bob's data
    val newBob = Player("p2", "Robert", 95)
    val updatedState = bobLens.set(initialState, newBob)
  }

  fun listComposition() {
    // Compose lenses to access nested properties
    val bobHealthLens = GameState.players.at(1) + Player.health
    val bobHealth = bobHealthLens[initialState] // 90

    // Update Bob's health
    val healedState = bobHealthLens.set(initialState, 100)

    // Or use mod to apply a function
    val damagedState = bobHealthLens.mod(initialState) { health -> health - 10 }
  }

  fun listConvenienceMethods() {
    // Access first and last elements
    val firstPlayerLens = GameState.players.first()
    val lastPlayerLens = GameState.players.last()

    val alice = firstPlayerLens[initialState] // Player("p1", "Alice", 100)
    val charlie = lastPlayerLens[initialState] // Player("p3", "Charlie", 80)
  }

  fun listSearching() {
    // Find player by predicate
    val bobLens = GameState.players.find { it.name == "Bob" }
    val bob = bobLens[initialState] // Player("p2", "Bob", 90)

    // Update Bob directly
    val updatedState = bobLens.set(initialState, Player("p2", "Robert", 100))
  }

  fun listMutations() {
    // Append a new player
    val withNewPlayer = GameState.players.append(
      Player("p4", "Dave", 70)
    )(initialState)

    // Prepend a player
    val withFirstPlayer = GameState.players.prepend(
      Player("p0", "Zero", 110)
    )(initialState)

    // Remove player at index
    val withoutBob = GameState.players.removeAt(1)(initialState)
  }

  fun listBoundaryBehavior() {
    // Append at the end using at(size)
    val appendLens = GameState.players.at(initialState.players.size)
    val withAppended = appendLens.set(initialState, Player("p4", "Dave", 70))
    // This is equivalent to append()

    // Out of bounds access returns null
    val nonExistent = GameState.players.at(999)[initialState] // null

    // Out of bounds set is a no-op
    val unchanged = GameState.players.at(999).set(initialState, Player("p99", "Ghost", 0))
    // unchanged == initialState
  }

  // ==================== PersistentMap Examples ====================

  fun mapAccessByKey() {
    // Access score by key
    val aliceScoreLens = GameState.scores.at("Alice")
    val aliceScore = aliceScoreLens[initialState] // 100

    // Update Alice's score
    val updatedState = aliceScoreLens.set(initialState, 150)
  }

  fun mapAddNewKey() {
    // Maps are permissive - setting a non-existent key adds it
    val daveScoreLens = GameState.scores.at("Dave")
    val daveScore = daveScoreLens[initialState] // null

    val withDave = daveScoreLens.set(initialState, 300)
    // Now the map contains "Dave" -> 300
  }

  fun mapWithDefault() {
    // Use atOrDefault for a regular (non-optional) lens
    val eveScoreLens = GameState.scores.atOrDefault("Eve", 0)
    val eveScore = eveScoreLens[initialState] // 0 (default value)

    val withEve = eveScoreLens.set(initialState, 50)
    // Now the map contains "Eve" -> 50
  }

  fun mapSearching() {
    // Find entry by predicate
    val highScoreLens = GameState.scores.find { it.value > 150 }
    val highScore = highScoreLens[initialState] // 200 (Bob's score)

    // Update the high score
    val boostedState = highScoreLens.set(initialState, 250)
  }

  fun mapMutations() {
    // Remove a key
    val withoutAlice = GameState.scores.removeKey("Alice")(initialState)
  }

  // ==================== PersistentSet Examples ====================

  fun setContains() {
    // Check if set contains an element
    val hasAlice = GameState.activePlayers.contains("Alice")(initialState) // true
    val hasDave = GameState.activePlayers.contains("Dave")(initialState) // false
  }

  fun setSearching() {
    // Find element by predicate
    val aNameLens = GameState.activePlayers.find { it.startsWith("A") }
    val aName = aNameLens[initialState] // "Alice"

    // Replace Alice with Andrew
    val withAndrew = aNameLens.set(initialState, "Andrew")
    // Set now contains "Andrew" and "Bob" (Alice was removed)
  }

  fun setMutations() {
    // Add an element
    val withCharlie = GameState.activePlayers.add("Charlie")(initialState)

    // Remove an element
    val withoutBob = GameState.activePlayers.remove("Bob")(initialState)
  }

  // ==================== Complex Composition Examples ====================

  fun complexComposition() {
    // Find Bob in the players list and update his health
    val bobHealthLens = GameState.players.find { it.name == "Bob" } + Player.health

    val bobHealth = bobHealthLens[initialState] // 90
    val healedBob = bobHealthLens.set(initialState, 100)

    // Or modify Bob's health
    val damagedBob = bobHealthLens.mod(initialState) { it - 20 }
  }

  fun workingWithOptionalLenses() {
    // OptionalLens.get() returns null if element not found
    val nonExistentLens = GameState.players.find { it.name == "NonExistent" }
    val player = nonExistentLens[initialState] // null

    // Setting on a non-existent element is a no-op
    val unchanged = nonExistentLens.set(initialState, Player("p99", "Ghost", 0))
    // unchanged == initialState

    // Use mod() which only applies if element exists
    val maybeUpdated = nonExistentLens.mod(initialState) { it.copy(health = 0) }
    // maybeUpdated == initialState (no change because element wasn't found)
  }
}
