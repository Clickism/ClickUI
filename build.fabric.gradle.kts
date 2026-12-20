plugins {
    id("java")
    id("net.fabricmc.fabric-loom") version "1.17-SNAPSHOT"
    id("maven-publish")
}
val modVersion = property("mod.version").toString()
val minecraftVersion = stonecutter.current.project.substringBeforeLast('-')
val loader = stonecutter.current.project.substringAfterLast('-')

group = project.property("maven_group").toString()
version = "$modVersion+$minecraftVersion-$loader"

repositories {
    mavenCentral()
    mavenLocal()
    maven("https://maven.parchmentmc.org")
}

sourceSets {
    create("testmod") {
        compileClasspath += sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().output
    }
}

loom {
    runConfigs.all {
        generateRunConfig.set(true)
        runDirectory.set(rootProject.file("runs/fabric"))
    }
    mods {
        create("clickui-testmod") {
            sourceSet(sourceSets["testmod"])
        }
    }
    runs {
        create("testmodClient") {
            client()
            displayName = "Testmod Client"
            sourceSet = "testmod"
        }
    }
}

java {
    // Only 26.x, so run/resolve with Java 25, but keep sourceCompatibility at Java 17
    // so IntelliJ and javac enforce Java 17 syntax/APIs for older Minecraft versions (1.20.1)
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_25
}

base {
    archivesName.set(property("archives_base_name").toString())
}

configurations {
    named("testmodCompileClasspath") {
        extendsFrom(named("compileClasspath").get())
    }

    named("testmodRuntimeClasspath") {
        extendsFrom(named("runtimeClasspath").get())
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")

    compileOnly("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")

    // Testmod-only dependencies
    "testmodImplementation"("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    "testmodImplementation"("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    compileOnly("org.jetbrains:annotations:24.0.1")

    // Testing
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    dependsOn(tasks.named("stonecutterGenerate"))
    val properties = mapOf(
        "mod_version" to modVersion,
        "minecraft_version" to project.property("mod.minecraft_version"),
        "fabric_loader_version" to project.property("deps.fabric_loader")
    )

    filesMatching(listOf("fabric.mod.json")) {
        expand(properties)
    }
    inputs.properties(properties)
}

tasks.test {
    useJUnitPlatform()
}

fabricApi {
    configureDataGeneration {
        val currentVersion = sc.current.version.substringBeforeLast("-")
        outputDirectory = rootProject.file("versions/datagen/$currentVersion/src/main/generated")
        client = true
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            groupId = group.toString()
            artifactId = "clickui"
            version = version.toString()
        }
    }
}
