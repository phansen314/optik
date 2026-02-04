plugins {
    kotlin("jvm")
    `maven-publish`
    signing
}

group = "tech.codingzen.optik"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.3.8")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8)
    }
}

java {
    withSourcesJar()
    withJavadocJar()
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            pom {
                name.set("Optik Core")
                description.set("Type-safe bidirectional lenses and optics for Kotlin with compile-time code generation")
                url.set("https://github.com/phansen314/optik")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                        distribution.set("repo")
                    }
                }
                developers {
                    developer {
                        id.set("phansen314")
                        name.set("phansen314")
                        email.set("codingzen314@gmail.com")
                    }
                }
                scm {
                    url.set("https://github.com/phansen314/optik")
                    connection.set("scm:git:https://github.com/phansen314/optik.git")
                    developerConnection.set("scm:git:https://github.com/phansen314/optik.git")
                }
            }
        }
    }
}

signing {
    sign(publishing.publications["mavenJava"])
}