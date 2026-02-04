package tech.codingzen.optik.core

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.test.assertFailsWith

class OptionalLensTest {

  // ==================== required(default) Tests ====================

  @Test
  fun `required(default) with present value returns actual value`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 0))
    val result = lens[state]

    assertEquals(Player("p1", "Alice", 100), result)
  }

  @Test
  fun `required(default) with absent value returns default`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val defaultPlayer = Player("default", "Default", 0)
    val lens = GameState.players.first().required(defaultPlayer)
    val result = lens[state]

    assertEquals(defaultPlayer, result)
  }

  @Test
  fun `required(default) set delegates to OptionalLens`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 0))
    val newState = lens.set(state, Player("p1", "Alicia", 105))

    assertEquals(Player("p1", "Alicia", 105), newState.players[0])
  }

  @Test
  fun `required(default) composition with regular Lens`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 0)) + Player.health
    val health = lens[state]

    assertEquals(100, health)
  }

  @Test
  fun `required(default) composition with absent value uses default`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 42)) + Player.health
    val health = lens[state]

    assertEquals(42, health)
  }

  @Test
  fun `required(default) works with mod()`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 0))
    val newState = lens.mod(state) { player ->
      player.copy(health = player.health + 10)
    }

    assertEquals(110, newState.players[0].health)
  }

  @Test
  fun `required(default) with at(index)`() {
    val players = persistentListOf(Player("p1", "Alice", 100), Player("p2", "Bob", 200))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.at(1).required(Player("default", "Default", 0))
    val result = lens[state]

    assertEquals(Player("p2", "Bob", 200), result)
  }

  @Test
  fun `required(default) with at(index) absent uses default`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val defaultPlayer = Player("default", "Default", 99)
    val lens = GameState.players.at(5).required(defaultPlayer)
    val result = lens[state]

    assertEquals(defaultPlayer, result)
  }

  // ==================== requiredOrThrow(block) Tests ====================

  @Test
  fun `requiredOrThrow with present value returns actual value`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No players in state")
    }
    val result = lens[state]

    assertEquals(Player("p1", "Alice", 100), result)
  }

  @Test
  fun `requiredOrThrow with absent value throws exception`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No players found")
    }

    val exception = assertFailsWith<IllegalStateException> {
      lens[state]
    }
    assertEquals("No players found", exception.message)
  }

  @Test
  fun `requiredOrThrow receives state in block`() {
    val state = GameState(persistentListOf(), persistentMapOf("key" to 123), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No players in state with scores: ${s.scores}")
    }

    val exception = assertFailsWith<IllegalStateException> {
      lens[state]
    }
    assertTrue(exception.message!!.contains("{key=123}"))
  }

  @Test
  fun `requiredOrThrow set delegates to OptionalLens`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No players")
    }
    val newState = lens.set(state, Player("p1", "Alicia", 105))

    assertEquals(Player("p1", "Alicia", 105), newState.players[0])
  }

  @Test
  fun `requiredOrThrow composition with regular Lens`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      NoSuchElementException("No first player")
    } + Player.health
    val health = lens[state]

    assertEquals(100, health)
  }

  @Test
  fun `requiredOrThrow composition with absent value throws exception`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      NoSuchElementException("No first player in state")
    } + Player.health

    assertFailsWith<NoSuchElementException> {
      lens[state]
    }
  }

  @Test
  fun `requiredOrThrow works with mod()`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No players")
    }
    val newState = lens.mod(state) { player ->
      player.copy(health = player.health + 10)
    }

    assertEquals(110, newState.players[0].health)
  }

  @Test
  fun `requiredOrThrow with custom exception type`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      NoSuchElementException("Custom exception for state: $s")
    }

    val exception = assertFailsWith<NoSuchElementException> {
      lens[state]
    }
    assertTrue(exception.message!!.contains("Custom exception"))
  }

  @Test
  fun `requiredOrThrow composition chain`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No player")
    } + Player.name
    val name = lens[state]

    assertEquals("Alice", name)
  }

  @Test
  fun `requiredOrThrow with find()`() {
    val players = persistentListOf(
      Player("p1", "Alice", 100),
      Player("p2", "Bob", 200)
    )
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Bob" }.requiredOrThrow { s ->
      IllegalStateException("Bob not found")
    }
    val result = lens[state]

    assertEquals(Player("p2", "Bob", 200), result)
  }

  @Test
  fun `requiredOrThrow with find() throws when not found`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens = GameState.players.find { it.name == "Charlie" }.requiredOrThrow { s ->
      IllegalStateException("Charlie not found")
    }

    val exception = assertFailsWith<IllegalStateException> {
      lens[state]
    }
    assertEquals("Charlie not found", exception.message)
  }

  // ==================== Edge Cases & Integration Tests ====================

  @Test
  fun `required(default) returns same type as original lens value type`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens: Lens<GameState, Player> = GameState.players.first().required(Player("default", "Default", 0))
    val result: Player = lens[state]

    assertEquals("Alice", result.name)
  }

  @Test
  fun `requiredOrThrow returns same type as original lens value type`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    val lens: Lens<GameState, Player> = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No player")
    }
    val result: Player = lens[state]

    assertEquals("Alice", result.name)
  }

  @Test
  fun `required(default) set on absent value uses OptionalLens behavior`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().required(Player("default", "Default", 0))
    val newState = lens.set(state, Player("p1", "New", 50))

    // Setting on empty list is a no-op for first() OptionalLens
    assertTrue(newState.players.isEmpty())
  }

  @Test
  fun `requiredOrThrow set on absent value uses OptionalLens behavior`() {
    val state = GameState(persistentListOf(), persistentMapOf(), persistentSetOf())

    val lens = GameState.players.first().requiredOrThrow { s ->
      IllegalStateException("No player")
    }
    val newState = lens.set(state, Player("p1", "New", 50))

    // Setting on empty list is a no-op for first() OptionalLens
    assertTrue(newState.players.isEmpty())
  }

  @Test
  fun `multiple required calls in composition chain`() {
    val players = persistentListOf(Player("p1", "Alice", 100))
    val state = GameState(players, persistentMapOf(), persistentSetOf())

    // This is a bit contrived but tests that required() returns a proper Lens
    val lens = GameState.players.first().required(Player("default", "Default", 0))
    val nameLens = lens + Player.name

    assertEquals("Alice", nameLens[state])
  }
}
