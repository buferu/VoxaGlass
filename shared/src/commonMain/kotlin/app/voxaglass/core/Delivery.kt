package app.voxaglass.core

import kotlinx.serialization.Serializable

@Serializable
enum class Reading { Tone, Ignore, Speak }

@Serializable
enum class Preset { Natural, Technical, Literal, Custom }

@Serializable
data class SymbolRule(val mode: Reading = Reading.Tone, val word: String = "") {
    init {
        require(word.length <= 100)
    }
}

@Serializable
data class SymbolProfile(val preset: Preset = Preset.Natural, val rules: Map<String, SymbolRule> = emptyMap(), val base: Preset = Preset.Natural)

@Serializable
data class Delivery(val speed: Float = 1f, val pitch: Float = 0f, val expression: Float = 1f, val symbols: SymbolProfile? = null) {
    init {
        require(speed in .1f..5f && pitch in -12f..12f && expression in 0f..2f)
    }
}
