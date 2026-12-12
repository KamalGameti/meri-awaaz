package com.meriawaaz.tts

import com.k2fsa.sherpa.onnx.GeneratedAudio
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig

/**
 * sherpa-onnx (Piper VITS) engine ka patla wrapper.
 * Model lazily load hota hai, max 2 model memory me rehte hain.
 */
class TtsEngine {

    private val cache = LinkedHashMap<String, OfflineTts>()

    private fun engineFor(v: Voice): OfflineTts {
        cache[v.id]?.let { return it }

        // purane model free karo (RAM bachao)
        while (cache.size >= 2) {
            val first = cache.keys.first()
            cache.remove(first)?.free()
        }

        val cfg = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = v.model.absolutePath,
                    tokens = v.tokens.absolutePath,
                    dataDir = v.espeakData?.absolutePath ?: "",
                ),
                numThreads = 2,
                debug = false,
            ),
        )

        val t = OfflineTts(config = cfg)
        cache[v.id] = t
        return t
    }

    /**
     * parts: (voice, text) — har hissa us voice se bolega.
     * Return: joda hua audio (ya null agar kuch na bane).
     */
    fun synthesize(parts: List<Pair<Voice, String>>, speed: Float): GeneratedAudio? {
        if (parts.isEmpty()) return null

        var sampleRate = 0
        val acc = ArrayList<Float>(4096)

        for ((voice, text) in parts) {
            val chunk = engineFor(voice).generate(text, 0, speed)
            if (chunk.samples.isEmpty()) continue

            if (sampleRate == 0) sampleRate = chunk.sampleRate
            val pcm = if (chunk.sampleRate == sampleRate) {
                chunk.samples
            } else {
                resample(chunk.samples, chunk.sampleRate, sampleRate)
            }

            for (s in pcm) acc.add(s)
            // hisson ke beech halka pause
            val gap = (sampleRate * 0.12f).toInt()
            repeat(gap) { acc.add(0f) }
        }

        if (sampleRate == 0 || acc.isEmpty()) return null
        return GeneratedAudio(acc.toFloatArray(), sampleRate)
    }

    fun releaseAll() {
        cache.values.forEach { it.free() }
        cache.clear()
    }

    private fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (x.isEmpty() || from <= 0) return x
        val n = (x.size.toLong() * to / from).toInt().coerceAtLeast(1)
        val y = FloatArray(n)
        for (i in 0 until n) {
            val p = i.toDouble() * from / to
            val i0 = p.toInt().coerceIn(0, x.size - 1)
            val i1 = (i0 + 1).coerceAtMost(x.size - 1)
            val f = (p - i0).toFloat()
            y[i] = x[i0] * (1f - f) + x[i1] * f
        }
        return y
    }
}
