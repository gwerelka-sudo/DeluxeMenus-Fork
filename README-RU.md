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

## Случайное размещение

При открытии меню плагин выбирает `count` разных слотов из списка
`random_placement.slots`. Случайные предметы перекрывают обычные предметы
в этих слотах и получают собственные команды и требования клика. При
обновлении открытого меню позиции сохраняются. Новое открытие делает новый выбор.

```yaml
menu_title: "Random field"
size: 45
items:
  field:
    material: RED_STAINED_GLASS_PANE
    slots: ["2-6", "11-15", "20-24", "29-33", "38-42"]
    click_commands:
      - "[message] &cFailed slot"
  lucky:
    material: LIME_STAINED_GLASS_PANE
    random_placement:
      enabled: true
      slots: ["2-6", "11-15", "20-24", "29-33", "38-42"]
      count: 3
    click_commands:
      - "[message] &aLucky slot"
```

Слоты можно задавать числами, диапазонами и строкой через запятую.
Если несколько случайных определений используют одни слоты, более раннее
определение резервирует их первым. При нехватке свободных слотов размещается
столько предметов, сколько осталось. `random_placement` нельзя совмещать
с `tick` или `loop_tick` в одном определении.

`args` подставляет аргументы открытия меню и не хранит изменяемый счётчик
попыток. Для счётчика используйте серверное хранилище, например scoreboard
или метаданные LuckPerms через команды. Проверяйте число попыток и баланс на
сервере, сбрасывайте счётчик после завершения раунда и учитывайте повторное
открытие меню. Значение из `args` игрок может подставить сам.

## Анимация заголовка

`title_animation` переключает заголовки по кругу. При включённой анимации
она имеет приоритет над `menu_title` или `title`. Интервал задаётся в
миллисекундах. Обновление выполняется с шагом сервера, обычно 50 мс.

```yaml
menu_title: "Статический заголовок"
title_animation:
  enabled: true
  change_interval: 50
  titles:
    - "<#54ceee>Test"
    - "<#54daff>Test"
    - "<#5490cf>Test"
```

## Анимированные цвета MiniMessage

```yaml
display_name: "<anim:bouncing:5:bold:#ffffff:#ff0000:#0000ff>Привет</anim> обычный текст"
```

Также доступен тег `<animation:...> ... </animation>`. Закрывающий тег
завершает эффект. Параметры идут в порядке `режим:ширина:формат:цвет_бегунка:цвета_градиента`.
Режимы — `bouncing`, `left_to_right`, `right_to_left`, `full_text_cycle`.
Форматы — `bold`, `italic`, `underlined`, `obfuscated`, `none`.
Формат можно пропустить. Первый цвет после ширины станет цветом бегунка.
`<anim:bouncing:5:#ffffff:#ff0000:#0000ff>Привет</anim>`
Цвета можно задавать как `#RRGGBB` или именами MiniMessage. Ширина 1–1000
управляет мягкостью свечения. В режиме `full_text_cycle` ширина игнорируется.
Тег работает в заголовках, названиях и описаниях предметов. В сообщениях
он отображает текущий кадр.

Код тега находится в Gradle-модуле `minimessage-animation`, подключённом
через `implementation(project(":minimessage-animation"))`. Модуль включается
в итоговый JAR при сборке `shadowJar`.

## Удаление предметов во время анимации

При включённой стартовой анимации `remove_tick` задаёт номер кадра, на котором
предмет исчезнет. Он остаётся видимым от `tick` до кадра перед `remove_tick`.
Этот параметр имеет приоритет над `stay_while_animation` и `stay_end_animation`.
Кадр удаления должен быть больше кадра появления. Если слот уже занят новым
предметом, удаление старого предмета его не затронет.

```yaml
animation:
  enabled: true
  ticks: 3
items:
  glass:
    material: lime_stained_glass_pane
    slot: 10
    tick: 1
    remove_tick: 11
```


## Инвентарь и шаблон

`hide_inventory: true` скрывает настоящие предметы во время открытия меню.
При `size: 90` скрытие включено всегда. Слоты 0–53 относятся к сундуку,
54–89 — к инвентарю игрока. Клики и требования работают и в нижних слотах.
`hide_hand: true` скрывает выбранный предмет в руке у игрока и наблюдателей
на время открытия меню. После закрытия отображение восстанавливается.

При запуске создаётся `template.yml`. Отсутствующие и пустые файлы
зарегистрированных меню заполняются из этого шаблона.

## Действия и примеры

Полное описание действий `[title]`, `[subtitle]`, `[actionbar]`,
`[enchant]`, `[unenchant]`, `[component]`, `[particle]` и
`[particleworld]` с примерами находится в [README.md](README.md).
Пример меню с `random_placement` и аргументом ставки находится в
`examples/casino.yml`.

## Подсказки аргументов команд

При `argument_hints: true` команда регистрируется через Paper Brigadier.
Имена аргументов берутся из `args`. Например, после ввода `/casino `
клиент показывает синтаксис `/casino <bet>` без предложений ников игроков.
Расположение подсказки зависит от клиента Minecraft. Вводите значение без
угловых скобок, например `/casino 100`.

```yaml
open_command: casino
register_command: true
argument_hints: true
args:
  bet:
    requirements:
      positive_integer:
        type: regex matches
        input: '{bet}'
        regex: '^[1-9][0-9]{0,4}$'
```

Для нескольких аргументов порядок задаётся порядком ключей в `args`.
Имена аргументов должны содержать только латинские буквы, цифры и подчёркивания.
Поддерживаются простые имена команд из букв, цифр и подчёркиваний.
Без `argument_hints` сохраняется прежняя регистрация команды.
После добавления команды или изменения её аргументов перезапустите сервер,
чтобы Paper заново зарегистрировал дерево команд. Обычная перезагрузка меню
обновляет содержимое существующего меню.
