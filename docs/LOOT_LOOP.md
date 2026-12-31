# The Loot Loop: salvage, appraisal, uniques, tempering, regions

## Salvage → Smith's Scrap
Put a single piece of equipment in a **grindstone**:
1. **It has regular inlays:** they're scraped off and enchantments are left alone.
2. **It has enchantments:** vanilla disenchants as usual.
3. **Otherwise:** it's salvaged into **Smith's Scrap**. The amount comes from the grade's `salvage` field: Shoddy 1,
   Common 1, Journeyman 2, Masterwork 4, Gearwrought 8, Unique 6.

Uses for scrap:
* 4 scrap make 1 Smith's Stamp (2×2 recipe).
* 2 scrap re-mark any equipment at the Assay Anvil (`recipe/reforge/scrap.json`).

## Setting botched gear right
1 **Smith's Stamp** in the Assay Anvil fixes a piece with a bad mark (Forsaken, Rusted, Broken...) or a Shoddy grade, both at
once if need be. The new mark is never a bad one, and the new grade is Common or better at crafting odds. It costs the same
for wood and netherite. The tooltip of such a piece says so. See [INTEGRATION.md](INTEGRATION.md).

## Appraisal
Found gear (from loot or mobs, not crafted) of a grade with `"appraise": true` (Masterwork, Gearwrought, Unique)
arrives **Unappraised**:
* Its name is "Unappraised Iron Sword" in the grade colour, and its affixes are **hidden and inactive**.
* The loot beam still shows, so you know it's worth carrying home.
* Put it in an **Assay Anvil** and strike the hammer. Appraisal is free and needs no material.
* On appraisal the affixes wake up, the real name or title appears, and the grade's fanfare plays.

## Uniques (`data/<ns>/uniques/*.json`)
Hand-written named items with fixed stats, optional virtual enchantments and a lore line. Found gear whose base item
matches has a chance, per roll source, to become the unique instead of rolling a grade. Uniques use the **Unique**
grade (light purple, `weights` all 0 so it never rolls normally). They arrive Unappraised, get a beam and a champion
title, are announced server-wide, and have 1 inlay slot.

| Unique | Base | Highlights |
|---|---|---|
| The Lamplighter's Hook | iron sword | +12 % damage, +0.75 reach, +1 Looting |
| Bellringer's Maul | iron axe | +18 % damage, +1 knockback, −8 % speed |
| Widow's Toll | crossbow | +18 % projectile damage, +0.5 luck, +1 Quick Charge |
| The Gearwright's Apron | leather chestplate | +3 armor, +1 toughness, +4 health, +2 Unbreaking |
| Coalwalkers | iron boots | −50 % burning, +3 safe fall, +5 % speed |
| The Quiet Charm | emerald amulet | +1 luck, +3 % damage resistance |

The default chances are 1 % from loot and 0.2 % from mobs (the Quiet Charm is 2 % from loot).
`/hallmarked unique set <id>` makes the held item a unique.

```json
{ "name": "hallmarked.unique.lamplighters_hook", "lore": "hallmarked.unique.lamplighters_hook.lore",
  "items": "minecraft:iron_sword", "chance": { "loot": 0.01, "mob": 0.002 },
  "tool": { "modifiers": [ { "name": "lamplighter_damage", "attribute": "minecraft:attack_damage",
                             "operation": "multiply_total", "value": 0.12 } ] },
  "enchantments": { "minecraft:looting": 1 } }
```

## Tempering at the Ashen Altar
* **Recipe:** candles, crying obsidian and polished blackstone.
* **Use:** open the altar, put in a graded, appraised, non-unique piece and an **offering**, and strike the hammer. The
  screen shows the odds for that piece, workmanship included, before you commit. Closing it returns what's inside.
  The items lying on the cloth, on the block and in its screen, are the loaded offerings; hover one for its odds.
  They move closer together as packs add more and pile up from the eighth; past 12, a random 12 are shown.
* The altar's tooltip (hold Shift) and its JEI page show the table below.

| Offering | Ascend | Forbidden | Marred | Silent |
|---|---|---|---|---|
| 8 Amethyst Shards | 10 % | 5 % | 15 % | 70 % |
| 4 Blaze Powder | 20 % | 15 % | 45 % | 20 % |
| 2 Ghast Tears | 15 % | 40 % | 30 % | 15 % |
| 1 Echo Shard | 40 % | 25 % | 20 % | 15 % |

Those are the odds for a piece of middling workmanship; finer work does better (see [WORKMANSHIP.md](WORKMANSHIP.md)).

| Outcome | Effect |
|---|---|
| Ascend | Goes up one grade and re-rolls its affixes. At the top grade, you get Forbidden instead. |
| Forbidden | Gains a **forbidden affix** beyond the normal limits: strong, with a cost. |
| Marred | Gains a flaw. |
| Silent | Nothing changes. |

Every outcome leaves the piece **Tempered**, which means:
* it can't be tempered again;
* it can't be re-marked at the Assay Anvil;
* it can't take inlays, including a Seal.

### Changing the offerings (`data/<ns>/offerings/*.json`)
One file per offering, in a datapack or KubeJS `data` folder. `/reload` applies it.

```json
{ "item": "minecraft:echo_shard", "count": 1,
  "odds": { "ascend": 40, "forbidden": 25, "flaw": 20, "nothing": 15 } }
```
* `item`: an item id, or a tag such as `"#c:gems/diamond"`. `count`: how many one try costs (1-64, default 1).
* `odds`: relative weights, so they don't have to add up to 100. An effect you leave out can't happen. Leave out `odds`
  entirely to use the weights in `data/<ns>/tempering/*.json`.
* **Change a built-in one:** put your version at `data/hallmarked/offerings/echo_shard.json` (or `amethyst_shard`,
  `blaze_powder`, `ghast_tear`). **Remove one:** same path, `{ "enabled": false }`.
* `"requires_mods": ["modid"]` skips the file unless those mods are installed; use it for another mod's items.
* Items in the `hallmarked:tempering_catalysts` tag (empty by default) also work, one at a time, at the
  `tempering/*.json` weights.

Forbidden affixes are affixes with `"type": "forbidden"` and never roll normally: Bloodbound, Hollow-Eyed, Soulworn,
Ash-Strung, Unquiet and Grave-Touched.

## Regional quality (`data/<ns>/regions/*.json`)
Where loot and mob rolls happen changes their odds. Every matching region applies: luck adds together, and grade
multipliers multiply.

| Region | Condition | Effect |
|---|---|---|
| Nether | dimension the_nether | +1 luck |
| The End | dimension the_end | +2 luck |
| Deep | overworld, y ≤ 0 | +0.5 luck |
| Frontier | overworld, ≥ 3000 blocks from spawn | +0.75 luck |
| Far frontier | overworld, ≥ 10000 blocks from spawn | +0.75 luck, Gearwrought ×1.5 |

Conditions are `dimension`, `min_distance`/`max_distance` (horizontal blocks from world spawn), `min_y`/`max_y` and
`sources`. `sources` defaults to loot and mob, so crafting somewhere special doesn't help.

## Material tiers and per-table odds
Two server-side data types shape how good a drop can be.

**Item tiers** (`data/<ns>/item_tiers/*.json`) cap crude bases, Diablo item-level style.

| Tier | Default items | Highest grade | Affix rolls up to | Blocked qualities |
|---|---|---|---|---|
| Crude | wooden tools, leather armor | Journeyman | 0.4 | Ascended, Divine, Mythic, Legendary |
| Plain | stone and copper tools, copper and chainmail armor | Journeyman | 0.6 | Ascended, Divine |
| Golden | gold tools and armor | no cap, +1 luck | rolls 20 % closer to best | none |
| (none) | iron, diamond, netherite, anything unlisted | no cap | no cap | none |

Gold takes a mark best, as it takes enchantments best: its grade rolls get +1 luck and every affix roll moves 20 % of the
way toward its maximum (`luck` and `roll_bonus`), traded against gold's poor durability. Any tier can use those two keys,
and `max_grade` is optional.

A roll above the cap becomes the tier's `overflow_grade` (Common by default), so better materials always roll better.
Items match by `items` (ids or `#tags`; `#hallmarked:tier/crude` and `#hallmarked:tier/plain` start empty for modded
gear), then by vanilla tool tier (`tool_tiers`) or armor material id (`armor_materials`).

```json
{ "items": ["#hallmarked:tier/crude"], "tool_tiers": ["wood"], "armor_materials": ["minecraft:leather"],
  "max_grade": "hallmarked.grade.journeyman", "max_roll": 0.4, "overflow_grade": "hallmarked.grade.common",
  "blocked_qualities": ["hallmarked.quality.ascended"] }
```

**Loot odds** (`data/<ns>/loot_odds/*.json`) adjust luck per loot table, and can lift tier caps.

| Entry | Tables | Luck | Cap shift |
|---|---|---|---|
| early | village chests, spawn bonus chest, igloo, shipwreck supply, small underwater ruin, ruined portal | -2 | 0 |
| late | ancient city (and ice box), end city treasure, bastion treasure, woodland mansion, ominous trial vaults | +1 | +1 |

`cap_shift` raises every tier's cap by that many grades and removes its roll cap: a wooden sword in an ancient city
can be Masterwork, because there's probably a reason it's there. A trailing `*` in a table id matches by prefix.

```json
{ "tables": ["minecraft:chests/village/*"], "luck": -2.0, "cap_shift": 0 }
```

Resulting loot odds (Luck 0, no region):

| Chest | Gear | Shoddy | Common | Journeyman | Masterwork | Gearwrought |
|---|---|---|---|---|---|---|
| village | crude / plain | 10 % | 57 % | 33 % | 0 | 0 |
| village | gold | 8 % | 41 % | 35 % | 15 % | 1.9 % |
| village | iron and up | 10 % | 47 % | 33 % | 10 % | 0.4 % |
| other | crude / plain | 6 % | 58 % | 36 % | 0 | 0 |
| other | gold | 5 % | 32 % | 37 % | 22 % | 3.9 % |
| other | iron and up | 6 % | 36 % | 36 % | 19 % | 3 % |
| ancient city | crude / plain | 5 % | 36 % | 37 % | 22 % | 0 |
| ancient city | gold | 3 % | 29 % | 38 % | 25 % | 4.6 % |
| ancient city | iron and up | 5 % | 32 % | 37 % | 22 % | 4 % |

Caps apply to loot, mob gear and crafted gear alike. They don't apply to uniques, to forced grades in the test commands
(`grade=...`), or to the Ashen Altar: tempering is how a crude piece is pushed past what its material allows.
`/hallmarked odds [source] [luck] [table]` shows the capped odds for the held item, and `/hallmarked tiers export` lists
modded gear with no tier and writes a suggested datapack for it (see [TESTING.md](TESTING.md)).

