package com.nessunafiore.meisplayer.player

/** Preajustes en dB sobre 5 puntos de referencia (Hz); se interpolan a las bandas reales del dispositivo. */
object EqualizerPresets {
    val refHz = listOf(60, 230, 910, 3600, 14000)

    data class Preset(val id: String, val gainsDb: List<Float>)

    val all = listOf(
        Preset("flat", listOf(0f, 0f, 0f, 0f, 0f)),
        Preset("bass", listOf(6f, 4f, 0f, 0f, 0f)),
        Preset("treble", listOf(0f, 0f, 0f, 4f, 6f)),
        Preset("vocal", listOf(-2f, 0f, 4f, 3f, -1f)),
        Preset("rock", listOf(5f, 2f, -2f, 3f, 5f)),
        Preset("pop", listOf(-1f, 3f, 4f, 2f, -1f)),
        Preset("jazz", listOf(3f, 1f, -2f, 2f, 4f)),
        Preset("classical", listOf(4f, 2f, -1f, 2f, 3f)),
        Preset("electronic", listOf(5f, 3f, 0f, 2f, 4f)),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** Ganancia en dB para una frecuencia, interpolando en escala logarítmica. */
    fun gainAt(preset: Preset, hz: Int): Float {
        if (hz <= refHz.first()) return preset.gainsDb.first()
        if (hz >= refHz.last()) return preset.gainsDb.last()
        val i = refHz.indexOfLast { it <= hz }
        val lo = Math.log(refHz[i].toDouble()); val hi = Math.log(refHz[i + 1].toDouble())
        val t = ((Math.log(hz.toDouble()) - lo) / (hi - lo)).toFloat()
        return preset.gainsDb[i] + (preset.gainsDb[i + 1] - preset.gainsDb[i]) * t
    }
}
