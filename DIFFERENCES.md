# Differences from NeoForge 21.1.240

Graft implements the NeoForge 1.21.1 API surface used by Industrial Foregoing Refabricated (with
Titanium) and Create Crafts & Additions Refabricated on top of Fabric Loader and Fabric API. This
file records the parts of the NeoForge API that are simplified, no-ops, or intentionally different.

## Lifecycle and registries

- Content and mod lifecycle events are recreated on a NeoForge-shaped event bus. `FabricModLoading`
  constructs mods and registers content during the main entrypoint; `commonSetup` runs from Graft's
  client or dedicated server entrypoint after all main entrypoints.
- Built-in fluid types and fluid ingredient types keep NeoForge's ids and registry keys
  (`neoforge:fluid_type`, `neoforge:fluid_ingredient_type`, `neoforge:water`, `neoforge:milk`, ...).
  Forge Config API Port v21.1.6 embeds Night Config 3.8.0; Graft's development dependency is pinned
  to 3.8.0 as well. Forge Config API Port's optional `@Pseudo` `IoUtilsMixin` (a Night Config 3.8.3
  class) is therefore skipped and logs one warning at startup; config loading and saving work.
- `DeferredRegister` registers entries immediately when the owning mod is constructed, in registry
  order (attributes, data components, armor materials, fluid types, then the vanilla registries).
  `NewRegistryEvent` is posted per mod at the end of its constructor.
- `ModList` only lists mods constructed through `FabricModLoading`; `isLoaded` asks Fabric Loader.

## Events

- `LivingDeathEvent` is cancellable; cancelling it stops `LivingEntity.die` and `ServerPlayer.die`.
- `ItemEntityPickupEvent.Pre` follows NeoForge: `TRUE` ignores both the pickup delay and the item's
  target player, `FALSE` denies the pickup.
- `EntityMountEvent` is mount-only and has no dismount action. It fires before `startRiding` assigns
  the vehicle, after vanilla's riding checks have passed.
- `EntityTickEvent` only has `Pre` (fired from `tickNonPassenger` and `rideTick`); there is no
  `Post` event.
- `PlayerInteractEvent` only implements `EntityInteract`. There are no `RightClickBlock`,
  `RightClickItem`, `LeftClickBlock` or `LeftClickEmpty` events.
- `CommonHooks.onPlaceItemIntoWorld` calls `ItemStack.useOn` directly; NeoForge's placement event
  pipeline (adventure mode check, block snapshots, place/right-click events) is not run.
- Cross-mod potion brewing and living-drops have no Fabric callback on 1.21.1, so
  `EventHooks.onPotionAttemptBrew` always returns `false` (the brew proceeds),
  `EventHooks.onPotionBrewed` and `CommonHooks.onLivingDrops` are no-ops, and no
  `PotionBrewEvent`/`LivingDropsEvent`/`FinalizeSpawnEvent` classes exist.
  `EventHooks.finalizeMobSpawn` calls vanilla `Mob.finalizeSpawn`.
- `EventHooks`/`CommonHooks` keep their method signatures so upstream code compiles unchanged.

## Capabilities and transfer

- Blocks, block entities and items bridge to Fabric's Transfer API lookups
  (`ItemStorage.SIDED`, `FluidStorage.SIDED`, `FluidStorage.ITEM`, `EnergyStorage.SIDED`,
  `EnergyStorage.ITEM`). Entity item inventories are exposed for players and `Container` entities.
  `Capabilities.EnergyStorage.ENTITY` and `Capabilities.FluidHandler.ENTITY` always return `null`.
  `RegisterCapabilitiesEvent` has `registerBlockEntity` and `registerItem`; NeoForge's
  `registerBlock`/`registerEntity` overloads are not implemented.
- NeoForge handlers can only simulate, not undo, so changes made through a Fabric transaction are
  simulated against the pending state and applied when the outermost transaction commits. Within one
  transaction a handler accepts either pending inserts or pending extracts; mixing both directions on
  the same handler in one transaction returns no transfer for the second direction.
- Handlers that share pending slot or tank state across distinct wrapper objects can implement
  `SlotMapped` (items, shared owner and slot) or `TransactionKeyed` (fluids, shared key).
  Graft's own `InvWrapper`, `RangedWrapper`, `CombinedInvWrapper` and player wrappers implement
  `SlotMapped`, so wrappers over the same `Container` share pending slot state.
- Fluid bridges move only whole millibuckets (1 mB = 81 droplets). Partial-droplet Fabric storages
  are retried with a whole-millibucket request and never rounded up. Multi-tank views project an open
  transaction's pending insert/extract across tanks that accept or hold the fluid, clamping each
  view to its tank capacity.

## Model loading

- `neoforge:obj` models support a single material resolved through the model's `textures` map and
  `mtllib`/`map_Kd`, `flip_v`, `parent` transforms and `display` transforms. Vertex normals (`vn`),
  smooth groups, multiple materials (`usemtl` switches), `automatic_culling`, `shade_quads` and
  `ambientToFullbright`/`emissive_ambient` are not implemented.
- `neoforge:fluid_container` models support the base model, a `fluid` mask (tint index 1), an
  optional `cover` mask (tint index 2), `cover_is_mask` and `flip_gas`. The contained fluid is
  resolved from the item stack at render time and cached per fluid. `apply_fluid_luminosity`
  (emissive quads) is not implemented because Fabric's baked model render path has no per-quad
  emissive light/render type.
- `BakedModelWrapper` exposes NeoForge's `ModelData` method overloads for source compatibility, but
  Fabric's model renderer only calls the vanilla `getQuads(state, side, random)` and
  `getParticleIcon()` methods. `ModelData` values are not passed to models by Graft.
- A liquid container model's parent must be a regular block model (for example
  `minecraft:item/generated` or `neoforge:item/bucket`).

## Items, fluids and energy

- `ItemStack.getBurnTime(recipeType)` reads Fabric's `FuelRegistry`; the recipe type parameter is
  ignored because Fabric has a single burn time per item.
- `Item.getCreatorModId(ItemStack)` defaults to the item's registry namespace (with NeoForge's
  enchanted book, potion and spawn egg handling).
- `ItemStack.is(Holder)` matches holders by registry key, so deferred holders work without forcing
  an unbound holder.
- Fluid stacks support data components and NeoForge's codecs, stream codecs and fluid ingredients
  (single, tag, empty, compound, intersection, difference, data component, sized).
- Energy is Team Reborn Energy with 1 FE = 1 E. Item energy capabilities update the stack's data
  components in place when asked through `ItemStack.getCapability`.
- `TagLoader` supports NeoForge's tag `remove` lists through a mixin. Fabric's own tag removal
  (`fabric:remove`) remains available as usual.
