# DeluxeMenus+

[English documentation](README-EN.md) В· [Р”РѕРєСѓРјРµРЅС‚Р°С†РёСЏ РЅР° СЂСѓСЃСЃРєРѕРј](README-RU.md)

A local fork of DeluxeMenus. This page covers the additions and fixes in
DeluxeMenus+.

## First startup

A fresh installation creates and registers five example menus in
`plugins/DeluxeMenus/gui_menus/`.

| Menu | Open command |
| --- | --- |
| Basics | `/basicsmenu` |
| Advanced | `/advancedmenu` |
| Requirements | `/requirementsmenu` |
| Actions | `/actionsmenu` |
| DeluxeMenus+ showcase | `/deluxeplusdemo` |

The tutorial menus may require `deluxemenus.admin`. The showcase includes
opening animations, loops, item frames, components, particles and inventory
options. Existing configurations are left unchanged on upgrade. To add the
showcase manually, copy `deluxeplus_showcase.yml` from `examples/` into
`gui_menus/` and register its file under `gui_menus` in `config.yml`.

## Color aliases

The plugin creates `colors.yml` next to `config.yml`. Each entry maps a color
code or MiniMessage fragment to an alias.

```yaml
colors:
  '&c': '[r]'
  '<#55aaff>': '[MyColor]'
  '<font:minecraft:default>': '[font]'
  '<#ff00ff><bold>': '[pinkbold]'
  '<gradient:#ff0000:#0000ff>': '[gr]'
```

Use `[MyColor]Hello` or `<MyColor>Hello` in text. Aliases are expanded once.
Run `/dm reload` after editing the file.

## MiniMessage

`menu_title`, `display_name`, and `lore` support MiniMessage tags, including
gradients, fonts, and decorations. Legacy color codes still work.

```yaml
menu_title: '<gradient:#55aaff:#55ffaa>Shop</gradient>'
items:
  example:
    material: DIAMOND
    slot: 13
    display_name: '[pinkbold]Diamond</bold></#ff00ff> Plain'
    lore:
      - '[font]Custom font</font> Default font'
```

## Item components

The `components` section passes values to Paper's item component parser.
Use component names supported by your Minecraft version. The `minecraft:`
prefix is optional.

```yaml
material: ELYTRA
slot: 13
components:
  glider: []
  custom_model_data:
    floats: [123.0]
    flags: [true]
    strings: ['example']
    colors: [16711935]
  enchantment_glint_override: true
  custom_data: '{example:1}'
```

Values can be YAML objects or SNBT strings. Use `'!component_name': []` to
remove a component. Invalid values are skipped with a warning in the console.
Available components and their formats depend on the Paper and Minecraft versions.

## Menu animations

```yaml
animation:
  enabled: true
  ticks: 3
  tick-sound: 'minecraft:block.glass.place'
  end-sound: 'minecraft:ui.button.click'
items:
  scan:
    material: BLACK_STAINED_GLASS_PANE
    slots: [0, 9, 18]
    tick: 1
    stay_while_animation: true
    stay_end_animation: false
  result:
    material: RED_TERRACOTTA
    slot: 9
```

- `ticks` sets the interval between frames in server ticks, with a minimum of 1.
- `tick` sets the item's frame number. Items without it appear when the animation ends.
- Item-level `tick` and `ticks` accept a number, a comma-separated string, or
  a YAML list. Ranges are inclusive. For example, `ticks: '5-9,4,3'` shows the
  item on frames 3 through 9. Use `stay_while_animation: false` for it to
  disappear between nonconsecutive frames.
- `stay_while_animation` keeps the item visible until the animation ends.
- `stay_end_animation` keeps the item visible after the animation.
- `tick-sound` and `end-sound` play on frame appearance and completion. Use an
  empty string to disable either sound.

A temporary item can share a slot with a final item. The final item is restored
when the animation ends. The older `animation: true` and `animation_ticks`
format remains supported.

See `examples/animated_shop.yml`, `examples/animated_pulse.yml`,
`examples/animated_scanner.yml`, and `examples/animation_example.yml`.

## Creator

`/dm creator chest 4` opens a four-row chest editor. Other GUI types include
`hopper`, `dispenser`, `dropper`, `barrel`, and `shulker_box`.
The permission is `deluxemenus.creator`, granted to operators by default.

Place items in the GUI and close it. Click `[COPY]` in chat to copy the
`items:` block. Items are returned to the player, with any overflow dropped
nearby. The `item_data` field stores the item in Base64, including its name,
enchantments, and components.

Creator messages use the English `DeluxeMenus+ В»` prefix. Tab completion
suggests GUI types and chest row counts.

## Any click

`any_click_commands` runs before the click-specific handler. Its optional
`any_click_requirement` uses the usual requirements format. A failed requirement
skips the any-click commands and runs its deny commands, while the specific
click can still proceed. Include `any_click_commands` to load the requirements.

```yaml
any_click_commands:
  - '[message] &aClicked!'
any_click_requirement:
  requirements:
    permission:
      type: has permission
      permission: menu.use
      deny_commands:
        - '[message] &cNo permission!'
left_click_commands:
  - '[message] &eLeft click'
```

## Drop clicks

Use `drop_click_commands` for Q and `control_drop_click_commands` for Ctrl+Q.
Each has its own optional requirements section. The corresponding commands field
must be present for its requirements to load. Set these keys on a menu item.

```yaml
drop_click_commands:
  - '[message] &aQ pressed'
drop_click_requirement:
  requirements:
    permission:
      type: has permission
      permission: menu.drop
      deny_commands:
        - '[message] &cNo permission!'
control_drop_click_commands:
  - '[message] &aCtrl+Q pressed'
control_drop_click_requirement:
  requirements:
    permission:
      type: has permission
      permission: menu.control_drop
      deny_commands:
        - '[message] &cNo permission!'
```

Generic `click_commands` takes priority over click-specific handlers.

## ItemCheck expansion

The standalone PlaceholderAPI expansion in `itemcheck-expansion/` checks the
player's main-hand item. Build it with `gradlew.bat -p itemcheck-expansion jar`,
place the JAR in `plugins/PlaceholderAPI/expansions/`, and register it with
`/papi register ItemCheck-1.3.0.jar`.

```text
%itemcheck_can_enchant:mending%
%itemcheck_enchantments:unbreaking=3+%
%itemcheck_enchantments:unbreaking=3-5%
%itemcheck_itemname_contains_sword,axe,stone%
```

All return `yes` or `no`. `can_enchant` checks applicability for any registered
enchantment and does not check conflicts with existing enchantments. The
`contains` list matches any substring of the material ID.

## Display and item actions

These actions can be used in click commands and other action lists.

```yaml
click_commands:
  - '[title] <gold>Welcome, %player_name%!</gold> 4'
  - '[subtitle] &aYour item has been updated 4'
  - '[actionbar] <gradient:#ff0000:#0000ff>Ready!</gradient> 3'
  - '[enchant] minecraft:sharpness 10'
  - '[component] minecraft:enchantment_glint_override true'
  - '[component] !minecraft:glider'
```

Titles, subtitles and action bars support placeholders, legacy color codes and
MiniMessage. The optional final number is the duration in seconds. Titles and
subtitles default to three seconds. A subtitle reuses the most recent active
title sent by these actions, or displays with a blank title. An action bar
without a duration is sent once.

Enchant and component actions modify the actual item in the player's main
hand, including when the hand is hidden by the menu. They work in action lists
without a click context. An empty hand is left unchanged. The entire held stack
is modified. Menu icon components remain configured separately under
`components`. Enchant levels may exceed the normal enchantment maximum;
the server's data format still applies.

Use `[unenchant] minecraft:sharpness` to remove one enchantment from the
main-hand item, or `[unenchant]` to remove all enchantments. Stored enchantments
on enchanted books are included. An unknown enchantment is logged and leaves
the item unchanged.

```yaml
click_commands:
  - '[unenchant] minecraft:sharpness'
  # Use [unenchant] alone to remove all enchantments.
```

For a component value, use the SNBT syntax accepted by your server version.
Prefix the component ID with `!` to remove it. Quote the full YAML action when
it contains special characters.


## Particle actions

```yaml
click_commands:
  - '[particle] flame 0.3,0.5,0.3 20'
  - '[particle] heart 0.5 10'
  - '[particle] dust 0.2 15 #ff0000 2.0'
  - '[particleworld] block 0.3 12 stone'
  - '[particle] item 0.3 10 diamond'
  - '[particle] dust_color_transition 0.2 15 #ff0000 #0000ff 1.5'
```

The syntax is `[particle] <type> [delta] [count] [data...]`.
Delta is one nonnegative number for all axes or three comma-separated
values for X, Y and Z. It defaults to 0.3. Count defaults to 10.
Particles appear one block above the player's feet. `[particle]` sends them
only to the viewer; `[particleworld]` uses the world's normal particle range.

Dust accepts a hex color and size (default red and 1). Size must be greater
than 0 and at most 4. Dust transitions require two hex colors and accept a size.
Block and item particles require a material. Particles requiring other data
types may be unsupported. Invalid arguments are logged to the server console.

## Loop animations

```yaml
loop:
  enabled: true
  ticks: 5
items:
  red:
    material: RED_STAINED_GLASS_PANE
    slot: 13
    loop_ticks: '1,4'
  yellow:
    material: YELLOW_STAINED_GLASS_PANE
    slot: 13
    loop_ticks: '2,5'
  green:
    material: LIME_STAINED_GLASS_PANE
    slot: 13
    loop_ticks: '3,6'
```

The loop begins after the opening animation and stops when the menu closes.
Menu-level `loop.ticks` is the interval in server ticks. Item-level `loop_tick` and `loop_ticks`
lists frame numbers starting at 1. Comma-separated numbers, ranges such as
`'2-4,7'`, and YAML lists are supported. The highest frame number determines
the cycle length. An empty frame shows the normal item underneath, or an empty
slot if none exists. View requirements, priorities and clicks apply to the
visible frame item. With looping disabled, these items are treated as normal
menu items. See `examples/loop_animation.yml`.


## Item frames

```yaml
items:
  reward:
    material: DIAMOND
    slot: 13
    display_name: '&6Reward'
    frames:
      ticks: 10
      mode: ping_pong
      items:
        - material: DIAMOND
          display_name: '&bDiamond'
        - material: EMERALD
          display_name: '&aEmerald'
        - material: GOLD_INGOT
          display_name: '&6Gold'
    click_commands:
      - '[message] &6&lDeluxe&r&eMenus &fReward selected.'
```

Frames run while the item is visible. Each frame inherits the base item's
settings and can override `material`, `display_name`, `lore`, `amount`,
`model_data`, `item_model` and `components`. Component entries override
matching base entries. Click handlers and requirements belong to the base item.

`ticks` is the interval in server ticks, defaulting to 10. Modes are `forward`,
`ping_pong` and `random`. Random mode avoids repeating the previous frame
when there is more than one frame. Item frames also work with menu loops.
See `examples/item_frames.yml`.
