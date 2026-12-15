plugins {
    id("dev.kikugie.loom-back-compat")
    id("maven-publish")
    id("java")
}

fun prop(key: String): String =
    sc.properties.getOrNull<String>(key) ?: error("Missing stonecutter property: $key")

val modJar = if (sc.current.parsed >= "26") tasks.named<AbstractArchiveTask>("jar") else tasks.named<AbstractArchiveTask>("remapJar")

version = "${prop("mod.version")}+${sc.current.version}"
base.archivesName = prop("mod.archives_base_name")

val requiredJava = when {
    sc.current.parsed >= "26" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.6" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_1_8
}

repositories {
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    loomx.applyMojangMappings()

    modImplementation("net.fabricmc:fabric-loader:${prop("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("deps.fabric_api")}")
}

java {
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
}

tasks {
    processResources {
        val props = mapOf(
            "id" to prop("mod.id"),
            "name" to prop("mod.name"),
            "version" to prop("mod.version"),
            "minecraft" to prop("mod.mc_dep"),
        )

        props.forEach { (key, value) -> inputs.property(key, value) }

        filesMatching("fabric.mod.json") { expand(props) }
    }

    register<Delete>("cleanArtifacts") {
        description = "Cleans the /artifacts directory."
        delete(rootProject.file("artifacts"))
    }
    
    register<Copy>("buildAndCollect") {
        description = "Builds all subprojects and copies their libs to main /build"
        group = "build"
        from(modJar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/{${prop("mod.version")}}"))
        dependsOn("build")
    }
    
    register<Copy>("collectArtifacts") {
        description = "Copies all mod jar files to /artifacts."
        group = "build"
        dependsOn("buildAndCollect")
    
        from(modJar.map { it.archiveFile })
        into(rootProject.file("artifacts"))
    }

    withType<AbstractArchiveTask>().configureEach {
        if (this == modJar.get()) {
            archiveFileName.set(
                "${base.archivesName.get()}-" +
                        "{${prop("mod.version")}}+" +
                        "mc${sc.current.version}.jar"
            )
        }
    }
}
