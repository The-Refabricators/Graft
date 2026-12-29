# Shared Graft repository

## Intent

Graft is the LGPL-2.1 NeoForge compatibility shim originally built inside Industrial Foregoing
refabricated. Create Crafts & Additions currently carries a byte-identical copy of `graft/`, so a
change in one repo has to be copied into the other. Move Graft to its own public repository,
`The-Refabricators/Graft`, and have both mods consume it from one place.

The chosen approach is a **git submodule at `graft/`** in both mod repos. Maven publishing and
sibling composite builds were considered and rejected: the first adds release/hosting work and
makes local Graft iteration slower, the second is fragile for contributors and CI. A submodule
keeps the existing Gradle subproject, Jar-in-Jar bundling, source-level tests and access-widener
path working.

## Goals

- Create `The-Refabricators/Graft` with the current Graft tree at its root: `LICENSE`, `NOTICE`,
  `src/`, Graft's mixins/access widener/fabric metadata, unit tests, a standalone Gradle build and
  a README.
- Preserve Graft's existing history from Industrial Foregoing starting with the NeoPort → Graft
  rename (the pre-rename NeoPort-only commits are omitted; the owner prefers not carrying them over)
  when creating the new repo; do not import Create Crafts & Additions' single copy commit.
- Publish a default branch named `port/fabric/1.21.1`, matching every other The-Refabricators repo.
- In Industrial Foregoing and Create Crafts & Additions, remove the tracked `graft/` source tree,
  add the shared repo as a git submodule at `graft/`, and keep `include 'graft'`,
  `include project(':graft')` and the `namedElements` dependency.
- Make Graft's own `build.gradle` self-contained so it builds and tests standalone, and ensure it
  still works when included as a subproject by both parents without being configured twice.
- Update Industrial Foregoing's GitHub Actions workflow to check out submodules recursively. Add a
  matching build/test workflow to the new Graft repository. Create Crafts & Additions currently has
  no workflow, so no CI change is required there.
- Update documentation and third-party notices in both mods to point at the shared Graft repository
  instead of claiming a vendored copy.

## Non-goals and anti-goals

- No Graft API, package, mod-id, data-id or behaviour changes. No rewrite or version bump: Graft
  remains `graft-fabric` version `1.21.1-1.0.0`, mod id `graft`, package `dev.xhyrom.graft`.
- No Maven repository, publishing workflow, or Gradle composite build.
- No move of Titanium or any other bundled library.
- No Minecraft, Fabric API, Loader, Loom or dependency version changes.
- Failure looks like: both mods still build from a second hidden copy of Graft; the submodule
  checkout is missing after clone/CI; the produced jars lose Graft, Forge Config API Port or the
  Energy API; or Graft's tests stop running.
- Existing Industrial Foregoing feature worktrees and branches still contain the old `graft/`
  tree. They are left alone and will resolve the submodule conversion when merged; this change does
  not rewrite or delete them.

## Constraints

- License stays LGPL-2.1-only, with `LICENSE` and `NOTICE` preserved at the new repo root and in
  built jars. The shim remains credited to xhyrom, Acula Corporation (original NeoPort) and
  NeoForge contributors.
- Target stack stays Minecraft 1.21.1, Mojang mappings, Java 21, Fabric Loom 1.17.19, Gradle 9.5.0,
  Fabric Loader 0.17.3, Fabric API 0.116.19+1.21.1, Forge Config API Port
  `v21.1.6-1.21.1-Fabric`, Team Reborn Energy 4.1.0 and night-config 3.8.3.
- Graft's access widener remains at `graft/src/main/resources/graft.accesswidener`; Industrial
  Foregoing's Titanium subproject compiles against that path, and Create Crafts & Additions' unit
  tests import Graft classes directly.
- The final mod jars must still contain Graft as a nested jar, with Forge Config API Port and the
  Energy API nested inside Graft as they are today.
- The existing Industrial Foregoing checkout has unrelated uncommitted work. It must not be
  modified or cleaned by this task.

## Approaches

| Approach | Trade-off |
|---|---|
| Git submodule at `graft/` (chosen) | Keeps Gradle subproject, AW path, source and tests local. Clone and CI need submodules; updating Graft means bumping the submodule pointer in each mod. |
| Published Maven artifact | Clean versioned dependency and source zips build without submodules, but adds Maven hosting/release workflow and `publishToMavenLocal` iteration, plus access-widener handling. |
| Sibling/composite build | No publishing, but assumes a sibling checkout and is fragile for contributors and CI. |

## Design

### New Graft repository

- Import history with `git subtree split --prefix=graft` from Industrial Foregoing's
  `port/fabric/1.21.1` history so the `graft/` commits apply to the repo root. This starts at the
  NeoPort → Graft rename commit (the pre-rename `neoport/` commits are intentionally not carried
  over); commits that also touched files outside the shim keep only their graft changes.
- Add the standalone build files that the parent repos currently provide for Graft:
  - `settings.gradle` with `rootProject.name = 'Graft'` and pluginManagement pinning
    `fabric-loom` 1.17.19.
  - `build.gradle` applying `fabric-loom` without a version (so the same script works standalone
    and as a subproject under a parent that already applies Loom), plus Graft's repositories,
    Minecraft/Fabric/dependency declarations, access-widener path, Java 21 toolchain,
    `version = "${minecraft_version}-${graft_version}"`, `archivesName = 'graft-fabric'`,
    `processResources` version expansion, license copy into the jar, sources jar and JUnit 5 tests.
  - `gradle.properties` with Graft's versions (`minecraft_version=1.21.1`, `graft_version=1.0.0`,
    `forge_config_api_port_version`, `energy_version`, `night_config_version`, `loader_version`,
    `fabric_api_version`, `loom_version`), plus the Gradle wrapper (Gradle 9.5.0), `.gitignore`,
    README and this design doc at `docs/superpowers/specs/2026-12-29-graft-repository-design.md`.
    Industrial Foregoing's local, gitignored `docs/superpowers/specs/2026-12-28-graft-rewrite-design.md`
    is not published; its "Nothing under docs/ is committed" note stays accurate.
- Keep `dependencies { include "maven.modrinth:forge-config-api-port:..." ; include "teamreborn:energy:..." }`
  so Graft continues to bundle both libraries in its own Jar-in-Jar.
- Graft's CI runs `./gradlew build` on Ubuntu with Java 21.

### Industrial Foregoing and Create Crafts & Additions

- Remove the tracked `graft/` tree and add `https://github.com/The-Refabricators/Graft.git` as a
  submodule at `graft/`, pointing at the initial pushed commit. Clean leftover untracked Graft run
  directories (`graft/run`, `graft/mods`) in the clean worktree before adding the submodule.
- Industrial Foregoing:
  - Scope the root `subprojects { ... }` configuration to `:titanium` (skip `:graft`) so Graft's
    own build script supplies its Loom/dependency/version configuration once.
  - Keep `include 'graft'` in `settings.gradle`, `include project(':graft')`, and Titanium's
    `api project(path: ':graft', configuration: 'namedElements')`.
  - Keep Titanium's `loom.accessWidenerPath = rootProject.file('graft/src/main/resources/graft.accesswidener')`.
  - Drop `graft_version` from Industrial Foregoing's `gradle.properties` and from its subproject
    version map once Graft owns its version.
- Create Crafts & Additions:
  - Exclude `:graft` from the root `allprojects { ... }` blanket configuration; remove the
    now-unnecessary `project(':graft') { group/accessWidener }` override.
  - Keep `include 'graft'`, Graft's `namedElements` dependency, `include project(':graft')` and
    the direct test imports of Graft classes.
  - Drop `graft_version` from Create Crafts & Additions' `gradle.properties`.
- Industrial Foregoing's workflow uses `actions/checkout` with `submodules: recursive`. README,
  DIFFERENCES.md and NOTICE/credit links in both mods reference the shared Graft repository and
  mention source builds need submodules.
- Source builds clone with `--recurse-submodules` (or run
  `git submodule update --init --recursive`) before `./gradlew build`.

### Working tree and integration

- Do not touch the existing dirty Industrial Foregoing checkout. Do implementation in clean
  worktrees from `origin/port/fabric/1.21.1` for both mod repos, push the commits to each
  repository's `port/fabric/1.21.1`, and remove temporary worktrees when finished. Existing
  checkout stays on its current commit with its uncommitted work intact.

## Acceptance

- `The-Refabricators/Graft` exists, with the imported Graft history (from the rename onward) and
  default branch `port/fabric/1.21.1`;
  `./gradlew build` passes standalone and produces `graft-fabric-1.21.1-1.0.0.jar` containing the
  Graft classes, mixins, access widener, metadata and nested Forge Config API Port / Energy jars.
- Industrial Foregoing and Create Crafts & Additions each have a `graft/` submodule at the same
  Graft commit, no tracked Graft source outside the submodule, and `.gitmodules`.
- `./gradlew build` passes in fresh clones/worktrees of both mods with submodules initialized; CCA
  unit tests and Graft's unit tests pass; existing relevant GameTests/smoke checks still run where
  feasible.
- Produced mod jars still embed `graft-fabric-1.21.1-1.0.0.jar` and its nested libraries, and
  their mod metadata still declares the `graft` dependency.
- Existing dirty Industrial Foregoing files are unchanged, and all three repositories are pushed
  to their `port/fabric/1.21.1` branches.

## Left to the builder

Exact Gradle script wording, pluginManagement layout, worktree mechanics, cleanup of untracked
Graft run directories, README/workflow wording and verification command selection.
