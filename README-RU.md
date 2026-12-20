# DeluxeMenus+

Локальный форк DeluxeMenus. Ниже описаны только добавления и исправления
DeluxeMenus+.

## Цветовые псевдонимы

Файл `colors.yml` создаётся рядом с `config.yml`. Слева указывается цветовой
код или фрагмент MiniMessage, справа — псевдоним.

```yaml
colors:
  '&c': '[r]'
  '<#55aaff>': '[MyColor]'
  '<font:minecraft:default>': '[font]'
  '<#ff00ff><bold>': '[pinkbold]'
  '<gradient:#ff0000:#0000ff>': '[gr]'
```

В тексте можно писать `[MyColor]Hello` или `<MyColor>Hello`.
Псевдонимы заменяются однократно. После изменения файла выполните
`/dm reload`.

## MiniMessage

В `menu_title`, `display_name` и `lore` доступны теги MiniMessage,
включая градиенты, шрифты и оформление. Старые цветовые коды продолжают
работать.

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

## Компоненты предметов

Раздел `components` передаёт значения парсеру компонентов Paper. Указывайте
имена компонентов вашей версии Minecraft. Префикс `minecraft:` необязателен.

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

Значения можно задавать объектами YAML или строками SNBT. Ключ
`'!component_name': []` удаляет компонент. Ошибочные значения пропускаются
с предупреждением в консоли. Поддержка конкретного компонента зависит от
версии Paper и Minecraft.

## Анимации меню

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

- `ticks` — интервал между кадрами в серверных тиках, минимум 1.
- `tick` — номер кадра предмета. Без него предмет появляется в конце.
- У предмета `tick` и `ticks` принимают число, строку через запятую или
  YAML-список. Диапазоны включают обе границы. Например,
  `ticks: '5-9,4,3'` показывает предмет на кадрах 3–9. Чтобы он исчезал между
  непоследовательными кадрами, оставьте `stay_while_animation: false`.
- `stay_while_animation` — оставить предмет до завершения анимации.
- `stay_end_animation` — оставить предмет после завершения.
- `tick-sound` и `end-sound` — звуки кадра и завершения. Пустая строка
  отключает звук.

Временный предмет может занимать тот же слот, что и финальный. После
анимации финальный предмет восстанавливается. Старый формат `animation: true`
и `animation_ticks` остаётся доступен.

Примеры в `examples/` — `animated_shop.yml`, `animated_pulse.yml`,
`animated_scanner.yml` и `animation_example.yml`.

## Любой клик

`any_click_commands` выполняется перед обработчиком конкретного клика.
Необязательный `any_click_requirement` использует обычный формат требований.
При отказе команды любого клика пропускаются и выполняются `deny_commands`.
Обработка конкретного клика может продолжиться. Для загрузки требований нужен
список `any_click_commands`.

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

## Клики выброса

`drop_click_commands` срабатывает на Q, а `control_drop_click_commands` на Ctrl+Q.
Для каждого доступны отдельные требования в `drop_click_requirement` и
`control_drop_click_requirement`. Для загрузки требований нужен соответствующий
список команд. Поля указываются внутри предмета меню.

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

Общий `click_commands` имеет приоритет над командами отдельных типов кликов.

## ItemCheck для PlaceholderAPI

Отдельный expansion в `itemcheck-expansion/` проверяет предмет в основной руке.
Соберите его через `gradlew.bat -p itemcheck-expansion jar`, поместите JAR в
`plugins/PlaceholderAPI/expansions/` и выполните
`/papi register ItemCheck-1.3.0.jar`.

```text
%itemcheck_can_enchant:mending%
%itemcheck_enchantments:unbreaking=3+%
%itemcheck_enchantments:unbreaking=3-5%
%itemcheck_itemname_contains_sword,axe,stone%
```

Плейсхолдеры возвращают `yes` или `no`. `can_enchant` проверяет применимость
зачарования к предмету без проверки конфликтов с имеющимися чарами.
`contains` ищет любую из подстрок в ID материала.

## Creator

`/dm creator chest 4` открывает редактор на 4 строки. Доступны также
`hopper`, `dispenser`, `dropper`, `barrel` и `shulker_box`.
Право — `deluxemenus.creator`, по умолчанию для операторов.

Разместите предметы и закройте окно. Нажмите `[COPY]` в чате, чтобы скопировать
блок `items:`. Предметы возвращаются игроку, остаток при нехватке места
выпадает рядом. Поле `item_data` сохраняет предмет в Base64 с названием,
зачарованиями и компонентами.

Для Creator добавлены английские сообщения с префиксом `DeluxeMenus+ »`
и автодополнение типа GUI и числа строк.

## Циклические анимации

Включите `loop.enabled: true` и задайте интервал через `loop.ticks`.
У предметов укажите `loop_ticks: '1,4'`, `'2,5'` или диапазон `'3-6'`.
Кадры начинаются с 1 и повторяются до закрытия меню. Цикл запускается
после анимации открытия. В пустом кадре отображается обычный предмет слота
или пустой слот. Требования, приоритеты и клики работают для видимого предмета.
Пример находится в `examples/loop_animation.yml`.


## Кадры одного предмета

`loop_tick` поддерживается наравне с `loop_ticks`.

В разделе `frames` можно задать `ticks`, `mode` и список `items`.
Режимы `forward`, `ping_pong` и `random` меняют порядок кадров.
Кадры наследуют настройки предмета и могут менять материал, название,
описание, количество, модель и компоненты. Клики и требования задаются
у основного предмета. Пример находится в `examples/item_frames.yml`.
