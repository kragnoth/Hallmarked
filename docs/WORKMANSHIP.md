# Workmanship & Charms

Hallmarked's take on Asheron's Call's treasure system (Turbine, *Treasure in Asheron's Call*, 2004): every found
item is **mutated** - its own stats roll somewhere between a minimum and a maximum - and better treasure can carry
**cantrips**. The pieces line up like this:

| Asheron's Call | Hallmarked |
|---|---|
| Treasure profile per creature / chest | the loot table and the roll source (`loot`, `mob`, `crafted`, custom) |
| Wealth rating (target level band) | grade odds per source, **loot odds** per table, **regions** (see [LOOT_LOOP.md](LOOT_LOOP.md)) |
| Selection by wealth | material **item tiers** (crude gear capped), loot-table contents |
| Quality (rolls lean to the top of the band) | **luck**: the Luck attribute + region + table odds + material tier |
| Mutation: damage, variance, armor level... | **workmanship** (this page) and **affixes** ([GRADES.md](GRADES.md)) |
| Workmanship 1-10 shown on the item | **Workmanship N/10** in the tooltip |
| Item spells | real enchantments the loot table gives, inlays |
| Minor / major cantrips | **lesser / greater charms** (this page) |

## Workmanship
Every graded piece rolls its **own base stats**, set once with its grade. Weapons and armor roll the base numbers
themselves: the item's default modifiers (vanilla's `base_attack_damage`, `base_attack_speed`, `armor.*`, or a modded
item's own) are scaled by the roll, added as a signed modifier (`hallmarked:work/<attribute>/<n>`). Hallmarked turns on NeoForge's merged
attribute tooltips, so the item shows one gold line with the final value (e.g. 7.2 Attack Damage, every modifier folded
in) and Shift lists the original base and each modifier - an iron
sword totals 4.8 to 7.8, a modded 20-damage greatsword 16 to 26 - and Sharpness, affixes, qualities, inlays and charms all stack
on top of it. Bows, diggers and shields, which have no base modifier for these stats, get an added modifier instead.

* The base is rescaled at runtime (NeoForge's item-attribute event), not written into the stack, so a netherite upgrade
  re-bases on the new item and editing a range in data rebalances gear players already have.
* The **grade** sets the band the rolls land in; **luck** skews where in the band (see below). The tooltip shows the
  average as **Workmanship 1-10**; Shift shows each stat (*Edge: +18% base Attack Damage*), advanced tooltips (F3+H)
  its range.
* A stat that only rescales a base the item doesn't have isn't rolled (no Temper on iron armor: no toughness).
* Workmanship also swings max durability: Workmanship 10 lasts 15 % longer, Workmanship 1 15 % shorter
  (`WorkmanshipDurability`), on top of the grade's own `durability`.
* It is the build, not a mark: visible and active even while a piece is Unappraised, kept through re-marking at the
  Assay Anvil, re-rolled (in the new band) when the Ashen Altar ascends a piece.
* Uniques and set pieces have fixed stats and no workmanship. Gear graded before 1.21 has none.

| Grade | Workmanship band | Typical Workmanship | Iron sword damage (vanilla 6) |
|---|---|---|---|
| Shoddy | 0 - 35 % | 1 - 4 | 4.8 - 5.9 |
| Common | 15 - 70 % | 2 - 7 | 5.3 - 6.9 |
| Journeyman | 30 - 80 % | 4 - 8 | 5.7 - 7.2 |
| Masterwork | 50 - 95 % | 6 - 10 | 6.3 - 7.7 |
| Gearwrought | 70 - 100 % | 7 - 10 | 6.9 - 7.8 |

So a fine iron sword can out-hit a poor diamond one (5.6 - 9.1), as in Asheron's Call.

**Luck skew.** A unit roll *u* becomes `1-(1-u)^k` for positive luck and `u^k` for negative luck, with
`k = 1 + |luck| × WorkmanshipLuck` (0.25). Luck is the same total that tips grade odds: the roller's Luck attribute,
every matching region, the loot table's `loot_odds` entry and the material tier. Gold's `roll_bonus` and crude gear's
`max_roll` apply to workmanship as they do to affixes.

**Workmanship in the loot loop** (AC: workmanship decided salvage yield and tinkering odds):
* **Salvage:** Smith's Scrap from a grindstone gets Workmanship 1-3 -1 (at least 1), 4-6 +0, 7-9 +1, 10 +2
  (`WorkmanshipSalvage`).
* **Ashen Altar:** the good outcomes' weights (Ascend, Forbidden) × `1 + (Workmanship - 5.5) × 0.08`, the flaw's ×
  `1 - ...` (`WorkmanshipTempering`). With the default outcomes: Workmanship 1 = 35 % good / 44 % marred,
  5 = 48 % / 32 %, 10 = 63 % / 18 %. Fine work is the piece worth gambling.
* Inlays are unchanged: known, fixed stats, no failure.

`data/<ns>/workmanship/<id>.json` - sections like an affix; `"operation": "base"` rescales the item's own modifier
(factor > 0, applied to the attribute total from the item, i.e. including the attribute's default value):
```json
{ "name": "hallmarked.work.edge", "for": "weapon",
  "tool": { "modifiers": [ { "name": "edge", "attribute": "minecraft:generic.attack_damage",
                             "operation": "base", "min": 0.8, "max": 1.3 } ] } }
```
Other operations (`addition`, `multiply_base`, `multiply_total`) add a modifier as affixes do. Every stat that applies
rolls (there is no picking). Items store a 0-1 roll per stat. `"weight": 0` stops a stat rolling on new gear;
`"enabled": false` removes it.

| Stat | On | Roll |
|---|---|---|
| Edge | weapons | base attack damage ×0.8 .. ×1.3 |
| Balance | weapons | base attack speed ×0.9 .. ×1.12 |
| Bite | diggers | −15 % .. +20 % mining speed |
| Draw | bows, crossbows | −12 % .. +18 % projectile damage |
| Plating | armor | base armor ×0.8 .. ×1.25 |
| Temper | armor with toughness | base toughness ×0.75 .. ×1.35 |
| Boss | shields | −0.5 .. +1.5 armor |

Grade keys: `"workmanship": { "min": 0.5, "max": 0.95 }` (defaults 0.2 - 0.8).

## Charms
AC's minor and major cantrips. A **lesser charm** adds +1, a **greater charm** +2, virtual levels of an enchantment
that suits the piece - added to whatever it really has, never written to it (the same mechanism as inlays), so they
survive grindstones and show as *Lesser Charm: Unbreaking +1*. Charms are dormant and hidden while Unappraised.

| Grade | Charm slots | Lesser | Greater |
|---|---|---|---|
| Common, Shoddy | - | - | - |
| Journeyman | 1 | 8 % | - |
| Masterwork | 1 | 30 % | 5 % |
| Gearwrought | 2 | 50 % | 20 % |

Per slot the greater chance is checked first, then the lesser. A charm only rolls if its enchantment can go on the item
(`Enchantment#canEnchant`), isn't already on it and doesn't clash with anything on it (Sharpness vs Smite).

`data/<ns>/charms/<id>.json`:
```json
{ "name": "hallmarked.charm.looting", "enchantment": "minecraft:looting", "weight": 2, "for": "weapon",
  "lesser": 1, "greater": 2 }
```
Grade keys: `"charms": { "lesser": 0.3, "greater": 0.05, "max": 1 }`. 24 vanilla charms ship (Unbreaking, Efficiency,
Fortune, Sharpness, Smite, Bane, Sweeping Edge, Knockback, Looting, Fire Aspect, Power, Punch, Quick Charge, Piercing,
the four Protections, Feather Falling, Respiration, Depth Strider, Thorns, Swift Sneak, Soul Speed). Modded
enchantments work the same way; add `"requires_mods"` so the file only loads with its mod.

## Config (`hallmarked-common.toml`, `[Grading]`)
| Key | Default | Meaning |
|---|---|---|
| `Workmanship` | true | roll workmanship on newly graded gear |
| `WorkmanshipLuck` | 0.25 | how hard luck skews workmanship rolls |
| `WorkmanshipDurability` | 0.15 | max-durability swing at Workmanship 1 / 10 |
| `Charms` | true | roll charms on newly graded gear |
| `WorkmanshipSalvage` | true | workmanship changes Smith's Scrap from salvage |
| `WorkmanshipTempering` | 0.08 | how much workmanship tips the Ashen Altar |

## Workmanship words (1.23)

The tooltip shows a word with the number: 1 Botched, 2 Crude, 3 Rough, 4 Serviceable, 5 Sound, 6 Well-made, 7 Fine,
8 Flawless, 9 Incomparable, 10 Priceless. The ends of the scale (1-2, 7-10) also go into the item's name:
"Flawless Teak Bow", "Crude Hammered Iron Sword". Titled items carry it on the base line under the title.

## Cantrips (1.23)

Wielder buffs on better grades, in four tiers: Minor, Major, Epic, Legendary. A cantrip works while its piece is used where
it belongs (weapon/tool in the main hand, bow in either hand, shield in the off hand, armor in its slot, baubles in a Curios
slot), and only the strongest cantrip of each group counts across all your gear (two Major Vitality = one Major Vitality).
Applied as a player modifier `hallmarked:cantrip/<group>`.

Data `data/<ns>/cantrips/<id>.json`:

```json
{ "name": "hallmarked.cantrip.vitality", "group": "max_health", "attribute": "minecraft:generic.max_health",
  "operation": "addition", "values": [1, 2, 3, 5], "on": ["armor", "shield", "bauble"], "weight": 10,
  "for": "weapon", "requires_mods": ["some_mod"] }
```

`values` = Minor, Major, Epic, Legendary. `for` (optional) narrows tools: weapon / digger. Chances per grade:

```json
"cantrips": { "slots": 2, "minor": 0.40, "major": 0.30, "epic": 0.12, "legendary": 0.04,
              "min_luck": { "epic": 1.0, "legendary": 1.5 } }
```

Each slot checks Legendary, Epic, Major, Minor in turn; a tier whose `min_luck` is above the roll's luck is skipped, so
Epic and Legendary come from lucky tables (hoards, vaults) only. Defaults: Journeyman 1 slot Minor 12%; Masterwork 1 slot
Minor 35% / Major 12%; Gearwrought 2 slots as above. Config `Cantrips`.

## Materials (1.23)

Cosmetic: a word in the name, no stats. "Teak Bow", "Wrought Iron Sword", "Drowned Diamond Chestplate".

```json
{ "name": "hallmarked.material.teak", "items": ["minecraft:bow", "#c:tools/bow"], "tool_tiers": ["iron"],
  "armor_materials": ["minecraft:iron"], "categories": ["shield"],
  "tables": ["minecraft:chests/shipwreck_*"], "dimensions": ["minecraft:the_nether"],
  "priority": 10, "chance": 0.7, "weight": 10 }
```

Base filters (`items`, `tool_tiers`, `armor_materials`, `categories`) work like item tiers; none = any equipment. Place
filters (`tables`, trailing `*` = prefix; `dimensions`) must all hold. Highest `priority` first: that group wins with its
`chance` (the highest in the group), else the next priority is tried. Hallmarked's own: families at 0 (Teak/Yew/Ash bows,
Wrought/Hammered iron, Boiled leather, Rose gold, Brilliant diamond, Ancient netherite ...), provenance at 10 (Drowned
shipwrecks, Ashen Nether, Pale End, Barrow ancient cities / trial chambers). Re-rolls keep the material. Config `Materials`.
