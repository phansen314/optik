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
    implementation("com.google.devtools.ksp:symbol-processing-api:2.0.21-1.0.25")
    compileOnly("tech.codingzen.kimera:kimera-map:1.0.0")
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
                name.set("Optik Processor")
                description.set("KSP annotation processor for Optik lens and builder code generation")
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