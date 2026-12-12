package com.meriawaaz.tts

/**
 * Hinglish text ko script ke hisaab se todta hai, taaki Hindi hissa
 * Hindi model se aur English hissa English model se bole jaye.
 */
object Segmenter {

    fun split(text: String): List<Pair<Lang, String>> {
        val out = ArrayList<Pair<Lang, String>>()
        val sb = StringBuilder()
        var cur: Lang? = null

        fun flush() {
            val s = sb.toString().trim()
            if (s.isNotEmpty() && cur != null) out.add(cur!! to s)
            sb.setLength(0)
        }

        for (ch in text) {
            val lang = when {
                isDevanagari(ch) -> Lang.HI
                ch in 'A'..'Z' || ch in 'a'..'z' -> Lang.EN
                else -> null
            }

            if (lang == null) {
                // space, digit, punctuation — jo chal raha hai usi me daalo
                if (cur != null) sb.append(ch)
                continue
            }

            if (cur == null) {
                cur = lang
                sb.append(ch)
            } else if (cur != lang) {
                flush()
                cur = lang
                sb.append(ch)
            } else {
                sb.append(ch)
            }
        }
        flush()

        return if (out.isEmpty()) emptyList() else out
    }

    private fun isDevanagari(ch: Char): Boolean =
        ch.code in 0x0900..0x097F
}
