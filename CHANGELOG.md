# VoxaGlass 0.2.0-alpha.1

Закрытая сборка для Android 8 и новее. Доступны 36 голосов с портретами, поиском и обновлением каталога с GitHub. Все пять моделей работают без сети. Синтез, хранение блокнотов и экспорт выполняются на устройстве.

[Сравнить голоса](https://github.com/buferu/VoxaGlass/blob/main/docs/CATALOG.md#встроенные-голоса) · [Снимки экранов и измерения](https://github.com/buferu/VoxaGlass/blob/main/docs/QA.md) · [Сообщить об ошибке](https://github.com/buferu/VoxaGlass/issues/new?template=android.yml)

### Что попробовать

- Откройте **Каталог → Тексты → Вечерний эфир**. Добавьте сценарий в блокноты и коснитесь слова во второй ячейке.
- Коснитесь портрета в плеере и выберите другого диктора. Чтение продолжится с текущего слова. Голоса, назначенные другим репликам, сохранятся.
- Создайте пустой блокнот. Добавьте реплики, нажмите на номер одной из них и выберите **Выбрать все → Изменить выбранные → Пауза после**. Задайте паузу с точностью до миллисекунды.
- Откройте скорость внизу экрана и выставьте **1,43×**. Размер шрифта и переход к реплике теперь в меню инструментов.
- В плеере выберите **Звук**. Сравните исходную запись с пресетом «Подкаст».
- Сохраните MP3 или вертикальный MP4. Для переноса проекта используйте ASUF.

### Какой файл скачать

| Файл | Назначение |
| --- | --- |
| ARM64 APK | Современные 64-битные телефоны Android |
| Universal APK | ARM64, ARMv7 и эмуляторы x86-64 |
| AAB | Пакет для сборки вариантов приложения, напрямую не устанавливается |
| SHA256SUMS.txt | Контрольные суммы трёх подписанных пакетов |

Оба APK содержат модели и устанавливаются без дополнительной загрузки голосов. Сборка для испытаний имеет идентификатор `app.voxaglass`. Отладочная версия `app.voxaglass.debug` хранит отдельную библиотеку. Проекты можно перенести через ASUF.

<details>
<summary>Проверка загрузки и подписи · Verify your download</summary>

Положите файлы рядом с `SHA256SUMS.txt` и [сверьте SHA-256](https://github.com/buferu/VoxaGlass/blob/main/docs/BUILD.md). У всех пакетов один сертификат подписи.

Signing certificate SHA-256

```text
7c2a481350518666a85ecb8afdb16b82e59c67955e05ed682dd29764742178d7
```

</details>

### Ограничения

Подсветка использует оценочные границы слов. При первом запуске голосу нужно время на подготовку. Проверка на эмуляторе не подтвердила целевую плавность. Основные сценарии доступны на русском и английском языках. Остальные языки покрывают первый экран и основную навигацию. В карточке «Руслана» указано ограничение коммерческого использования данных. [Источники](https://github.com/buferu/VoxaGlass/blob/main/docs/THIRD_PARTY.md) · [Объём версии](https://github.com/buferu/VoxaGlass/blob/main/docs/SCOPE.md) · [Проверки](https://github.com/buferu/VoxaGlass/blob/main/docs/QA.md)

---

## English

Private Android 8+ test build. The GitHub catalog includes 3 Russian and 33 English speaker profiles. Five models are bundled for offline use. Switch speakers during playback, start with a blank notebook or adjust pauses across multiple cells. Tap any word to start reading, edit individual lines, fine-tune the sound and export WAV, MP3, AAC, H.264 video, subtitles or a portable ASUF notebook.

Choose the ARM64 APK for recent Android phones or the universal APK for ARMv7 and x86-64 devices. Verify downloads against `SHA256SUMS.txt`. The AAB is a distribution bundle.

Word timing is approximate. Cold synthesis and rendering performance vary by device. The emulator did not meet the frame pacing goal. Secondary UI languages are incomplete. Review the model notices before redistribution. This build is intended for private testing.
