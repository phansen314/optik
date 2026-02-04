package tech.codingzen.optik.core

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class BuilderTest {

    // ========================================
    // Basic Builder Generation Tests
    // ========================================

    @Test
    fun `builder generates for simple data class`() {
        val address = Address("Main St", "NYC", "10001")
        val updated = address.mutate {
            street = "Second Ave"
            city = "Boston"
        }

        assertEquals("Second Ave", updated.street)
        assertEquals("Boston", updated.city)
        assertEquals("10001", updated.zipCode)
        assertEquals("Main St", address.street) // Original unchanged
    }

    @Test
    fun `mutate creates new instance with changes`() {
        val product = Product(1L, "Widget", 19.99)

        val updated = product.mutate {
            name = "Gadget"
            price = 29.99
        }

        assertEquals(1L, updated.id)
        assertEquals("Gadget", updated.name)
        assertEquals(29.99, updated.price)
    }

    @Test
    fun `original object unchanged after mutate`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
        val updated = user.mutate {
            name = "Bob"
            age = 31
        }

        assertEquals("Alice", user.name)
        assertEquals(30, user.age)
        assertEquals("Bob", updated.name)
        assertEquals(31, updated.age)
    }

    @Test
    fun `mutate with no changes returns equal object`() {
        val address = Address("Main St", "NYC", "10001")
        val updated = address.mutate {
            // No changes
        }

        assertEquals(address, updated)
    }

    @Test
    fun `builder allows multiple property mutations`() {
        val product = Product(1L, "Widget", 19.99)

        val updated = product.mutate {
            id = 2L
            name = "Gadget"
            price = 29.99
        }

        assertEquals(2L, updated.id)
        assertEquals("Gadget", updated.name)
        assertEquals(29.99, updated.price)
    }

    @Test
    fun `multiple property updates in single mutate`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
        val updated = user.mutate {
            name = "Bob"
            age = 31
            address = Address("Park Ave", "LA", "90001")
        }

        assertEquals("Bob", updated.name)
        assertEquals(31, updated.age)
        assertEquals("Park Ave", updated.address.street)
        assertEquals("LA", updated.address.city)
    }

    @Test
    fun `builder works with all property types`() {
        val player = Player("p1", "Alice", 100)
        val updated = player.mutate {
            id = "p2"
            name = "Bob"
            health = 75
        }

        assertEquals("p2", updated.id)
        assertEquals("Bob", updated.name)
        assertEquals(75, updated.health)
    }

    @Test
    fun `builder preserves data class equality`() {
        val addr1 = Address("Main St", "NYC", "10001")
        val addr2 = addr1.mutate {
            street = "Main St"
            city = "NYC"
            zipCode = "10001"
        }

        assertEquals(addr1, addr2)
    }

    @Test
    fun `builder works with Long properties`() {
        val product = Product(100L, "Test", 50.0)
        val updated = product.mutate {
            id = 999L
        }

        assertEquals(999L, updated.id)
    }

    // ========================================
    // Collection Builder Tests
    // ========================================

    @Test
    fun `PersistentList builder add operations`() {
        val game = GameState(
            players = persistentListOf(Player("p1", "Alice", 100)),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players.add(Player("p2", "Bob", 100))
            players.add(Player("p3", "Charlie", 100))
        }

        assertEquals(3, updated.players.size)
        assertEquals("p1", updated.players[0].id)
        assertEquals("p2", updated.players[1].id)
        assertEquals("p3", updated.players[2].id)
        assertEquals(1, game.players.size) // Original unchanged
    }

    @Test
    fun `PersistentList builder remove operations`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100),
                Player("p3", "Charlie", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players.removeAt(1) // Remove Bob
        }

        assertEquals(2, updated.players.size)
        assertEquals("p1", updated.players[0].id)
        assertEquals("p3", updated.players[1].id)
    }

    @Test
    fun `PersistentList builder clear operation`() {
        val game = GameState(
            players = persistentListOf(Player("p1", "Alice", 100)),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players.clear()
        }

        assertEquals(0, updated.players.size)
        assertEquals(1, game.players.size) // Original unchanged
    }

    @Test
    fun `PersistentMap builder put operations`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf("p1" to 100),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            scores["p2"] = 200
            scores["p3"] = 150
        }

        assertEquals(3, updated.scores.size)
        assertEquals(100, updated.scores["p1"])
        assertEquals(200, updated.scores["p2"])
        assertEquals(150, updated.scores["p3"])
        assertEquals(1, game.scores.size) // Original unchanged
    }

    @Test
    fun `PersistentMap builder remove operations`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf("p1" to 100, "p2" to 200, "p3" to 150),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            scores.remove("p2")
        }

        assertEquals(2, updated.scores.size)
        assertEquals(100, updated.scores["p1"])
        assertEquals(150, updated.scores["p3"])
        assertNull(updated.scores["p2"])
    }

    @Test
    fun `PersistentSet builder add operations`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf("p1")
        )

        val updated = game.mutate {
            activePlayers.add("p2")
            activePlayers.add("p3")
        }

        assertEquals(3, updated.activePlayers.size)
        assertTrue(updated.activePlayers.contains("p1"))
        assertTrue(updated.activePlayers.contains("p2"))
        assertTrue(updated.activePlayers.contains("p3"))
        assertEquals(1, game.activePlayers.size) // Original unchanged
    }

    @Test
    fun `PersistentSet builder remove operations`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf("p1", "p2", "p3")
        )

        val updated = game.mutate {
            activePlayers.remove("p2")
        }

        assertEquals(2, updated.activePlayers.size)
        assertTrue(updated.activePlayers.contains("p1"))
        assertTrue(updated.activePlayers.contains("p3"))
        assertFalse(updated.activePlayers.contains("p2"))
    }

    @Test
    fun `mixed collection updates in single mutate`() {
        val game = GameState(
            players = persistentListOf(Player("p1", "Alice", 100)),
            scores = persistentMapOf("p1" to 100),
            activePlayers = persistentSetOf("p1")
        )

        val updated = game.mutate {
            players.add(Player("p2", "Bob", 100))
            scores["p2"] = 200
            activePlayers.add("p2")
        }

        assertEquals(2, updated.players.size)
        assertEquals(2, updated.scores.size)
        assertEquals(2, updated.activePlayers.size)
    }

    @Test
    fun `empty collections can be mutated`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players.add(Player("p1", "Alice", 100))
            scores["p1"] = 100
            activePlayers.add("p1")
        }

        assertEquals(1, updated.players.size)
        assertEquals(1, updated.scores.size)
        assertEquals(1, updated.activePlayers.size)
    }

    @Test
    fun `collection mutations don't affect original`() {
        val game = GameState(
            players = persistentListOf(Player("p1", "Alice", 100)),
            scores = persistentMapOf("p1" to 100),
            activePlayers = persistentSetOf("p1")
        )

        game.mutate {
            players.clear()
            scores.clear()
            activePlayers.clear()
        }

        // Original unchanged
        assertEquals(1, game.players.size)
        assertEquals(1, game.scores.size)
        assertEquals(1, game.activePlayers.size)
    }

    // ========================================
    // Nested Object Update Tests
    // ========================================

    @Test
    fun `update nested object via copy`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            address = address.copy(city = "Boston")
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("Main St", updated.address.street)
        assertEquals("NYC", user.address.city) // Original unchanged
    }

    @Test
    fun `update nested object via nested mutate`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            address = address.mutate {
                city = "Boston"
                street = "Park Ave"
            }
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("Park Ave", updated.address.street)
        assertEquals("NYC", user.address.city)
        assertEquals("Main St", user.address.street)
    }

    @Test
    fun `multiple nested updates in single mutate`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            name = "Bob"
            age = 31
            address = address.mutate {
                city = "Boston"
                zipCode = "02101"
            }
        }

        assertEquals("Bob", updated.name)
        assertEquals(31, updated.age)
        assertEquals("Boston", updated.address.city)
        assertEquals("02101", updated.address.zipCode)
    }

    @Test
    fun `deep nesting with builders`() {
        val store = Store(
            1L,
            Address("Main St", "NYC", "10001"),
            User("Alice", 30, Address("Park Ave", "Boston", "02101"))
        )

        val updated = store.mutate {
            owner = owner.mutate {
                name = "Bob"
                address = address.mutate {
                    city = "LA"
                }
            }
        }

        assertEquals("Bob", updated.owner.name)
        assertEquals("LA", updated.owner.address.city)
        assertEquals("Alice", store.owner.name) // Original unchanged
    }

    @Test
    fun `update nested object in collection`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players[0] = players[0].mutate {
                name = "Alicia"
                health = 75
            }
        }

        assertEquals("Alicia", updated.players[0].name)
        assertEquals(75, updated.players[0].health)
        assertEquals("Alice", game.players[0].name) // Original unchanged
    }

    @Test
    fun `complex multi-level update`() {
        val store = Store(
            1L,
            Address("Main St", "NYC", "10001"),
            User("Alice", 30, Address("Park Ave", "Boston", "02101"))
        )

        val updated = store.mutate {
            id = 2L
            address = address.mutate {
                street = "Broadway"
                city = "LA"
            }
            owner = owner.mutate {
                name = "Bob"
                age = 35
            }
        }

        assertEquals(2L, updated.id)
        assertEquals("Broadway", updated.address.street)
        assertEquals("LA", updated.address.city)
        assertEquals("Bob", updated.owner.name)
        assertEquals(35, updated.owner.age)
    }

    // ========================================
    // Integration with Lenses Tests
    // ========================================

    @Test
    fun `lens mod with builder for deep updates`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        // Use lens to navigate, builder to mutate
        val updated = User.address.mod(user) { addr ->
            addr.mutate {
                city = "Boston"
                zipCode = "02101"
            }
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("02101", updated.address.zipCode)
        assertEquals("Main St", updated.address.street) // Unchanged
    }

    @Test
    fun `lens mod with builder for nested user`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        // Use lens to navigate to nested address, then mutate with builder
        val updated = User.address.mod(user) { addr ->
            addr.mutate {
                city = "Boston"
                zipCode = "02101"
            }
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("02101", updated.address.zipCode)
        assertEquals("Main St", updated.address.street) // Unchanged
    }

    @Test
    fun `nested lens navigation with builder`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        // Navigate to nested city with lens, then use builder for address
        val updated = User.address.mod(user) { addr ->
            addr.mutate {
                street = "Park Ave"
                city = "LA"
            }
        }

        assertEquals("Park Ave", updated.address.street)
        assertEquals("LA", updated.address.city)
    }

    @Test
    fun `builder combined with simple lens set`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        // First use builder, then use lens
        val withBuilder = user.mutate {
            name = "Bob"
            age = 35
        }

        val withLens = (User.address + Address.city).set(withBuilder, "Boston")

        assertEquals("Bob", withLens.name)
        assertEquals(35, withLens.age)
        assertEquals("Boston", withLens.address.city)
    }

    @Test
    fun `lens first then builder for store`() {
        val store = Store(
            1L,
            Address("Main St", "NYC", "10001"),
            User("Alice", 30, Address("Park Ave", "Boston", "02101"))
        )

        // Use builder to update owner properties
        val updated = store.mutate {
            id = 2L
            owner = owner.mutate {
                name = "Bob"
                age = 35
            }
        }

        assertEquals(2L, updated.id)
        assertEquals("Bob", updated.owner.name)
        assertEquals(35, updated.owner.age)
    }


    // ========================================
    // Edge Case Tests
    // ========================================

    @Test
    fun `single property data class`() {
        // Player has 3 properties, but we can test Product with just id mutation
        val product = Product(1L, "Widget", 19.99)
        val updated = product.mutate {
            id = 2L
        }

        assertEquals(2L, updated.id)
        assertEquals("Widget", updated.name)
        assertEquals(19.99, updated.price)
    }

    @Test
    fun `all collection properties`() {
        val game = GameState(
            players = persistentListOf(),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            players.add(Player("p1", "Alice", 100))
            scores["p1"] = 100
            activePlayers.add("p1")
        }

        assertEquals(1, updated.players.size)
        assertEquals(1, updated.scores.size)
        assertEquals(1, updated.activePlayers.size)
    }

    @Test
    fun `all simple properties`() {
        val address = Address("Main St", "NYC", "10001")

        val updated = address.mutate {
            street = "Park Ave"
            city = "Boston"
            zipCode = "02101"
        }

        assertEquals("Park Ave", updated.street)
        assertEquals("Boston", updated.city)
        assertEquals("02101", updated.zipCode)
    }

    @Test
    fun `builder preserves unchanged properties`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            name = "Bob"
            // age and address unchanged
        }

        assertEquals("Bob", updated.name)
        assertEquals(30, updated.age)
        assertEquals(user.address, updated.address)
    }

    @Test
    fun `nested data classes work with mutate`() {
        val store = Store(
            1L,
            Address("Main St", "NYC", "10001"),
            User("Alice", 30, Address("Park Ave", "Boston", "02101"))
        )

        val updated = store.mutate {
            id = 2L
            address = Address("Broadway", "LA", "90001")
        }

        assertEquals(2L, updated.id)
        assertEquals("Broadway", updated.address.street)
        assertEquals("LA", updated.address.city)
    }

    // ========================================
    // Nested Builder Fusion Tests
    // ========================================

    @Test
    fun `nested builder DSL function updates property`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            address {
                city = "Boston"
                zipCode = "02101"
            }
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("02101", updated.address.zipCode)
        assertEquals("Main St", updated.address.street) // Unchanged
        assertEquals("NYC", user.address.city) // Original unchanged
    }

    @Test
    fun `nested builder DSL combines with direct property updates`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            name = "Bob"
            age = 35
            address {
                street = "Park Ave"
                city = "LA"
            }
        }

        assertEquals("Bob", updated.name)
        assertEquals(35, updated.age)
        assertEquals("Park Ave", updated.address.street)
        assertEquals("LA", updated.address.city)
    }

    @Test
    fun `nested builder DSL can be called multiple times`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            address {
                city = "Boston"
            }
            address {
                zipCode = "02101"
            }
        }

        assertEquals("Boston", updated.address.city)
        assertEquals("02101", updated.address.zipCode)
        assertEquals("Main St", updated.address.street)
    }

    @Test
    fun `direct assignment clears pending nested builder`() {
        val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

        val updated = user.mutate {
            address {
                city = "Boston" // This gets discarded
            }
            address = Address("Broadway", "LA", "90001") // Overwrites
        }

        assertEquals("LA", updated.address.city)
        assertEquals("Broadway", updated.address.street)
        assertEquals("90001", updated.address.zipCode)
    }

    @Test
    fun `multiple levels of nested builder DSL`() {
        val store = Store(
            1L,
            Address("Store St", "NYC", "10001"),
            User("Alice", 30, Address("Home St", "Boston", "02101"))
        )

        val updated = store.mutate {
            address {
                city = "LA"
            }
            owner {
                name = "Bob"
                address {
                    city = "SF"
                }
            }
        }

        assertEquals("LA", updated.address.city)
        assertEquals("Bob", updated.owner.name)
        assertEquals("SF", updated.owner.address.city)
    }

    @Test
    fun `deep nesting with builder DSL`() {
        val deep = DeepNested(
            Level1(
                Level2(
                    Level3("original"),
                    "level2"
                ),
                "level1"
            )
        )

        val updated = deep.mutate {
            level1 {
                value = "updated-level1"
                level2 {
                    value = "updated-level2"
                    level3 {
                        value = "updated-level3"
                    }
                }
            }
        }

        assertEquals("updated-level1", updated.level1.value)
        assertEquals("updated-level2", updated.level1.level2.value)
        assertEquals("updated-level3", updated.level1.level2.level3.value)
    }

    // ========================================
    // Sparse List Builder Tests
    // ========================================

    @Test
    fun `sparse list builder updates single element`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100),
                Player("p3", "Charlie", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            player(1) {
                name = "Robert"
                health = 75
            }
        }

        assertEquals("Alice", updated.players[0].name) // Unchanged
        assertEquals("Robert", updated.players[1].name)
        assertEquals(75, updated.players[1].health)
        assertEquals("Charlie", updated.players[2].name) // Unchanged
        assertEquals("Bob", game.players[1].name) // Original unchanged
    }

    @Test
    fun `sparse list builder updates multiple elements`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100),
                Player("p3", "Charlie", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            player(0) {
                health = 50
            }
            player(2) {
                health = 75
            }
        }

        assertEquals(50, updated.players[0].health)
        assertEquals(100, updated.players[1].health) // Unchanged
        assertEquals(75, updated.players[2].health)
    }

    @Test
    fun `sparse list builder same index multiple times reuses builder`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            player(0) {
                name = "Alicia"
            }
            player(0) {
                health = 50
            }
        }

        assertEquals("Alicia", updated.players[0].name)
        assertEquals(50, updated.players[0].health)
    }

    @Test
    fun `sparse list builder combined with direct collection access`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        val updated = game.mutate {
            player(0) {
                health = 50
            }
            // Accessing players flushes sparse builders
            players.add(Player("p3", "Charlie", 100))
        }

        assertEquals(50, updated.players[0].health)
        assertEquals(3, updated.players.size)
        assertEquals("Charlie", updated.players[2].name)
    }

    @Test
    fun `sparse list builder out of bounds throws`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        assertThrows(IndexOutOfBoundsException::class.java) {
            game.mutate {
                player(5) {
                    health = 50
                }
            }
        }
    }

    @Test
    fun `sparse list builder negative index throws`() {
        val game = GameState(
            players = persistentListOf(
                Player("p1", "Alice", 100)
            ),
            scores = persistentMapOf(),
            activePlayers = persistentSetOf()
        )

        assertThrows(IndexOutOfBoundsException::class.java) {
            game.mutate {
                player(-1) {
                    health = 50
                }
            }
        }
    }

    // ========================================
    // Sparse Map Builder Tests
    // ========================================

    @Test
    fun `sparse map builder updates single element`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100),
                "p2" to Player("p2", "Bob", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            member("p1") {
                health = 50
            }
        }

        assertEquals(50, updated.members["p1"]!!.health)
        assertEquals(100, updated.members["p2"]!!.health) // Unchanged
        assertEquals(100, team.members["p1"]!!.health) // Original unchanged
    }

    @Test
    fun `sparse map builder multiple keys`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100),
                "p2" to Player("p2", "Bob", 100),
                "p3" to Player("p3", "Charlie", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            member("p1") {
                health = 50
            }
            member("p3") {
                health = 75
            }
        }

        assertEquals(50, updated.members["p1"]!!.health)
        assertEquals(100, updated.members["p2"]!!.health) // Unchanged
        assertEquals(75, updated.members["p3"]!!.health)
    }

    @Test
    fun `sparse map builder missing key throws`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        assertThrows(NoSuchElementException::class.java) {
            team.mutate {
                member("missing") {
                    health = 50
                }
            }
        }
    }

    @Test
    fun `sparse map builder orCreate creates with default`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            memberOrCreate("p2", { Player("p2", "Default", 50) }) {
                health = 75
            }
        }

        assertEquals(2, updated.members.size)
        assertEquals(75, updated.members["p2"]!!.health)
        assertEquals("Default", updated.members["p2"]!!.name)
    }

    @Test
    fun `sparse map builder orCreate updates existing`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            memberOrCreate("p1", { Player("p1", "Default", 50) }) {
                health = 25
            }
        }

        assertEquals(1, updated.members.size)
        assertEquals(25, updated.members["p1"]!!.health)
        assertEquals("Alice", updated.members["p1"]!!.name) // Name unchanged, uses existing
    }

    @Test
    fun `sparse map builder orNull does nothing when absent`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            memberOrNull("missing") {
                health = 50
            }
        }

        assertEquals(1, updated.members.size)
        assertNull(updated.members["missing"])
    }

    @Test
    fun `sparse map builder orNull updates when present`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            memberOrNull("p1") {
                health = 50
            }
        }

        assertEquals(50, updated.members["p1"]!!.health)
    }

    @Test
    fun `sparse map builder combined with direct map access`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100)
            ),
            roster = persistentListOf()
        )

        val updated = team.mutate {
            member("p1") {
                health = 50
            }
            // Accessing members flushes sparse builders
            members["p2"] = Player("p2", "Bob", 100)
        }

        assertEquals(50, updated.members["p1"]!!.health)
        assertEquals(2, updated.members.size)
    }

    // ========================================
    // Combined Sparse List and Map Tests
    // ========================================

    @Test
    fun `team with both sparse list and map builders`() {
        val team = Team(
            name = "Alpha",
            members = persistentMapOf(
                "p1" to Player("p1", "Alice", 100),
                "p2" to Player("p2", "Bob", 100)
            ),
            roster = persistentListOf(
                Player("p1", "Alice", 100),
                Player("p2", "Bob", 100)
            )
        )

        val updated = team.mutate {
            name = "Beta"
            member("p1") {
                health = 50
            }
            rosterItem(0) {
                health = 75
            }
        }

        assertEquals("Beta", updated.name)
        assertEquals(50, updated.members["p1"]!!.health)
        assertEquals(75, updated.roster[0].health)
    }

    // ========================================
    // From Factory Method Tests
    // ========================================

    @Test
    fun `from factory creates builder with all values`() {
        val player = Player("p1", "Alice", 100)
        val builder = PlayerBuilder.from(player)

        assertEquals("p1", builder.id)
        assertEquals("Alice", builder.name)
        assertEquals(100, builder.health)
    }

    @Test
    fun `builder from factory produces equal object`() {
        val player = Player("p1", "Alice", 100)
        val builder = PlayerBuilder.from(player)
        val rebuilt = builder.build()

        assertEquals(player, rebuilt)
    }
}
