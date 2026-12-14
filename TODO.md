# TODO — 26.1.2 branch

The native pass is done (see "Done" below). What's left needs a decision or an in-game check.

## Needs a decision

- [ ] **Mountebank trades** — still injected by `mixin/VillagerTradesMixin` (VillagerTradesEvent is gone in 26.1).
      Going fully data-driven (`villager_trade` + `trade_set` JSON per level, profession `tradeSetsByLevel`) is
      possible, but 26.1's trade sets pick trades uniformly and each trade has one fixed price item, so it would lose:
      parcel `weight`, the reserved "always" slot, and per-parcel currency/price ranges living in the parcel JSON.
      Options: keep the mixin (current), or move parcel *offers* to villager_trade data and keep parcel JSON for
      contents only.

## Needs in-game testing

- [ ] Assay Anvil: inventory, hopper/pipe insert (no extract), comparator signal, drops on break, renderer items.
      Anvils placed in 1.21.1 worlds lose their contents on upgrade (the storage format changed to the transfer API's).
- [ ] JEI: reforge + inlay pages, Assay Anvil / smithing table shown as crafting stations.
- [ ] Smithing inlays: template/base/addition slots accept the right items, also after `/reload`.
- [ ] Spears are graded as weapons.
- [ ] `/hallmarked defaults rebuild world` (and `kubejs`): from the built jar, and the generated `pack.mcmeta` loads.
- [ ] Loot beams and Assay Anvil renderer visuals.
- [ ] QA harness: `./gradlew runQaServer` (now compiles; trade tests sample `MountebankTrades.offersFor`).

## Optional

- [ ] Data loaders (`DataStore` + 17 hand-written `parse(JsonObject)` types) → codecs. Only an internal tidy-up;
      skipped because it's a large rewrite with no player-facing gain and would change JSON error tolerance.

## Done (native pass)

- Assay Anvil on the transfer API: `block/AnvilItems` (`ItemStacksResourceHandler`), `ResourceHandlerSlot` in the
  menu, insert-only `DelegatingResourceHandler` as the `Capabilities.Item.BLOCK` capability, comparator via
  `ResourceHandlerUtil`. `LegacyItemHandlerResource` deleted.
- JEI: `IRecipeType`, `addCraftingStation`, `add(Ingredient)`.
- Procs damage through `hurtServer` (Entity.hurt deprecated).
- Coffer uses the NeoForge `IItemStackExtension#canFitInsideContainerItems`.
- Defaults rebuild writes `min_format` / `max_format` from the running game's data pack version.
- Inlay smithing ingredients cached per data reload (`DataStore.generation()`) instead of a registry scan per call.
- `ItemKinds`: 26.1 `#minecraft:spears` count as weapons.
- QA harness ported to 26.1.2.
- No `[removal]` warnings left. Remaining `-Xlint:deprecation` hits are Mojang's internal-API markers with no
  replacement (`Ingredient.items()`, `Enchantment.canEnchant`, `BlockState.rotate`), plus Curios 15's own
  `IItemHandler` API (suppressed in `CuriosCompat`, which needs its slot order).
- Recipe client sync (`OnDatapackSyncEvent.sendRecipes` + `RecipesReceivedEvent`) reviewed: that is NeoForge's
  intended 26.1 path; kept.
