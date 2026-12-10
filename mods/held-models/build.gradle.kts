plugins {
  java
  id("net.neoforged.moddev") version "2.0.148"
  id("com.diffplug.spotless") version "8.11.0"
}

val modId = providers.gradleProperty("mod_id").get()
val minecraftVersion = providers.gradleProperty("minecraft_version").get()

version = providers.gradleProperty("mod_version").get()

group = providers.gradleProperty("mod_group").get()

base { archivesName = "$modId-neoforge-$minecraftVersion" }

java { toolchain.languageVersion = JavaLanguageVersion.of(21) }

repositories {
  mavenCentral()
  exclusiveContent {
    forRepository { maven("https://api.modrinth.com/maven") }
    filter {
      includeModule("maven.modrinth", "punchy-fpa")
      includeModule("maven.modrinth", "createfluidlogistic")
      includeModule("maven.modrinth", "naturalist")
      includeModule("maven.modrinth", "teallib")
    }
  }
}

dependencies {
  compileOnly("maven.modrinth:punchy-fpa:83nCNSX4") { isTransitive = false }
  compileOnly("maven.modrinth:createfluidlogistic:HiLD5edv") { isTransitive = false }
  compileOnly("maven.modrinth:naturalist:9Yn8ig4c") { isTransitive = false }
  compileOnly("maven.modrinth:teallib:lZTBRemW") { isTransitive = false }
}

neoForge {
  version = providers.gradleProperty("neo_version").get()
  runs {
    create("client") { client() }
    create("server") { server() }
  }
  mods { create(modId) { sourceSet(sourceSets.main.get()) } }
}

val metadata =
  listOf("minecraft_version", "neo_version", "mod_id", "mod_name", "mod_description", "mod_license")
    .associateWith { providers.gradleProperty(it).get().replace("\"", "\\\"") } +
    ("mod_version" to version.toString())

tasks.processResources {
  inputs.properties(metadata)
  filesMatching("META-INF/neoforge.mods.toml") { expand(metadata) }
}

spotless {
  java { googleJavaFormat("1.36.1") }
  kotlinGradle { ktfmt("0.65").googleStyle() }
}

tasks.withType<JavaCompile>().configureEach {
  options.release = 21
  options.encoding = "UTF-8"
  options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}

tasks.jar {
  isPreserveFileTimestamps = false
  isReproducibleFileOrder = true
  from("LICENSE") { into("META-INF") }
}
