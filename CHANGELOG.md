# Changelog

## 1.26.0 for Minecraft 26.1.2

### Added
- The Ashen Altar has its own screen: put in a piece and an offering, check the odds for that piece, then strike the
  hammer. Closing it returns what's inside.
- The altar wears a green cloth with its offerings laid out on it, on the block and in the screen. Hover one in the
  screen for its odds. Offerings added by datapacks join the pile; past 12, a random 12 are shown.
- Botched gear can be set right: one Smith's Stamp in the Assay Anvil replaces a bad mark and a Shoddy grade with sound
  ones, at the same price for wood and netherite. The item tag `hallmarked:sets_right` changes the material.
- JEI has a handbook of every mark, grade, affix, set, unique and Mountebank price, written from the loaded data. Look up
  the uses of the Assay Anvil.

### Fixed
- The altar works while you hold a two-handed weapon (Better Combat).

## 1.25.0 for Minecraft 26.1.2

### Added
- The Ashen Altar takes four offerings instead of only Echo Shards, each with its own odds: 8 Amethyst Shards, 4 Blaze
  Powder, 2 Ghast Tears or 1 Echo Shard. Add, change or remove them with small JSON files in
  `data/<namespace>/offerings/`; see [docs/LOOT_LOOP.md](docs/LOOT_LOOP.md).
- The altar explains itself: its tooltip lists the offerings (hold Shift for how to use it and the odds), JEI has a page
  per offering, and using it the wrong way says what is missing.

### Changed
- Echo Shards have better odds: 65 % for a good result instead of 50 %.
- For packs: `tempering/*.json` weights no longer set the Echo Shard's odds; edit its offering file. The
  `hallmarked:tempering_catalysts` tag is empty now, and items you add to it still work at the `tempering` weights.

## 1.24.4 for Minecraft 26.1.2

### Fixed
- Stats where less is better, such as *-25% Burning Time*, are blue in tooltips instead of red and are listed with the
  other good stats.
- The *Forsaken* quality is dark red instead of black, which was unreadable on a tooltip.

## 1.24.3 for Minecraft 26.1.2

### Fixed
- On-hit effects (*of Embers*, *of Bleeding* and so on) keep rolling for every pellet of a Creative Arsenal shotgun blast, which now lands
  as one hit.

## 1.24.2 for Minecraft 26.1.2

### Changed
- What you hold no longer changes your maximum health, so swapping tools and weapons doesn't play the hurt animation
  any more. Gear you already have changes too.
  - *of Vigor* on tools and weapons gives 0.5 to 1.5 attack damage, and on bows 3 to 8 % projectile damage. On rings and
    amulets it still gives health.
  - *Bloodbound* and *Ash-Strung* cost 2 armor instead of 2 health.
  - A set's bonus health only counts pieces you wear, not its weapon in your hand. Its other bonuses still count both.
  - Vigil of the Frostwarden: the 4 health moved from the 5-piece to the 4-piece bonus, and 2 toughness the other way.

## 1.24.1 for Minecraft 26.1.2

### Changed
- A mob only gets a beam for gear that is certain to drop (picked up, or given a 100% drop chance) and has no downside:
  no bad quality, flaw, curse or other stat loss. Beams on dropped items and the mob titles work as before. The server
  needs this version too, or mobs show no beams.

### Fixed
- The grey line under a unique's or set piece's name shows the base item again ("Iron Sword") instead of repeating the
  name. Pieces that already have the wrong line repair themselves once they are in a player's inventory.

## 1.24.0 for Minecraft 26.1.2

The first Hallmarked release for Minecraft 26.1.2. It has the same features as the 1.21.1 version. Requires NeoForge
26.1.2.130 or newer; Curios 15+ and JEI 29+ are optional.

**Back up your world before upgrading from 1.21.1, and empty your Assay Anvils first: items left inside one are lost.**

### New in this version
- Spears count as weapons and can be graded, marked and inlaid.
- Copper tools and armor are in the Plain material tier, with stone and chainmail.
- The Mountebank's trades are now ordinary villager trade data, so datapacks can change them. See `docs/GAMBLING.md`.

### Fixed
- `/hallmarked tiers export` writes a suggested datapack in the 26.1.2 format.
- `/hallmarked defaults rebuild world` no longer ends in an error on dedicated servers, and it updates the `pack.mcmeta`
  of a defaults pack written on 1.21.1.
- On a dedicated server, one entry a client can't read no longer stops the rest of Hallmarked's data from syncing, and
  an inlay or unique that uses a tag added in the same `/reload` now reaches players without a relog.

### For pack makers
- Vanilla attribute names lost their prefix: `minecraft:generic.attack_damage` is now `minecraft:attack_damage`, and
  `minecraft:player.block_break_speed` is now `minecraft:block_break_speed`. Affixes, cantrips, workmanship stats and
  conversions using the old names are skipped; other entries lose that stat.
- Ingredients are plain strings: `"minecraft:string"` for an item, `"#c:gems/quartz"` for a tag.
- Loot modifiers load on their own; `global_loot_modifiers.json` is no longer used.
- Parcel files only describe contents. `level`, `weight`, `price`, `second_cost`, `max_uses`, `xp`, `currency` and
  `always` are ignored there: set them in the villager trade files.
- Defaults written by `/hallmarked defaults rebuild` on 1.21.1 use the old formats. Run the command again on 26.1.2 and
  redo your edits; your old files are backed up first.
