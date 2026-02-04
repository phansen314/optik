package tech.codingzen.optik.core

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersistentCollectionLensesTest {

  // ==================== PersistentList Tests ====================

  @Test
  fun `at(index) with valid index - get returns element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(1)
    val result = lens[state]

    assertEquals(Player("p2", "Bob", 90), result)
  }

  @Test
  fun `at(index) with valid index - set updates element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(1)
    val newPlayer = Player("p2", "Robert", 95)
    val newState = lens.set(state, newPlayer)

    assertEquals(newPlayer, newState.players[1])
    assertEquals(3, newState.players.size)
  }

  @Test
  fun `at(index) out of bounds - get returns null`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(10)
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `at(index) out of bounds - set is no-op`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(10)
    val newPlayer = Player("p3", "Charlie", 80)
    val newState = lens.set(state, newPlayer)

    assertEquals(state, newState)
    assertEquals(2, newState.players.size)
  }

  @Test
  fun `at(size) - get returns null`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(players.size)
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `at(size) - set appends element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(players.size)
    val newPlayer = Player("p3", "Charlie", 80)
    val newState = lens.set(state, newPlayer)

    assertEquals(3, newState.players.size)
    assertEquals(newPlayer, newState.players[2])
  }

  @Test
  fun `at(negative index) - get returns null`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(-1)
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `at(negative index) - set is no-op`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(-1)
    val newPlayer = Player("p3", "Charlie", 80)
    val newState = lens.set(state, newPlayer)

    assertEquals(state, newState)
    assertEquals(2, newState.players.size)
  }

  @Test
  fun `first() on empty list - get returns null`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first()
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `first() on empty list - set is no-op`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first()
    val newPlayer = Player("p1", "Alice", 100)
    val newState = lens.set(state, newPlayer)

    assertEquals(state, newState)
    assertTrue(newState.players.isEmpty())
  }

  @Test
  fun `first() on populated list - get returns first element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first()
    val result = lens[state]

    assertEquals(Player("p1", "Alice", 100), result)
  }

  @Test
  fun `first() on populated list - set updates first element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first()
    val newPlayer = Player("p1", "Alicia", 105)
    val newState = lens.set(state, newPlayer)

    assertEquals(newPlayer, newState.players[0])
    assertEquals(3, newState.players.size)
  }

  @Test
  fun `last() on empty list - get returns null`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.last()
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `last() on empty list - set is no-op`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.last()
    val newPlayer = Player("p1", "Alice", 100)
    val newState = lens.set(state, newPlayer)

    assertEquals(state, newState)
    assertTrue(newState.players.isEmpty())
  }

  @Test
  fun `last() on populated list - get returns last element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.last()
    val result = lens[state]

    assertEquals(Player("p3", "Charlie", 80), result)
  }

  @Test
  fun `last() on populated list - set updates last element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.last()
    val newPlayer = Player("p3", "Charles", 85)
    val newState = lens.set(state, newPlayer)

    assertEquals(newPlayer, newState.players[2])
    assertEquals(3, newState.players.size)
  }

  @Test
  fun `find() with matching predicate - get returns element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Bob" }
    val result = lens[state]

    assertEquals(Player("p2", "Bob", 90), result)
  }

  @Test
  fun `find() with non-matching predicate - get returns null`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Dave" }
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `find() with matching predicate - set updates element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Bob" }
    val newPlayer = Player("p2", "Robert", 95)
    val newState = lens.set(state, newPlayer)

    assertEquals(newPlayer, newState.players[1])
    assertEquals(3, newState.players.size)
  }

  @Test
  fun `find() with non-matching predicate - set is no-op`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Dave" }
    val newPlayer = Player("p4", "Dave", 70)
    val newState = lens.set(state, newPlayer)

    assertEquals(state, newState)
    assertEquals(3, newState.players.size)
  }

  @Test
  fun `append() adds element to end`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val updater = GameState.players.append(Player("p3", "Charlie", 80))
    val newState = updater(state)

    assertEquals(3, newState.players.size)
    assertEquals(Player("p3", "Charlie", 80), newState.players[2])
  }

  @Test
  fun `prepend() adds element to beginning`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val updater = GameState.players.prepend(Player("p0", "Zero", 110))
    val newState = updater(state)

    assertEquals(3, newState.players.size)
    assertEquals(Player("p0", "Zero", 110), newState.players[0])
    assertEquals(Player("p1", "Alice", 100), newState.players[1])
  }

  @Test
  fun `removeAt() with valid index removes element`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val updater = GameState.players.removeAt(1)
    val newState = updater(state)

    assertEquals(2, newState.players.size)
    assertEquals(Player("p1", "Alice", 100), newState.players[0])
    assertEquals(Player("p3", "Charlie", 80), newState.players[1])
  }

  @Test
  fun `removeAt() with invalid index is no-op`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val updater = GameState.players.removeAt(10)
    val newState = updater(state)

    assertEquals(state, newState)
    assertEquals(2, newState.players.size)
  }

  @Test
  fun `composition - at(index) + nested lens`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val composedLens = GameState.players.at(1) + Player.health
    val health = composedLens[state]

    assertEquals(90, health)

    val newState = composedLens.set(state, 95)
    assertEquals(95, newState.players[1].health)
    assertEquals("Bob", newState.players[1].name)
  }

  @Test
  fun `OptionalLens mod() works with at()`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 90),
      Player("p3", "Charlie", 80)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(1)
    val newState = lens.mod(state) { player ->
      player.copy(health = player.health + 10)
    }

    assertEquals(100, newState.players[1].health)
    assertEquals("Bob", newState.players[1].name)
  }

  // ==================== PersistentMap Tests ====================

  @Test
  fun `map at(key) with existing key - get returns value`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.at("Bob")
    val result = lens[state]

    assertEquals(200, result)
  }

  @Test
  fun `map at(key) with existing key - set updates value`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.at("Bob")
    val newState = lens.set(state, 250)

    assertEquals(250, newState.scores["Bob"])
    assertEquals(3, newState.scores.size)
  }

  @Test
  fun `map at(key) with new key - get returns null`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.at("Charlie")
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `map at(key) with new key - set adds key-value pair`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.at("Charlie")
    val newState = lens.set(state, 150)

    assertEquals(150, newState.scores["Charlie"])
    assertEquals(3, newState.scores.size)
  }

  @Test
  fun `atOrDefault() with existing key - get returns value`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.atOrDefault("Alice", 0)
    val result = lens[state]

    assertEquals(100, result)
  }

  @Test
  fun `atOrDefault() with new key - get returns default`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.atOrDefault("Charlie", 0)
    val result = lens[state]

    assertEquals(0, result)
  }

  @Test
  fun `atOrDefault() with new key - set adds key-value pair`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.atOrDefault("Charlie", 0)
    val newState = lens.set(state, 150)

    assertEquals(150, newState.scores["Charlie"])
    assertEquals(3, newState.scores.size)
  }

  @Test
  fun `map find() with matching predicate - get returns value`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.find { it.value > 150 }
    val result = lens[state]

    assertEquals(200, result)
  }

  @Test
  fun `map find() with non-matching predicate - get returns null`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.find { it.value > 300 }
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `map find() with matching predicate - set updates value`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.find { it.value > 150 }
    val newState = lens.set(state, 250)

    assertEquals(250, newState.scores["Bob"])
    assertEquals(3, newState.scores.size)
  }

  @Test
  fun `map find() with non-matching predicate - set is no-op`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val lens = GameState.scores.find { it.value > 300 }
    val newState = lens.set(state, 400)

    assertEquals(state, newState)
    assertEquals(3, newState.scores.size)
  }

  @Test
  fun `removeKey() with existing key removes entry`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200, "Charlie" to 150)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val updater = GameState.scores.removeKey("Bob")
    val newState = updater(state)

    assertEquals(2, newState.scores.size)
    assertNull(newState.scores["Bob"])
    assertEquals(100, newState.scores["Alice"])
  }

  @Test
  fun `removeKey() with non-existing key is no-op`() {
    val scores = persistentMapOf("Alice" to 100, "Bob" to 200)
    val state = GameState(persistentListOf(), scores, persistentSetOf())

    val updater = GameState.scores.removeKey("Charlie")
    val newState = updater(state)

    assertEquals(state.scores, newState.scores)
    assertEquals(2, newState.scores.size)
  }

  // ==================== PersistentSet Tests ====================

  @Test
  fun `set contains() with existing element returns true`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val checker = GameState.activePlayers.contains("Bob")
    val result = checker(state)

    assertTrue(result)
  }

  @Test
  fun `set contains() with non-existing element returns false`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val checker = GameState.activePlayers.contains("Dave")
    val result = checker(state)

    assertFalse(result)
  }

  @Test
  fun `set find() with matching predicate - get returns element`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val lens = GameState.activePlayers.find { it.startsWith("B") }
    val result = lens[state]

    assertEquals("Bob", result)
  }

  @Test
  fun `set find() with non-matching predicate - get returns null`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val lens = GameState.activePlayers.find { it.startsWith("D") }
    val result = lens[state]

    assertNull(result)
  }

  @Test
  fun `set find() with matching predicate - set replaces element`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val lens = GameState.activePlayers.find { it.startsWith("B") }
    val newState = lens.set(state, "Robert")

    assertEquals(3, newState.activePlayers.size)
    assertTrue(newState.activePlayers.contains("Robert"))
    assertFalse(newState.activePlayers.contains("Bob"))
  }

  @Test
  fun `set find() with non-matching predicate - set is no-op`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val lens = GameState.activePlayers.find { it.startsWith("D") }
    val newState = lens.set(state, "Dave")

    assertEquals(state, newState)
    assertEquals(3, newState.activePlayers.size)
  }

  @Test
  fun `set add() with new element adds to set`() {
    val activePlayers = persistentSetOf("Alice", "Bob")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val updater = GameState.activePlayers.add("Charlie")
    val newState = updater(state)

    assertEquals(3, newState.activePlayers.size)
    assertTrue(newState.activePlayers.contains("Charlie"))
  }

  @Test
  fun `set add() with existing element is no-op`() {
    val activePlayers = persistentSetOf("Alice", "Bob")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val updater = GameState.activePlayers.add("Bob")
    val newState = updater(state)

    assertEquals(2, newState.activePlayers.size)
    assertTrue(newState.activePlayers.contains("Bob"))
  }

  @Test
  fun `set remove() with existing element removes from set`() {
    val activePlayers = persistentSetOf("Alice", "Bob", "Charlie")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val updater = GameState.activePlayers.remove("Bob")
    val newState = updater(state)

    assertEquals(2, newState.activePlayers.size)
    assertFalse(newState.activePlayers.contains("Bob"))
    assertTrue(newState.activePlayers.contains("Alice"))
  }

  @Test
  fun `set remove() with non-existing element is no-op`() {
    val activePlayers = persistentSetOf("Alice", "Bob")
    val state = GameState(persistentListOf(), persistentMapOf(), activePlayers)

    val updater = GameState.activePlayers.remove("Charlie")
    val newState = updater(state)

    assertEquals(state.activePlayers, newState.activePlayers)
    assertEquals(2, newState.activePlayers.size)
  }
}
