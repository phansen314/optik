# Optik

A Kotlin code generation framework for type-safe lenses, builders, and property access utilities using KSP (Kotlin Symbol Processing).

## Features

- **Type-safe bidirectional optics** via `Lens<S, V>` interface for immutable data transformation
- **Optional value support** with `OptionalLens<S, V>` for nullable properties
- **Builder DSL generation** with compile-time type safety
- **Lens composition** using the `+` operator
- **Persistent collection lenses** for kotlinx-collections-immutable
- **Zero runtime overhead** - all code generated at compile time

## Modules

### Core

Runtime library providing lens interfaces and utilities.

**Artifact**: `tech.codingzen.optik:core`

Contains:
- `Lens<S, V>` - Bidirectional lens interface
- `OptionalLens<S, V>` - Lens for optional values
- `BuilderContract<T>` - Base interface for generated builders
- Collection lens utilities for persistent data structures

### Processor

KSP annotation processor for code generation.

**Artifact**: `tech.codingzen.optik:processor`

Generates:
- Lens properties for data class fields
- Type-safe builder DSLs
- Companion object extensions

## Installation

Add the KSP plugin and dependencies to your `build.gradle.kts`:

```kotlin
plugins {
    kotlin("jvm") version "2.0.21"
    id("com.google.devtools.ksp") version "2.0.21-1.0.27"
}

dependencies {
    implementation("tech.codingzen.optik:core:0.1.0-SNAPSHOT")
    ksp("tech.codingzen.optik:processor:0.1.0-SNAPSHOT")
}
```

## Usage

### Lenses

Generate lens properties for data classes:

```kotlin
@Lenses
data class Person(
    val name: String,
    val age: Int,
    val address: Address?
)

@Lenses
data class Address(
    val street: String,
    val city: String
)

// Generated lens properties are available via companion object
val updatedPerson = Person.name.set(person, "Jane")

// Compose lenses with the + operator
val streetLens = Person.address + Address.street
val personWithNewStreet = streetLens.set(person, "123 Main St")
```

### Builders

Generate type-safe builder DSLs:

```kotlin
@Builder
data class Person(
    val name: String,
    val age: Int,
    val email: String
)

// Generated builder DSL
val person = Person.build {
    name = "John"
    age = 30
    email = "john@example.com"
}
```

### Manual Builders

For more control over builder behavior:

```kotlin
@ManualBuilder
data class Config(
    val host: String,
    val port: Int,
    val ssl: Boolean = false
)

// Provides builder base class for custom implementation
class ConfigBuilder : ConfigBuilderBase() {
    override fun build(): Config {
        // Custom validation logic
        require(port in 1..65535) { "Invalid port" }
        return super.build()
    }
}

val config = ConfigBuilder().apply {
    host = "localhost"
    port = 8080
}.build()
```

### Persistent Collections

Work with kotlinx-collections-immutable:

```kotlin
import kotlinx.collections.immutable.persistentListOf

@Lenses
data class Team(
    val name: String,
    val members: PersistentList<String>
)

val team = Team("Engineers", persistentListOf("Alice", "Bob"))

// Add member using lens
val updatedTeam = Team.members.add(team, "Charlie")

// Update member at index
val renamedTeam = Team.members.setAt(team, 0, "Alicia")
```

## Annotations

### `@Lenses`

Generates lens properties for all fields in a data class.

**Generated for each field**:
- `val FieldName: Lens<DataClass, FieldType>` - For non-nullable fields
- `val FieldName: OptionalLens<DataClass, FieldType>` - For nullable fields

**Requirements**:
- Must be applied to a `data class`
- All constructor parameters must be `val` properties

### `@Builder`

Generates a complete builder DSL with a `build()` extension function.

**Generated**:
- Builder class with mutable properties
- `build {}` extension function on companion object
- Automatic initialization tracking

**Requirements**:
- Must be applied to a `data class`
- All constructor parameters must have default values or be provided in builder

### `@ManualBuilder`

Generates a builder base class for custom builder implementations.

**Generated**:
- Abstract builder base class with protected properties
- Virtual `build()` method that can be overridden
- Initialization tracking

**Use when**:
- Custom validation logic is needed
- Builder behavior needs customization
- Multiple build variants are required

## Building

Build all modules:

```bash
./gradlew build
```

Build specific modules:

```bash
./gradlew :core:build
./gradlew :processor:build
```

Run tests:

```bash
./gradlew test
```

Publish to local Maven repository:

```bash
./gradlew publishToMavenLocal
```

## Requirements

- Kotlin 2.0.21 or higher
- KSP 2.0.21-1.0.27 or higher
- Gradle 8.5 or higher

## Dependencies

- [kotlinx-collections-immutable](https://github.com/Kotlin/kotlinx.collections.immutable) - Persistent collection support
- [kimera-map](https://github.com/phansen314/kimera-map) - Type-safe heterogeneous map (processor only)

## License

[Add license information]

## Contributing

[Add contribution guidelines]
