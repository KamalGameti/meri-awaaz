package com.meriawaaz.tts

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** filesDir/voices/<voice-name>/ ... manage karta hai. */
class VoiceStore(private val ctx: Context) {

    val root: File get() = File(ctx.filesDir, "voices").apply { mkdirs() }

    fun list(): List<Voice> =
        (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory }
            .mapNotNull { Voice.fromDir(it) }
            .sortedBy { it.label.lowercase() }

    fun delete(v: Voice) {
        v.dir.deleteRecursively()
    }

    /**
     * Zip se voice import karo. Zip ke andar ek hi root folder ho to
     * usko voice folder maana jata hai, warna zip ke naam se folder banta hai.
     */
    fun importZip(stream: InputStream, displayName: String): Voice {
        val tmp = File(ctx.cacheDir, "import_${System.currentTimeMillis()}")
        try {
            tmp.mkdirs()
            unzip(stream, tmp)

            var src = tmp
            // wrapper folder hatao (model/… ya vits-piper-…/…)
            while (true) {
                val kids = src.listFiles()?.filter { it.name != "__MACOSX" } ?: break
                if (kids.size == 1 && kids[0].isDirectory) src = kids[0] else break
            }

            val probe = Voice.fromDir(src)
                ?: throw IllegalStateException("Zip me .onnx + tokens.txt nahi mila")

            val clean = displayName
                .removeSuffix(".zip")
                .replace(Regex("[^A-Za-z0-9._ -]"), "_")
                .ifBlank { "voice" }
            var name = clean
            var n = 2
            while (File(root, name).exists()) {
                name = "$clean-$n"
                n++
            }

            val dest = File(root, name)
            try {
                dest.mkdirs()

                // Sirf model wala folder copy karo (extra files chhod do)
                val modelParent = probe.model.parentFile!!
                modelParent.copyRecursively(dest, overwrite = true)

                // espeak-ng-data agar model folder ke bahar hai to bhi le aao
                val espeakOutside = File(src, "espeak-ng-data")
                if (!File(dest, "espeak-ng-data").exists() && espeakOutside.isDirectory) {
                    espeakOutside.copyRecursively(File(dest, "espeak-ng-data"), overwrite = true)
                }

                return Voice.fromDir(dest)
                    ?: throw IllegalStateException("Voice folder banane me dikkat")
            } catch (t: Throwable) {
                dest.deleteRecursively()
                throw t
            }
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun unzip(stream: InputStream, dest: File) {
        ZipInputStream(stream.buffered()).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                val name = e.name.replace('\\', '/')
                if (!e.isDirectory && !name.contains("..") && !name.startsWith("__MACOSX")) {
                    val out = File(dest, name)
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
            }
        }
    }
}
