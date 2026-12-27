import java.util.zip.ZipFile

plugins {
  java
  id("net.neoforged.moddev") version "2.0.148"
  id("com.diffplug.spotless") version "8.11.0"
}

val modId = providers.gradleProperty("mod_id").get()
val minecraftVersion = providers.gradleProperty("minecraft_version").get()

version = providers.gradleProperty("mod_version").get()

group = providers.gradleProperty("mod_group").get()

base { archivesName = "evasion-neoforge-$minecraftVersion" }

java { toolchain.languageVersion = JavaLanguageVersion.of(21) }

repositories {
  mavenCentral()
  exclusiveContent {
    forRepository { maven("https://api.modrinth.com/maven") }
    filter {
      includeModule("maven.modrinth", "create")
      includeModule("maven.modrinth", "GWp4jCJj")
      includeModule("maven.modrinth", "sable")
    }
  }
}

val sableApi =
  configurations.create("sableApi") {
    isCanBeConsumed = false
    isTransitive = false
  }
val sableLibraries = layout.buildDirectory.dir("sable-libraries")
val extractSableLibraries =
  tasks.register<Sync>("extractSableLibraries") {
    from(sableApi.map { zipTree(it) })
    include("META-INF/jarjar/sable-companion-common-1.21.1-1.6.0.jar")
    eachFile { path = name }
    includeEmptyDirs = false
    into(sableLibraries)
  }

val createApi =
  configurations.create("createApi") {
    isCanBeConsumed = false
    isTransitive = false
  }
val createLibraries = layout.buildDirectory.dir("create-libraries")
val createLibraryPaths =
  listOf(
    "META-INF/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar",
    "META-INF/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar",
  )
val extractCreateLibraries =
  tasks.register<Sync>("extractCreateLibraries") {
    from(createApi.map { zipTree(it) })
    inputs.property("libraries", createLibraryPaths)
    include(createLibraryPaths)
    eachFile { path = name }
    includeEmptyDirs = false
    into(createLibraries)
  }

dependencies {
  compileOnly("maven.modrinth:GWp4jCJj:bOiDu0LS") { isTransitive = false }
  createApi("maven.modrinth:create:UjX6dr61")
  compileOnly(files(createApi))
  implementation(
    files(fileTree(createLibraries) { include("*.jar") }).builtBy(extractCreateLibraries),
  )
  sableApi("maven.modrinth:sable:fg9dTRz9")
  compileOnly(files(sableApi))
  compileOnly(files(fileTree(sableLibraries) { include("*.jar") }).builtBy(extractSableLibraries))
}

neoForge {
  enable {
    version = providers.gradleProperty("neo_version").get()
    // The binary-patched API can produce different javac bridge methods on CI.
    isDisableRecompilation = false
  }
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
  from("publishing/modrinth/icon.png") { rename { "logo.png" } }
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
  includeEmptyDirs = false
  isPreserveFileTimestamps = false
  isReproducibleFileOrder = true
  from("LICENSE") { into("META-INF") }
  // Preserve Create's nested jars, including their MIT notices and JarJar identifiers.
  from(extractCreateLibraries) { into("META-INF/jarjar") }
  doLast {
    ZipFile(archiveFile.get().asFile).use { jar ->
      ZipFile(createApi.singleFile).use { create ->
        createLibraryPaths.forEach { path ->
          val bundled = requireNotNull(jar.getEntry(path)) { "Missing $path" }
          val original = requireNotNull(create.getEntry(path)) { "Create no longer supplies $path" }
          check(
            jar
              .getInputStream(bundled)
              .use { it.readBytes() }
              .contentEquals(create.getInputStream(original).use { it.readBytes() }),
          )
        }
      }
    }
  }
}

val regression =
  sourceSets.create("regression") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
  }

val generatorSettingsTest =
  tasks.register<JavaExec>("generatorSettingsTest") {
    classpath = regression.runtimeClasspath
    mainClass = "io.github.alittlemorecraft.smoke_screens.GeneratorSettingsTest"
  }

tasks.check { dependsOn(generatorSettingsTest) }
