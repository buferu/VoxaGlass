package app.voxaglass

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlinx.serialization.Serializable

@Serializable
data class Optics(
    val hue: Float = -1f,
    val warmth: Float = 0f,
    val bend: Float = 1f,
    val fringe: Float = 1f,
    val shine: Float = 1f,
    val glow: Float = 1f,
) {
    init {
        require(
            hue in -1f..360f &&
                warmth in -1f..1f &&
                bend in 0f..2f &&
                fringe in 0f..2f &&
                shine in 0f..2f &&
                glow in 0f..2f,
        )
    }

    fun tune(base: Palette): Palette {
        val accent = if (hue < 0f) {
            base.accent
        } else if (base.light) {
            Color.hsv(hue, .92f, .37f)
        } else {
            Color.hsv(hue, .34f, 1f)
        }
        val tint = if (warmth >= 0f) Color(0xffc47532) else Color(0xff3377ca)
        return base.copy(accent = accent, bg = lerp(base.bg, tint, kotlin.math.abs(warmth) * .075f))
    }
}

@Serializable
data class ThemeRecipe(val name: String, val base: Int, val optics: Optics)

@Composable
fun Studio.ThemeStudio() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    RowAction(t("Theme studio", "Своя тема"), if (expanded) "−" else "+", Glyph.Tune) { expanded = !expanded }
    if (expanded) {
        Txt(t("Accent hue", "Оттенок акцента"))
        PrecisionSettingControl(optics.hue, { optics = optics.copy(hue = it) }, valueRange = -1f..360f, default = -1f, onValueChangeFinished = ::persist)
        Txt(t("Tint warmth", "Теплота стекла"))
        PrecisionSettingControl(optics.warmth, { optics = optics.copy(warmth = it) }, valueRange = -1f..1f, onValueChangeFinished = ::persist)
        listOf(
            t("Refraction", "Преломление"),
            t("Edge dispersion", "Дисперсия"),
            t("Specular light", "Блики"),
            t("Background light", "Подсветка фона"),
        ).forEachIndexed { index, label ->
            Txt(label)
            PrecisionSettingControl(listOf(optics.bend, optics.fringe, optics.shine, optics.glow)[index], {
                optics = when (index) {
                    0 -> optics.copy(bend = it)
                    1 -> optics.copy(fringe = it)
                    2 -> optics.copy(shine = it)
                    else -> optics.copy(glow = it)
                }
            }, valueRange = 0f..2f, default = 1f, onValueChangeFinished = ::persist)
        }
        Field(name, t("Theme name", "Название темы")) { name = it.take(50) }
        Action(t("Save theme", "Сохранить тему")) {
            if (name.isNotBlank()) {
                recipes = recipes.filterNot { it.name == name.trim() } + ThemeRecipe(name.trim(), theme, optics)
                persist()
                name = ""
                expanded = false
            } else {
                message = t("Enter a name", "Введите название")
            }
        }
    }
    recipes.forEach { saved ->
        RowAction(saved.name, if (saved.base == theme && saved.optics == optics) "✓" else "") {
            theme = saved.base
            optics = saved.optics
            persist()
        }
    }
}
