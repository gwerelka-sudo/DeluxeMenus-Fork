# ItemCheck

A standalone external PlaceholderAPI expansion. Checks the item in the
player's main hand and returns `yes` or `no`.

## Placeholders

- `%itemcheck_can_enchant:mending%` checks whether Mending can be applied to the held item.
- `%itemcheck_can_enchant:sharpness%` and `%itemcheck_can_enchant:minecraft:unbreaking%` work with other registered enchantments too.
- `%itemcheck_enchantments:sharpness=3%` checks for exactly Sharpness III.
- `%itemcheck_enchantments:unbreaking=3+%` checks for Unbreaking III or higher.
- `%itemcheck_enchantments:unbreaking=3-5%` checks for Unbreaking III through V, inclusive.
- `%itemcheck_enchantments:minecraft:unbreaking=3%` checks a namespaced enchantment.
- `%itemcheck_itemname_contains_sword%` matches item IDs such as `diamond_sword`.
- `%itemcheck_itemname_contains_pickaxe%` matches pickaxes.
- `%itemcheck_itemname_contains_sword,axe,stone%` matches IDs containing any of these strings. Spaces around commas are ignored.

The item-name check uses the Minecraft material ID, not the display name.
`can_enchant` checks item applicability using Paper's `canEnchantItem` API. It does not check conflicts with existing enchantments or whether the item already has the enchantment.
Enchanted books are checked for stored enchantments too. Empty hands,
unknown enchantments and invalid levels return `no`. Asynchronous requests use
a snapshot refreshed every five ticks.

## Install

Place `ItemCheck-1.3.0.jar` in `plugins/PlaceholderAPI/expansions/` and run
`/papi reload`. Test with `/papi parse me %itemcheck_itemname_contains_sword%`.

## Build

From the repository root, run `gradlew.bat -p itemcheck-expansion jar`.
The jar is written to `itemcheck-expansion/build/libs/`.
