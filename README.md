# Dark Hospital

Асимметричный хоррор-мод и карта для **Minecraft Fabric 1.21.1** в стиле *Dead by Daylight*.  
Asymmetrical survival horror mod & custom map for **Minecraft Fabric 1.21.1**, inspired by *Dead by Daylight*.

---

## Русский

### О проекте
**Dark Hospital** — это командная мини-игра **«1 Доктор против 2–6 выживших»** на двухэтажной карте заброшенной больницы с подвалом, крышей и канализацией. В репозитории открыт весь исходный код мода и исходные модели Blockbench, чтобы любой игрок мог убедиться в безопасности модификации.

### Основной геймплей
- **Роли:** один игрок становится **Доктором** (маньяк), остальные (**2–6 выживших**) пытаются спастись. Победа определяется по доле сбежавших выживших: `< 50%` — победа Доктора, `= 50%` — ничья, `> 50%` — победа выживших.
- **Погоня и защита:** стоячие и сбрасываемые **паллеты** (оглушение и ослепление Доктора, поломка за время), **окна** для перепрыгивания с блокировкой при частом использовании в одном месте и односторонние **вентиляционные люки** (`F2 → F1`).
- **Электрокресла и лечение:** у каждого выжившего 3 стадии на электрокресле (на второй стадии появляются проверки реакции). Напарники могут спасать с кресла и лечить раненых.
- **Способности Доктора:**
  - *Скальпель* — атака ближнего боя с рывком.
  - *Разряд* — заряжаемый луч, ранящий здоровых или замедляющий раненых.
  - *Жалобный крик* — заряжаемая волна, раскрывающая выживших на той же вертикальной зоне и мешающая взлёту вертолёта.
  - *Радиус террора* (биение сердца по мере приближения) и *красное свечение* перед маньяком, перекрываемое сплошными стенами.
- **Лобби и обучение:** безопасная зона старта с работающими учебными паллетами, окнами и интерактивными блоками управления матчем (кнопка старта, выбор маньяка или случайный выбор, число выживших и меню настроек).
- **Интерфейс:** во время матча клавиша `E` открывает меню с инвентарём выжившего (или списком способностей Доктора) и встроенным **гайдом** по всем механикам и управлению.

### 3 способа побега
1. **Вертолёт (Крыша):** найти и установить лопасть, лобовое стекло и канистры дизеля, затем запустить двигатель и дождаться взлёта.
2. **Лифты (`F2 → B1`):** установить предохранитель и печатную плату, подать питание, приложить западную или восточную ключ-карту и спуститься к воротам гаража.
3. **Канализация (`B1`):** расчистить выход строго по порядку: *лом* (доски) → *кусачки* (решётка) → *отвёртка* (люк).

### Установка
1. Установите **Minecraft 1.21.1** и **Fabric Loader `>= 0.20.1`** (требуется **Java 21**).
2. Скачайте архив `v0.6.1-beta.1.zip` из раздела [**Releases**](https://github.com/wrost-drop/Dark-Hospital/releases).
3. Поместите 3 файла `.jar` из корня архива (`hospital-0.6.1-beta.1.jar`, `fabric-api-0.116.6+1.21.1.jar`, `geckolib-fabric-1.21.1-4.9.6.jar`) в папку `mods`.
4. Распакуйте папку карты `Hospital_0.6.1-beta.1` в папку `saves`.
5. Запустите игру, откройте мир **Dark Hospital**, соберите игроков в лобби (минимум 2) и нажмите большую кнопку запуска игры в лобби.

---

## English

### Overview
**Dark Hospital** is an asymmetrical **1 Doctor vs 2–6 Survivors** survival horror mod and custom map for **Minecraft Fabric 1.21.1**, featuring an abandoned multi-floor hospital with a basement, rooftop, and sewer tunnels. The full mod source code and Blockbench source models are published here so anyone can inspect and verify the mod is safe.

### Core Gameplay
- **Roles & Win Condition:** one player plays as the **Doctor**, while **2–6 Survivors** try to escape. Match outcome depends on the escaped ratio: `< 50%` Doctor win, `= 50%` Draw, `> 50%` Survivors win.
- **Chases & Loops:** upright and droppable **pallets** (stunning/blinding the Doctor, breakable afterwards), **windows** with temporary repeat-vault blocking, and one-way **ventilation hatches** (`F2 → F1`).
- **Electric Chairs & Healing:** each Survivor has 3 electric chair stages (with linear skill checks on Stage 2). Teammates can rescue from chairs and heal injured allies.
- **Doctor Abilities:**
  - *Scalpel* — melee lunge attack.
  - *Discharge* — charged beam that injures healthy targets or slows injured ones.
  - *Wailing Scream* — charged pulse that reveals Survivors in the same vertical zone and interrupts helicopter takeoff.
  - *Terror Radius* (proximity heartbeat) and a horizontal *Red Stain* blocked only by solid walls.
- **Lobby:** safe pre-game area with functional practice pallets and windows plus in-world controls to start the match, pick the Doctor (or random), adjust the Survivor limit, and open configuration menus.
- **In-Game Menu & Guide:** press `E` during a match to view Survivor items (or Doctor abilities) and open the built-in bilingual gameplay guide.

### 3 Escape Routes
1. **Helicopter (Roof):** install the Rotor Blade, Windshield, and Diesel Fuel, start the engine, and survive until takeoff.
2. **Elevators (`F2 → B1`):** install the Fuse and Circuit Board, restore power, swipe the West or East Keycard, and ride down to the Garage Gate.
3. **Sewer (`B1`):** clear the exit in strict order: *Crowbar* (boards) → *Wire Cutters* (metal bar) → *Screwdriver* (hatch).

### Installation
1. Install **Minecraft 1.21.1** and **Fabric Loader `>= 0.20.1`** (**Java 21** required).
2. Download `v0.6.1-beta.1.zip` from [**Releases**](https://github.com/wrost-drop/Dark-Hospital/releases).
3. Copy all 3 `.jar` files from the root of the archive (`hospital-0.6.1-beta.1.jar`, `fabric-api-0.116.6+1.21.1.jar`, `geckolib-fabric-1.21.1-4.9.6.jar`) into your `mods` folder.
4. Extract `Hospital_0.6.1-beta.1` into your `saves` folder.
5. Launch Minecraft, load **Dark Hospital**, gather at least 2 players in the lobby, and press the Play button inside the lobby.

---

## Source Inspection & Build / Проверка исходников и сборка

- `src/main/` — server & shared game logic, blocks, items, entities, networking, assets (`en_us` / `ru_ru`).
- `src/client/` — renderers, HUD, screens, Red Stain, keybind & camera handling.
- `blockbench/` — original Blockbench (`.bbmodel`) models for custom blocks and entities.

To rebuild locally with **Java 21**:
```bash
./gradlew build
```
*(On Windows: `gradlew.bat build`)*

### Version Note / Примечание о версии
For full transparency: the release binary `hospital-0.6.1-beta.1.jar` in `v0.6.1-beta.1.zip` reports internal version `0.6.0-beta.1` in its bundled `fabric.mod.json` and logs, and was built from this exact source tree prior to changing the repository's `license` metadata field to `MIT`. SHA-256 checksums are attached to the release notes.

## License / Лицензия
This project is licensed under the [MIT License](LICENSE).
