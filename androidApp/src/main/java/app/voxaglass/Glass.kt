package app.voxaglass

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import android.graphics.RenderEffect as NativeEffect

@Immutable
data class Palette(val bg: Color, val accent: Color, val ink: Color, val sub: Color, val light: Boolean = false) {
    val speaking = if (light) Color(0xff004329) else Color(0xff6bffb8)
    val action = accent
    val danger = if (light) Color(0xffb51233) else Color(0xffff8290)
    val onAccent = if (light) Color.White else Color(0xff041523)
}

val palettes = listOf(
    Palette(Color(0xff080b12), Color(0xff4cc9ff), Color(0xfff5f8ff), Color(0xffabbad2)),
    Palette(Color(0xfff2f5fa), Color(0xff004898), Color(0xff0d1526), Color(0xff4b5973), true),
    Palette(Color(0xff060d16), Color(0xff38f2c6), Color(0xfff2fbff), Color(0xffa4c7d7)),
    Palette(Color.Black, Color(0xff52cfff), Color.White, Color(0xffa3b1c6)),
    Palette(Color(0xff061711), Color(0xff77e4b7), Color(0xfff1fff8), Color(0xffaccbbb)),
    Palette(Color(0xff191310), Color(0xffffc684), Color(0xfffff7ee), Color(0xffd0bfae)),
    Palette(Color(0xff0b1630), Color(0xffb3d2ff), Color(0xfff2f6ff), Color(0xffb7c5e1)),
    Palette(Color(0xff1d1018), Color(0xffffacc3), Color(0xfffff6fb), Color(0xffdbbbca)),
    Palette(Color(0xff101113), Color(0xffd5dae0), Color(0xfffafafa), Color(0xffc1c3c6)),
    Palette(Color(0xfffaf6ec), Color(0xff74401e), Color(0xff251d14), Color(0xff615444), true),
    Palette(Color(0xfff0f9fc), Color(0xff00566d), Color(0xff0b2330), Color(0xff385569), true),
    Palette(Color(0xfffbf2e7), Color(0xff783d26), Color(0xff281c18), Color(0xff635147), true),
)

val LocalPalette = staticCompositionLocalOf { palettes[0] }
val colors: Palette @Composable get() = LocalPalette.current
val LocalStudio = staticCompositionLocalOf<Studio> { error("Studio outside app") }
val LocalBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }

@OptIn(ExperimentalTextApi::class)
val manrope = FontFamily(
    Font(
        R.font.manrope,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(475)),
    ),
    Font(
        R.font.manrope,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(720)),
    ),
)
val faces = listOf(
    manrope,
    FontFamily(Font(R.font.literata)),
    FontFamily(Font(R.font.jetbrainsmono)),
    FontFamily(Font(R.font.atkinsonhyperlegible)),
)

fun Modifier.capture(layer: GraphicsLayer) = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

@Composable
fun Ambient() {
    val c = colors
    val light = LocalStudio.current.optics.glow
    Canvas(Modifier.fillMaxSize().background(c.bg)) {
        fun glow(center: Offset, radius: Float, color: Color) {
            drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center)
        }
        val gain = if (c.bg == Color.Black) 0f else light * (if (c.light) .07f else .11f)
        glow(Offset(size.width * .78f, size.height * .1f), size.minDimension * .85f, c.accent.copy(alpha = gain))
        glow(Offset(0f, size.height * .54f), size.minDimension * .95f, c.accent.copy(alpha = gain * .74f))
        glow(Offset(size.width * .75f, size.height), size.minDimension * .8f, c.accent.copy(alpha = gain * .6f))
    }
}

@RequiresApi(33)
private class Lens(code: String) {
    val shader = RuntimeShader(code)
    fun effect(w: Float, h: Float, r: Float, z: Int, c: Palette, density: Float, balanced: Boolean, optics: Optics, hot: Boolean): RenderEffect {
        shader.apply {
            setFloatUniform("resolution", w, h)
            setFloatUniform("cornerRadii", r, r, r, r)
            setFloatUniform(
                "refractionIndex",
                optics.bend * when (z) {
                    1 -> .04f
                    2 -> .095f
                    else -> .11f
                },
            )
            setFloatUniform("chromaticAberration", if (hot) 0f else optics.fringe * .005f)
            setFloatUniform("edgeBevelWidth", 10f * density)
            setFloatUniform("lightDir", -.6f, -.8f)
            setFloatUniform("touchPos", w * .5f, h * .5f)
            setFloatUniform("touchRipple", 0f)
            setFloatUniform("noiseIntensity", .012f)
            setFloatUniform("shine", optics.shine)
            if (c.light) {
                setFloatUniform("glassTint", 1f, 1f, 1f, .52f)
            } else {
                setFloatUniform("glassTint", .65f + optics.warmth * .2f, .83f, .9f - optics.warmth * .1f, if (z == 1) .055f else .09f)
            }
        }
        val lens = NativeEffect.createRuntimeShaderEffect(shader, "backdrop")
        if (balanced && z == 1) return lens.asComposeRenderEffect()
        val blur = density * (
            if (z == 1) {
                3f
            } else if (balanced) {
                6f
            } else {
                13f
            }
            )
        return NativeEffect.createChainEffect(
            lens,
            NativeEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        ).asComposeRenderEffect()
    }
}

@Composable
fun Glass(
    mod: Modifier = Modifier,
    radius: Int = 24,
    z: Int = 1,
    picked: Boolean = false,
    action: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val vm = LocalStudio.current
    val c = colors
    val bg = LocalBackdrop.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        if (vm.reduced) {
            1f
        } else if (pressed) {
            .96f
        } else if (hovered) {
            1.012f
        } else {
            1f
        },
        spring(.7f, 900f),
        label = "press",
    )
    val shape = RoundedCornerShape(radius.dp)
    val optics = Build.VERSION.SDK_INT >= 33 && vm.useBackdrop
    val lens = if (Build.VERSION.SDK_INT >= 33 && vm.useBackdrop && bg != null) remember(vm) { Lens(vm.lensSource) } else null
    var pos by remember { mutableStateOf(Offset.Zero) }
    val edge = if (picked) {
        Brush.linearGradient(listOf(c.accent, c.accent.copy(alpha = .65f)))
    } else {
        Brush.linearGradient(listOf(c.ink.copy(alpha = .28f), c.ink.copy(alpha = .045f), c.ink.copy(alpha = .14f)))
    }
    val click = if (action == null) Modifier else Modifier.clickable(source, LocalIndication.current, role = Role.Button, onClick = action)
    Box(
        mod.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }.clip(shape).then(click)
            .border(if (picked) 1.5.dp else .75.dp, edge, shape),
    ) {
        if (bg != null && !vm.contrast) {
            val density = LocalDensity.current.density
            var bounds by remember { mutableStateOf(IntSize.Zero) }
            val effect = remember(bounds, lens, c, z, radius, density, vm.profile, vm.optics, vm.hot) {
                if (Build.VERSION.SDK_INT >= 33 && lens != null && bounds != IntSize.Zero) {
                    lens.effect(bounds.width.toFloat(), bounds.height.toFloat(), radius * density, z, c, density, vm.profile == 1 || vm.hot, vm.optics, vm.hot)
                } else if (Build.VERSION.SDK_INT >= 31 && vm.profile != 2) {
                    BlurEffect(16f, 16f, TileMode.Clamp)
                } else {
                    null
                }
            }
            Box(
                Modifier.matchParentSize().onGloballyPositioned {
                    pos = it.positionInRoot()
                    bounds = it.size
                }
                    .graphicsLayer {
                        renderEffect = effect
                        clip = true
                    }
                    .drawBehind { translate(-pos.x, -pos.y) { drawLayer(bg) } },
            )
        }
        val tone = when {
            vm.contrast -> if (c.light) Color.White else Color(0xff101b2c)
            picked -> c.accent.copy(alpha = if (c.light) .16f else .2f)
            z > 1 && !vm.useBackdrop -> if (c.light) Color(0xfffcfdff) else Color(0xff111e30)
            z > 1 -> if (c.light) Color.White.copy(.66f) else Color(0xff101c30).copy(.68f)
            c.light -> Color.White.copy(.32f)
            else -> Color(0xffbadaff).copy(if (optics) .018f else .075f)
        }
        val tint = androidx.compose.animation.animateColorAsState(
            tone,
            androidx.compose.animation.core.tween(165),
            label = "selection",
        )
        Box(
            Modifier.matchParentSize().drawBehind { drawRect(tint.value) }.background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(if (c.light) .21f else .05f), Color.Transparent, c.accent.copy(.024f)),
                ),
            ),
        )
        content()
    }
}

@Composable
fun Txt(
    text: String,
    size: Int = 15,
    color: Color = colors.ink,
    bold: Boolean = false,
    mod: Modifier = Modifier,
    center: Boolean = false,
    lines: Int = Int.MAX_VALUE,
) {
    Text(
        text, mod, color, fontSize = size.sp, fontFamily = manrope,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, lineHeight = (size * 1.31f).sp,
        letterSpacing = (if (size >= 24) -size * .028f else 0f).sp,
        textAlign = if (center) TextAlign.Center else TextAlign.Start, maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFeatureSettings = "tnum", textDirection = TextDirection.ContentOrLtr),
    )
}

enum class Glyph(val svg: String) {
    Reset("M3 4V10H9 M3 10C5 3 14 1 19 7C25 15 16 25 8 20C6 19 5 18 4 16"),
    Tag("M3 3H12L21 12L12 21L3 12Z M8 8H8.5"),
    Download("M12 3V16M6 10L12 16L18 10M4 16V20H20V16"),
    Select("M8 3H5Q3 3 3 5V19Q3 21 5 21H19Q21 21 21 19V12M8 11L12 15L21 4"),
    Books("M5 3H18Q20 3 20 5V21H6Q3 21 3 18V6Q3 3 5 3ZM3 18Q3 15 6 15H20M8 3V15"),
    Wave("M2 10V14M6 6V18M10 3V21M14 8V16M18 5V19M22 10V14"),
    Catalog("M12 2L22 7L12 12L2 7ZM2 12L12 17L22 12M2 17L12 22L22 17"),
    Tune("M3 6H8M13 6H21M3 18H11M16 18H21M3 12H14M19 12H21M8 4V8M14 10V14M11 16V20"),
    Search("M16 16L21 21M18 10.5A7.5 7.5 0 1 1 3 10.5A7.5 7.5 0 1 1 18 10.5"),
    Add("M4 12H20M12 4V20"),
    Close("M5 5L19 19M19 5L5 19"),
    Tick("M4 12L9 17L20 6"),
    Play("M6 3.8Q6 2 8 3L21 11Q22.5 12 21 13L8 21Q6 22 6 20Z"),
    Pause("M6 4H10V20H6ZM14 4H18V20H14Z"),
    More("M3 12H4M11 12H12M19 12H20"),
    Folder("M3 5H10L12 8H21V20H3Z"),
    Pin("M8 3H16L15 10L19 14H5L9 10ZM12 14V22"),
    Edit("M4 16L16 4Q18 2 20 4Q22 6 20 8L8 20L3 21ZM14 6L18 10"),
    Back("M20 12H4M11 5L4 12L11 19"),
    Next("M4 12H20M13 5L20 12L13 19"),
    Star("M12 3L15 9L22 10L17 15L18 22L12 18.5L6 22L7 15L2 10L9 9Z"),
    Down("M5 9L12 16L19 9"),
    Prev("M5 5V19M19 5L9 12L19 19Z"),
    Skip("M19 5V19M5 5L15 12L5 19Z"),
    Send("M12 15V2M6 8L12 2L18 8M4 13V21H20V13"),
    Trash("M3 6H21M9 6V3H15V6M5 6L6 21H18L19 6M10 10V17M14 10V17"),
    Loop("M17 2L21 6L17 10M21 6H8Q3 6 3 11M7 22L3 18L7 14M3 18H16Q21 18 21 13"),
    Expand("M8 4H4V8M16 4H20V8M8 20H4V16M16 20H20V16"),
    Grip("M5 9H19M5 15H19"),
}

@Composable
fun IconArt(g: Glyph, color: Color = colors.ink, dp: Int = 22) {
    val path = remember(g) { PathParser().parsePathString(g.svg).toPath() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl && g in listOf(Glyph.Next, Glyph.Back)
    Canvas(Modifier.size(dp.dp)) {
        scale(if (rtl) -1f else 1f, 1f) {
            scale(size.width / 24f, pivot = Offset.Zero) {
                drawPath(
                    path,
                    color,
                    style = if (g == Glyph.Play || g == Glyph.Pause) {
                        Fill
                    } else {
                        Stroke(if (g == Glyph.More) 3.4f else 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    },
                )
            }
        }
    }
}

@Composable
fun Tool(g: Glyph, label: String, color: Color = colors.ink, mod: Modifier = Modifier, click: () -> Unit) {
    Box(
        mod.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = click)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { IconArt(g, color) }
}

@Composable
fun Action(label: String, mod: Modifier = Modifier, icon: Glyph? = null, click: () -> Unit) {
    val c = colors
    val interaction = remember { MutableInteractionSource() }
    val down by interaction.collectIsPressedAsState()
    val hover by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        if (down) {
            .968f
        } else if (hover) {
            1.01f
        } else {
            1f
        },
        spring(.76f, 850f),
        label = "action",
    )
    Box(
        mod.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(32.dp)).background(c.action)
            .background(Brush.verticalGradient(listOf(Color.White.copy(.18f), Color.Transparent)))
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = click).padding(horizontal = 24.dp, vertical = 13.dp),
    ) {
        Txt(label, 17, c.onAccent, true, Modifier.align(Alignment.Center).padding(horizontal = if (icon == null) 0.dp else 22.dp), true)
        if (icon != null) Box(Modifier.align(Alignment.CenterEnd)) { IconArt(icon, c.onAccent) }
    }
}

@Composable
fun Pill(label: String, picked: Boolean = false, mod: Modifier = Modifier, compact: Boolean = false, click: () -> Unit) {
    Glass(mod.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { selected = picked }, 32, picked = picked, action = click) {
        Txt(
            label,
            14,
            if (picked) colors.accent else colors.ink,
            true,
            Modifier.align(Alignment.Center).padding(horizontal = if (compact) 9.dp else 15.dp, vertical = 9.dp),
            true,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrecisionSettingControl(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    exact: Boolean = true,
    whole: Boolean = false,
    offset: Int = 0,
    default: Float = 0f,
    even: Boolean = false,
    suffix: String = "",
) {
    val c = colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value,
            { n ->
                onValueChange(
                    when {
                        even -> (kotlin.math.round(n / 2f) * 2f).coerceIn(valueRange)
                        whole -> kotlin.math.round(n)
                        else -> kotlin.math.round(n * 100f) / 100f
                    },
                )
            },
            Modifier.weight(1f),
            enabled = enabled,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            thumb = {
                Box(
                    Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(
                        Brush.linearGradient(
                            listOf(Color.White, c.action, c.accent),
                        ),
                    ).border(1.dp, c.accent.copy(.6f), RoundedCornerShape(50)),
                )
            },
            track = { state ->
                val fraction = ((state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(c.sub.copy(.28f))) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(c.accent))
                }
            },
        )
        if (exact) {
            var editing by remember { mutableStateOf(false) }
            val vm = LocalStudio.current
            val shown = if (whole) (value.toInt() + offset).toString() else (kotlin.math.round(value * 100f) / 100f).toString()
            Pill(shown + suffix, compact = true, mod = Modifier.semantics { contentDescription = shown + suffix }) { if (enabled) editing = true }
            if (editing) {
                vm.NumberEntry(
                    value + offset,
                    (valueRange.start + offset)..(valueRange.endInclusive + offset),
                    whole,
                    { editing = false },
                    even,
                ) {
                    onValueChange(it - offset)
                    onValueChangeFinished?.invoke()
                }
            }
        }
        val origin = default.coerceIn(valueRange)
        val feedback = LocalHapticFeedback.current
        val owner = LocalStudio.current
        Tool(Glyph.Reset, owner.t("Reset value", "Сбросить значение"), if (value == origin) c.sub else c.accent) {
            if (enabled && value != origin) {
                val previous = value
                if (owner.haptic) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onValueChange(origin)
                onValueChangeFinished?.invoke()
                owner.offerUndo {
                    onValueChange(previous)
                    onValueChangeFinished?.invoke()
                }
            }
        }
    }
}

@Composable
fun Field(
    value: String,
    hint: String,
    mod: Modifier = Modifier,
    multi: Boolean = false,
    numeric: Boolean = false,
    search: Boolean = false,
    change: (String) -> Unit,
) {
    Glass(mod.fillMaxWidth(), radius = if (search) 30 else 19) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (search) {
                IconArt(Glyph.Search, colors.sub, 19)
                Spacer(Modifier.width(10.dp))
            }
            BasicTextField(
                value, change, Modifier.weight(1f).padding(vertical = 13.dp).semantics { contentDescription = hint },
                textStyle = TextStyle(
                    color = colors.ink,
                    fontFamily = manrope,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textDirection = if (numeric) TextDirection.Ltr else TextDirection.Content,
                ),
                singleLine = !multi, minLines = if (multi) 4 else 1, maxLines = if (multi) 12 else 1,
                keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
                cursorBrush = SolidColor(colors.accent), decorationBox = { input ->
                    Box {
                        if (value.isEmpty()) Txt(hint, 15, colors.sub)
                        input()
                    }
                },
            )
            if (search && value.isNotEmpty()) Tool(Glyph.Close, LocalStudio.current.t("Clear", "Очистить")) { change("") }
        }
    }
}

@Composable
fun Art(id: Int, size: Int, mod: Modifier = Modifier) {
    Image(painterResource(id), null, mod.size(size.dp))
}

@Composable
fun Strip(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
        content,
    )
}

@Composable
fun RowAction(label: String, value: String = "", icon: Glyph? = null, danger: Boolean = false, click: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = click).padding(horizontal = 8.dp, vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) IconArt(icon, if (danger) colors.danger else colors.accent, 20)
        Txt(label, 16, if (danger) colors.danger else colors.ink, mod = Modifier.weight(1f))
        if (value.isNotEmpty()) Txt(value, 14, colors.accent, true, Modifier.widthIn(max = 145.dp))
    }
}
