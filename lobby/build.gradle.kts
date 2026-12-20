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
    implementation("ch.qos.logback:logback-classic:1.6.8")
    implementation("net.kyori:adventure-text-minimessage:5.2.0")
}

tasks.test {
    useJUnitPlatform()
}