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

## Первый дубль

1. [Соберите APK](docs/BUILD.md) и установите его на Android 8 или новее. Тестовые APK в [черновиках GitHub](https://github.com/buferu/VoxaGlass/releases) доступны участникам с правом записи.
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

**[Послушать 36 голосов](docs/CATALOG.md#встроенные-голоса)** · [Скачать банк голосов](https://github.com/buferu/VoxaGlass/releases/tag/bank-1) · [Скачать сценарии ASUF](catalog/scripts/) · [Посмотреть результаты на Android](docs/QA.md)

## Статус

Сборка `0.2.0-alpha.1` предназначена для закрытого тестирования. [Результаты проверок](docs/QA.md), [история изменений](CHANGELOG.md) и [границы реализации](docs/SCOPE.md) отделяют работающие функции от требований [технического задания](promts/prompt.md) и [дизайн-спецификации](promts/design.md).

[Публичный каталог](catalog/studio/bank.json) содержит 3 русских и 33 английских голоса. Для них используются пять моделей Piper, включая многоголосую LibriTTS-R. Портреты и копия каталога входят в приложение. При открытии списка голосов приложение проверяет обновления на GitHub. Распознавание языка фразы работает для русского и английского. Границы слов после начала фразы оценочные. Время подготовки зависит от процессора. В [карточке модели «Руслан»](licenses/ru_RU-ruslan.md) для набора данных указана лицензия CC BY-NC-SA 4.0. Перед распространением изучите [источники и условия](docs/THIRD_PARTY.md).

## Сборка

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

This Android alpha includes 36 offline speaker profiles across five Russian and English models. Tap the portrait to switch narrators or select cell numbers to batch edit pauses. Word timings are estimates. The Android app is the runnable target. The shared Kotlin module and Metal shader are the first steps towards an iOS port. See the [release notes](CHANGELOG.md) for limitations.

The [private draft](https://github.com/buferu/VoxaGlass/releases) is visible to collaborators with write access. Choose ARM64 for recent phones or the universal APK for an x86-64 emulator. You can compare the [36 voice samples](docs/CATALOG.md#встроенные-голоса) before installing.
