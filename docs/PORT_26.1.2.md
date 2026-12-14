# Port to Minecraft 26.1.2 (branch `26.1.2`)

From the 1.21.1 version (`main`, mod 1.23.5). Not compiled or tested in game yet. Same behaviour and data; what had to
change for 26.1.2 / NeoForge 26.1.2.130:

**Build:** Java 25, Gradle 9.2.1, ModDevGradle 2.0.150, no Parchment (26.1 is unobfuscated), Curios 15.0.0+26.1.2,
JEI 29.54.0.123 (both still optional).

**Equipment detection** (`compat/ItemKinds`): TieredItem, Tiers, ArmorItem and Equipable no longer exist; items are
data components. Tools / weapons come from the vanilla tool tags or the tool / weapon components; the old vanilla tier
names (`wood` ... `netherite`) from the item's repair tag matching a vanilla ToolMaterial; armor from the equippable
component (head / chest / legs / feet with an armor attribute), its material id from the equipment asset id
(`minecraft:iron`, same ids as the old armor materials). Existing tier / material JSON keeps working.
`/hallmarked tiers` describes modded materials from the item's components (durability, enchantability, armor).

**Recipes:** recipes are server-only in 26.1, so the reforge material recipes are sent to clients
(`OnDatapackSyncEvent`) and kept in `recipe/HMRecipeAccess` for the anvil screen and JEI. Recipe classes use the new
Recipe API (record RecipeSerializer, placement info, book category). The inlay smithing recipe builds its template /
base / addition ingredients from the inlay data (26.1 smithing slots only accept items some smithing recipe lists);
the inlay data loads before recipes for that. GradedIngredient uses the new custom-ingredient API (display stacks
keep the grade / quality stamp).

**Data:** ingredients are strings now (`"minecraft:string"`, `"#c:tools/bow"`) in recipes, inlays and uniques
(converted); Hallmarked parses inlay / unique ingredients with registry-aware ops so tags work. Item definition files
added under `assets/hallmarked/items/`. Reload listeners are registered with ids (AddServerReloadListenersEvent).

**Mountebank trades:** 26.1 removed VillagerTradesEvent (vanilla trades are data now). The straight port used a
Villager mixin; the native pass replaced it with villager_trade / trade_set data (below).

**Client:** Assay Anvil renderer and screen on the 26.1 render / GUI pipeline; loot beams drawn from
SubmitCustomGeometryEvent (no frustum culling there, the beam range still limits them); name tags via
RenderNameTagEvent.CanRender.

**Blocks / items:** registered with NeoForge's `registerBlock` / `registerItem` (26.1 needs the registry id inside the
properties); block-entity contents drop from `preRemoveSideEffects`; NBT through ValueInput / ValueOutput.

**Not ported yet:** the QA harness (`src/qa`, `qaServer` run): its villager-trade checks used the removed trade table
and several test helpers changed API. `./gradlew build` doesn't compile it.

## Native pass (after the straight port)

- Assay Anvil inventory moved to the transfer API (`block/AnvilItems`); the legacy-handler adapter is gone.
  Anvil contents from 1.21.1 worlds are not migrated (new storage format).
- JEI moved to `IRecipeType` / crafting stations; procs use `hurtServer`; the defaults-rebuild `pack.mcmeta` uses
  `min_format`/`max_format` from the running game.
- Inlay smithing ingredients are cached per data reload; spears count as weapons.
- Mountebank trades moved to vanilla villager_trade / trade_set data with a `hallmarked:set_parcel` loot function;
  the trade mixin is gone and parcel JSON only describes contents (see `docs/GAMBLING.md`).
- QA harness ported. See `TODO.md` for the in-game checks.
