plugins {
    id("fabric-loom")
    id("maven-publish")
}

group = "dev.xhyrom.graft"
version = "${property("minecraft_version")}-${property("graft_version")}"
base {
    archivesName.set("graft-fabric")
}

repositories {
    maven {
        name = "Fabric"
        url = uri("https://maven.fabricmc.net/")
    }
    exclusiveContent {
        forRepository {
            maven {
                name = "Modrinth"
                url = uri("https://api.modrinth.com/maven")
            }
        }
        filter {
            includeGroup("maven.modrinth")
        }
    }
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    modImplementation("maven.modrinth:forge-config-api-port:${property("forge_config_api_port_version")}")
    modImplementation("teamreborn:energy:${property("energy_version")}")
    include("maven.modrinth:forge-config-api-port:${property("forge_config_api_port_version")}")
    include("teamreborn:energy:${property("energy_version")}")
    implementation("com.electronwill.night-config:core:${property("night_config_version")}")
    implementation("com.electronwill.night-config:toml:${property("night_config_version")}")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

loom {
    accessWidenerPath = file("src/main/resources/graft.accesswidener")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "5000"))
}

tasks.named<ProcessResources>("processResources") {
    val props = mapOf(
        "version" to project.version.toString(),
        "minecraft_version" to project.property("minecraft_version").toString(),
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

tasks.jar {
    from(projectDir) {
        include("LICENSE", "NOTICE")
    }
}

tasks.test {
    useJUnitPlatform()
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "graft-fabric"
            // Publish the remapped mod jar; bundled libraries stay inside META-INF/jars, so the
            // publication is self-contained and has no transitive POM dependencies.
            artifact(tasks.named("remapJar"))
            artifact(tasks.named("remapSourcesJar")) {
                classifier = "sources"
            }
            pom {
                name.set("Graft")
                description.set("Fabric compatibility shim for the NeoForge API used by the Refabricated ports.")
                packaging = "jar"
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/The-Refabricators/Graft")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: findProperty("gpr.user")?.toString()
                password = System.getenv("GITHUB_TOKEN") ?: findProperty("gpr.token")?.toString()
            }
        }
    }
}
