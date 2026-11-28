// SPDX-License-Identifier: GPL-3.0-only
package io.adrip.keyboard.ink

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions

/** Spike for the Adripio handwriting mode: pen canvas + ML Kit digital ink, with event and network diagnostics. */
class MainActivity : Activity() {
    private val languages = listOf("en-US", "fr-FR", "de-DE", "es-ES")
    private val manager = RemoteModelManager.getInstance()
    private var model: DigitalInkRecognitionModel? = null
    private var recognizer: DigitalInkRecognizer? = null
    private lateinit var status: TextView
    private lateinit var result: TextView
    private lateinit var events: TextView
    private lateinit var ink: InkView
    private lateinit var spinner: Spinner
    private val eventLog = ArrayDeque<String>()

    private fun logEvent(s: String) {
        Log.i("InkSpike", "[$packageName] $s")
        eventLog.addLast(s)
        while (eventLog.size > 10) eventLog.removeFirst()
        events.text = eventLog.joinToString("\n")
    }

    private fun button(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        setOnClickListener { onClick() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 16, 16, 16) }
        status = TextView(this)
        result = TextView(this).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
        events = TextView(this).apply { typeface = Typeface.MONOSPACE; textSize = 11f }
        ink = InkView(this, ::logEvent)
        spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, languages)
        }
        val row1 = LinearLayout(this).apply {
            addView(spinner)
            addView(button("Download model") { download() })
            addView(button("Delete model") { deleteModel() })
        }
        val finger = CheckBox(this).apply {
            text = "accept finger"
            setOnCheckedChangeListener { _, checked -> ink.acceptFinger = checked }
        }
        val row2 = LinearLayout(this).apply {
            addView(button("Recognize") { recognize() })
            addView(button("Clear") { ink.clear(); result.text = "" })
            addView(finger)
        }
        root.addView(status)
        root.addView(row1)
        root.addView(ink, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(row2)
        root.addView(result)
        root.addView(events)
        setContentView(root)
        // the app is drawn edge to edge: keep the controls clear of the status bar and navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(16 + bars.left, 16 + bars.top, 16 + bars.right, 16 + bars.bottom)
            insets
        }
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) = selectLanguage()
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun selectLanguage() {
        recognizer?.close()
        recognizer = null
        val tag = languages[spinner.selectedItemPosition]
        val id = DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)
        model = id?.let { DigitalInkRecognitionModel.builder(it).build() }
        updateStatus()
    }

    private fun online(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun updateStatus(extra: String = "") {
        val hasInternetPermission = checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED
        val m = model
        var text = "INTERNET permission of this app: $hasInternetPermission | device online: ${online()}"
        status.text = text
        Log.i("InkSpike", "[$packageName] status: $text")
        if (m == null) return
        manager.isModelDownloaded(m).addOnSuccessListener { downloaded ->
            text += "\nmodel ${languages[spinner.selectedItemPosition]} downloaded: $downloaded"
            status.text = text + (if (extra.isEmpty()) "" else "\n$extra")
            Log.i("InkSpike", "[$packageName] model ${languages[spinner.selectedItemPosition]} downloaded=$downloaded $extra")
        }
    }

    private fun download() {
        val m = model ?: return
        updateStatus("downloading...")
        manager.download(m, DownloadConditions.Builder().build())
            .addOnSuccessListener { updateStatus("download finished") }
            .addOnFailureListener { Log.e("InkSpike", "download failed", it); updateStatus("download failed: $it") }
    }

    private fun deleteModel() {
        val m = model ?: return
        manager.deleteDownloadedModel(m)
            .addOnSuccessListener { recognizer?.close(); recognizer = null; updateStatus("model deleted") }
            .addOnFailureListener { updateStatus("delete failed: $it") }
    }

    private fun recognize() {
        val m = model ?: return
        if (ink.strokeCount == 0) return
        manager.isModelDownloaded(m).addOnSuccessListener { downloaded ->
            if (downloaded) doRecognize(m)
            else {
                result.text = "model not downloaded yet: tap \"Download model\" first"
                Log.w("InkSpike", "[$packageName] recognize without downloaded model")
            }
        }
    }

    private fun doRecognize(m: DigitalInkRecognitionModel) {
        val r = recognizer ?: DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(m).build()).also { recognizer = it }
        val start = System.currentTimeMillis()
        r.recognize(ink.toInk())
            .addOnSuccessListener { res ->
                val ms = System.currentTimeMillis() - start
                result.text = res.candidates.take(5).joinToString("  |  ") { it.text } + "   (${ms} ms)"
                Log.i("InkSpike", "[$packageName] recognized in $ms ms, strokes=${ink.strokeCount}: ${result.text}")
            }
            .addOnFailureListener { Log.e("InkSpike", "recognition failed", it); result.text = "recognition failed: $it" }
    }
}
