plugins {
    id("java")
}

group = "dev.tastypommeslul"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.minestom:minestom:2026.12.14a-26.4")
}

tasks.test {
    useJUnitPlatform()
}