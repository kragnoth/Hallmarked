# TODO — 26.1.2 branch

The 26.1.2 branch is currently a **straight port**: it compiles and builds, but in many places it reproduces 1.21.1
behaviour through shims instead of using 26.1.2's own systems. Before release:

## 1. Fix deprecations (all are `[removal]`, so they will break on a later NeoForge/JEI)

- [ ] **Item transfer API** — replace `ItemStackHandler` / `IItemHandler` / `SlotItemHandler` with the transfer API
      (`ResourceHandler<ItemResource>`, `ItemStacksResourceHandler`, `ResourceHandlerSlot`).
  - `block/AssayAnvilBlockEntity.java` (inventory + insert-only automation view)
  - `menu/AssayAnvilMenu.java` (slots, quick-move)
  - Delete `compat/LegacyItemHandlerResource.java` once the anvil uses the transfer API natively.
- [ ] **JEI** — move off the deprecated `RecipeType` / `RecipeType.create` / `addRecipeCatalyst(ItemStack, …)` /
      `addIngredients(Ingredient)` to the current `IRecipeType` APIs.
  - `compat/jei/HallmarkedJeiPlugin.java`, `InlayCategory.java`, `ReforgeCategory.java`
- [ ] Build with `-Xlint:deprecation` and clear whatever is left.

## 2. Full 26.1.2 functionality pass (not just a port)

- [ ] **Recipes** — recipes are server-only in 26.1; currently synced to the client by hand (`HMRecipeAccess`,
      `OnDatapackSyncEvent` / `RecipesReceivedEvent`). Re-check this against vanilla's recipe-display system and
      decide whether JEI/reforging should use it instead.
- [ ] **Smithing / inlays** — `InlayRecipe` builds its template/base/addition ingredients dynamically from the item
      registry to satisfy `RecipePropertySet`. Review for correctness and performance with large modpacks.
- [ ] **Equipment detection** — `compat/ItemKinds` detects tools/armour/tiers from data components. Verify against
      modded gear (Curios items, Create/TFMG tools, armour without `Equippable`) and tune.
- [ ] **Villager trades** — `mixin/VillagerTradesMixin` injects Mountebank trades because `VillagerTradesEvent` was
      removed. Replace with data-driven trades (`TradeSet` / `VillagerTrade` JSON) and drop the mixin if possible.
- [ ] **Loot beams / rendering** — `LootBeams` (`SubmitCustomGeometryEvent`, `BeaconRenderer.submitBeaconBeam`) and
      `AssayAnvilRenderer` (render states) were ported mechanically; check visuals in game.
- [ ] **Data loaders** — `DataStore`, `Qualities`, `TitleWords` use `SimpleJsonResourceReloadListener<JsonElement>`;
      move them to real codecs where the JSON shape allows.
- [ ] **Defaults rebuild command** (`HallmarkedCommands`) — `IModFile.findResource` is gone; now reads
      `data/hallmarked` from the mod's content roots. Test in dev and from the built jar.
- [ ] **Pack format** — the rebuild command writes `pack_format: 48` (1.21.1); update it for 26.1.2.
- [ ] **QA harness** (`src/qa`) — not ported yet (~40 errors); not compiled by `./gradlew build`.
- [ ] Full in-game test: grading on loot/craft/pickup, reforging, inlays, sets, procs/bleeding, coffer, JEI pages.

See `docs/PORT_26.1.2.md` for what the port changed.
