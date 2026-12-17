# FlopiaPerks 2.0.0

Косметические привилегии для Paper 26.2 (Java 25) с правами через LuckPerms. Управление только командами, без GUI.

> ⚠️ **Статус:** проект написан без возможности скомпилировать его в среде автора (не было JDK и доступа в сеть). Код **ещё ни разу не собирался и не запускался**. Первая сборка в GitHub Actions покажет, есть ли ошибки компиляции. См. раздел «Что нужно проверить».

## Как получить готовый JAR без установки Java

1. Создайте новый репозиторий на GitHub (можно приватный).
2. Загрузите в него **содержимое** этого проекта (не папку-обёртку, а файлы: `build.gradle.kts`, `src/`, `.github/` и т.д.). Папка `.github` должна оказаться в корне репозитория.
   Через веб-интерфейс: *Add file → Upload files*, перетащите все файлы и папки.
3. Откройте вкладку **Actions**. Сборка запускается автоматически после загрузки (`push` в ветку `main`/`master`). Если не запустилась: *Actions → Build FlopiaPerks → Run workflow*.
4. Дождитесь зелёной галочки (1–3 минуты). Откройте запуск и внизу, в разделе **Artifacts**, скачайте `FlopiaPerks-2.0.0`. Внутри ZIP лежит `FlopiaPerks-2.0.0.jar`.
5. Если создать git-тег вида `v2.0.0`, JAR дополнительно прикрепится к GitHub Release.

Workflow устанавливает JDK 25 и Gradle 9.1.0, скачивает Paper API и LuckPerms API, компилирует плагин и проверяет JAR (наличие `plugin.yml`, `config.yml`, `players.yml`, главного класса, отсутствие вшитых классов Bukkit). Если проверка не проходит, артефакт не публикуется.

## Установка на сервер

1. Положите `FlopiaPerks-2.0.0.jar` в `plugins/` сервера Paper 26.2 (Java 25).
2. Убедитесь, что установлен **LuckPerms** (он обязателен).
3. Запустите сервер: появятся `plugins/FlopiaPerks/config.yml` и `players.yml`.
4. Выдайте права, например: `/lp user Steve permission set flopiaperks.rank.vip true` или группе: `/lp group mvp permission set flopiaperks.rank.mvp true`.

## Права LuckPerms

| Право | Описание |
|---|---|
| `flopiaperks.rank.vip` | VIP: размер 0.8–1.2, частицы (3 типа), сообщение при входе |
| `flopiaperks.rank.vipplus` | VIP+: размер 0.6–1.3, частицы (6 типов), свечение (5 цветов), сообщение при входе, эффекты убийства (2) |
| `flopiaperks.rank.mvp` | MVP: размер 0.5–1.4, все частицы, все 16 цветов свечения, сообщение при входе, все эффекты убийства |
| `flopiaperks.admin` | `/perksadmin` (по умолчанию только у операторов) |

Если у игрока несколько прав привилегий, действует самая высокая (MVP > VIP+ > VIP). Состав возможностей каждой привилегии меняется в `config.yml`.
Права привилегий проверяются напрямую через LuckPerms API. Права `flopiaperks.admin` — через обычную систему прав Bukkit, которую обслуживает LuckPerms.

## Команды

Игрок:

- `/perks` — список доступных команд
- `/perks scale <число>` · `/perks scale reset`
- `/perks particles <on|off>` · `/perks particles type <тип>` · `/perks particles list`
- `/perks glow <on|off>` · `/perks glow color <цвет>` · `/perks glow list`
- `/perks join <on|off>` · `/perks join message <текст|reset>` — персональное сообщение (теги MiniMessage: цвета и оформление; `<player>` — ник)
- `/perks kill <on|off>` · `/perks kill type <тип>` · `/perks kill list`
- `/perks status` — ваши текущие настройки

Администратор:

- `/perksadmin reload`
- `/perksadmin reset <игрок>`
- `/perksadmin setscale <игрок> <число>` (границы задаются в `settings.admin-scale-min/max`; размер, выданный админом, не ограничивается привилегией)
- `/perksadmin info <игрок>`

## Как это работает

- **Размер** — атрибут `scale` игрока. Применяется при заходе, после смерти (респавн) и при изменении прав в LuckPerms.
- **Сохранение** — `players.yml`; запись происходит автоматически при каждом изменении (атомарно, в фоновом потоке) и при остановке сервера.
- **Понижение привилегии** — сохранённые настройки не стираются, но действует только то, что разрешено текущей привилегией (размер зажимается в допустимый диапазон, недоступные функции отключаются). При возврате привилегии всё восстанавливается.
- **Свечение** — через цвет служебной scoreboard-команды `fp_<цвет>`. Побочный эффект: цвет также красит ник игрока в табе и над головой. Если игрок состоит в другой команде скорборда (например, от плагина табов), на время свечения он будет переведён в `fp_*`.
- **Частицы** — поддерживаются только частицы без дополнительных данных. Неподходящие названия в конфиге пропускаются с предупреждением в консоли.
- **Только Paper** (не Folia): используется обычный планировщик Bukkit.

## Что нужно проверить после первой сборки

Это **не проверено** — код ни разу не запускался:

1. **Строка версии Paper API** в `gradle.properties` (`paperApiVersion=26.2.build.+`). Если сборка падает на `Could not find io.papermc.paper:paper-api`, сверьте точное значение на docs.papermc.io и исправьте её. Это самое вероятное место первой ошибки.
2. **`api-version: '26.2'`** в `plugin.yml`. Если Paper отклоняет значение при запуске, укажите формат, который он ожидает.
3. **Версия Gradle** (`9.1.0` в `.github/workflows/build.yml`) — она поддерживает Java 25.
4. **Имена API**, которые могли поменяться в новых версиях Paper: `Attribute.SCALE`, `Registry.PARTICLE_TYPE`, `Bukkit.getOfflinePlayerIfCached`. При несовпадении лог компиляции в Actions покажет точную строку.
5. **Тесты на сервере** (ни один не проводился): все команды; права LuckPerms (игрок без группы получает `no-rank`); перезапуск сервера и восстановление размера; смерть и респавн; заход и выход; `/perksadmin` под обычным игроком; отсутствие ошибок в консоли при загрузке; имена частиц и звуков из `config.yml`.

Если сборка упала, откройте лог шага **Build** в Actions и пришлите ошибку — её можно будет исправить точечно.

## Структура

```
build.gradle.kts, settings.gradle.kts, gradle.properties
.github/workflows/build.yml
src/main/java/com/flopia/perks/
  FlopiaPerksPlugin.java
  command/   PerksCommand, PerksAdminCommand
  listener/  PerksListener
  luckperms/ LuckPermsHook
  model/     PlayerData, PlayerDataStore
  rank/      Rank
  service/   PerksManager, RankService, GlowService, ParticleService
  util/      Messages, Permissions
src/main/resources/ plugin.yml, config.yml, players.yml
```

Локальная сборка (необязательно): JDK 25 и Gradle 9.1+, команда `gradle build`; результат — `build/libs/FlopiaPerks-2.0.0.jar`.
