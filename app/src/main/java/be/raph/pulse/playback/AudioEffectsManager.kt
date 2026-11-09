package be.raph.pulse.playback

import android.media.audiofx.Equalizer
import be.raph.pulse.core.model.EqualizerBands
import be.raph.pulse.core.model.EqualizerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerCapability(val supported: Boolean = false, val message: String = "Lancez un morceau pour vérifier l’égaliseur.")

/** The playback service alone owns the platform effect and its audio-session lifetime. */
class AudioEffectsManager {
    private var effect: Equalizer? = null
    private var settings = EqualizerSettings()
    private val mutableCapability = MutableStateFlow(EqualizerCapability())
    val capability = mutableCapability.asStateFlow()
    fun bind(sessionId: Int) {
        release()
        if (sessionId <= 0) return
        try {
            effect = Equalizer(0, sessionId)
            mutableCapability.value = EqualizerCapability(true, "Égaliseur connecté au lecteur. Les bandes dépendent de l’appareil.")
            apply(settings)
        } catch (_: RuntimeException) {
            effect?.release(); effect = null
            mutableCapability.value = EqualizerCapability(false, "Cet appareil ne fournit pas d’égaliseur audio compatible. Vos profils restent sauvegardés.")
        }
    }
    fun apply(value: EqualizerSettings) {
        settings = value
        val equalizer = effect ?: return
        try {
            val range = equalizer.bandLevelRange
            repeat(equalizer.numberOfBands.toInt()) { index ->
                val band = index.toShort()
                val gain = EqualizerBands.gain(equalizer.getCenterFreq(band) / 1000, value) * 100
                equalizer.setBandLevel(band, gain.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
            equalizer.enabled = value.enabled
        } catch (_: RuntimeException) {
            mutableCapability.value = EqualizerCapability(false, "L’effet audio est indisponible pour cette session.")
        }
    }
    fun release() { try { effect?.release() } catch (_: RuntimeException) { }; effect = null; mutableCapability.value = EqualizerCapability() }
}
