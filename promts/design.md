# MASTER DESIGN, SHADER & MOTION SPECIFICATION: VOXAGLASS (LIQUID REFRACTIVE GLASS)

> **Document Role:** Mandatory visual, optical shader, motion choreography, and ergonomics specification for the autonomous AI engineering agent.
> **Non-Negotiable Rule:** If the rendered app looks "acceptable, like a typical Android app," it has **FAILED**. Every screen must feel like a precision-machined physical object of liquid refractive glass—effortless, calm, fluid at 120 Hz, and completely free of AI slop.

---

## PART 1. DESIGN MANIFESTO & ANTI-AI-SLOP CHARTER

### 1.1. Aesthetic Philosophy: "Optical Quietude & Living Glass"
VoxaGlass solves a classic design paradox: delivering **breathtaking, tangible optical luxury (real refractive liquid glass)** while keeping the reading and scripting workspace **serene, airy, and visually uncluttered**.

Core Pillars:
1. **Glass Is an Optical Lens, Not Frosted Gray Plastic:** Every floating surface (bottom navigation capsule, mini-player, Edge Liquid Rail, word action menu, modal sheets) physically **refracts** whatever scrolls beneath it. Text, cell dividers, and covers subtly bend near the beveled rim, emit faint spectral chromatic dispersion on high-contrast edges, and catch a crisp Fresnel specular highlight.
2. **Inter-Component Physical Choreography:** UI elements react to one another as if suspended in a shared fluid medium. Dragging a cell makes sibling cells part elastically; swiping across the bottom navigation bar stretches a liquid mercury-glass droplet proportionally to finger velocity while refracting the icons passing underneath; tapping Play sends a subtle caustic pulse along the player bezel and flows a luminous capsule onto the active word.
3. **80% Text Breathing Room:** On the core Audio Teleprompter screen, at least **80% of the viewport** belongs to crisp, generously spaced typography. Power tools live inside the collapsible **Edge Liquid Rail**, contextual long-press menus, and swipeable glass docks—never cluttering the reading plane.

### 1.2. Zero AI-Slop Blacklist (Automatic Rejection Criteria)
If any screenshot during autonomous QA exhibits any item below, **reject the build and fix the root cause**:
- ❌ **Fake Glassmorphism:** Plain `Color.White.copy(alpha = 0.14f)` rectangles without AGSL optical refraction, beveled Fresnel rims, or real backdrop blur.
- ❌ **Cliché AI Neon Gradients:** Generic purple-magenta-cyan glowing backgrounds or harsh neon card borders. Our palettes are disciplined, architectural, and optically grounded (Obsidian, Sapphire Graphite, Cool Alabaster, Liquid Ice, Deep Aurora).
- ❌ **Stock Material 3 Chrome:** Default gray `NavigationBar`, boxy `8.dp` cards, stock `AlertDialog`, or unstyled `Switch`/`Slider` widgets.
- ❌ **Icon Mismatch:** Mixing outline weights or styles. Use a single unified optical icon system (`1.75.dp` stroke, rounded caps/joins, dedicated filled active variants).
- ❌ **Robotic Linear Motion:** Zero `LinearEasing` for spatial UI transitions and zero sloppy under-damped wobbling (`dampingRatio < 0.65`).
- ❌ **Unreadable Text Over Glass:** Any text dropping below **4.5:1 WCAG AA** (or **7.0:1 WCAG AAA** on the teleprompter reading plane) is a critical defect.
- ❌ **Localization Overflow:** Any Russian or German button/tab clipping with `...` or wrapping awkwardly on a `360.dp` width phone.

---

## PART 2. OPTICAL SHADER MATHEMATICS (AGSL FOR ANDROID 13+ & METAL FOR iOS)

### 2.1. Zero-Lag 120Hz Rendering Pipeline
1. **Backdrop Capture:** The scrolling content layer renders into an offscreen `GraphicsLayer` (`rememberGraphicsLayer()`). Floating glass containers apply `RenderEffect.createRuntimeShaderEffect(liquidGlassShader, "backdrop")` (Android 13+ / API 33+).
2. **Half-Res Blur + Full-Res Optics:** Pre-blur the backdrop at `0.5x` resolution using fast dual-Kawase/Gaussian blur, then execute the refraction, bevel normal, chromatic dispersion, and Fresnel specular pass at **1.0x native display resolution**. This guarantees razor-sharp optical edges at `< 2.0 ms/frame`.
3. **Static Layer Caching:** When the backdrop is idle and no touch/morph is active, freeze the rendered glass layer—**zero per-frame shader execution at rest**.

### 2.2. Production AGSL Shader (`LiquidRefractiveGlass.agsl`)
```glsl
// LiquidRefractiveGlass.agsl — Android 13+ (API 33+) RuntimeShader
uniform shader backdrop;
uniform float2 resolution;         // Container size in px
uniform float4 cornerRadii;        // Squircle corner radius in px
uniform float refractionIndex;     // Optical bend strength (0.04..0.14, default 0.088)
uniform float chromaticAberration; // RGB edge dispersion (0.002..0.008, default 0.0045)
uniform float edgeBevelWidth;      // Physical bevel rim thickness in px (14.0..28.0)
uniform float2 lightDir;           // Normalized light vector (base top-left + smoothed gyro tilt)
uniform float2 touchPos;           // Finger contact point in px
uniform float touchRipple;         // Animated ripple envelope (0.0..1.0)
uniform half4 glassTint;           // Ultra-subtle optical tint (alpha 0.08..0.22 dark, 0.52..0.72 light)
uniform float noiseIntensity;      // Anti-banding micro-grain (0.014)

float sdSquircleBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

half4 main(float2 fragCoord) {
    float2 halfSize = resolution * 0.5;
    float2 centered = fragCoord - halfSize;
    float radius = min(cornerRadii.x, min(halfSize.x, halfSize.y));

    float dist = sdSquircleBox(centered, halfSize, radius);
    if (dist > 0.0) {
        return half4(0.0);
    }

    // Bevel normal vector pointing outward along the curved glass rim
    float bevelFactor = smoothstep(-edgeBevelWidth, 0.0, dist);
    float2 eps = float2(1.0, 0.0);
    float2 grad = normalize(float2(
        sdSquircleBox(centered + eps.xy, halfSize, radius) - sdSquircleBox(centered - eps.xy, halfSize, radius),
        sdSquircleBox(centered + eps.yx, halfSize, radius) - sdSquircleBox(centered - eps.yx, halfSize, radius)
    ) + float2(0.0001));

    // Interactive liquid ripple radiating from finger touch point
    float2 toTouch = fragCoord - touchPos;
    float touchDist = length(toTouch);
    float rippleWave = sin(touchDist * 0.08 - touchRipple * 12.0) * exp(-touchDist * 0.012) * touchRipple;
    float2 rippleOffset = normalize(toTouch + float2(0.001)) * rippleWave * 6.0;

    // Snell-inspired edge lens displacement
    float lensCurve = pow(bevelFactor, 1.85) * edgeBevelWidth * refractionIndex;
    float2 refractOffset = -grad * lensCurve * 18.0 + rippleOffset;

    // Chromatic dispersion (subtle R/G/B separation on beveled edges)
    float disp = chromaticAberration * bevelFactor * 22.0;
    float2 uvR = clamp(fragCoord + refractOffset + grad * disp, float2(0.0), resolution);
    float2 uvG = clamp(fragCoord + refractOffset, float2(0.0), resolution);
    float2 uvB = clamp(fragCoord + refractOffset - grad * disp, float2(0.0), resolution);

    half3 refracted = half3(
        backdrop.eval(uvR).r,
        backdrop.eval(uvG).g,
        backdrop.eval(uvB).b
    );

    // Directional Fresnel specular rim + secondary caustic counter-rim
    float rimMask = smoothstep(-3.2, -0.4, dist);
    float lightAlign = max(dot(grad, normalize(lightDir)), 0.0);
    float counterAlign = max(dot(grad, -normalize(lightDir)), 0.0) * 0.35;
    half specular = half(pow(lightAlign, 2.2) * rimMask * 0.68 + counterAlign * rimMask * 0.24);
    half innerDepth = half(pow(bevelFactor, 3.0) * (0.11 + 0.14 * lightAlign));

    // Final composite + anti-banding dither + 1px smooth AA edge
    half3 rgb = mix(refracted, glassTint.rgb, glassTint.a) + half3(specular + innerDepth);
    rgb += half3((hash12(fragCoord) - 0.5) * noiseIntensity);
    half alpha = half(smoothstep(0.0, -1.25, dist));
    return half4(clamp(rgb, 0.0, 1.0), alpha);
}
```

### 2.3. Mirror Metal Shader (`LiquidRefractiveGlass.metal`) for iOS Portability
Maintain an exact uniform-compatible Metal / SkSL fragment shader in `iosApp` and `core-designsystem/iosMain` (`resolution`, `cornerRadii`, `refractionIndex`, `chromaticAberration`, `edgeBevelWidth`, `lightDir`, `touchPos`, `touchRipple`, `glassTint`, `noiseIntensity`) using `backdrop.sample(linearSampler, uv / resolution)` so iOS builds achieve 100% visual parity.

### 2.4. High-Craft Fallback (Android API 26–32 & Ultra Battery Saver)
On devices without AGSL or when Ultra Battery Saver is active:
- Combine downscaled `RenderEffect.createBlurEffect` (API 31–32) or fast Kawase blur (API 26–30) with a 2-stop directional specular inner stroke (`135°`, `White 40% → White 6% → White 18%`), `0.75.dp` optical border, and soft tinted ambient shadow—preserving premium clarity with near-zero GPU cost.

---

## PART 3. VISUAL TOKENS, THEMES & BILINGUAL/MULTILINGUAL TYPOGRAPHY

### 3.1. Four Curated Color Palettes

| Token | Obsidian Liquid (Dark Default) | Crystal Daylight (Light) | Deep Aurora (Rich Dark) | OLED Pure (Max Battery) |
| :--- | :--- | :--- | :--- | :--- |
| `bg.canvas` | `#080B12` | `#F2F5FA` | `#060D16` | `#000000` |
| `bg.ambientGlow1` | `#162B4D` (22%) | `#CBE4FF` (35%) | `#0E3B43` (28%) | `#0A1628` (10%) |
| `bg.ambientGlow2` | `#1E1B3A` (18%) | `#E3D9FF` (25%) | `#1A2456` (22%) | `#000000` (0%) |
| `glass.tint.primary` | `#E6F0FF` (alpha `0.10`) | `#FFFFFF` (alpha `0.58`) | `#D6F8FF` (alpha `0.11`) | `#DCE8FF` (alpha `0.07`) |
| `glass.tint.elevated` | `#F0F6FF` (alpha `0.16`) | `#FFFFFF` (alpha `0.76`) | `#E0FAFF` (alpha `0.17`) | `#E6F0FF` (alpha `0.12`) |
| `accent.primary` | `#4CC9FF` (Liquid Ice) | `#0070E0` (Optical Sapphire) | `#38F2C6` (Aqua Crystal) | `#52CFFF` (Pure Cyan) |
| `accent.speaking` | `#6BFFB8` (Active Word) | `#008A5E` (Emerald Read) | `#6BFFB8` (Active Word) | `#6BFFB8` (Active Word) |
| `text.primary` | `#F5F8FF` (> 14:1) | `#0D1526` (> 15:1) | `#F2FBFF` (> 14:1) | `#FFFFFF` (21:1) |
| `text.secondary` | `#9AA9C4` (> 6.5:1) | `#4B5973` (> 6.2:1) | `#8FAEC2` (> 6.5:1) | `#A3B1C6` (> 7.0:1) |
| `semantic.danger` | `#FF5C72` | `#D92641` | `#FF6178` | `#FF5C72` |
| `semantic.warning` | `#FFB84D` | `#C77800` | `#FFC15E` | `#FFB84D` |

### 3.2. Multilingual Typography & Optical Discipline
Ship high-craft Variable Fonts with complete **Cyrillic, Extended Latin, Greek, and fallback CJK/Arabic** coverage:
- **UI Chrome:** `Manrope Variable` or `Inter Variable` (`tnum` tabular numerals enabled globally for all timers, speed wheels `1.35x`, cell indices, and download percentages so digits never jitter horizontally).
- **Teleprompter Reading Fonts (User-Selectable Live):**
  1. `Onest / Inter` — clean neo-grotesque with superb Cyrillic legibility for fast announcer reading.
  2. `Literata` — refined editorial serif for audiobooks and long-form narration.
  3. `JetBrains Mono` — monospace for technical scripts and timecoded cues.
  4. `Atkinson Hyperlegible` — high-differentiation typeface for accessibility.
- **Length-Resilient Multilingual Layouts:** Russian and German UI labels average 18–25% longer than English. Every tab label, button, and chip MUST be tested in **both `en` and `ru`** at `360.dp` width and `1.3x` system font scale with zero ellipsis truncation on primary controls.

### 3.3. Concentric Squircle Geometry & 4-Tier Optical Elevation
- **Continuous Corners (Squircle, `CornerSmoothing = 0.6`):** Enforce concentric radii (`R_inner = max(8.dp, R_outer - padding)`).
- **Z-Axis Hierarchy:**
  - **Z0 (Canvas):** Deep background + subtle ambient mesh glow.
  - **Z1 (Content Cards & Cells):** Light frosted glass (`refraction = 0.04`, `blur = 12.dp`, radius `24.dp`).
  - **Z2 (Floating Controls — Bottom Capsule, Mini-Player, Edge Liquid Rail):** Full optical liquid glass (`refraction = 0.095`, `dispersion = 0.005`, `blur = 20.dp`, pill/squircle radius `28.dp`).
  - **Z3 (Modal Sheets, Word Context Popover, Language Picker Cards):** Deep optical lens (`refraction = 0.11`, `blur = 28.dp`, background dim `35%`).


---

## PART 4. FIRST-LAUNCH LANGUAGE PICKER & FLUID ONBOARDING CHOREOGRAPHY

### 4.1. Step 0 — The Liquid Glass Language Picker (First Frame Experience)
The very first screen a user sees MUST immediately establish the app's flagship identity:
- **Visual Composition:** Deep Obsidian Liquid canvas with a softly rotating, translucent 3D optical glass globe/prism floating at the top third (refractively bending ambient light).
- **Header:** Smoothly morphing bilingual greeting (`Выберите язык · Choose Language`).
- **Interactive Language Grid / List:** Tactile Z2 Liquid Glass capsules showing native language names + subtle region tags (e.g., `Русский`, `English`, `Español`, `Deutsch`, `Français`, `Português`, `Italiano`, `Polski`, `Українська`, `Türkçe`, `日本語`, `한국어`, `简体中文`, `العربية`).
  - System-detected language is auto-highlighted at the top with a luminous liquid accent border and haptic confirmation.
  - **Live Instant Preview:** Tapping any language capsule triggers a 180-ms cross-fade morph of the header, subtitle, and bottom `Продолжить / Continue` glass button into that language immediately—zero screen reload, zero flash.
  - Selecting `العربية` smoothly animates the layout mirror into RTL (`LayoutDirection.Rtl`).

### 4.2. Steps 1–3 — Rapid 15-Second Tactile Onboarding (Skippable Anytime)
1. **Step 1 (Tap-Any-Word Demo):** A real interactive 2-line sample cell in the chosen language where the user can literally **tap any word right on the onboarding card** to hear the bundled flagship Russian/English voice speak instantaneously.
2. **Step 2 (Theme & Glass Taste):** Live 1-tap preview pills for *Obsidian Liquid*, *Crystal Daylight*, *Deep Aurora*, and *OLED Pure*—the entire screen refracts and transitions live.
3. **Step 3 (Storage & Handedness):** Optional quick toggle for **Right-Handed / Left-Handed Edge Liquid Rail** and optional External Folder (SAF) setup (defaulting silently to internal storage so the user can enter the app in 1 tap).

---

## PART 5. INTER-COMPONENT ANIMATION PHYSICS & GESTURE CHOREOGRAPHY

### 5.1. Calibrated 120Hz Spring Library

| Spring Token | `dampingRatio` | `stiffness` | Physical Feel & Usage |
| :--- | :---: | :---: | :--- |
| `LiquidSnap` | `0.78f` | `480f` | Bottom tab mercury droplet slide, chip toggle, switch snap |
| `LiquidMorph` | `0.82f` | `340f` | Shared-element Notebook Card → Prompter, Mini-Player → Full Glass Player |
| `TactilePress` | `0.70f` | `900f` | Crisp button depression (`scale 0.96f`) + touch ripple impulse |
| `CellReorder` | `0.76f` | `420f` | Elastic parting of sibling cells during drag-and-drop |
| `GlassSheet` | `0.86f` | `380f` | Modal bottom sheets preserving finger fling velocity (Velocity Transfer) |
| `WordFlow` | `0.90f` | `600f` | Fluid luminous highlight gliding seamlessly from word to word |

### 5.2. Six Signature Interacting Animations
1. **Liquid Mercury Tab Droplet (`LiquidNavigationBar`):**
   - Floating glass capsule (`16.dp` horizontal & bottom margin above navigation inset).
   - Active indicator is a convex optical lens droplet that **stretches along the velocity vector** (`scaleX` up to `1.28`, `scaleY` down to `0.88`) while sliding between tabs, **refracting the icons passing beneath it**, and supports direct finger scrubbing across all 4 tabs with crisp haptic ticks.
2. **1:1 Interactive Mini-Player ↔ Full Player Morph:**
   - Dragging up on the floating mini-player continuously expands its squircle silhouette, live FFT waveform, voice crystal, and Play button into the Full-Screen Glass Player with zero frame discontinuity.
3. **Fluid Word-Highlight Capsule:**
   - Instead of harsh blinking highlights, a soft luminous glass pill **glides and resizes** smoothly from word `W_k` to `W_{k+1}` matching exact word bounding boxes, while tapping any word emits a 180-ms radial refraction ripple from the tap coordinates.
4. **Elastic Cell Parting:**
   - Lifting a cell elevates it to Z3 (`scale 1.03f`, intensified bevel refraction, soft depth shadow) while sibling cells subtly dim (`alpha 0.85f`) and part elastically with magnetic snap haptics.
5. **Scroll-Coupled Optical Header:**
   - As notebooks or catalog cards scroll beneath the top bar, the header smoothly condenses while dynamically ramping up backdrop blur and edge refraction proportional to scroll offset.
6. **Audio-Reactive 3D Voice Orb (Full Player):**
   - Real-time low-cost 16-band FFT from `OboeAudioEngine` modulates the internal caustic glow and subtle vertex/refraction pulse of the 3D glass orb in sync with the narrator's voice cadence.

### 5.3. Complete Touch & Gesture Map (Effortless Mobile Mastery)
- **Tap any word:** Instant playback from that exact word.
- **Long-press any word:** Liquid Word Context Popover (stress/IPA, dictionary, pause chip, split cell, A-B loop).
- **Two-finger tap anywhere on Prompter:** Instant Play / Pause.
- **Pinch-to-zoom on Prompter:** Live font size scaling (`16.sp` – `48.sp`) with floating `28 pt` glass badge.
- **Swipe horizontally on Speed Pill:** Fine-tune speed in `0.05x` increments; tap pill to enter exact decimal via keypad.
- **Swipe right on Cell:** Quick play / loop cell; **Swipe left on Cell:** Duplicate / Mute / Delete.
- **Drag Edge Liquid Rail inward:** Expand vertical quick-control capsule (Speed Wheel, Cell Scrubber, Font Size, Zen Mode).

### 5.4. Haptic Choreography (`VibrationEffect.Composition`)
- Word tap start → `PRIMITIVE_QUICK_RISE` (delicate crystal tick).
- Speed wheel `0.05x` detent → `PRIMITIVE_TICK` (heavier `PRIMITIVE_CLICK` on `1.00x`, `1.50x`, `2.00x`).
- Tab droplet cross → `CLOCK_TICK`.
- Export/download complete → crisp double pulse.
- Configurable intensity + master off switch in Settings.

---

## PART 6. MOBILE ERGONOMICS & THE EDGE LIQUID RAIL

### 6.1. Thumb-Zone & Edge-to-Edge Discipline
- **90% of high-frequency controls live in the lower third and side edge** for effortless one-handed use on 6.3"–6.9" screens.
- Full Edge-to-Edge layout (`WindowCompat.setDecorFitsSystemWindows(window, false)`), respecting `statusBarsPadding()`, `navigationBarsPadding()`, and display cutouts.

### 6.2. Edge Liquid Rail (Mobile Side Quick-Controller)
- **Docked Idle State:** Ultra-sleek translucent glass handle (`76.dp` tall × `6.dp` wide, subtle Fresnel highlight) anchored to the right edge (configurable to left edge for left-handed users, or mirrored automatically in RTL).
- **Predictive Back Coexistence:** Registers `systemGestureExclusionRects` strictly for the `76.dp` handle height (well within Android's 200dp limit) so system Back swipes work everywhere else along the edge.
- **Expanded Glass Capsule:** Touching or pulling inward smoothly morphs the handle into a compact floating vertical dock containing:
  1. **Precision Speed Thumb-Wheel** (`0.10x`–`5.00x`, live magnified glass callout `1.42x`, tap for numeric entry),
  2. **Vertical Cell Scrubber** (jump instantaneously across 100+ cells with cell-number tooltip),
  3. **Quick `A- / A+` Typography Zoom**,
  4. **1-Tap Zen Mode** (hides all chrome except pure text and a whisper-thin pause pill).

---

## PART 7. SCREEN-BY-SCREEN & SYSTEM SURFACE SPECIFICATIONS

Bottom Floating Liquid Capsule houses **4 balanced, high-clarity tabs** (tested in RU & EN for zero truncation):
1. **Notebooks / Блокноты**
2. **Prompter / Суфлёр**
3. **Catalog / Каталог**
4. **Settings / Настройки**

### 7.1. Screen 1 — Notebooks Library
- **Top:** Floating glass FTS5 search bar (searches titles, tags, AND words inside scripts with highlighted snippets) + Filter/Sort pill + Folders/Trash button.
- **Folder & Tag Strip:** Horizontally scrollable glass chips (*All*, *Pinned*, custom folders, *+ Folder*).
- **Notebook Cards (Z1, `24.dp` Squircle):** Color-coded optical dot, title, 2-line preview, assigned voice chip, cell count, dynamic duration (`04:12`), subtle glass playback-progress bar.
- **Liquid Radial FAB (`+`):** Fans out into smooth glass action pills: *New Notebook*, *Paste Clipboard*, *Import File / `.asuf`*, *Scan Text (OCR)*, *Import URL*.

### 7.2. Screen 2 — Audio Teleprompter & Cell Editor (Core Workspace)
- **Top Compact Glass Bar (auto-hides in Zen Mode):** Notebook switcher pill, segmented **`Text | Cells`** (`Текст | Ячейки`) liquid toggle, overflow `•••` menu (Export Audio/Video, Share `.asuf`, Smart Pacing, Mirror Mode, Floating PiP, Pronunciation Dict, Version History).
- **Reading/Editing Plane:**
  - *Continuous Mode:* Generous typography, tap any word to play, magnetic luminous word capsule, optional focus-line guide.
  - *Cells Mode:* Airy numbered glass cards with left Play button, per-cell voice/speed override chips, inline pause capsules `[⏱ 0.6s]`, Director Notes in muted italic, drag handle, and quick `+` divider between cells.
- **Floating Bottom Prompter Dock:** Voice quick-picker chip, `-5s / Prev Cell`, hero luminous **Play/Pause** glass orb with synthesis progress ring, `+5s / Next Cell`, and tactile **Speed Pill (`1.00x`)**.

### 7.3. Screen 3 — Full-Screen Glass Player & Offline Export Studio
- **Hero Center:** Audio-reactive 3D glass crystal of the active voice + 3-line live karaoke preview (tap any word right here).
- **Optical Timeline Scrubber:** Shows cell boundary notches + tabular `01:14 / 04:30`.
- **Sub-Tabs Inside Player:**
  1. **Controls** (Play/Pause, A-B Loop, Speed `0.10x–5.00x`, Sleep Timer, VAD Speech-Following toggle),
  2. **Sound & DSP** (Pitch, 10-band EQ, LUFS, De-Esser, Reverb, Background Music + Ducking),
  3. **Export Studio** (Live aspect-ratio video preview `9:16 / 16:9 / 1:1`, style picker, Audio/Video/SRT format selector, instant **"Render Offline"** CTA).

### 7.4. Screen 4 — GitHub Catalog (`Voices | Scripts`)
- **Top:** Segmented **`Voices | Scripts`** (`Голоса | Тексты`) toggle + search bar + Custom GitHub Sources / Local `.vpack` Import button.
- **Featured Carousel:** 3D-illustrated glass banners.
- **Voice Cards:** 3D crystal avatar with overlaid **▶ 3s Preview** button + circular playback ring, localized name & subtitle, badges (`HD 24kHz`, `34 MB`, `RU`), glass action button morphing seamlessly `Download → Circular % Progress + Pause → Active ✓`.
- **Script Cards:** Localized title, category chip, cell count, duration, **"Preview 3 Cells"** sheet, and 1-tap **"Add to Notebooks"**.

### 7.5. Screen 5 — Searchable Super-Settings
- **Pinned Glass Search Bar:** Real-time fuzzy search across all 100+ settings in Russian & English (matching synonyms like *"battery / батарея"*, *"blur / стекло"*, *"headphones / наушники"*, *"language / язык"*), rendering live interactive toggles/sliders directly in search results!
- **Top Performance Profile Selector:** 3 tactile glass cards (*Maximum Beauty*, *Balanced*, *Ultra Battery Saver*).
- **11 Clean Categories:** Language & Localization, Speech & Neural TTS, Speed & Audio DSP, Teleprompter & Cells, Liquid Glass & Themes, Animations & Haptics, Headphones & Hardware Keys, External Folder (SAF) & Cache, GitHub Catalog & Sources, Audio/Video/`.asuf` Export, Accessibility & Device Benchmark.

### 7.6. Floating Overlay / PiP Teleprompter & Home Screen Widgets
- **Floating Glass Mini-Prompter:** Resizable, draggable translucent glass window that floats over TikTok/Instagram Camera or Zoom/Meet, featuring opacity slider (`15%–95%`), font-size +/-, Play/Pause, and optional **Click-Through Lock** (tap notification to unlock).
- **Home Screen Widgets (Glance / RemoteViews):** 3 matched glass-styled widgets — *Quick Play Last Notebook*, *Paste Clipboard & Speak*, and *Pinned Notebooks Stack*.


---

## PART 8. COMPONENT LIBRARY & MICRO-STATE SPECIFICATIONS

Every component in `core-designsystem` MUST implement all 7 visual states: `Default`, `Pressed` (touch ripple + `0.96f` spring scale), `Focused`, `Disabled`, `Loading` (flowing optical glass shimmer—never flat gray skeleton boxes), `Empty`, and `Error`:

- **`LiquidGlassSurface`:** Core modifier accepting `elevationLevel (Z1..Z3)`, `cornerRadius`, `tintOverride`, `enableRefraction`, `enableTouchRipple`, and `adaptiveContrastGuard`. Automatically routes to AGSL on API 33+, Metal on iOS, and multi-layer blur/specular on API 26–32.
- **`LiquidNavigationBar`:** Floating pill with velocity-stretched refracting mercury droplet and continuous finger-scrub support.
- **`EdgeLiquidRail`:** Adaptive right/left/RTL-mirrored side handle morphing smoothly into the Speed Wheel + Cell Scrubber + Font Zoom + Zen capsule.
- **`LiquidSlider` & `PrecisionSpeedWheel`:** Optical track that expands slightly on grab, illuminates active progress with internal caustic glow, and ticks haptically at `0.05x` detents.
- **`LiquidSwitch`:** Translucent glass droplet knob that elongates elastically mid-toggle and shifts internal luminance.
- **`LiquidWordCapsule`:** Morphing highlight pill tracking exact word bounds (`Rect`) during speech playback with smooth spring interpolation.
- **`EmptyStateGlass` & `LiquidBannerToast`:** Every empty state pairs a bespoke 3D glass sculpture with calm localized copy and one clear action; toasts glide into the top safe area as compact refracting capsules with an `Undo` action.

---

## PART 9. 3D ASSET PRODUCTION (BLENDER `bpy` / IMAGE GEN) & ACCESSIBILITY

### 9.1. Bespoke 3D Optical Asset Package
Use **Blender headless Python (`bpy`)** (Cycles/EEVEE glass BSDF shader with `IOR = 1.48`, subtle dispersion, top-left studio key light `(-0.6, -0.8)`) and/or image generation tools to create:
1. **Adaptive App Icon (`ic_launcher_foreground.webp` + `background` + `monochrome.xml`):** Sculpted sapphire-ice refractive lens encapsulating a minimalist floating acoustic wave.
2. **Voice Category 3D Crystals (`512×512` transparent WebP, `< 100 KB` each):**
   - *Studio Announcers:* faceted clear quartz studio prism.
   - *Cinema & Dubbing:* deep cobalt optical prism with warm amber caustic core.
   - *Characters & Cartoons:* playful iridescent liquid glass droplet.
   - *Memes & Viral:* dynamic chrome-glass spark.
   - *Cloned / Custom Voices:* mirrored glass sphere with luminous halo ring.
3. **Onboarding & Empty-State 3D Sculptures:** Translucent glass globe (Step-0 Language Picker), floating glass pages, and optical microphone—visually consistent across both Obsidian Dark and Crystal Daylight themes, with verified clean alpha edges (zero white/black halo artifacts).

### 9.2. Accessibility, Bilingual Craft & UI Power Hygiene
- **Touch Targets:** Minimum `48.dp × 48.dp` on every interactive control.
- **Screen Readers (TalkBack / VoiceOver):** Full localized `contentDescription` and semantic actions in Russian, English, and all supported locales.
- **System Preferences:** Honor `AnimatorDurationScale == 0` / Reduce Motion (graceful cross-fade) and Reduce Transparency / High Contrast (boost glass backing opacity to `0.88` for `> 10:1` contrast).
- **Zero Background GPU Drain:** Pause all ambient mesh animations, FFT orbs, and gyroscope listeners immediately when `Lifecycle.State < STARTED`.

---

## PART 10. 100-POINT BILINGUAL VISUAL QA AUDIT RUBRIC

During the Autonomous Verification Loop (`prompt.md` Part 11), inspect every captured emulator screenshot in **both Russian (`ru`) and English (`en`)**, in **Dark Obsidian and Light Crystal** themes, and score ruthlessly. **Release threshold: `>= 92/100` on every screen and ZERO automatic-rejection defects.**

| Evaluation Dimension | Max Pts | Museum-Grade Standard (Pass Criteria) | Automatic Failure (0 Pts) |
| :--- | :---: | :--- | :--- |
| **1. True Optical Refraction** | 20 | Bottom capsule, mini-player, Edge Rail, and sheets visibly refract underlying content with crisp Fresnel bevels and subtle rim dispersion | Flat translucent gray/white rectangles with no lens bend or specular bevel |
| **2. Visual Quietude (Zero Clutter)** | 15 | Teleprompter viewport gives `>= 80%` space to clean typography; progressive disclosure hides secondary controls gracefully | Crowded toolbars, double borders, cluttered dashboard aesthetic |
| **3. Contrast & Multilingual Type** | 15 | Text contrast `>= 4.5:1` (`>= 7:1` on prompter); crisp Cyrillic & Latin metrics; tabular digits (`tnum`); **zero truncated Russian/English labels** at `360.dp` width | Low-contrast text over glass, clipped Russian buttons (`...`), overlapping text |
| **4. Squircle Geometry & Edge-to-Edge** | 15 | Concentric squircle radii; exact safe-area padding below status bar and above gesture pill; unified alignment axes | Content colliding with status bar or gesture bar; inconsistent padding |
| **5. Fluid Motion & 120Hz Pacing** | 15 | Natural spring curves, stretching liquid tab droplet, smooth word-highlight glide; `dumpsys gfxinfo` jank `< 2%` | Linear/robotic jumps, teleporting tab indicators, scroll stutter |
| **6. One-Handed Ergonomics & Rail** | 10 | Primary actions sit in the lower thumb zone; Edge Liquid Rail is unobtrusive, respects Predictive Back, and mirrors cleanly in RTL | Primary controls stranded in top corners; side rail blocking text |
| **7. Zero AI-Slop & 3D Cohesion** | 10 | Architectural color palettes, unified `1.75.dp` optical icons, crisp 3D crystals, refined empty states and Step-0 Language Picker | Generic purple-neon AI gradients, stock Material 3 chrome, placeholder art |

### Mandatory Remediation Protocol
1. List every visual defect found across the RU/EN and Dark/Light screenshots by screen and component.
2. Fix the root cause inside `core-designsystem` or the owning feature module (never patch symptoms).
3. Rebuild APK, re-capture screenshots and `gfxinfo`, and re-score.
4. Proceed to GitHub Release **only** when every screen in Russian and English stands shoulder-to-shoulder with Apple Design Award winners.
