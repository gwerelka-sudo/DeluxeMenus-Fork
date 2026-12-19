# DeluxeMenus+

A local fork of DeluxeMenus. This page covers the additions and fixes in
DeluxeMenus+.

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

Creator messages use the English `DeluxeMenus+ »` prefix. Tab completion
suggests GUI types and chest row counts.
