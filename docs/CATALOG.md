# Перенос проектов и каталогов

## Проекты

ASUF версии 1 представляет собой ZIP с двумя файлами в корне. В `manifest.json` хранятся версия, заголовок, флаг шифрования и требуемые голоса. Файл `notebook.json` сериализует [Book](../shared/src/commonMain/kotlin/app/voxaglass/core/Script.kt). Контейнер не шифруется. Импорт присваивает блокноту новый идентификатор. Файлы не распаковываются в произвольные пути. Ограничение на каждую запись составляет 4 МБ.

## Встроенные голоса

Сравните звучание одной фразы на каждом языке. Ссылки открывают файлы Opus в контейнере Ogg. Примеры получены локально с теми же моделями и индексами дикторов, что и в приложении.

| Голос | Пример | Карточка |
| --- | --- | --- |
| Дмитрий | [Послушать](../catalog/previews/ru_RU-dmitri.ogg) | [Модель](../catalog/voices/ru_RU-dmitri.json) |
| Денис | [Послушать](../catalog/previews/ru_RU-denis.ogg) | [Модель](../catalog/voices/ru_RU-denis.json) |
| Руслан | [Послушать](../catalog/previews/ru_RU-ruslan.ogg) | [Модель](../catalog/voices/ru_RU-ruslan.json) |
| Clara | [Listen](../catalog/previews/en_US-ljspeech.ogg) | [Model](../catalog/voices/en_US-ljspeech.json) |
| Arthur | [Listen](../catalog/previews/en_US-libritts_r.ogg) | [Model](../catalog/voices/en_US-libritts_r.json) |

## Студийные голоса

[Хана · Hana](../catalog/samples/hana.ogg) — оригинальная героиня в стиле аниме. Её английский профиль использует диктора 29, сдвиг на 2,4 полутона и темп 1,07×. Остальные примеры ниже тоже англоязычные. Каждый профиль использует отдельный индекс диктора. Примеры на сайте и воспроизведение на Android могут отличаться из-за обработки звука.

<img src="../androidApp/src/main/res/drawable-nodpi/portraits.png" width="600" alt="Портреты 36 голосов в порядке каталога">

| Голос | Голос | Голос |
| --- | --- | --- |
| [Медный лис · Copper](../catalog/samples/copper.ogg) | [Финн · Fin](../catalog/samples/fin.ogg) | [Ива · Willow](../catalog/samples/willow.ogg) |
| [Ада · Ada](../catalog/samples/ada.ogg) | [Орион · Orion](../catalog/samples/orion.ogg) | [Фрейя · Freya](../catalog/samples/freya.ogg) |
| [Луна · Luna](../catalog/samples/luna.ogg) | [Искра · Ember](../catalog/samples/ember.ogg) | [Эхо · Echo](../catalog/samples/echo.ogg) |
| [Джейд · Jade](../catalog/samples/jade.ogg) | [Медуза · Jelly](../catalog/samples/jelly.ogg) | [Леон · Leon](../catalog/samples/leon.ogg) |
| [Аэро · Aero](../catalog/samples/aero.ogg) | [Феликс · Felix](../catalog/samples/felix.ogg) | [Сильва · Silver](../catalog/samples/silver.ogg) |
| [Мох · Moss](../catalog/samples/moss.ogg) | [Руби · Ruby](../catalog/samples/ruby.ogg) | [Болт · Bolt](../catalog/samples/bolt.ogg) |
| [Неон · Neon](../catalog/samples/neon.ogg) | [Флора · Flora](../catalog/samples/flora.ogg) | [Пип · Pip](../catalog/samples/pip.ogg) |
| [Морган · Morgan](../catalog/samples/morgan.ogg) | [Мерлин · Merlin](../catalog/samples/merlin.ogg) | [Ворон · Crow](../catalog/samples/crow.ogg) |
| [Пич · Peach](../catalog/samples/peach.ogg) | [Сумрак · Dusk](../catalog/samples/dusk.ogg) | [Иней · Frost](../catalog/samples/frost.ogg) |
| [Коралл · Coral](../catalog/samples/coral.ogg) | [Вереск · Briar](../catalog/samples/briar.ogg) | [Нова · Nova](../catalog/samples/nova.ogg) |

### Как обновляется каталог

При открытии каталога или списка голосов приложение загружает [bank.json](https://raw.githubusercontent.com/buferu/VoxaGlass/main/catalog/studio/bank.json) с GitHub. Оно использует ETag и проверяет обновления не чаще раза в 15 минут после успешной синхронизации. Нажмите строку с количеством голосов для ручной проверки. Сценарий остаётся на устройстве.

В версии 1 профиля проверяются имя, идентификатор, модель, номер диктора, темп, высота и номер портрета в сетке 6 × 6. Успешный ответ заменяет файл кэша атомарно. Без сети доступны последний сохранённый каталог и встроенная копия. Пять моделей и лист портретов поставляются с приложением. Для изменения состава моделей или расширения сетки нужна новая сборка.

[Банк голосов на GitHub](https://github.com/buferu/VoxaGlass/releases/tag/bank-1) содержит исходные архивы моделей Piper, индекс, портреты и примеры. Загружать архивы вручную для работы плеера не нужно. [Источники и условия использования](THIRD_PARTY.md).

У встроенных моделей отдельная [схема метаданных](../catalog-schema/bundled-voice.schema.json). Внешний индекс перечисляет только пакеты для загрузки. Голоса, уже находящиеся внутри APK, в список загрузок не входят. Кнопка воспроизведения в приложении синтезирует пробную реплику на устройстве.

Для создания новых примеров после подготовки моделей нужны Python с `sherpa-onnx==1.12.40` и FFmpeg с libopus. Выполните `py scripts/previews.py`, затем `py scripts/studio.py`, чтобы синтезировать примеры и обновить хеши в метаданных. Из-за вариативности синтеза контрольные суммы могут измениться. Обычная сборка использует готовые записи.

## Каталог

[Локальный индекс](../catalog/index.json) содержит десять готовых сценариев. Приложение берёт те же тексты из встроенной библиотеки. Внешний каталог добавляется через **Каталог → +**. Используйте адрес `https://raw.githubusercontent.com/OWNER/REPOSITORY/BRANCH/catalog/index.json` с доступом без входа. Приложение не хранит токен GitHub. Индекс приватного репозитория не доступен анонимно.

Схема [index.schema.json](../catalog-schema/index.schema.json) требует идентификаторы, русские и английские названия, URL пакета и SHA-256. Обновление метаданных использует ETag. Повторная загрузка запрашивает недостающую часть пакета через HTTP Range. Перед импортом проверяется SHA-256. Этот хеш подтверждает совпадение с индексом. Подключайте только доверенные источники.

Для локального пакета VITS нужны `model.onnx`, `tokens.txt` и `voice.json` в корне ZIP с расширением `.vpack`. Метаданные должны содержать поля `id`, `engine`, `license`, `name_ru` и `name_en`. Поддерживаются одноголосые варианты Sherpa VITS с eSpeak. Предварительный просмотр стороннего голоса до установки пока недоступен.

Чтобы обновить сценарии, измените `templates` в [Screens.kt](../androidApp/src/main/java/app/voxaglass/Screens.kt), затем запустите `python scripts/catalog.py` и `python scripts/check.py`. При изменении структуры сценариев обновите генератор. Сверка хешей использует байты ZIP-файлов. Для дополнительной проверки схем выполните `python scripts/validate_catalog.py` с установленным `jsonschema==4.25.1`.
