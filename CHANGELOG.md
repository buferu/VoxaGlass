# VoxaGlass 0.4.0 RC 1

Предварительная версия для Android 8 и новее. Попробуйте открыть блокнот, назначить голос рассказчику и настроить, как звучат выделения, скобки и паузы.

### Что изменилось

- Навигация и плеер получили собственное место под списком. В каталоге можно переключать коллекции, открывать избранное и редактировать профиль по значку карандаша.
- В редакторе голоса есть галерея из 46 иллюстраций, кадрирование своего изображения и отдельные настройки для роли в коллекции.
- Кнопка **Знаки** в блокноте показывает найденные символы. Выберите режим чтения, включите произношение для всей группы или задайте исключения и прослушайте результат.
- Для репетиций появились повтор фразы, ожидание команды, настройка пауз, эквалайзер и пульт по локальной сети. Включайте пульт только в доверенной сети, поскольку он использует HTTP.
- Архивы ASUF сохраняют параметры речи. Голоса, демозаписи и готовые тексты доступны через каталог. Встроены Дмитрий и Клара.

[Голоса и произношение](https://github.com/buferu/VoxaGlass/blob/v0.4.0-rc.1/docs/CAST.md) · [Репетиции и экспорт](https://github.com/buferu/VoxaGlass/blob/v0.4.0-rc.1/docs/REHEARSAL.md)

### Как установить

| Файл | Назначение |
| --- | --- |
| [APK для ARM64](https://github.com/buferu/VoxaGlass/releases/download/v0.4.0-rc.1/VoxaGlass-v0.4.0-rc.1-arm64-v8a.apk) | Большинство современных телефонов |
| [Универсальный APK](https://github.com/buferu/VoxaGlass/releases/download/v0.4.0-rc.1/VoxaGlass-v0.4.0-rc.1-universal.apk) | Если архитектура неизвестна, а также для ARMv7 и x86_64 |
| AAB | Пакет для распространения через магазин |
| SHA256SUMS.txt | Контрольные суммы APK и AAB |

Перед установкой сохраните важные блокноты в ASUF. Для возврата к предыдущей версии Android может потребовать удаления приложения вместе с локальными данными. Пользователи стабильного канала автоматически не перейдут на RC.

# VoxaGlass 0.3.0

Обновление для Android 8+. В комплект входят Дмитрий и Клара. Остальные голоса устанавливаются из [банка голосов](https://github.com/buferu/VoxaGlass/tree/voice-assets/bank-2). Синтез, хранение блокнотов и экспорт выполняются на устройстве.

[Сравнить голоса](https://github.com/buferu/VoxaGlass/blob/main/docs/CATALOG.md#встроенные-голоса) · [Снимки экранов и измерения](https://github.com/buferu/VoxaGlass/blob/main/docs/QA.md) · [Сообщить об ошибке](https://github.com/buferu/VoxaGlass/issues/new?template=android.yml)

### Что попробовать

- Послушайте любой из 46 голосов без загрузки модели. Для русского языка доступны 13 голосов, включая «Апрель» в категории аниме. В фильтрах можно исключать языки и категории, сортировать по имени, размеру или наличию на устройстве.
- Найдите нужную реплику по тексту или заголовку. В настройках включите чтение заголовков или отключите воспроизведение по нажатию.
- Выберите несколько ячеек или блокнотов для удаления с подтверждением. Блокноты остаются в корзине 30 дней.
- Нажмите на карандаш рядом с ползунком для ввода точного значения. Сброс настроек сохраняет проекты и установленные модели.
- В режиме «Баланс» на устройствах с небольшим объёмом оперативной памяти панели используют облегчённую отрисовку.
- Проверяйте новые версии в настройках или дождитесь автоматической проверки при открытии приложения.

**Обновление с 0.2**. Если выбранного ранее голоса нет на устройстве, откройте каталог и установите его. Профили LibriTTS-R используют одну загрузку. Для получения новых уведомлений сначала установите эту версию вручную.

### Какой файл скачать

| Файл | Назначение |
| --- | --- |
| ARM64 APK | Современные 64-битные телефоны Android |
| Universal APK | ARM64, ARMv7 и эмуляторы x86-64 |
| AAB | Пакет для сборки вариантов приложения, напрямую не устанавливается |
| SHA256SUMS.txt | Контрольные суммы трёх подписанных пакетов |

Оба APK включают две базовые модели и все примеры. Идентификатор приложения в обоих APK — `app.voxaglass`. Отладочная версия `app.voxaglass.debug` хранит отдельную библиотеку. Проекты можно перенести через ASUF.

<details>
<summary>Проверка загрузки и подписи · Verify your download</summary>

Положите файлы рядом с `SHA256SUMS.txt` и [сверьте SHA-256](https://github.com/buferu/VoxaGlass/blob/main/docs/BUILD.md). У всех пакетов один сертификат подписи.

Signing certificate SHA-256

```text
7c2a481350518666a85ecb8afdb16b82e59c67955e05ed682dd29764742178d7
```

</details>

### Ограничения

Подсветка использует оценочные границы слов. При первом запуске голосу нужно время на подготовку. Среди дополнительных русских голосов есть экспериментальные модели. Тембр и точность ударений различаются. Проверка на эмуляторе не подтвердила целевую плавность. Основные сценарии доступны на русском и английском языках. Остальные языки покрывают первый экран и основную навигацию. В карточке «Руслана» указано ограничение коммерческого использования данных. [Источники](https://github.com/buferu/VoxaGlass/blob/main/docs/THIRD_PARTY.md) · [Объём версии](https://github.com/buferu/VoxaGlass/blob/main/docs/SCOPE.md) · [Проверки](https://github.com/buferu/VoxaGlass/blob/main/docs/QA.md)

---

## English

Android 8+ release. Audition 46 voices offline, install more models from GitHub and filter the library by language or category. Search cells by heading or text, enable spoken headings, toggle tap-to-play and delete selected items with confirmation. Numeric controls support direct input. Reset preferences without deleting notebooks or installed voices. Future updates are announced in the app.

Choose the ARM64 APK for recent Android phones or the universal APK for ARMv7 and x86-64 devices. Verify downloads against `SHA256SUMS.txt`. The AAB is a distribution bundle.

Word timing is approximate. Cold synthesis and rendering performance vary by device. The emulator did not meet the frame pacing goal. Secondary UI languages are incomplete. Review the model notices before redistribution. Extra voice packages are served from the voice-assets branch.
