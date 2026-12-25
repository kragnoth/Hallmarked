# TODO — 26.1.2 branch

The native pass is done (see "Done" below). What's left needs a decision or an in-game check.

## Needs in-game testing

- [ ] Assay Anvil: how the items on it render. (Inventory, pipe insert, comparator, reforge and break: covered by QA.)
      Anvils placed in 1.21.1 worlds lose their contents on upgrade (the storage format changed to the transfer API's).
- [ ] JEI: reforge + inlay pages, Assay Anvil / smithing table shown as crafting stations.
- [ ] Smithing inlays: template/base/addition slots accept the right items, also after `/reload`.
- [ ] Spears are graded as weapons.
- [x] `/hallmarked defaults rebuild world` (and `kubejs`): from the built jar, and the generated `pack.mcmeta` loads.
- [ ] Loot beams and Assay Anvil renderer visuals.
- [ ] Mountebank trades (now data): each level offers its trades; Apprentice always has the Sworn Parcel + an
      Arms/Harness bundle; Novice buys scrap. Watch the log on world load for `villager_trade` / `trade_set` errors.
- [x] QA harness: `./gradlew runQaServer`: 0 bugs for 1.24.0. Set `max-tick-time=-1` in `run-qa/server.properties`, or the
      server watchdog stops it during structure placement.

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
- Mountebank trades are vanilla data: `villager_trade/mountebank/*`, `#hallmarked:mountebank/level_N` tags,
  `trade_set/mountebank/level_N`, with the new `hallmarked:set_parcel` loot function (weighted). The profession
  points at the trade sets; `VillagerTradesMixin` is gone. Parcel JSON now only describes contents (old trade keys
  are ignored with a warning). Documented in `docs/GAMBLING.md`; included in `/hallmarked defaults rebuild`.
- Recipe client sync (`OnDatapackSyncEvent.sendRecipes` + `RecipesReceivedEvent`) reviewed: that is NeoForge's
  intended 26.1 path; kept.
