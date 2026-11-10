package be.raph.pulse.playback

import android.media.audiofx.Equalizer
import be.raph.pulse.core.model.EqualizerBands
import be.raph.pulse.core.model.EqualizerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A band exactly as the device's effect reports it: center frequency and the level really applied. */
data class EqualizerBand(val centerHz: Int, val levelMillibels: Int)

data class EqualizerCapability(
    val supported: Boolean = false,
    /** True only when the effect is enabled and this app controls it. */
    val active: Boolean = false,
    val bands: List<EqualizerBand> = emptyList(),
    val message: String = "Lancez un morceau pour vérifier l’égaliseur.",
)

/** The playback service alone owns the platform effect and its audio-session lifetime. */
class AudioEffectsManager(private val report: (Throwable) -> Unit = {}) {
    private var effect: Equalizer? = null
    private var sessionId = 0
    private var settings = EqualizerSettings()
    private val mutableCapability = MutableStateFlow(EqualizerCapability())
    val capability = mutableCapability.asStateFlow()

    fun bind(sessionId: Int) {
        release()
        this.sessionId = sessionId
        attach()
    }

    /** Retries when playback starts: some devices refuse the effect until the session has an active track. */
    fun ensureAttached() {
        if (effect == null && sessionId > 0) attach()
    }

    private fun attach() {
        if (sessionId <= 0) return
        try {
            effect = Equalizer(0, sessionId).also { equalizer ->
                // Another app or a system effect can take control; settings are re-applied when it is given back.
                equalizer.setControlStatusListener { _, granted -> if (granted) apply(settings) else publish(equalizer) }
            }
            apply(settings)
        } catch (failure: RuntimeException) {
            report(failure)
            effect?.release()
            effect = null
            mutableCapability.value = EqualizerCapability(message = "Cet appareil ne fournit pas d’égaliseur audio compatible. Vos profils restent sauvegardés.")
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
            publish(equalizer)
        } catch (failure: RuntimeException) {
            report(failure)
            mutableCapability.value = EqualizerCapability(message = "L’effet audio est indisponible pour cette session.")
        }
    }

    private fun publish(equalizer: Equalizer) {
        try {
            val bands = List(equalizer.numberOfBands.toInt()) { index ->
                EqualizerBand(equalizer.getCenterFreq(index.toShort()) / 1000, equalizer.getBandLevel(index.toShort()).toInt())
            }
            val control = equalizer.hasControl()
            val enabled = equalizer.enabled
            val message = when {
                !control -> "Un autre effet audio du téléphone contrôle l’égaliseur. Vos réglages seront appliqués dès qu’il sera libéré."
                enabled -> "Égaliseur actif sur la lecture en cours."
                else -> "Égaliseur désactivé : activez-le ou déplacez un curseur pour l’entendre."
            }
            mutableCapability.value = EqualizerCapability(true, enabled && control, bands, message)
        } catch (failure: RuntimeException) {
            report(failure)
        }
    }

    fun release() {
        try {
            effect?.release()
        } catch (_: RuntimeException) {
        }
        effect = null
        sessionId = 0
        mutableCapability.value = EqualizerCapability()
    }
}
