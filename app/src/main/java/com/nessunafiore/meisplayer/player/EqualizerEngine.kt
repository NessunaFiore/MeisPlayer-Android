package com.nessunafiore.meisplayer.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val presetId: String = "flat",
    val bandHz: List<Int> = emptyList(),
    val bandLevels: List<Int> = emptyList(),   // milibelios, lo que ve el usuario
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val bass: Int = 0,                         // 0..100
    val treble: Int = 0,                       // -100..100
)

/**
 * Ecualizador con android.media.audiofx (Equalizer + BassBoost) sobre la sesión de audio de ExoPlayer.
 * Los ajustes se guardan aunque el servicio aún no exista y se aplican al conectarse la sesión.
 */
class EqualizerEngine(private val store: SettingsStore) {
    private var eq: Equalizer? = null
    private var boost: BassBoost? = null
    private val _state = MutableStateFlow(load(EqState()))
    val state: StateFlow<EqState> = _state.asStateFlow()

    @Synchronized
    fun attach(sessionId: Int) {
        if (sessionId == 0) return
        release()
        runCatching {
            val e = Equalizer(0, sessionId)
            val range = e.bandLevelRange
            val hz = (0 until e.numberOfBands.toInt()).map { e.getCenterFreq(it.toShort()) / 1000 }
            eq = e
            boost = runCatching { BassBoost(0, sessionId).takeIf { it.strengthSupported } }.getOrNull()
            val s = _state.value
            val levels = if (s.bandLevels.size == hz.size) s.bandLevels else presetLevels(s.presetId, hz, range[0].toInt(), range[1].toInt())
            _state.value = s.copy(available = true, bandHz = hz, bandLevels = levels, minLevel = range[0].toInt(), maxLevel = range[1].toInt())
            apply()
        }.onFailure { _state.value = _state.value.copy(available = false) }
    }

    @Synchronized
    fun release() {
        runCatching { eq?.release() }; runCatching { boost?.release() }
        eq = null; boost = null
    }

    fun setEnabled(on: Boolean) = change { it.copy(enabled = on) }

    fun setPreset(id: String) = change { s ->
        s.copy(presetId = id, bandLevels = presetLevels(id, s.bandHz, s.minLevel, s.maxLevel), bass = 0, treble = 0)
    }

    fun setBand(index: Int, level: Int) = change { s ->
        s.copy(presetId = "custom", bandLevels = s.bandLevels.toMutableList().also { it[index] = level.coerceIn(s.minLevel, s.maxLevel) })
    }

    fun setBass(value: Int) = change { it.copy(bass = value.coerceIn(0, 100), presetId = custom(it)) }
    fun setTreble(value: Int) = change { it.copy(treble = value.coerceIn(-100, 100), presetId = custom(it)) }
    fun reset() = setPreset("flat")

    private fun custom(s: EqState) = if (s.presetId == "flat" || EqualizerPresets.byId(s.presetId) != null) s.presetId else "custom"

    private fun change(f: (EqState) -> EqState) {
        _state.value = f(_state.value)
        save(_state.value)
        apply()
    }

    @Synchronized
    private fun apply() {
        val s = _state.value
        val e = eq ?: return
        runCatching {
            e.enabled = s.enabled
            val n = s.bandLevels.size
            for (i in 0 until n) e.setBandLevel(i.toShort(), effective(s, i, n).toShort())
            boost?.let { it.enabled = s.enabled && s.bass > 0; it.setStrength((s.bass * 10).toShort()) }
        }
    }

    /** Nivel real de una banda: el del usuario + desplazamiento de graves (bandas bajas) y agudos (bandas altas). */
    private fun effective(s: EqState, i: Int, n: Int): Int {
        if (n <= 1) return s.bandLevels[i]
        val pos = i.toFloat() / (n - 1)
        val half = s.maxLevel * 0.5f
        val bassShift = if (pos < 0.5f) s.bass / 100f * half * (1f - pos * 2f) else 0f
        val trebleShift = if (pos > 0.5f) s.treble / 100f * half * (pos * 2f - 1f) else 0f
        return (s.bandLevels[i] + bassShift + trebleShift).toInt().coerceIn(s.minLevel, s.maxLevel)
    }

    private fun presetLevels(id: String, hz: List<Int>, min: Int, max: Int): List<Int> {
        val p = EqualizerPresets.byId(id) ?: EqualizerPresets.all.first()
        return hz.map { (EqualizerPresets.gainAt(p, it) * 100).toInt().coerceIn(min, max) }
    }

    private fun save(s: EqState) {
        store.putString(
            "eq", JSONObject().put("on", s.enabled).put("preset", s.presetId).put("bass", s.bass).put("treble", s.treble)
                .put("levels", JSONArray(s.bandLevels)).toString(),
        )
    }

    private fun load(base: EqState): EqState = runCatching {
        val o = JSONObject(store.getString("eq") ?: return base)
        val a = o.optJSONArray("levels")
        base.copy(
            enabled = o.optBoolean("on"), presetId = o.optString("preset", "flat"), bass = o.optInt("bass"),
            treble = o.optInt("treble"), bandLevels = a?.let { arr -> List(arr.length()) { arr.getInt(it) } } ?: emptyList(),
        )
    }.getOrDefault(base)
}
