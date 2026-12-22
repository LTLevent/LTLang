plugins {
    kotlin("jvm") version "2.1.20"
    id("com.gradleup.shadow") version "9.2.2"
}
group = "com.ltlang"
version = "3.0.0"
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://maven.enginehub.org/repo/")
    maven("https://nexus.velocitypowered.com/repository/maven-public/")
    maven("https://oss.sonatype.org/content/repositories/snapshots")
}
dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    compileOnly("com.velocitypowered:velocity-api:3.4.0")
    compileOnly("net.md-5:bungeecord-api:1.21-R0.5-SNAPSHOT")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7") { exclude(group = "org.bukkit", module = "bukkit") }
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.sk89q.worldguard:worldguard-bukkit:7.0.14")
    compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.3.10")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20250107")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation(kotlin("stdlib"))
}
kotlin {
    jvmToolchain(21)
}
tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
    filesMatching("velocity-plugin.json") {
        expand("version" to project.version)
    }
    filesMatching("bungee.yml") {
        expand("version" to project.version)
    }
}
tasks.shadowJar {
    archiveClassifier.set("")
}
tasks.build {
    dependsOn(tasks.shadowJar)
}


configurations.configureEach {
    resolutionStrategy {
        force(
            "com.google.guava:guava:33.3.1-jre",
            "com.google.code.gson:gson:2.11.0"
        )
    }
}
