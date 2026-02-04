package tech.codingzen.optik.core

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class LensTest {

  @Test
  fun `lens get returns property value`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

    assertEquals("Alice", User.name[user])
    assertEquals(30, User.age[user])
  }

  @Test
  fun `lens set updates property immutably`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val updated = User.name.set(user, "Bob")

    assertEquals("Bob", updated.name)
    assertEquals("Alice", user.name) // Original unchanged
    assertEquals(user.age, updated.age) // Other properties unchanged
  }

  @Test
  fun `lens mod applies function to property`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val updated = User.age.mod(user) { it + 1 }

    assertEquals(31, updated.age)
    assertEquals(30, user.age)
  }

  @Test
  fun `lens composition with plus operator`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val cityLens = User.address + Address.city

    assertEquals("NYC", cityLens[user])

    val updated = cityLens.set(user, "LA")
    assertEquals("LA", updated.address.city)
    assertEquals("NYC", user.address.city)
  }

  @Test
  fun `nested lens chaining syntax`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

    // Property chaining - THE MAGIC!
    assertEquals("NYC", User.address.city[user])
    assertEquals("Main St", User.address.street[user])
    assertEquals("10001", User.address.zipCode[user])

    // Setting via chained property
    val updated = User.address.city.set(user, "LA")
    assertEquals("LA", updated.address.city)
    assertEquals("Main St", updated.address.street) // Other props unchanged
  }

  @Test
  fun `nested lens is still a regular lens`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

    // User.address implements Lens<User, Address>
    val addressLens: Lens<User, Address> = User.address
    val address = addressLens[user]
    assertEquals("NYC", address.city)

    // Can be used as a normal lens
    val newAddress = Address("Broadway", "LA", "90001")
    val updated = addressLens.set(user, newAddress)
    assertEquals("LA", updated.address.city)
  }

  @Test
  fun `nested lens composition works both ways`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))

    // Chaining syntax
    val cityLens1 = User.address.city
    assertEquals("NYC", cityLens1[user])

    // Plus operator
    val cityLens2 = User.address + Address.city
    assertEquals("NYC", cityLens2[user])

    // Both produce the same result
    assertEquals(
      cityLens1.set(user, "LA"),
      cityLens2.set(user, "LA")
    )
  }

  @Test
  fun `lens satisfies get-set law`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val lens = User.name

    // Setting a value and then getting it returns that value
    val value = "Bob"
    assertEquals(value, lens[lens.set(user, value)])
  }

  @Test
  fun `lens satisfies set-get law`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val lens = User.name

    // Setting the current value doesn't change the object
    assertEquals(user, lens.set(user, lens[user]))
  }

  @Test
  fun `lens satisfies set-set law`() {
    val user = User("Alice", 30, Address("Main St", "NYC", "10001"))
    val lens = User.name

    // Setting twice is the same as setting once with the last value
    val result1 = lens.set(lens.set(user, "Bob"), "Charlie")
    val result2 = lens.set(user, "Charlie")
    assertEquals(result1, result2)
  }

  @Test
  fun `product lenses work independently`() {
    val product = Product(1L, "Widget", 9.99)

    assertEquals(1L, Product.id[product])
    assertEquals("Widget", Product.name[product])
    assertEquals(9.99, Product.price[product])

    val updated = Product.price.set(product, 19.99)
    assertEquals(19.99, updated.price)
    assertEquals(9.99, product.price) // Original unchanged
  }

  @Test
  fun `address lenses work standalone`() {
    val address = Address("Main St", "NYC", "10001")

    assertEquals("Main St", Address.street[address])
    assertEquals("NYC", Address.city[address])
    assertEquals("10001", Address.zipCode[address])

    val updated = Address.city.set(address, "LA")
    assertEquals("LA", updated.city)
    assertEquals("NYC", address.city)
  }
}
