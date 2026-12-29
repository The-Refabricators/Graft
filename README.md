<h1 align="center">
  <img src=".github/graft.png" alt="graft thumbnail" width="300">
</h1>

**Graft** is a Fabric 1.21.1 compatibility shim for the NeoForge API surface used by
[Industrial Foregoing Refabricated](https://github.com/The-Refabricators/Industrial-Foregoing)
(and its bundled Titanium library) and
[Create Crafts & Additions Refabricated](https://github.com/The-Refabricators/Create-Crafts-Additions).

It provides NeoForge-style extensions, capabilities, events, fluid/item/energy handlers, model
loading, networking and registries on top of Fabric Loader, Fabric API, Forge Config API Port and
Team Reborn Energy.

## Using it from a mod

Both refabricated mods consume Graft as a git submodule at `graft/`:

```bash
git clone --recurse-submodules <mod-repo-url>
```

Their Gradle builds include the submodule as `:graft` and bundle it as Jar-in-Jar. When included
as a subproject, Graft's own `build.gradle` supplies its dependencies, version, access widener and
tests; the parent must not configure `:graft` a second time.

## Building

Requirements: Minecraft 1.21.1, Java 21 and Fabric Loom 1.17.19 (resolved by Gradle).

```bash
./gradlew build
./gradlew test
```

The remapped library jar is written to `build/libs/graft-fabric-1.21.1-1.0.0.jar`. It embeds Forge
Config API Port and the Energy API under `META-INF/jars/`.

## Layout

- `src/main/java/dev/xhyrom/graft` — compatibility API, extensions, events, capabilities and mixins
- `src/main/resources` — Fabric metadata, mixins, access widener and assets
- `src/test` — JUnit 5 tests for the event bus and transfer helpers
- `docs/superpowers/specs` — design notes

## Provenance and licence

Graft started from NeoPort by Acula Corporation and derives in part from NeoForge. It is licensed
under **LGPL-2.1-only**; see [LICENSE](LICENSE) and [NOTICE](NOTICE). The jar bundles Forge Config
API Port (MPL-2.0) and Team Reborn Energy (MIT) as Jar-in-Jar libraries, preserving their own
licence files.
