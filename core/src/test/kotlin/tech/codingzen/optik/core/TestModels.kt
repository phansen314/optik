package tech.codingzen.optik.core

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet

@Lenses
@Builder
data class User(
  val name: String,
  val age: Int,
  val address: Address
) {
  companion object
}

@Lenses
@Builder
data class Address(
  val street: String,
  val city: String,
  val zipCode: String
) {
  companion object
}

@Lenses
@Builder
data class Product(
  val id: Long,
  val name: String,
  val price: Double
) {
  companion object
}

@Lenses
@Builder
data class Store(
  val id: Long,
  val address: Address,
  val owner: User
)

@Lenses
@Builder
data class GameState(
  val players: PersistentList<Player>,
  val scores: PersistentMap<String, Int>,
  val activePlayers: PersistentSet<String>
) {
  companion object
}

@Lenses
@Builder
data class Player(
  val id: String,
  val name: String,
  val health: Int
) {
  companion object
}

@Lenses
@Builder
data class Team(
  val name: String,
  val members: PersistentMap<String, Player>,
  val roster: PersistentList<Player>
) {
  companion object
}

@Lenses
@Builder
data class DeepNested(
  val level1: Level1
) {
  companion object
}

@Lenses
@Builder
data class Level1(
  val level2: Level2,
  val value: String
) {
  companion object
}

@Lenses
@Builder
data class Level2(
  val level3: Level3,
  val value: String
) {
  companion object
}

@Lenses
@Builder
data class Level3(
  val value: String
) {
  companion object
}
