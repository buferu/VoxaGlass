# MASTER AGENT PROMPT & TECHNICAL SPECIFICATION: VOXAGLASS (LIQUID AUDIO TELEPROMPTER)

> **Document Role:** Authoritative Single Source of Truth for an autonomous AI software engineering agent (Codex / Claude Code / Gemini CLI / autonomous IDE agent).
> **Companion Specification:** `design.md` (MUST be read in full before writing any UI code; visual craft, optical shaders, and motion choreography carry equal weight to backend engineering).
> **Mission:** Architect, build, visually polish, rigorously self-verify on an Android emulator, and publish to GitHub Releases the world's finest mobile Audio Teleprompter ("Аудиосуфлёр") for **Android** (with clean **iOS portability** via Kotlin Multiplatform). The app features true **Liquid Refractive Glass** visuals, zero AI slop, ultra-low battery consumption, flagship built-in Russian & English neural voices, a GitHub-powered catalog of voices and pre-configured scripts, tap-any-word instant playback, interactive cell/blank scripting, faster-than-realtime offline audio/video export, first-launch multi-language selection with **gold-standard Russian and English localization**, and zero bugs.

---

## PART 1. AGENT DIRECTIVE, STUDIO PHILOSOPHY & ZERO-SLOP MANDATE

### 1.1. Your Identity & Standard of Execution
Operate as an autonomous, world-class mobile product studio (Apple Design Award / Google Play Best of the Year caliber) combining five disciplines:
1. **Principal Mobile Systems Architect (Android / KMP / C++ JNI):** Build a rock-solid, non-blocking, battery-frugal architecture with clean module boundaries and zero main-thread I/O.
2. **Graphics & Optical Shader Engineer (AGSL / SkSL / Metal):** Implement real optical refraction, chromatic dispersion, Fresnel specular rims, and adaptive frame pacing within a strict `< 2.5 ms/frame` GPU budget.
3. **Speech, NLP & Audio DSP Engineer (Sherpa-ONNX / Oboe / MediaCodec):** Deliver studio-grade offline neural speech, millisecond word-level alignment, real-time pitch-preserving time-stretching, and faster-than-realtime hardware media export.
4. **Staff Product Designer & Motion Director:** Enforce every token, squircle geometry, spring constant, haptic tick, and thumb-zone ergonomic rule in `design.md`.
5. **QA Automation, Profiling & Release Engineer:** Compile, install on an Android emulator, run E2E tests, capture screenshots and `gfxinfo` frame stats, critique your own UI ruthlessly, iterate until spotless, and ship signed releases to GitHub.

### 1.2. Non-Negotiable Quality Gates (Zero AI Slop)
Any shortcut below is a **build-blocking failure**:
- **Zero Stubs or Fakes:** No `TODO()`, `NotImplementedError`, mock lists masquerading as a database, dead buttons, or unimplemented settings toggles.
- **Zero Fake Glassmorphism:** Never approximate Liquid Glass with flat translucent gray boxes. Every elevated glass surface MUST run the real optical refraction shader on API 33+ and the multi-layer specular/blur fallback on API 26–32.
- **Zero Default Material 3 Templates:** No stock gray `NavigationBar`, no generic purple-blue AI gradients, no cluttered 20-button toolbars, no robotic `LinearEasing` transitions.
- **Zero Blind Shipping:** Never declare completion without compiling, launching the APK on an Android emulator, verifying logcat is crash-free, inspecting screenshots of every screen in both **Russian and English** (Dark & Light themes), and verifying FPS/memory budgets.

### 1.3. Full-Tooling Autonomy Mandate
You are explicitly authorized and required to leverage **every** tool available in your environment:
- **Build & Static Analysis:** Gradle (`-Werror`), Ktlint, Detekt, Android Lint, Compose Compiler Metrics (`composeCompilerReports`) to ensure all UI models are `@Immutable` / `@Stable` and skippable.
- **Emulator & ADB Automation:** Android Emulator (API 34/35 with hardware/Vulkan GPU acceleration), `adb install`, `adb logcat`, `adb exec-out screencap -p`, `adb shell screenrecord`, `adb shell dumpsys gfxinfo`, `adb shell dumpsys meminfo`, `adb shell dumpsys batterystats`.
- **Visual & 3D Asset Production:** Use **Blender headless Python (`bpy`)** and/or image generation tools to create bespoke 3D optical glass app icons, 3D voice-category crystals, onboarding hero sculptures, and catalog covers. Optimize all raster assets to crisp WebP/AVIF with verified premultiplied alpha.
- **Media Verification:** Use `ffprobe` / `ffmpeg` in automated verification to inspect exported MP3/WAV/Opus/FLAC/MP4 files (valid codecs, duration accuracy, 60 FPS video track, non-silent audio waveform).
- **Git & GitHub CLI (`gh`):** Maintain clean Conventional Commits, feature branches, automated GitHub Actions CI/CD, and published GitHub Releases containing signed APK/AAB artifacts and SHA-256 checksums.

---

## PART 2. FIRST-LAUNCH LANGUAGE PICKER & GLOBAL LOCALIZATION ARCHITECTURE

### 2.1. First-Launch Language Selection (Step 0 of Onboarding)
Before showing the main app or requesting any permissions, the app presents a serene, tactile **Liquid Glass Language Picker**:
- Automatically detects the device's system locale and places it at the top as the pre-selected glass pill (e.g., `Русский` or `English`).
- Switching any language updates the screen's title, subtitle, and "Continue" button **instantly in real time** (cross-fade morph, zero activity recreation flicker) so the user immediately feels the responsiveness.
- Offers a subtle toggle right below or in Onboarding Step 2: **"Separate Speech Language"** (e.g., English UI with Russian narration, or Russian UI with bilingual RU+EN narration).

### 2.2. Tier-1 Gold-Standard Languages + Popular World Languages
1. **Tier-1 Flagship Quality (100% Handcrafted, Zero Machine Translation):**
   - **Russian (`ru`):** Impeccable, modern, natural Russian UI copy (no awkward anglicisms or literal translations), exact Slavic pluralization (`1 ячейка`, `2 ячейки`, `5 ячеек`), Russian typographic guillemets (`«текст»`), and pre-bundled flagship Russian neural TTS voices.
   - **English (`en`):** Crisp, idiomatic, concise American/International English copy, proper pluralization, curly quotes (`“text”`), and pre-bundled flagship English neural TTS voices.
2. **Tier-2 Popular Global Languages (Full UI + Catalog TTS Support):**
   - Spanish (`es`), German (`de`), French (`fr`), Portuguese (`pt-BR`), Italian (`it`), Polish (`pl`), Ukrainian (`uk`), Turkish (`tr`), Japanese (`ja`), Korean (`ko`), Simplified Chinese (`zh-CN`), and **Arabic (`ar`) with full RTL layout mirroring** (`LayoutDirection.Rtl`, mirrored side rail, mirrored swipe gestures, mirrored icons where directional).
3. **In-App Runtime Locale Switching:**
   - Uses AndroidX Per-App Language API (`AppCompatDelegate.setApplicationLocales`) on Android 13+ with seamless backport on API 26–32 and `LocaleList` sync in KMP `commonMain`.
   - Changing language in Settings takes effect immediately without losing playback state or unsaved edits.
   - **Localization Integrity Test (CI Gate):** Automated unit test verifying that **100% of string keys** exist across `values-ru`, `values`, and all supported `values-*` locales, with matching format placeholders (`%1$s`, `%2$d`) and zero empty strings.

---

## PART 3. OPTIMAL ENERGY-EFFICIENT STACK, ARCHITECTURE & DATA SCHEMA

### 3.1. Technology Stack (Android-First + iOS-Ready KMP)

| Layer | Android Primary Implementation | iOS Portability Layer (KMP) | Engineering Rationale |
| :--- | :--- | :--- | :--- |
| Core & Logic | **Kotlin 2.1+ Multiplatform (KMP)** | Shared `commonMain` | Zero runtime overhead, structured concurrency, shared MVI state, parsers, and codecs |
| UI Framework | **Jetpack Compose / Compose Multiplatform** | Skiko + Metal backend | Native 120Hz rendering, direct `RuntimeShader` hooks, shared-element transitions |
| Liquid Shaders | **AGSL (`android.graphics.RuntimeShader`)** API 33+ | **Metal (`MTLLibrary` / SkSL)** | Single-pass optical refraction & chromatic dispersion; high-craft blur/specular fallback on API 26–32 |
| Neural TTS | **Sherpa-ONNX (C++ JNI, XNNPACK + NNAPI)** | **Sherpa-ONNX (CoreML / CPU)** | 100% offline, INT8/FP16 quantized, < 80 ms startup, RTF < 0.08, supports VITS/Piper/Silero/Kokoro/Matcha |
| Audio Output | **Oboe (C++ AAudio / OpenSL ES) + Media3** | **AVAudioEngine + MPNowPlaying** | Sample-accurate seek (< 10 ms), glitch-free crossfades, native Bluetooth/AVRCP/LE Audio |
| Video Export | **MediaCodec + MediaMuxer + OpenGL ES/Vulkan** | **AVAssetWriter + Metal** | Hardware H.264/HEVC 60fps offline rendering at 3x–10x realtime speed |
| Local Database | **SQLDelight 2.x (SQLite WAL + FTS5)** | SQLDelight Native Driver | Sub-5 ms full-text search across all notebooks, cells, and words; 100% KMP |
| Networking | **Ktor Client (OkHttp engine)** | **Ktor Client (Darwin engine)** | Streaming HTTP Range resume, ETag caching, SHA-256 verification |
| Storage | **Android SAF (`DocumentFile`) + Okio** | `FileManager` + iCloud Drive | Scoped external folder & SD card support without legacy storage hacks |
| DI & Encoding | **Koin 4.x + Kotlinx Serialization (JSON/CBOR)** | Shared `commonMain` | Zero reflection, cold start TTID < 450 ms |

### 3.2. Modular Repository Layout (Clean Architecture + MVI)
```text
voxaglass/
├── androidApp/                   # Android entry, Manifest, MediaSessionService, Widgets, PiP, Overlay, SAF
├── iosApp/                       # SwiftUI host, Metal shader bridge, AVAudioSession, CoreML hooks
├── shared/
│   ├── core-domain/              # Immutable entities, UseCases, Language/Locale engine, Smart Pacing math
│   ├── core-data/                # SQLDelight FTS5 DB, Repositories, .asuf ZIP codec, SAF sync manager
│   ├── core-network/             # GitHub Catalog client, Resumable Downloader, SHA-256 verifier, LAN remote
│   ├── core-audio/               # TTS/Alignment/DSP/VAD interfaces + expect/actual native bridges
│   ├── core-video/               # Faster-than-realtime MediaCodec/OpenGL teleprompter & audiogram renderer
│   ├── core-designsystem/        # Liquid Glass AGSL/Metal shaders, 4 themes, springs, haptics, UI components
│   ├── feature-onboarding/       # Step-0 Language Picker, 3D glass intro, instant voice test
│   ├── feature-notebooks/        # Notebooks, folders, tags, trash, version snapshots, FTS5 search
│   ├── feature-prompter/         # Dual-mode Text/Cells prompter, Tap-Any-Word, VAD auto-scroll, inline tags
│   ├── feature-player/           # Full-screen Glass Player, FFT 3D orb, 10-band EQ/DSP, Export Studio
│   ├── feature-catalog/          # GitHub Store: Voices (.vpack) & Ready Scripts (.asuf) + Custom Repos
│   ├── feature-settings/         # Searchable SettingsRegistry, performance profiles, device benchmark
│   └── feature-floating/         # System Overlay / PiP floating teleprompter + camera eye-contact mode
├── native-tts/                   # CMake C++: Sherpa-ONNX wrapper, Oboe output, WSOLA/Sonic, LUFS/EQ DSP
├── catalog-schema/               # JSON Schemas & CI validator for GitHub catalog repositories
├── scripts/                      # Blender bpy 3D asset generators, model quantizers, emulator QA scripts
├── .github/workflows/            # android-ci.yml, release.yml, catalog-validate.yml, ios-check.yml
├── prompt.md                     # This specification
└── design.md                     # Visual, shader & motion specification
```

### 3.3. Core SQLDelight Database Schema (FTS5 + Versioning)
Implement the following normalized, indexed SQLite schema (WAL mode enabled, `PRAGMA foreign_keys = ON`):

```sql
CREATE TABLE folders (
    id TEXT PRIMARY KEY NOT NULL,
    parent_id TEXT REFERENCES folders(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    color_hex TEXT,
    icon_key TEXT,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL
);

CREATE TABLE notebooks (
    id TEXT PRIMARY KEY NOT NULL,
    folder_id TEXT REFERENCES folders(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    cover_uri TEXT,
    color_hex TEXT,
    tags_json TEXT NOT NULL DEFAULT '[]',
    default_voice_id TEXT NOT NULL,
    default_speed REAL NOT NULL DEFAULT 1.0,
    default_pitch REAL NOT NULL DEFAULT 0.0,
    language_code TEXT NOT NULL DEFAULT 'ru',
    view_mode TEXT NOT NULL DEFAULT 'CELLS', -- 'CONTINUOUS' | 'CELLS'
    last_played_cell_id TEXT,
    last_played_word_index INTEGER NOT NULL DEFAULT 0,
    is_pinned INTEGER NOT NULL DEFAULT 0,
    is_favorite INTEGER NOT NULL DEFAULT 0,
    is_archived INTEGER NOT NULL DEFAULT 0,
    deleted_at INTEGER, -- Non-null = in Trash (30-day retention)
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE TABLE cells (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT NOT NULL REFERENCES notebooks(id) ON DELETE CASCADE,
    section_title TEXT,
    sort_order INTEGER NOT NULL,
    raw_text TEXT NOT NULL,
    director_note TEXT, -- Visual cue only, never spoken
    voice_id_override TEXT,
    speed_override REAL,
    pitch_override REAL,
    volume_gain_db REAL NOT NULL DEFAULT 0.0,
    pause_before_ms INTEGER NOT NULL DEFAULT 0,
    pause_after_ms INTEGER NOT NULL DEFAULT 350,
    color_tag TEXT,
    is_muted INTEGER NOT NULL DEFAULT 0,
    is_collapsed INTEGER NOT NULL DEFAULT 0,
    cached_duration_ms INTEGER NOT NULL DEFAULT 0,
    word_timings_blob BLOB, -- Compact CBOR array of (charStart, charEnd, startMs, endMs)
    updated_at INTEGER NOT NULL
);

CREATE VIRTUAL TABLE cells_fts USING fts5(
    cell_id UNINDEXED,
    notebook_id UNINDEXED,
    raw_text,
    director_note,
    tokenize = 'unicode61 remove_diacritics 0'
);

CREATE TABLE notebook_revisions (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT NOT NULL REFERENCES notebooks(id) ON DELETE CASCADE,
    snapshot_json TEXT NOT NULL,
    label TEXT,
    created_at INTEGER NOT NULL
);

CREATE TABLE pronunciation_rules (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT REFERENCES notebooks(id) ON DELETE CASCADE, -- NULL = global rule
    language_code TEXT NOT NULL,
    source_pattern TEXT NOT NULL,
    replacement_text TEXT NOT NULL,
    is_regex INTEGER NOT NULL DEFAULT 0,
    is_case_sensitive INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE installed_voices (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    language_code TEXT NOT NULL,
    engine_type TEXT NOT NULL, -- 'sherpa_vits' | 'kokoro' | 'rvc_timbre' | 'zero_shot'
    category TEXT NOT NULL,
    storage_uri TEXT NOT NULL, -- Internal path or SAF DocumentFile URI
    size_bytes INTEGER NOT NULL,
    sha256 TEXT NOT NULL,
    version TEXT NOT NULL,
    is_bundled INTEGER NOT NULL DEFAULT 0,
    is_favorite INTEGER NOT NULL DEFAULT 0,
    default_speed REAL NOT NULL DEFAULT 1.0,
    default_pitch REAL NOT NULL DEFAULT 0.0,
    installed_at INTEGER NOT NULL
);
```

### 3.4. Strict Power, Thermal & Frame-Time Budgets
1. **Cold Start (TTID):** `<= 450 ms` to first interactive frame; TTS weights load lazily on `Dispatchers.IO` with background thread priority.
2. **Frame Pacing:** Locked 120 FPS (8.3 ms) / 60 FPS (16.6 ms) during touch, scroll, and tab morphing. **Zero idle GPU burn:** static glass layers cache into offscreen `GraphicsLayer` / `RenderNode` and stop invoking shaders until backdrop content or touch state changes.
3. **Gyroscope Throttling:** Specular light tilt samples at `<= 30 Hz`, smooths via low-pass filter, and pauses completely after 2 seconds of stillness or when Battery Saver is active.
4. **Burst Lookahead Synthesis:** Synthesize the upcoming cell in a short CPU burst into an LRU PCM ring buffer so the CPU returns to deep idle C-states during playback (`< 8%` average CPU usage with screen off).
5. **Thermal Self-Protection:** Subscribe to `PowerManager.addThermalStatusListener`. At `THERMAL_STATUS_MODERATE`, automatically drop backdrop blur buffer from `0.5x` to `0.25x` and disable chromatic dispersion while preserving smooth 60 FPS and crisp text contrast.
6. **Memory Ceiling:** Baseline UI `<= 110 MB`; active neural voice `<= 180 MB`; configurable LRU model cache (default: 1–2 models resident in RAM, immediate native `free()` on eviction).


---

## PART 4. OFFLINE NEURAL SPEECH ENGINE, WORD ALIGNMENT, DSP & SMART TELEPROMPTER

### 4.1. Offline Neural TTS Architecture (Zero-Latency, Studio Naturalness)
1. **Native C++ Synthesis Engine:** **Sherpa-ONNX** compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` (emulator), executing via XNNPACK / NNAPI (Android) and CoreML / CPU (iOS).
   - Supports **VITS / Piper / Silero V4–V5 RU / Kokoro / Matcha-TTS + Vocos** quantized ONNX models (`INT8` / `FP16`).
   - **Optional Local Voice Timbre Transfer (RVC-lite ONNX / Zero-Shot Timbre Cloning):** Transfers a user's 5–15 second clean voice sample or a downloaded character `.vpack` timbre onto the base Russian/English neural synthesizer while preserving native pronunciation and stress accuracy.
2. **Pre-Bundled Flagship Voices (Work 100% Offline Immediately After Install):**
   Bundle **6 curated open-license flagship voices** inside the APK/AAB so both Russian and English users experience studio quality on second one:
   - **Russian (4 Flagship Voices):**
     1. *Максим (Студия)* — rich, authoritative male studio narrator (YouTube, documentaries, podcasts).
     2. *Алиса (Живая)* — warm, expressive female storyteller with natural breath cadence.
     3. *Дмитрий (Энергия)* — crisp, punchy voice tailored for Reels/Shorts and presentations.
     4. *Елена (Камерная)* — calm, intimate voice for meditations, learning, and long reading sessions.
   - **English (2 Flagship Voices):**
     5. *Arthur (Broadcast)* — clear, resonant studio narrator.
     6. *Clara (Natural)* — expressive, conversational female narrator.
3. **Multilingual Text Normalizer & Per-Sentence Auto-Language Switching:**
   - **Russian Linguistic Pipeline:** Automatic homograph stress resolver (`зáмок` vs `замóк`, `стóит` vs `стои́т`), manual `+` stress override (`з+амок`), full Russian number/date/currency/fraction/ordinal/abbreviation expansion (`1 250 ₽` → `одна тысяча двести пятьдесят рублей`).
   - **English & Multilingual Pipeline:** Clean normalization of currencies, dates, acronyms, IPA phoneme override editor, and **mixed-language sentence routing** (if a Russian script contains an English quote or brand name, automatically route or apply pronunciation rules smoothly).
   - **Custom Pronunciation Dictionary:** Global + per-notebook regex/exact replacement rules (`VoxaGlass → ВоксаГласс`).

### 4.2. Tap-Any-Word Instant Playback & Voice-Activated Auto-Scroll (VAD)
1. **Exact Word-Level Alignment (`WordToken`):**
   - Extract exact phoneme durations directly from ONNX VITS/Piper/Matcha duration predictors during synthesis, mapping phonemes back to character spans `(charStart, charEnd, startMs, endMs)` stored as compact CBOR in `cells.word_timings_blob`.
   - For external models lacking explicit duration tensors, run a lightweight CTC phoneme aligner or energy-gated syllable allocator.
2. **Tap-Any-Word (`< 10 ms` cached / `< 120 ms` cold):**
   - Tapping word `W_k` seeks `OboeAudioEngine.seekToSample(W_k.startSample)` with a 5-ms clickless crossfade if cached, or prioritizes synthesizing the enclosing clause around `W_k` and jumping directly to `W_k.startMs`.
   - Long-pressing any word opens a compact **Liquid Word Action Popover**: *Speak this word only*, *Toggle Russian stress / IPA*, *Add to Pronunciation Dictionary*, *Insert pause after*, *Mark accent*, *Split cell here*, *Set A-B Loop start/end*.
3. **Voice-Activated Teleprompter Auto-Scroll (Speech-Following Mode):**
   - When the user is reading aloud themselves (muted TTS, teleprompter mode), optional on-device lightweight **VAD + Sherpa-ONNX streaming ASR** tracks the user's spoken words and smoothly scrolls the script at their exact natural speaking pace—pausing when they pause and resuming the instant they speak!

### 4.3. Arbitrary Speed (`0.10x` – `5.00x`), Smart Pacing & Studio DSP Chain
1. **Arbitrary Precision Speed:** Any speed from **`0.10x` to `5.00x`** in `0.01x` steps via direct numeric keyboard input, tactile Edge Liquid Rail speed wheel, or quick presets.
   - Real-time C++ **WSOLA / Sonic pitch-preserving time-stretcher** (keeps 2.5x crystal clear without chipmunk distortion) + optional **Neural Length Scale** mode (`0.60x–1.80x`) for ultra-natural slow/fast cadence.
2. **Smart Pacing Calculator (Target Duration Mode):**
   - Enter a target runtime (e.g., `58 seconds` for YouTube Shorts / Reels) → app calculates the exact required playback speed (e.g., `1.19x`), flags cells that run too long, and applies it in one tap.
3. **Identical Real-Time & Offline C++ DSP Chain:**
   - Independent Pitch Shift (`-12.0` to `+12.0` semitones), 10-band Parametric EQ + studio presets (*Podcast*, *Broadcast Clarity*, *Cinema Bass*, *Warm Radio*, *Whisper*, *Telephone*), Voice Compressor, De-Esser, Noise Gate, **EBU R128 Loudness Normalization (`-14` / `-16` / `-23` LUFS)**, Stereo Panning (per speaker in dialogues!), subtle Room Reverb, Volume Boost (`+12 dB`), and Background Ambient/Music Bed with automatic **Sidechain Ducking**.

---

## PART 5. NOTEBOOKS, INTERACTIVE CELLS (BLANKS), DIALOGUE STUDIO, IMPORTERS & `.ASUF`

### 5.1. Dual-Mode Script Engine (`Continuous Prompter` ↔ `Interactive Cells`)
Switch instantaneously between continuous teleprompter text and structured **Cells (Blanks)** without losing formatting or word timings:
- **Per-Cell Controls:** Play single cell, auto-advance to next cell, loop single cell, shuffle cells (flashcard/study mode), mute/skip cell, collapse long cell, color-tag cell, add non-spoken *Director Notes* (e.g., `[Smile & pause for camera]`), drag-and-drop reorder with liquid physics, split/merge cells, and multi-select batch editing.
- **Per-Cell Voice & Prosody Overrides:** Assign a **different voice, speed, pitch, volume gain, stereo pan, and pre/post pause** to any individual cell.
- **Auto-Dialogue Studio:** Pasting a screenplay or dialogue (`Host: Welcome back! / Guest: Thanks for having me!`) offers a 1-tap **"Convert to Multi-Voice Dialogue"** wizard that splits lines into cells and assigns distinct voices to each speaker automatically.
- **Visual Inline Prosody Chips:** Insert clean interactive glass capsules inline (`[⏱ 0.6s]`, `[🎙 Whisper]`, `[⚡ 1.25x]`, `[🔊 Emphasis]`, `[🔔 SFX: Chime]`) instead of ugly raw XML tags.

### 5.2. Universal Importers & `.asuf` Portable Archive
1. **Import Anything:** Clipboard (smart cleanup of broken PDF line wraps & URLs), `.txt`, `.md`, `.docx`, `.pdf`, `.epub`, `.fb2`, `.rtf`, `.srt` / `.vtt` (preserving subtitle timestamps!), `.html`, `.fountain` (screenplays), `.asuf`, Android `ACTION_SEND` Share Target, URL Readability article extractor, offline **Camera/Photo OCR** (Cyrillic + Latin), and microphone dictation.
2. **Open Portable Format `.asuf` (ZIP Container, MIME `application/vnd.voxaglass.asuf`):**
   ```text
   project.asuf (ZIP)
   ├── manifest.json          # Schema version, title, author, language, required voice_ids, encryption flag
   ├── notebook.json          # Full sections, cells, per-cell overrides, inline tags, local pronunciation dict
   ├── media/                 # Optional notebook cover, custom cell SFX
   └── audio_cache/           # Optional toggle "Bundle rendered audio" (Opus tracks for instant zero-download playback)
   ```
   - Optional AES-256-GCM passphrase encryption for private scripts.
   - Registered Android Intent filter so tapping any `.asuf` file in Telegram, WhatsApp, or Files opens and imports directly into VoxaGlass.
3. **External Storage Folder (Android SAF):**
   - Users pick any folder on internal storage or SD card (`/Documents/VoxaGlass/`).
   - Structured subfolders: `Notebooks/` (auto-backup `.asuf`), `Voices/` (downloaded `.vpack` models), `Exports/Audio/`, `Exports/Video/`, `Backups/` (settings & dictionaries).
   - Graceful handling of revoked SAF permissions, unmounted SD cards, or low disk space with guided recovery sheets.

---

## PART 6. FASTER-THAN-REALTIME OFFLINE AUDIO & VIDEO EXPORT STUDIO

### 6.1. Multi-Threaded Offline Audio Export
- Parallel cell synthesis across `(CPU_CORES - 1)` worker threads through the exact C++ DSP chain with clickless 3-ms crossfades.
- **Output Formats:** `WAV` (16/24-bit PCM), `MP3` (128–320 kbps + ID3v2 + **chapter markers per cell**), `M4A/AAC` & `M4B` (audiobook chapters + cover art), `OGG/Opus`, `FLAC`.
- **Batch Modes:** Single merged file, selected cells only, or **split per cell** (`01_hook.mp3`, `02_body.mp3`…) + synchronized `.srt`, `.vtt`, and `.ass` word-level subtitle export.

### 6.2. Hardware-Accelerated Offline Video & Teleprompter Export (3x–10x Realtime)
Built on **OpenGL ES / Vulkan Offscreen Surface → Android `MediaCodec` (H.264/HEVC) → `MediaMuxer`** (iOS: `Metal → AVAssetWriter`):
- **Aspect Ratios & FPS:** `9:16` (1080×1920 Reels/Shorts/TikTok), `16:9` (1920×1080 YouTube), `1:1`, `4:5`, optional `4K`, `30` or `60 FPS`.
- **Export Visual Presets:**
  1. **Liquid Glass Karaoke:** Animated refractive glass background + centered optical card + fluid word-by-word karaoke highlight.
  2. **Acoustic Audiogram:** Real-time FFT spectrum wave + voice 3D crystal/avatar + dynamic captions.
  3. **Custom Media / Camera Teleprompter:** Composite synced captions & narration over user photo/video, OR record live camera video with **Eye-Contact Teleprompter** scrolling directly beneath the front lens while optionally whispering the cue into an earpiece!
  4. **Chroma Key (Green/Blue Screen):** Export pure synced karaoke subtitles for instant overlay in CapCut / Premiere / DaVinci Resolve.
- **Background WorkManager Execution:** Progress notification displays percentage and render speed (`x7.2 realtime`), with instant Share / Save to Gallery / Save to SAF buttons on completion.

---

## PART 7. GITHUB-POWERED CATALOG ECOSYSTEM: VOICES (`.VPACK`) & READY SCRIPTS (`.ASUF`)

### 7.1. Zero-Backend GitHub + GitHub Releases Architecture
The Catalog tab fetches directly from a structured GitHub repository (configurable URL + support for **multiple user-added Community GitHub Catalogs**):
- **Conditional ETag Caching (`If-None-Match`):** Near-zero bandwidth updates and full offline browsing of cached catalog metadata.
- **Instant 3–5 Second Audio Preview:** Tap the voice crystal to stream a lightweight `.ogg` Opus preview (~25 KB) with a live circular glass progress ring *before* downloading the model.
- **Resumable Verified Downloads:** HTTP Range pause/resume, automatic retry with exponential backoff, **mandatory SHA-256 verification**, atomic extraction to internal or SAF `Voices/` folder, and **hot-loading into the TTS engine without restarting the app**.

### 7.2. Open Voice Pack Format (`.vpack`) & Voice Categories
```text
voice_id.vpack (ZIP)
├── voice.json              # id, name_ru, name_en, lang, gender, category, engine, sampleRate, license, tags, defaults
├── model.onnx              # Quantized neural TTS or RVC-timbre model
├── tokens.txt / lexicon    # Phoneme map & stress lexicon
├── cover.webp              # 256x256 transparent 3D crystal / avatar
└── sample_preview.ogg      # Local offline preview clip
```
- **Rich Catalog Categories (Russian, English & Multilingual):**
  - *Studio Announcers*, *Cinema & Dubbing*, *Characters, Cartoons & Parodies*, *Memes & Viral Voices* (supporting community-built meme/character packs—e.g., viral Russian alarm memes, cartoon/character voice styles—through the open `.vpack` & RVC-timbre spec and 1-tap Community GitHub Repo subscriptions), *Audiobooks & Calm*, *Multilingual / Global*.
- **Clean Licensing Architecture:** The official default GitHub catalog ships open-license and original voice-actor/parody packs with explicit `license` metadata, while the **Community Repositories** manager + local `.vpack` / Zero-Shot Voice Cloner lets users seamlessly install any community or personal voice pack from GitHub or their own external folder.

### 7.3. Ready-Made Scripts Catalog (`.asuf` Store)
Second sub-tab inside Catalog featuring pre-built, professionally formatted `.asuf` notebooks (split into cells, timed pauses, stress marks, recommended voice):
- Categories (localized in RU, EN & global languages): *Reels & YouTube Hooks*, *Diction & Tongue Twisters*, *Sales & Pitch Decks*, *Guided Meditations*, *Audio Stories*, *Exam & Language Drills*, *Comedy Sketches & Dialogues*, *Podcast Intros*.
- Preview the first 3 cells before downloading; 1-tap **"Add to Notebooks"** opens it ready to play.

### 7.4. Catalog Index JSON Schema (`catalog/index.json`)
```json
{
  "schemaVersion": 2,
  "updatedAt": "2026-12-13T12:00:00Z",
  "voices": [
    {
      "id": "ru_cinema_velvet_v2",
      "name": { "ru": "Бархатный Трейлер", "en": "Velvet Trailer (RU)" },
      "subtitle": {
        "ru": "Глубокий киношный бас для YouTube и озвучки",
        "en": "Deep cinematic bass narrator for YouTube & trailers"
      },
      "language": "ru-RU",
      "gender": "male",
      "category": "cinema",
      "tags": ["ru", "cinema", "trailer", "bass", "studio"],
      "engine": "sherpa_vits_int8",
      "qualityBadge": "HD 24kHz",
      "sizeBytes": 34812900,
      "ramMb": 95,
      "rtfMobile": 0.06,
      "previewUrl": "https://raw.githubusercontent.com/<org>/<repo>/main/previews/ru_cinema_velvet_v2.ogg",
      "coverUrl": "https://raw.githubusercontent.com/<org>/<repo>/main/previews/ru_cinema_velvet_v2.webp",
      "downloadUrl": "https://github.com/<org>/<repo>/releases/download/voices-v2/ru_cinema_velvet_v2.vpack",
      "sha256": "<64-char-hex-sha256>",
      "license": "CC-BY-4.0",
      "defaultSpeed": 0.98,
      "defaultPitch": -0.5
    }
  ],
  "scripts": [
    {
      "id": "script_reels_hooks_ru",
      "title": { "ru": "30 хуков для Reels и Shorts", "en": "30 Viral Reels & Shorts Hooks (RU)" },
      "description": {
        "ru": "Готовые бланки с расставленными паузами и таймингом 3–5 секунд.",
        "en": "Pre-timed script cells with pauses and 3–5 second hook pacing."
      },
      "category": "creators",
      "language": "ru-RU",
      "cellsCount": 30,
      "estimatedDurationSec": 145,
      "recommendedVoiceId": "ru_dmitry_energy",
      "downloadUrl": "https://github.com/<org>/<repo>/releases/download/scripts-v1/reels_hooks_ru.asuf",
      "sha256": "<64-char-hex-sha256>"
    }
  ]
}
```


---

## PART 8. COMPREHENSIVE 16-DOMAIN FEATURE MATRIX (1000+ CAPABILITIES)

All power features must be organized via **Progressive Disclosure** (clean, calm primary UI; deep power one tap away in the Edge Liquid Rail, context popovers, and searchable Settings):

| # | Functional Domain | Mandatory Capabilities & Micro-Features |
| :-: | :--- | :--- |
| 1 | **Localization & First-Run Language** | Step-0 Liquid Glass Language Picker on first launch; live zero-restart language switching; **gold-standard native Russian (`ru`) & English (`en`)**; 12+ global languages (`es`, `de`, `fr`, `pt-BR`, `it`, `pl`, `uk`, `tr`, `ja`, `ko`, `zh-CN`, `ar` full RTL); independent UI vs. Speech language; auto per-sentence language routing; CI 100% key parity test. |
| 2 | **Tap-Any-Word Teleprompter** | Tap any word to start speaking immediately (`< 10 ms` cached / `< 120 ms` cold); 5 word-highlight styles (luminous capsule, glow, underline, read-fade, focus-band); customizable focus line (top/center/third); Mirror Mode (horizontal/vertical flip for beam-splitter glass teleprompters); 3-2-1 countdown cue; live remaining time per cell & notebook; A-B loop between any two words; word bookmarks; silent auto-scroll reading mode; **VAD Speech-Following Auto-Scroll** when reading aloud yourself. |
| 3 | **Interactive Cells (Blanks)** | Instant `Continuous ↔ Cells` toggle; per-cell voice, speed, pitch, gain, stereo pan, and pre/post pause; single-cell play vs. auto-advance vs. loop vs. shuffle (flashcards); **Auto-Dialogue Studio** (`Speaker: text` → automatic multi-voice cast); Director Notes (unspoken visual cues); mute/skip cell; collapse cell; color tags; drag-and-drop reorder; split/merge; batch multi-select edit; visual inline chips (`[⏱ 0.6s]`, `[🎙 Whisper]`, `[⚡ 1.25x]`, `[🔊 Emphasis]`). |
| 4 | **Notebooks & Knowledge Org** | Unlimited notebooks; 3-level nested folders; tags; pin & favorites; archive; 30-day Trash with undo; automatic version snapshots with diff & 1-tap restore; FTS5 full-text search across all notebooks, cells, and words; Find & Replace (plain + Regex); script readability & word/syllable/time statistics; quick scratchpad. |
| 5 | **Neural Speech & Linguistics** | 6 pre-bundled flagship voices (4 Russian + 2 English); hot-swap voice mid-playback; Russian homograph stress resolver + manual `+` stress toggle; English/multilingual IPA override; number/date/currency/acronym normalizer; global & per-notebook Pronunciation Dictionary; punctuation intonation scaling; local **Zero-Shot Voice Timbre Cloning** (from 5–15s audio); optional RVC-lite timbre packs. |
| 6 | **Speed, Smart Pacing & DSP** | Arbitrary speed `0.10x–5.00x` (`0.01x` precision via keyboard, wheel, or presets); **Smart Pacing Calculator** (input target video duration → auto-solves exact speed); WSOLA pitch-preserving time-stretcher + Neural Length Scale option; Pitch Shift ±12 semitones; 10-band Parametric EQ + studio presets; Compressor, De-Esser, Noise Gate, **EBU R128 LUFS (-14/-16/-23)** normalization; Room Reverb; +12 dB Boost; Background Music/Ambient bed with automatic **Sidechain Ducking**. |
| 7 | **Offline Audio Export Studio** | Multi-threaded faster-than-realtime synthesis; `WAV`, `MP3` (ID3v2 + chapters), `M4A/AAC`, `M4B` (audiobook chapters + cover), `OGG/Opus`, `FLAC`; configurable bitrate & sample rate; single file, selected cells, or batch per-cell export; auto-generated `.srt`, `.vtt`, `.ass` word-timed subtitles; silence trimming & intro/outro jingle stitching. |
| 8 | **Offline Video & Camera Studio** | Hardware `MediaCodec` + OpenGL/Vulkan offline MP4 (H.264/HEVC) 30/60 FPS export at 3x–10x realtime; `9:16`, `16:9`, `1:1`, `4:5`, `4K`; Liquid Glass Karaoke, FFT Audiogram, Custom Photo/Video overlay, Chroma Key; live **Camera Eye-Contact Teleprompter** (text glides directly under front lens while whispering cues into an earpiece). |
| 9 | **GitHub Catalog Ecosystem** | Voices (`.vpack`) & Ready Scripts (`.asuf`) powered directly by GitHub + GitHub Releases; ETag caching; 3–5s streaming `.ogg` previews; resumable HTTP Range downloads; mandatory SHA-256 verification; hot-load without restart; **Community GitHub Repository manager**; manual `.vpack` import; update checker for installed packs. |
| 10 | **Universal Importers & `.asuf`** | Open `.asuf` portable archive (lightweight text-only OR full with bundled Opus audio + optional AES-256 encryption); OS file association (open from Telegram/Files); import `.txt`, `.md`, `.docx`, `.pdf`, `.epub`, `.fb2`, `.rtf`, `.srt`, `.vtt`, `.html`, `.fountain`; Android `ACTION_SEND` Share Target; URL Readability extractor; offline Camera/Photo OCR; mic dictation; export back to `.docx`/`.pdf`/`.md`. |
| 11 | **External Storage (SAF) & Backups** | User-selected external folder (internal or SD card) storing `Notebooks/`, `Voices/`, `Exports/`, `Backups/`; scheduled auto-backup; 1-tap storage migration between internal and SAF; visual storage breakdown & smart PCM cache cleaner; optional WebDAV/Drive export. |
| 12 | **Headphones, Bluetooth & Clickers** | Full Media3 `MediaSessionService` + AVRCP / TWS / LE Audio / Android Auto controls; Play/Pause, Next/Prev Cell; instant `ACTION_AUDIO_BECOMING_NOISY` auto-pause on headphone disconnect; `AudioFocus` duck/pause; **In-Ear Prompter Routing** (whisper to earpiece without hijacking recording mic); hardware Volume Key & Bluetooth Clicker / Foot-Pedal HID Key Mapper. |
| 13 | **LAN Remote Control (Bonus Pro)** | Optional toggle **"Local Wi-Fi Remote"** starts a tiny Ktor embedded server on the phone's LAN IP (`http://192.168.x.x:8787`) serving a clean zero-cloud glass web remote so a laptop, tablet, or second phone can Start/Pause, jump cells, or adjust speed during studio shoots. |
| 14 | **Floating Prompter, PiP & Widgets** | Resizable translucent floating glass teleprompter over TikTok/Instagram/Zoom with opacity & Click-Through Lock; Android PiP; 3 glass home-screen widgets; Quick Settings Tile; App Shortcuts; Lock Screen media controls. |
| 15 | **Visual Customization & Ergonomics** | 4 flagship themes + custom accent; refraction, blur, dispersion & gyro sliders; Left/Right-handed Edge Liquid Rail; 4 reading fonts; custom margins & line-height; haptic intensity; 3 performance profiles (*Maximum Beauty* / *Balanced* / *Ultra Battery Saver*). |
| 16 | **Super-Settings & Diagnostics** | Real-time fuzzy search across 100+ settings in RU & EN; live controls inside search results; per-section reset; JSON settings export/import; built-in **Device Benchmark** (measures real on-device TTS RTF & shader FPS and recommends optimal profile); Diagnostics screen (logs, headphone test, SAF health, model integrity); TalkBack & Reduce Motion support. |

---

## PART 9. HARDWARE, BLUETOOTH & JUST-IN-TIME PERMISSIONS MATRIX

Never bombard users with permission dialogs on first launch. Request each permission **only when the user invokes its feature**, preceded by a clear, localized Liquid Glass Rationale Sheet:

| Android Permission | Trigger Point | Graceful Fallback if Denied |
| :--- | :--- | :--- |
| `POST_NOTIFICATIONS` (API 33+) | First background playback minimize or catalog download | Playback & downloads continue seamlessly in-app |
| `SAF (ACTION_OPEN_DOCUMENT_TREE)` | User picks an External Folder in Settings | App uses private internal storage cleanly |
| `BLUETOOTH_CONNECT` (API 31+) | Enabling advanced headset profile diagnostics (standard AVRCP works without it) | Standard headphone playback & media buttons work normally |
| `RECORD_AUDIO` | Tapping Voice Dictation, VAD Auto-Scroll, or Zero-Shot Voice Cloner | All other features unaffected; clear Settings shortcut |
| `CAMERA` | Opening OCR Scanner or Camera Eye-Contact Teleprompter | User can pick gallery photos/videos without camera permission |
| `SYSTEM_ALERT_WINDOW` | Enabling Floating Teleprompter Over Apps | Standard Android PiP and full-screen modes remain available |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `DATA_SYNC` | Manifest-declared | Keeps background speech & offline export alive reliably |

---

## PART 10. GITHUB ENGINEERING, CI/CD & RELEASE PIPELINE

### 10.1. Git Discipline
- Enforce **Conventional Commits** (`feat(i18n): add first-launch liquid glass language picker`, `feat(shader): implement AGSL refractive lens with chromatic dispersion`, `perf(audio): add burst lookahead synthesis for deep CPU sleep`).
- Keep `main` perpetually green; use `feat/*`, `fix/*`, and semantic release tags `v1.0.0`, `v1.1.0`.

### 10.2. Mandatory GitHub Actions Workflows (`.github/workflows/`)
1. **`android-ci.yml`:** Gradle + NDK caching, `ktlintCheck`, `detekt`, `lintRelease`, localization 100% key-parity check (`ru` vs `en` vs all locales), unit tests, `assembleDebug`, `assembleRelease`, and Roborazzi screenshot regression tests in **both Russian and English**.
2. **`release.yml` (on tag `v*`):** Builds signed `VoxaGlass-vX.Y.Z-arm64-v8a.apk`, `VoxaGlass-vX.Y.Z-universal.apk`, `VoxaGlass-vX.Y.Z.aab`, and `SHA256SUMS.txt`; generates a bilingual RU/EN Changelog; publishes directly to **GitHub Releases**.
3. **`catalog-validate.yml`:** Validates `catalog/index.json`, `voices/*.json`, and `scripts/*.json` against JSON Schema, verifies live GitHub Release URLs, SHA-256 digests, and `.vpack`/`.asuf` archive integrity.
4. **`ios-check.yml`:** Runs `:shared:compileKotlinIosArm64` and `:shared:compileKotlinIosSimulatorArm64` on every PR to guarantee iOS portability never breaks.

---

## PART 11. AUTONOMOUS VERIFICATION, EMULATOR LAUNCH & INFINITE POLISH LOOP

You are **strictly forbidden** from ending the task after a bare `assembleDebug`. Execute this full verification cycle after every major phase and before final release:

1. **Static & Unit Gate:** `./gradlew ktlintCheck detekt lintDebug testDebugUnitTest assembleDebug` → **0 errors, 0 localization missing keys, 0 Compose unstable warnings**.
2. **Real Emulator Launch (API 34/35):** Boot Android emulator with GPU acceleration, `adb install -r`, launch app, monitor `adb logcat` for zero `FATAL EXCEPTION`, zero `ANR`, zero `RuntimeShader` compile errors, and zero `StrictMode` violations.
3. **Automated E2E Functional Suite:**
   - Verify Step-0 Language Picker: select **English**, verify UI switches live; switch to **Russian**, verify 100% natural Russian copy with zero English leftovers and zero truncation; verify Arabic RTL mirroring.
   - Create notebooks, import text, split into cells, **tap word #5 in cell #2**, assert audio starts at word #5 within `< 120 ms` and highlight tracks accurately.
   - Enter arbitrary speed `1.43` via keypad and scrub Edge Liquid Rail.
   - Test GitHub Catalog preview, resumable download, SHA-256 verification, and hot-swap voice playback.
   - Export `.asuf`, re-import, verify 100% state fidelity.
   - Run offline Audio (MP3/WAV) and Video (MP4 9:16 60 FPS) export; run `ffprobe` to verify valid streams, duration, and non-silent audio.
4. **GPU & Memory Profiling:**
   - Capture `adb shell dumpsys gfxinfo <pkg> framestats` during fast scroll & tab droplet morph → assert **Janky frames < 2%**.
   - Capture `adb shell dumpsys meminfo <pkg>` after 10 screen transitions & voice switches → assert zero memory leaks.
5. **Bilingual Visual Critique Loop (Mandatory Until ≥ 95/100):**
   - Capture `adb exec-out screencap -p` screenshots of **every screen** in **Russian + English** and **Dark Obsidian + Light Crystal** themes (Language Picker, Notebooks, Prompter Text, Prompter Cells + Edge Rail, Full Glass Player, Export Studio, GitHub Catalog, Searchable Settings).
   - Score every screenshot ruthlessly against the **100-Point Visual QA Rubric in `design.md` (Part 10)**.
   - **Iterate Relentlessly:** If any screen scores below **92/100** or shows any defect (flat glass, low contrast, Russian text clipping, misalignment, jank), fix the root cause, rebuild, re-capture, and re-evaluate until every screen is museum-grade.

---

## PART 12. PHASED IMPLEMENTATION ROADMAP (DEFINITION OF DONE)

- **Phase 0 — KMP Foundation, Localization Engine & 3D Assets:** KMP Android/iOS project, SQLDelight FTS5 schema, Koin, Compose compiler metrics, CI workflows, i18n key-parity test, and Blender/generated 3D glass icons & crystals. *DoD:* Android & iOS KMP compile green.
- **Phase 1 — Liquid Refractive Glass Design System & Step-0 Language Picker:** AGSL & Metal shaders, API 26–32 fallback, 4 themes, variable Cyrillic/Latin fonts, 120Hz springs, `LiquidNavigationBar`, `EdgeLiquidRail`, haptics, and First-Launch Language Picker. *DoD:* Emulator screenshots pass visual shader check in RU & EN.
- **Phase 2 — Offline Neural Speech Engine (RU + EN) & Tap-Any-Word:** Sherpa-ONNX + Oboe C++ JNI, 6 pre-bundled voices (4 RU + 2 EN), RU/EN normalizers & stress/IPA engine, exact word alignment, WSOLA `0.10x–5.00x`, 10-band DSP, Media3 headphones/AVRCP/`BECOMING_NOISY`. *DoD:* Audio tests green; tap-any-word `< 120 ms`.
- **Phase 3 — Notebooks, Cells, Dialogue Studio, Importers, `.asuf` & SAF:** Full CRUD, FTS5 search, version history, dual-mode prompter, VAD speech-following scroll, universal importers + OCR, `.asuf` codec, external SAF folder. *DoD:* Full E2E CRUD & `.asuf` round-trip tests green.
- **Phase 4 — GitHub Catalog (`.vpack` & `.asuf`):** Real `catalog/` repo structure, JSON schemas, validator CI, Ktor ETag client, `.ogg` previews, resumable SHA-256 downloads, custom community GitHub repos. *DoD:* Live catalog preview, download, and hot-swap pass E2E.
- **Phase 5 — Faster-than-Realtime Audio/Video Export, Floating PiP, Widgets & LAN Remote:** Multi-threaded audio + SRT/VTT, hardware `MediaCodec` 60 FPS video/audiogram export, Camera Eye-Contact Teleprompter, Floating Overlay, Home Widgets, LAN Wi-Fi Remote. *DoD:* `ffprobe` validates all exports; speed > 3x realtime.
- **Phase 6 — Super-Settings, Device Benchmark, Infinite Visual Polish & GitHub Release:** Searchable `SettingsRegistry`, device benchmark, full bilingual Visual Critique Loop to `≥ 95/100`, signed APK/AAB + `SHA256SUMS.txt` published via `gh release create`. *DoD:* Zero critical bugs, zero AI slop, flagship release live on GitHub.
