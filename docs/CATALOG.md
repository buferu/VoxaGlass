# Перенос проектов и каталогов

## Проекты

ASUF версии 1 представляет собой ZIP с двумя файлами в корне. В `manifest.json` хранятся версия, заголовок, флаг шифрования и требуемые голоса. Файл `notebook.json` сериализует [Book](../shared/src/commonMain/kotlin/app/voxaglass/core/Script.kt). Контейнер не шифруется. Импорт присваивает блокноту новый идентификатор. Файлы не распаковываются в произвольные пути. Ограничение на каждую запись составляет 4 МБ.

## Встроенные голоса

На чистой установке доступны две модели, Дмитрий и Клара. Короткие записи всех 46 дикторов входят в APK. Для пробного прослушивания нажмите ▶. Стрелка загрузки устанавливает пакет и показывает прогресс. Для LibriTTS-R одна загрузка открывает 32 профиля. Выбранные ранее модели сохраняют свои идентификаторы. При обновлении с версии 0.2 ранее использованная модель может уже быть в локальном хранилище.

В каталоге нажмите «На устройстве», чтобы увидеть только установленные профили. Кнопка с ползунками открывает сортировку и фильтры. Нажмите один раз для включения, два для исключения, три для снятия условия. Внутри группы допускается несколько значений. Условия языка и категории применяются вместе. Те же фильтры доступны в выборе голоса плеера.

### Русские голоса

| Профиль | Категория | Модель | Пример |
| --- | --- | --- |
| Дмитрий | studio | В приложении | [▶ Дмитрий](../catalog/previews/ru_RU-dmitri.ogg) |
| Апрель | anime | [ru_RU-april](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-april.vpack) | [▶ Апрель](../catalog/samples/ru_RU-april.ogg) |
| Денис | studio | [ru_RU-denis](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-denis.vpack) | [▶ Денис](../catalog/previews/ru_RU-denis.ogg) |
| Руслан | studio | [ru_RU-ruslan](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-ruslan.vpack) | [▶ Руслан](../catalog/previews/ru_RU-ruslan.ogg) |
| Диктор | retro | [ru_RU-dict](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-dict.vpack) | [▶ Диктор](../catalog/samples/ru_RU-dict.ogg) |
| Фрэн | studio | [ru_RU-fr](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-fr.vpack) | [▶ Фрэн](../catalog/samples/ru_RU-fr.ogg) |
| Игорь | studio | [ru_RU-igm](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-igm.vpack) | [▶ Игорь](../catalog/samples/ru_RU-igm.ogg) |
| Катя | studio | [ru_RU-kat](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-kat.vpack) | [▶ Катя](../catalog/samples/ru_RU-kat.ogg) |
| Мари | studio | [ru_RU-mari](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-mari.vpack) | [▶ Мари](../catalog/samples/ru_RU-mari.ogg) |
| Нара | studio | [ru_RU-nara](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-nara.vpack) | [▶ Нара](../catalog/samples/ru_RU-nara.ogg) |
| Сова | character | [ru_RU-sova](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-sova.vpack) | [▶ Сова](../catalog/samples/ru_RU-sova.ogg) |
| Сушков | retro | [ru_RU-sushkov](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-sushkov.vpack) | [▶ Сушков](../catalog/samples/ru_RU-sushkov.ogg) |
| Терра | studio | [ru_RU-terra](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/ru_RU-terra.vpack) | [▶ Терра](../catalog/samples/ru_RU-terra.ogg) |

### English voices

| Профиль | Категория | Модель | Пример |
| --- | --- | --- |
| Clara | studio | В приложении | [▶ Clara](../catalog/previews/en_US-ljspeech.ogg) |
| Arthur | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Arthur](../catalog/previews/en_US-libritts_r.ogg) |
| Hana | anime | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Hana](../catalog/samples/hana.ogg) |
| Copper | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Copper](../catalog/samples/copper.ogg) |
| Fin | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Fin](../catalog/samples/fin.ogg) |
| Willow | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Willow](../catalog/samples/willow.ogg) |
| Ada | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Ada](../catalog/samples/ada.ogg) |
| Orion | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Orion](../catalog/samples/orion.ogg) |
| Freya | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Freya](../catalog/samples/freya.ogg) |
| Luna | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Luna](../catalog/samples/luna.ogg) |
| Ember | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Ember](../catalog/samples/ember.ogg) |
| Echo | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Echo](../catalog/samples/echo.ogg) |
| Jade | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Jade](../catalog/samples/jade.ogg) |
| Jelly | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Jelly](../catalog/samples/jelly.ogg) |
| Leon | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Leon](../catalog/samples/leon.ogg) |
| Aero | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Aero](../catalog/samples/aero.ogg) |
| Felix | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Felix](../catalog/samples/felix.ogg) |
| Silver | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Silver](../catalog/samples/silver.ogg) |
| Moss | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Moss](../catalog/samples/moss.ogg) |
| Ruby | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Ruby](../catalog/samples/ruby.ogg) |
| Bolt | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Bolt](../catalog/samples/bolt.ogg) |
| Neon | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Neon](../catalog/samples/neon.ogg) |
| Flora | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Flora](../catalog/samples/flora.ogg) |
| Pip | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Pip](../catalog/samples/pip.ogg) |
| Morgan | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Morgan](../catalog/samples/morgan.ogg) |
| Merlin | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Merlin](../catalog/samples/merlin.ogg) |
| Crow | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Crow](../catalog/samples/crow.ogg) |
| Peach | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Peach](../catalog/samples/peach.ogg) |
| Dusk | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Dusk](../catalog/samples/dusk.ogg) |
| Frost | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Frost](../catalog/samples/frost.ogg) |
| Coral | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Coral](../catalog/samples/coral.ogg) |
| Briar | character | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Briar](../catalog/samples/briar.ogg) |
| Nova | studio | [en_US-libritts_r](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/en_US-libritts_r.vpack) | [▶ Nova](../catalog/samples/nova.ogg) |

### Как обновляется каталог

При открытии каталога или списка голосов приложение загружает [bank.json](https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2/bank.json) с GitHub. Оно использует ETag и проверяет обновления не чаще раза в 15 минут после успешной синхронизации. Для ручной проверки нажмите «Обновить каталог». Сценарий остаётся на устройстве.

В схеме версии 2 каждому пакету сопоставлены имя файла, размер и SHA-256. Приложение получает [пакеты .vpack](https://github.com/buferu/VoxaGlass/tree/voice-assets/bank-2) с GitHub через HTTPS, сверяет хеш, распаковывает в промежуточную папку, проверяет идентификатор и переносит пакет в локальную библиотеку. В каждом профиле указаны модель, номер диктора, темп, высота, категория и путь к образцу. Если запись на сервере обновилась, приложение загрузит и проверит её при прослушивании. При первом показе доступна локальная иллюстрация. Обновления портретов проходят проверку SHA-256 по индексу `catalog-data`.

[Сведения об условиях использования](THIRD_PARTY.md). Голоса различаются по тембру и качеству исходных данных. Апрель и Hana — самостоятельные профили в категории аниме.

### Подготовка данных

Для сборки APK достаточно `py scripts/prepare.py`. Для выпуска пакетов дополнительно нужны Python 3.11+, sherpa-onnx 1.12.40, onnx, numpy и FFmpeg с libopus. Команды для полной пересборки в чистом каталоге проекта приведены ниже.

```powershell
py scripts/prepare.py --all
py scripts/previews.py
py scripts/studio.py
py scripts/voice_packs.py
py scripts/check.py
```

Контрольные суммы при повторном синтезе могут меняться. Архивы моделей находятся в `out/bank-2`. Приложение поставляется с индексом и демо из Git. Рабочий индекс и пакеты находятся в ветке `voice-assets`, в каталоге `bank-2`. В `main` хранится резервная копия индекса. Для обновления сначала добавьте пакеты в ветку голосов, затем обновите там индекс и контрольные суммы. Идентификаторы моделей привязаны к уже установленным весам. Для изменённых весов задавайте новый идентификатор.

## Каталог

[Локальный индекс](../catalog/index.json) содержит десять готовых сценариев. Приложение берёт те же тексты из встроенной библиотеки. Внешний каталог добавляется через **Каталог → +**. Используйте адрес `https://raw.githubusercontent.com/OWNER/REPOSITORY/BRANCH/catalog/index.json` с доступом без входа. Приложение не хранит токен GitHub. Индекс приватного репозитория не доступен анонимно.

Схема [index.schema.json](../catalog-schema/index.schema.json) требует идентификаторы, русские и английские названия, URL пакета и SHA-256. Обновление метаданных использует ETag. Повторная загрузка запрашивает недостающую часть пакета через HTTP Range. Перед импортом проверяется SHA-256. Этот хеш подтверждает совпадение с индексом. Подключайте только доверенные источники.

Для локального пакета VITS нужны `model.onnx`, `tokens.txt` и `voice.json` в корне ZIP с расширением `.vpack`. Метаданные должны содержать поля `id`, `engine`, `license`, `name_ru` и `name_en`. Поддерживаются одноголосые варианты Sherpa VITS с eSpeak. Для стороннего GitHub-каталога укажите адрес примера в `previewUrl`. Если модель импортирована без каталога, пробная реплика синтезируется локально.

Чтобы обновить сценарии, измените `templates` в [Screens.kt](../androidApp/src/main/java/app/voxaglass/Screens.kt), затем запустите `python scripts/catalog.py` и `python scripts/check.py`. При изменении структуры сценариев обновите генератор. Сверка хешей использует байты ZIP-файлов. Для дополнительной проверки схем выполните `python scripts/validate_catalog.py` с установленным `jsonschema==4.25.1`.
