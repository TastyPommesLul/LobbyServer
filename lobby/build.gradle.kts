plugins {
    id("java")
    id("com.gradleup.shadow") version "8.3.0"
}

group = "dev.tastypommeslul"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.minestom:minestom:2026.12.14a-26.4")
    implementation("ch.qos.logback:logback-classic:1.6.8")
    implementation("net.kyori:adventure-text-minimessage:5.2.0")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks {
    test {
        useJUnitPlatform()
    }
    jar {
        manifest {
            attributes["Main-Class"] = "dev.tastypommeslul.Lobby"
        }
    }
    build {
        dependsOn(shadowJar)
    }
    shadowJar {
        mergeServiceFiles()
        archiveClassifier.set("") // Prevent the -all suffix on the shadowjar file.
    }
}