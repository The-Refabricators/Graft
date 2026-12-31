<h1 align="center">
  <img src=".github/graft.png" alt="graft thumbnail" width="300">
</h1>

**Graft** is a Fabric 1.21.1 compatibility shim for the NeoForge API surface used by
[Industrial Foregoing Refabricated](https://github.com/The-Refabricators/Industrial-Foregoing)
(and its bundled Titanium library) and
[Create Crafts & Additions Refabricated](https://github.com/The-Refabricators/Create-Crafts-Additions).

It provides NeoForge-style extensions, capabilities, events, fluid/item/energy handlers, model
loading, payload context helpers and registries on top of Fabric Loader, Fabric API, Forge Config API
Port and Team Reborn Energy. Known Fabric gaps and simplifications are listed in
[DIFFERENCES.md](DIFFERENCES.md).

## Using it from a mod

Both refabricated mods consume Graft as a git submodule at `graft/`:

```bash
git clone --recurse-submodules <mod-repo-url>
```

Their Gradle builds include the submodule as `:graft` and bundle it as Jar-in-Jar. When included
as a subproject, Graft's own `build.gradle.kts` supplies its dependencies, version, access widener and
tests; the parent must not configure `:graft` a second time.

## Using it from Maven (GitHub Packages)

Graft is also published to GitHub Packages as `dev.xhyrom.graft:graft-fabric:1.21.1-1.0.1`.
GitHub Packages requires authentication even for public packages, so provide a GitHub username and
a token with `read:packages` through the `GITHUB_ACTOR` and `GITHUB_TOKEN` environment variables:

```groovy
repositories {
    maven {
        name = 'GitHubPackages'
        url = uri('https://maven.pkg.github.com/The-Refabricators/Graft')
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    modImplementation 'dev.xhyrom.graft:graft-fabric:1.21.1-1.0.1'
    include 'dev.xhyrom.graft:graft-fabric:1.21.1-1.0.1'
}
```

[`dev.xhyrom.graft:graft-fabric`](https://github.com/The-Refabricators/Graft/packages) is the remapped
Fabric mod jar (with sources jar published alongside); Forge Config API Port and the Energy API stay
embedded under `META-INF/jars/`.

## Building

Requirements: Minecraft 1.21.1, Java 21 and Fabric Loom 1.17.19 (resolved by Gradle).

```bash
./gradlew build
./gradlew test
./gradlew publish          # publish to GitHub Packages (needs GITHUB_ACTOR and GITHUB_TOKEN with write:packages)
```

The remapped library jar is written to `build/libs/graft-fabric-1.21.1-1.0.1.jar`. It embeds Forge
Config API Port and the Energy API under `META-INF/jars/`.

## Layout

- `src/main/java/dev/xhyrom/graft` — compatibility API, extensions, events, capabilities and mixins
- `src/main/resources` — Fabric metadata, mixins, access widener and assets
- `src/test` — JUnit 5 tests for the event bus and transfer helpers

## Provenance and licence

Graft started from NeoPort by Acula Corporation and derives in part from NeoForge. It is licensed
under **LGPL-2.1-only**; see [LICENSE](LICENSE) and [NOTICE](NOTICE). The jar bundles Forge Config
API Port (MPL-2.0) and Team Reborn Energy (MIT) as Jar-in-Jar libraries, preserving their own
licence files.
