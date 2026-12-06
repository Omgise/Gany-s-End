# Gany's End — GTNH port

Unofficial port of [Gany's End](https://github.com/buttilda/Gany-s-End) 1.11.3 (Minecraft 1.7.10)
to the GTNH build environment. The fork's own version line is **1.13.0** (upstream stayed on
1.11.3); the jar and `mcmod.info` carry the fork version.

This branch (`mc1.7`) is a personal-use fork. It is not affiliated with the GTNH team and is not
published to CurseForge/Modrinth.

## Build environment

| Item | Value |
|---|---|
| Minecraft / Forge | 1.7.10 / 10.13.4.1614 |
| MCP | channel `stable`, version `12` |
| Build framework | RetroFuturaGradle via `com.gtnewhorizons.gtnhconvention` 2.0.33 |
| Gradle | 9.7.1 (wrapper) |
| JDK | Gradle daemon 25, toolchains 17/21 (Azul Zulu), game runtime 8 |

```bat
:: from the repository root
gradlew.bat build
```

Artifacts land in `build/libs/`:

| File | Purpose |
|---|---|
| `ganysend-1.13.0.jar` | release build (SRG names), drop this into `mods/` |
| `ganysend-1.13.0-dev.jar` | development build (MCP names), for `runClient` |
| `ganysend-1.13.0-sources.jar` | sources |

Optional integrations are compiled against GTNH Maven artifacts and are only class-loaded at
runtime when the matching mod is installed (`ModIntegrator` scans the `integration` package and
each `Integration#shouldIntegrate` checks `Loader.isModLoaded`):

* CodeChickenCore `1.5.2` + NotEnoughItems `2.9.28-GTNH` (ender furnace recipe tab, hidden
  `enderTogglerAir` item)
* Thaumcraft `1.7.10-4.2.3.5` (aspects, infusion enchantment, portable hole blacklist)
* TinkersConstruct `1.15.2-GTNH` (Endium tool material, smeltery melting/casting)

EE3 / Forestry / Thermal Expansion are wired through `FMLInterModComms` string/compound
messages only, so they need no compile-time artifact.

`Spotless` and `Checkstyle` are disabled in `gradle.properties`: the upstream code base is
tab-indented with a different import order, and running `spotlessApply` would reformat the whole
mod and bury the port changes.

## What changed in the port

1. **Build migration**: ForgeGradle 1.2 / Gradle 2.0 → GTNH RFG / Gradle 9.7.1. Upstream declared
   no dependencies at all, so every integration API is now a real `compileOnly` dependency
   (CodeChickenCore, NotEnoughItems, Thaumcraft, TinkersConstruct).
2. `enableGenericInjection = false`: the code is written against raw types (`ModIntegrator`
   collects `Class`/`Integration` through guava `ClassPath`), and injection would change
   signatures for no benefit.
3. Eclipse project files (`.classpath` / `.project`) were dropped; the project is Gradle-only.
4. `mcmod.info` uses the GTNH placeholders (`${modId}` / `${modName}` / `${modVersion}` /
   `${minecraftVersion}`) instead of a hard-coded version, so `modVersion` in `gradle.properties`
   is the only place the version lives (next to `Reference.VERSION_NUMBER`).

No content was removed: Gany's End does not overlap Et Futurum Requiem the way Gany's Surface
does.

## Functional blocks — NPE hardening

A null-safety pass over every block that owns a tile entity, a GUI, or an NBT-bound state. Each
item below is a path that could throw on the server thread (or in the client GUI) and take the
world down:

* **GUI handler** (`CommonProxy`): the block checks its tile entity before `openGui`, but the tile
  can be gone by the time the handler runs (another player breaks the block, a world edit replaces
  it, an old save has the block without its tile). Containers/GUIs dereference the tile in their
  constructor (`ContainerFilteringHopper` calls `tile.isFilter()`, the furnace sends GUI data every
  tick), so the handler now type-checks the tile and returns no GUI instead of constructing one
  around null. FML falls back cleanly on a null container/GUI, so this does not cascade.
* **Filtering hoppers** (`BasicFilteringHopper`): `getComparatorInputOverride` passed the result of
  `Utils.getTileEntity` straight into `Container.calcRedstoneFromInventory`, which NPEs when the
  tile entity is missing. It now returns 0.
* **Filtering hopper tile entity** (`TileEntityFilteringHopper`): `getSideToInsert` indexed
  `ForgeDirection.VALID_DIRECTIONS` with the raw metadata (AIOOBE for metadata above 6, which
  `/setblock` and world edits can write); inventory accessors now bounds-check the slot index
  instead of throwing `AIOOBE` when another mod or a forged slot id asks for slot 99.
* **Advanced filtering hopper** (`TileEntityAdvancedFilteringHopper`): its five filter slots live in
  a separate array, and every accessor computed `filter[slot - 5]` without checking the array
  length. Slot ids past 9 now read as "empty" instead of crashing.
* **Ender furnace** (`TileEntityEnderFurnace`): `smelt()` re-reads the recipe and dereferenced the
  result; a recipe removed at runtime (IMC) would NPE mid-tick. `markDirty()` is called by every
  inventory read, including before the tile entity has a world, and then dereferenced `worldObj`.
* **Infinite water source** (`TileEntityInfiniteWaterSource`): `drain(from, resource, ...)` called
  `resource.isFluidEqual(fluid)` with `fluid == null` after the creative source was emptied with an
  empty container; `canDrain` reported `true` for an empty tank; `readFluidStack` built a
  `FluidStack` around a fluid id that no longer exists in `FluidRegistry` (fluid from a removed
  mod), which then NPE'd in the renderer and in the neighbour-fill loop.
* **Inventory binder / anchored ender chest** (`TileEntityInventoryBinder`): `getDescriptionPacket`
  passed a null profile to `NBTUtil.func_152460_a`, and that packet is built for **every chunk
  sent to a client** — a binder placed by a world edit (no profile) crashed the server during
  chunk load. `getInventoryName` returned null when the bound player is offline (the anchored
  chest GUI then fed null into `fontRenderer.getStringWidth`); it falls back to the block name.
  `updateProfile` dereferenced `MinecraftServer.getServer()`, which is null on a client connected
  to a remote server, while `readFromNBT` runs there too.
* **Block shifter** (`TileEntityBlockShifter`): `TileEntity.createAndLoadEntity` returns null for an
  unregistered tile entity id (block from a removed mod); the old code moved the block first and
  then NPE'd, losing the tile entity data. It now refuses the move. The bound Ender Tag / Endium
  tool read `getIntArray("Position")[0..2]` behind a `hasKey` check only — a hand-edited tag with
  an empty/short array was an AIOOBE; all five call sites use `Utils.getTaggedPosition`.
* **Emulator** (`Emulator`): the `Facing` offset tables are indexed with the block metadata in
  `getIcon`/`colorMultiplier`; out-of-range metadata is clamped.
* **Tooltip / harvest / drop handlers**: the same `Position` array bug (tooltips, bound-tool
  harvest, scythe drop collection), plus `isEndiumTool(null)`.
* **InventoryUtils**: `getSlotsFromSide` could return null (both for a null inventory and for a
  modded `ISidedInventory` that returns null for a face), and all three callers iterate the result;
  `extractFromInventory` / `addStackToInventory` / `inventoryContains` now no-op on a null
  inventory.
* **Misc**: `Utils.getTileEntity` rejects a null world (a client packet can arrive after the world
  is torn down); `EnderFurnaceRecipe` no longer calls `obj.getClass()` on a null ingredient (IMC
  recipes may omit one); `VersionCheckTickHandler` no longer messages a null player at the main
  menu; `EndWorldGenerator` skips endium ore when the endium content is disabled (the block is not
  registered then); the NEI fuel cycling no longer divides by an empty fuel list.

## Verification

| Item | Result |
|---|---|
| `gradlew build` | BUILD SUCCESSFUL — `build/libs/ganysend-1.13.0.jar` (+ `-dev` / `-sources`) |
| `gradlew runServer` (fresh world) | `Done (3.534s)!`, `Forge Mod Loader has successfully loaded 6 mods` (ganysend + NEI + CodeChickenCore on the dev classpath), no mod errors, clean shutdown |
| Functional-block NPE self-test (temporary class, removed before commit) | `runServer` + `-Dganysend.selftest=true`: **62/62 checks passed** — comparator/GUI with the tile entity gone, invalid hopper metadata, slot 99 on both hopper inventories, furnace `markDirty` without a world and `isItemValidForSlot(9, null)`, water source drain on an empty tank and with an unknown fluid id, binder description packet with a null profile, binder placement without a tile, shifter teleport, forged `Position` tags, IMC recipes with null inputs |
| NPE self-test before the `getDescriptionPacket` fix | The binder check failed with the NPE it was written for (this is what found the chunk-load crash); the second run passed 62/62 |
| Client GUI smoke in a real 1.7.10 Forge client (temporary class, removed before commit) | **22/22 checks passed** — basic/advanced filtering hopper, ender furnace and void crate: the server opens the container through the real `onBlockActivated` → `openGui` path (classes and slot counts 42 / 46 / 42 / 101), the client builds the matching `Gui*` via `getClientGuiElement` and keeps it displayed for a frame, and both GUI handlers return null when the tile entity is missing |
| GTNH pack (244 mods) load test | run with the 1.12.0 build: `ganysend@1.12.0` on both sides, all 29 blocks registered, no mod errors; in-pack world creation and `/give` of the mod's items work. 1.13.0 only changes the version constant, nothing else in the jar |
| 1.13.0 acceptance run (`mc1710_accept`, run `ganysend-1.13.0-green`, summary kept) | **15/15 steps green**: launch → Singleplayer → Create New World (cheats on, creative) → in world; the client joins with `ganysend@1.13.0` and `/give Offline ganysend:voidCrate` logs `Given [Void Crate] * 1 to Offline` |

## Notes

* The dev server needs `run/server/eula.txt` (`eula=true`); the run directory is git-ignored.
* `gradlew runServer` starts a vanilla+NEI+CCC dev server, not the full GTNH pack. In-pack
  behaviour (Tinkers, Thaumcraft) is only exercised when those mods are present; their integration
  classes are skipped otherwise.
