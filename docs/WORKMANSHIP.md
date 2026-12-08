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
Every graded piece rolls its **own base stats**, set once with its grade: a sword's edge (damage) and balance (swing
speed), a pickaxe's bite (mining speed), a bow's draw (projectile damage), armor's plating and temper (armor,
toughness), a shield's boss. Two iron swords are never quite the same.

* Each stat's range is symmetric around the vanilla item: a middling roll is the item as vanilla makes it.
* The **grade** sets the band the rolls land in; **luck** skews where in the band (see below). The tooltip shows the
  average as **Workmanship 1-10**; Shift shows the stat lines, and advanced tooltips (F3+H) each stat's range.
* Workmanship also swings max durability: Workmanship 10 lasts 15 % longer, Workmanship 1 15 % shorter
  (`WorkmanshipDurability`), on top of the grade's own `durability`.
* It is the build, not a mark: visible and active even while a piece is Unappraised, kept through re-marking at the
  Assay Anvil, re-rolled (in the new band) when the Ashen Altar ascends a piece.
* Uniques and set pieces have fixed stats and no workmanship. Gear graded before 1.21 has none.

| Grade | Workmanship band | Typical Workmanship |
|---|---|---|
| Shoddy | 0 - 35 % | 1 - 4 |
| Common | 15 - 70 % | 2 - 7 |
| Journeyman | 30 - 80 % | 4 - 8 |
| Masterwork | 50 - 95 % | 6 - 10 |
| Gearwrought | 70 - 100 % | 7 - 10 |

**Luck skew.** A unit roll *u* becomes `1-(1-u)^k` for positive luck and `u^k` for negative luck, with
`k = 1 + |luck| × WorkmanshipLuck` (0.25). Luck is the same total that tips grade odds: the roller's Luck attribute,
every matching region, the loot table's `loot_odds` entry and the material tier. So an early village chest (luck -2)
leans to the bottom of each band and a deep vault (+1.5) to the top, exactly like AC's per-profile "quality".
Gold's `roll_bonus` and crude gear's `max_roll` apply to workmanship as they do to affixes.

`data/<ns>/workmanship/<id>.json` - the same shape as an affix (sections, min/max modifiers, optional `for`):
```json
{ "name": "hallmarked.work.edge", "for": "weapon",
  "tool": { "modifiers": [ { "name": "work_edge", "attribute": "minecraft:generic.attack_damage",
                             "operation": "multiply_total", "min": -0.08, "max": 0.08 } ] } }
```
Every stat that applies to an item rolls (there is no picking). Items store a 0-1 roll per stat, so editing a range
rebalances existing gear. `"weight": 0` stops a stat rolling on new gear; `"enabled": false` removes it.

| Stat | On | Range |
|---|---|---|
| Edge | weapons | ±8 % attack damage |
| Balance | weapons | ±5 % attack speed |
| Bite | diggers | ±8 % mining speed |
| Draw | bows, crossbows | ±8 % projectile damage |
| Plating | armor | −3 % .. +4 % armor |
| Temper | armor | −0.25 .. +0.5 toughness |
| Boss | shields | −0.25 .. +0.75 armor |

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
