package com.meriawaaz.tts

import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var store: VoiceStore
    private val engine = TtsEngine()

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var voiceSpinner: Spinner
    private lateinit var textInput: EditText
    private lateinit var speedBar: SeekBar
    private lateinit var speedLabel: TextView
    private lateinit var btnSpeak: Button
    private lateinit var btnShare: Button
    private lateinit var btnImport: Button
    private lateinit var btnDelete: Button

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private var voices: List<Voice> = emptyList()
    private var busy = false
    private var player: MediaPlayer? = null
    private var lastWav: File? = null

    private val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importVoice(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = VoiceStore(this)

        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        voiceSpinner = findViewById(R.id.voiceSpinner)
        textInput = findViewById(R.id.textInput)
        speedBar = findViewById(R.id.speedBar)
        speedLabel = findViewById(R.id.speedLabel)
        btnSpeak = findViewById(R.id.btnSpeak)
        btnShare = findViewById(R.id.btnShare)
        btnImport = findViewById(R.id.btnImport)
        btnDelete = findViewById(R.id.btnDelete)

        if (textInput.text.isNullOrBlank()) {
            textInput.setText("नमस्ते, यह मेरी अपनी आवाज़ है. Hello, this is my cloned voice.")
        }

        speedBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                speedLabel.text = "Speed: ${"%.2f".format(speed())}x"
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        speedLabel.text = "Speed: ${"%.2f".format(speed())}x"

        btnSpeak.setOnClickListener { speak() }
        btnShare.setOnClickListener { shareWav() }
        btnImport.setOnClickListener { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        btnDelete.setOnClickListener { confirmDelete() }

        voiceSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, pos: Int, id: Long) {
                prefs().edit().putString(KEY_VOICE, voices.getOrNull(pos)?.id).apply()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        refreshVoices()

        if (voices.isEmpty()) {
            status.text = "Koi voice nahi. \"Voice import (.zip)\" dabao."
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
        engine.releaseAll()
        io.shutdown()
    }

    // ---------------- voices ----------------

    private fun prefs() = getSharedPreferences("meriawaaz", MODE_PRIVATE)

    private fun refreshVoices() {
        voices = store.list()
        val labels = voices.map { "${it.label}  ·  ${it.lang.label}" }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        voiceSpinner.adapter = adapter

        val savedId = prefs().getString(KEY_VOICE, null)
        val idx = voices.indexOfFirst { it.id == savedId }
        if (idx >= 0) voiceSpinner.setSelection(idx)

        btnDelete.isEnabled = voices.isNotEmpty()
        btnSpeak.isEnabled = voices.isNotEmpty()
    }

    private fun currentVoice(): Voice? {
        if (voices.isEmpty()) return null
        val i = voiceSpinner.selectedItemPosition
        return voices.getOrNull(i) ?: voices.firstOrNull()
    }

    private fun importVoice(uri: Uri) {
        if (busy) return
        val name = displayName(uri) ?: "voice.zip"
        setBusy("Import ho raha hai…")
        io.execute {
            var err: String? = null
            var v: Voice? = null
            try {
                contentResolver.openInputStream(uri)?.use { ins ->
                    v = store.importZip(ins, name)
                } ?: run { err = "File khul nahi rahi" }
            } catch (t: Throwable) {
                err = t.message ?: t.toString()
            }
            main.post {
                busy = false
                hideBusy()
                if (v != null) {
                    refreshVoices()
                    val idx = voices.indexOfFirst { it.id == v!!.id }
                    if (idx >= 0) voiceSpinner.setSelection(idx)
                    status.text = "Voice add ho gayi: ${v!!.label}"
                    toast("Voice import ho gayi")
                } else {
                    status.text = "Import fail: $err"
                    toast("Import fail — ${err ?: "unknown"}")
                }
            }
        }
    }

    private fun confirmDelete() {
        val v = currentVoice() ?: return
        AlertDialog.Builder(this)
            .setTitle("Delete voice?")
            .setMessage("${v.label} phone se hat jayegi.")
            .setPositiveButton("Delete") { _, _ ->
                io.execute {
                    store.delete(v)
                    engine.releaseAll()
                    main.post {
                        refreshVoices()
                        status.text = "Delete ho gaya"
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- speak ----------------

    private fun speed(): Float = 0.5f + speedBar.progress / 100f

    private fun speak() {
        val text = textInput.text.toString().trim()
        if (text.isEmpty()) {
            toast("Pehle text likho")
            return
        }
        if (busy) return

        val chosen = currentVoice()
        if (chosen == null) {
            toast("Pehle voice import karo")
            return
        }

        setBusy("Bana raha hoon…")
        val sp = speed()

        io.execute {
            var err: String? = null
            var out: File? = null
            try {
                val parts = plan(text, chosen)
                val audio = engine.synthesize(parts, sp)
                if (audio == null || audio.samples.isEmpty()) {
                    err = "Audio nahi bana"
                } else {
                    val dir = File(filesDir, "out").apply { mkdirs() }
                    val f = File(dir, "speech.wav")
                    if (audio.save(f.absolutePath)) out = f else err = "WAV save fail"
                }
            } catch (t: Throwable) {
                err = t.message ?: t.toString()
            }

            main.post {
                busy = false
                hideBusy()
                if (out != null) {
                    lastWav = out
                    btnShare.isEnabled = true
                    status.text = "Taiyaar — play ho raha hai"
                    play(out)
                } else {
                    status.text = "Error: $err"
                    toast("Error: ${err ?: "unknown"}")
                }
            }
        }
    }

    /** Text ko hisson me baant kar sahi model chunta hai (Hinglish support). */
    private fun plan(text: String, chosen: Voice): List<Pair<Voice, String>> {
        val hi = voices.firstOrNull { it.lang == Lang.HI }
        val en = voices.firstOrNull { it.lang == Lang.EN }
        val segs = Segmenter.split(text)
        if (segs.isEmpty()) return listOf(chosen to text)

        val out = ArrayList<Pair<Voice, String>>()
        for ((lang, s) in segs) {
            val v = when (lang) {
                Lang.HI -> hi ?: en ?: chosen
                Lang.EN -> en ?: hi ?: chosen
                Lang.OTHER -> chosen
            }
            out.add(v to s)
        }
        return out
    }

    private fun play(f: File) {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { status.text = "Khatam" }
                prepare()
                start()
            }
        } catch (t: Throwable) {
            status.text = "Play fail: ${t.message}"
        }
    }

    private fun shareWav() {
        val f = lastWav ?: return
        if (!f.exists()) return
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(android.content.Intent.createChooser(send, "WAV share karo"))
    }

    // ---------------- helpers ----------------

    private fun setBusy(msg: String) {
        busy = true
        status.text = msg
        progress.visibility = android.view.View.VISIBLE
        btnSpeak.isEnabled = false
        btnImport.isEnabled = false
    }

    private fun hideBusy() {
        progress.visibility = android.view.View.GONE
        btnSpeak.isEnabled = voices.isNotEmpty()
        btnImport.isEnabled = true
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun displayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) c.getString(i) else null
                } else null
            }
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        private const val KEY_VOICE = "selected_voice"
    }
}
