<p align="center">
  <img src="androidApp/src/main/res/drawable-nodpi/globe.webp" width="136" alt="">
</p>

<h1 align="center">VoxaGlass</h1>
<p align="center">Аудиосуфлёр для Android · Offline audio teleprompter</p>

Подготовьте текст, разбейте его на реплики и коснитесь слова, с которого хотите начать дубль. Суфлёр читает сценарий локально. Режиссёрские заметки видны на экране и не попадают в запись.

<p align="center">
  <img src="docs/screens/ru0-cells.png" width="31%" alt="Ячейки, паузы и панель воспроизведения">
  <img src="docs/screens/ru0-player.png" width="31%" alt="Плеер и настройки звука">
  <img src="docs/screens/en1-catalog.png" width="31%" alt="Offline voice library in daylight mode">
</p>

## Ветка разработки

[Предварительная версия 0.4.0 RC 1](https://github.com/buferu/VoxaGlass/releases/tag/v0.4.0-rc.1) доступна для тестирования. [Настройка произношения, портретов и коллекций](docs/CAST.md). [Руководство по репетициям, пульту и переносу блокнотов](docs/REHEARSAL.md) относится к исходному коду этой ветки. Пакеты по ссылкам ниже относятся к стабильной версии 0.3.0.

## Первый дубль

1. Скачайте [подписанный APK для ARM64](https://github.com/buferu/VoxaGlass/releases/download/v0.3.0/VoxaGlass-v0.3.0-arm64-v8a.apk) или [универсальную сборку](https://github.com/buferu/VoxaGlass/releases/download/v0.3.0/VoxaGlass-v0.3.0-universal.apk). [Сверьте SHA-256](docs/BUILD.md) и установите приложение.
2. Выберите язык. Чтобы попробовать без подготовки, откройте **Каталог → Тексты → Вечерний эфир → В блокноты**.
3. Нажмите слово в любой ячейке. Удерживайте его, чтобы поставить паузу, разделить фразу или изменить произношение.
4. Нажмите на портрет, чтобы сменить голос. Нажмите на скорость и сдвиньте ползунок или введите, например, `1,43`. Для чтения с расстояния откройте **Текст** и увеличьте шрифт двумя пальцами.
5. Нажмите значок экспорта вверху. WAV, MP3 и M4A сохраняют озвучку, MP4 добавляет бегущие субтитры, SRT и VTT сохраняют разметку. Выберите ASUF, чтобы перенести сценарий вместе с репликами, настройками и заметками.

Чтобы начать с чистого листа, выберите **+ → Пустой блокнот → Добавить ячейку**. Для групповой правки коснитесь номера реплики, отметьте нужные строки или нажмите **Выбрать все**. Выберите **Изменить выбранные**, включите нужные параметры и нажмите **Применить**. Если нужна только пауза, остальные поля можно оставить выключенными.

<p align="center">
  <img src="docs/screens/ru0-voices.png" width="31%" alt="Поиск и переключение голосов">
  <img src="docs/screens/ru0-selection.png" width="31%" alt="Массовое редактирование двух реплик">
  <img src="docs/screens/ru0-speed.png" width="31%" alt="Ползунок скорости и точный ввод">
</p>

**[Послушать 46 голосов](docs/CATALOG.md#встроенные-голоса)** · [Скачать банк голосов](https://github.com/buferu/VoxaGlass/tree/voice-assets/bank-2) · [Скачать сценарии ASUF](catalog/scripts/) · [Посмотреть результаты на Android](docs/QA.md)

## Статус

[Версия 0.3.0 для Android](https://github.com/buferu/VoxaGlass/releases/tag/v0.3.0) доступна в GitHub Releases. Модели размещены отдельно в [ветке voice-assets](https://github.com/buferu/VoxaGlass/tree/voice-assets). [Результаты проверок](docs/QA.md), [история изменений](CHANGELOG.md) и [границы реализации](docs/SCOPE.md) отделяют работающие функции от требований [технического задания](promts/prompt.md) и [дизайн-спецификации](promts/design.md).

[Публичный каталог](catalog/studio/bank.json) содержит 13 русских и 33 английских голоса. Дмитрий, Клара и все 46 примеров работают без загрузок. Нажмите ▶, чтобы послушать пример, или стрелку вниз, чтобы установить пакет. Он проверяется по SHA-256. В фильтрах первое нажатие включает язык или категорию, второе исключает, третье сбрасывает условие.

Внутри блокнота нажмите лупу, введите часть текста или заголовка и нажмите на результат. По умолчанию заголовки не читаются. В настройках можно включить их озвучивание, отключить воспроизведение по нажатию или сбросить параметры без потери проектов.

Распознавание языка фразы работает для русского и английского. Границы слов после начала фразы оценочные. Время подготовки зависит от процессора. В [карточке модели «Руслан»](licenses/ru_RU-ruslan.md) для набора данных указана лицензия CC BY-NC-SA 4.0. Перед распространением изучите [источники и условия](docs/THIRD_PARTY.md).

## Сборка

Для работы с кодом достаточно клонировать основную ветку без архивов моделей.

```powershell
git clone --single-branch --branch main https://github.com/buferu/VoxaGlass.git
cd VoxaGlass
```

Нужны JDK 21, Android SDK Platform 35, Build Tools 35.0.0 и Python 3.11+. Укажите путь к SDK в `ANDROID_HOME` или `local.properties`. В Windows можно вызывать Python через `py`.

```powershell
py scripts/prepare.py
py scripts/check.py
.\gradlew.bat :shared:jvmTest :androidApp:testDebugUnitTest :androidApp:lintDebug :androidApp:assembleDebug
```

Первый шаг загружает модели и нативную библиотеку из GitHub Releases Sherpa-ONNX, сверяет SHA-256 и распаковывает только нужные файлы. Повторный запуск использует кэш. В Linux и macOS замените `py` на `python3`, а `.\gradlew.bat` на `./gradlew`.

[Подпись и тестирование](docs/BUILD.md) · [Устройство приложения](docs/ARCHITECTURE.md) · [Каталог и формат ASUF](docs/CATALOG.md) · [Сообщить об ошибке](https://github.com/buferu/VoxaGlass/issues/new?template=android.yml)

## English

VoxaGlass reads a script aloud on Android 8 or later. Open **Catalog → Scripts → After sunset → Add to notebooks**. Tap a word to start a take, hold it to add a pause, or open the player to adjust the sound. Export an ASUF project to preserve cell settings and silent cues.

The [Android 0.3.0 release](https://github.com/buferu/VoxaGlass/releases/tag/v0.3.0) includes two offline models and 46 short previews. Download additional models from the catalog. Search by heading or text, select several notebooks or cells to delete, and tap the edit icon next to a slider to enter a precise value. See the [release notes](CHANGELOG.md) for limitations.

Choose ARM64 for recent phones or the universal APK for an x86-64 emulator. You can compare the [46 voice samples](docs/CATALOG.md#встроенные-голоса) before installing.
