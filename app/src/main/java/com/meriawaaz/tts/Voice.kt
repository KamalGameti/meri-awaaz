package com.meriawaaz.tts

import java.io.File

enum class Lang(val code: String, val label: String) {
    HI("hi", "Hindi"),
    EN("en", "English"),
    OTHER("", "Other");

    companion object {
        fun fromEspeakVoice(v: String?): Lang {
            val s = (v ?: "").lowercase()
            return when {
                s.startsWith("hi") -> HI
                s.startsWith("en") -> EN
                else -> OTHER
            }
        }

        fun guessFromName(name: String): Lang {
            val s = name.lowercase()
            return when {
                s.contains("hi_in") || s.contains("-hi") || s.contains("_hi") || s.contains("hindi") -> HI
                s.contains("en_us") || s.contains("-en") || s.contains("_en") || s.contains("english") -> EN
                else -> OTHER
            }
        }
    }
}

/**
 * Ek voice = ek Piper model folder.
 * Folder me: <name>.onnx + tokens.txt (+ espeak-ng-data/ + <name>.onnx.json)
 */
data class Voice(
    val id: String,
    val dir: File,
    val model: File,
    val tokens: File,
    val espeakData: File?,
    val lang: Lang,
) {
    val label: String get() = id

    companion object {
        /** Folder se voice banao. Galat folder ho to null. */
        fun fromDir(dir: File): Voice? {
            if (!dir.isDirectory) return null
            val onnx = dir.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".onnx") }
                .maxByOrNull { it.length() } ?: return null
            val base = onnx.parentFile ?: return null

            val tokens = File(base, "tokens.txt").takeIf { it.isFile }
                ?: dir.walkTopDown().firstOrNull { it.isFile && it.name == "tokens.txt" }
                ?: return null

            val espeak = File(base, "espeak-ng-data").takeIf { it.isDirectory }
                ?: dir.walkTopDown().firstOrNull { it.isDirectory && it.name == "espeak-ng-data" }

            val cfg = File(onnx.absolutePath + ".json").takeIf { it.isFile }
                ?: base.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".onnx.json") }

            val lang = langFromConfig(cfg) ?: Lang.guessFromName(dir.name)

            return Voice(
                id = dir.name,
                dir = dir,
                model = onnx,
                tokens = tokens,
                espeakData = espeak,
                lang = lang,
            )
        }

        private fun langFromConfig(cfg: File?): Lang? {
            if (cfg == null) return null
            return try {
                val json = org.json.JSONObject(cfg.readText())
                val espeak = json.optJSONObject("espeak")
                val v = espeak?.optString("voice")
                if (v.isNullOrBlank()) null else Lang.fromEspeakVoice(v)
            } catch (t: Throwable) {
                null
            }
        }
    }
}
