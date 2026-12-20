# Компоненты и источники

Сборка предназначена для внутренней проверки. Сторонние компоненты сохраняют условия своих авторов. Этот список не подтверждает права на коммерческую публикацию.

| Компонент | Источник и условия |
| --- | --- |
| Sherpa-ONNX 1.12.20 | [Библиотека и исходники](https://github.com/k2-fsa/sherpa-onnx/tree/v1.12.20), [Apache 2.0](../licenses/sherpa-onnx.txt) |
| ONNX Runtime | [Исходники](https://github.com/microsoft/onnxruntime), [MIT](../licenses/onnxruntime.txt) |
| eSpeak NG | [Исходники](https://github.com/espeak-ng/espeak-ng), [GPL](../licenses/espeak-ng.txt) |
| Jump3r 1.0.5 | [Исходники](https://repo.maven.apache.org/maven2/de/sciss/jump3r/1.0.5/jump3r-1.0.5-sources.jar), [LGPL 2.1+](../licenses/jump3r.txt) |
| AndroidX | [Android Open Source Project](https://android.googlesource.com/platform/frameworks/support/), Apache 2.0 |
| Google Fonts | [Manrope](../licenses/manrope.txt), [Literata](../licenses/literata.txt), [JetBrains Mono](../licenses/jetbrainsmono.txt), [Atkinson Hyperlegible](../licenses/atkinsonhyperlegible.txt) |

## Голоса

Модели Piper взяты из [набора Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models). Включены исходные карточки моделей. Ниже указаны сведения об исходных наборах данных из этих карточек.

| Голос | Модель | Данные |
| --- | --- | --- |
| Дмитрий | [ru_RU-dmitri](../licenses/ru_RU-dmitri.md) | OHF-Voice, CC0 |
| Денис | [ru_RU-denis](../licenses/ru_RU-denis.md) | OHF-Voice, CC0 |
| Руслан | [ru_RU-ruslan](../licenses/ru_RU-ruslan.md) | [RUSLAN](https://ruslan-corpus.github.io/), [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) |
| Clara | [en_US-ljspeech](../licenses/en_US-ljspeech.md) | [LJ Speech](https://keithito.com/LJ-Speech-Dataset/), public domain |
| Arthur | [en_US-libritts_r](../licenses/en_US-libritts_r.md) | [LibriTTS-R](https://www.openslr.org/141/), CC BY 4.0, speaker index 1 |

Имена в каталоге обозначают голоса приложения. Для Arthur и ещё 31 профиля используется одна модель LibriTTS-R и разные индексы дикторов. Профили, темп и смещение высоты перечислены в [bank.json](../catalog/studio/bank.json). Примеры синтезированы специально для каталога. Портреты собраны из оригинальных векторных контуров [Station](../scripts/portraits.cjs). PNG 640 × 640 входят в приложение и каталог.

Десять дополнительных русских голосов опубликованы [rraaww/ru_piper](https://huggingface.co/rraaww/ru_piper/tree/ba4a8c784ff536f71e4dd48bd6815092fb02cd65) под лицензией Apache 2.0. Веса сохранены. Для Sherpa добавлены метаданные ONNX и таблица токенов. Каждый пакет содержит источник и текст лицензии. Сопоставление названий с файлами есть в [voice_packs.py](../scripts/voice_packs.py). Для профиля «Апрель» в категории аниме использована модель april682. Голоса из этой группы экспериментальные. Файлы моделей не переименовывают авторов исходных записей. Контрольные суммы исходных пакетов находятся в [prepare.py](../scripts/prepare.py).
