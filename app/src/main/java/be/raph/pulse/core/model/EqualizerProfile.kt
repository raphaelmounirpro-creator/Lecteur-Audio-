package be.raph.pulse.core.model

data class EqualizerProfile(val id: String, val name: String, val bass: Int, val mid: Int, val treble: Int)
data class EqualizerSettings(val enabled: Boolean = false, val bass: Int = 0, val mid: Int = 0, val treble: Int = 0, val profiles: List<EqualizerProfile> = emptyList())

object EqualizerBands {
    fun gain(centerHz: Int, settings: EqualizerSettings): Int = when {
        centerHz < 250 -> settings.bass
        centerHz <= 4000 -> settings.mid
        else -> settings.treble
    }.coerceIn(-12, 12)
}
