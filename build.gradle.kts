plugins {
    id("net.neoforged.moddev") version "2.0.140"
    id("java")
}

val modId: String by project
val modVersion: String by project
val modGroupId: String by project
val minecraftVersion: String by project
val neoforgeVersion: String by project
val dtVersion: String by project
val parchmentMcVersion: String by project
val parchmentVersion: String by project

version = "$modVersion+$minecraftVersion"
group = modGroupId

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
    withSourcesJar()
}

neoForge {
    version = neoforgeVersion

    parchment {
        mappingsVersion = parchmentVersion
        minecraftVersion = parchmentMcVersion
    }

    runs {
        create("client") {
            client()
        }
        create("server") {
            server()
            programArgument("--nogui")
        }
        create("data") {
            data()
            programArguments.addAll(
                "--mod", modId,
                "--all",
                "--output", file("src/generated/resources/").absolutePath,
                "--existing", file("src/main/resources/").absolutePath
            )
        }
    }

    mods {
        create(modId) {
            sourceSet(sourceSets["main"])
        }
    }
}

repositories {
    maven {
        name = "HarleyOConnor"
        url = uri("https://harleyoconnor.com/maven/")
    }
    maven {
        name = "Parchment"
        url = uri("https://maven.parchmentmc.org")
    }
}

dependencies {
    implementation("com.dtteam.dynamictrees:dynamictrees-neoforge-1.21.1:$dtVersion")
}

tasks.withType<ProcessResources>().configureEach {
    val replaceProperties = mapOf(
        "mod_id" to modId,
        "mod_version" to version,
        "mod_name" to project.property("mod_name"),
        "mod_authors" to project.property("mod_authors"),
        "mod_description" to project.property("mod_description"),
        "neoforge_version_range" to project.property("neoforge_version_range"),
        "minecraft_version_range" to project.property("minecraft_version_range"),
        "loader_version_range" to project.property("loader_version_range")
    )
    inputs.properties(replaceProperties)
    filesMatching("META-INF/mods.toml") {
        expand(replaceProperties)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
