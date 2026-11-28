// SPDX-License-Identifier: GPL-3.0-only
package io.adrip.keyboard.ink

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Bound service used by the Adripio keyboard (and only by apps signed with the same key).
 * Protocol (Binder transactions, see [HandwritingProtocol]):
 *  - TRANSACTION_LANGUAGES: reply: String[] of language tags whose model is downloaded
 *  - TRANSACTION_RECOGNIZE: in: language tag, stroke count, then per stroke: point count, x[], y[], t[]; reply: String[] candidates
 */
class InkService : Service() {
    private val recognizers = ConcurrentHashMap<String, DigitalInkRecognizer>()
    private val manager = RemoteModelManager.getInstance()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        recognizers.values.forEach { it.close() }
        recognizers.clear()
        super.onDestroy()
    }

    private fun model(tag: String): DigitalInkRecognitionModel? =
        DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)?.let { DigitalInkRecognitionModel.builder(it).build() }

    private fun downloadedLanguages(): List<String> = HandwritingProtocol.SUPPORTED_LANGUAGES.filter {
        val m = model(it) ?: return@filter false
        try {
            Tasks.await(manager.isModelDownloaded(m), 5, TimeUnit.SECONDS)
        } catch (e: Exception) {
            Log.w(TAG, "isModelDownloaded($it) failed", e)
            false
        }
    }

    private fun recognize(tag: String, ink: Ink): List<String> {
        val m = model(tag) ?: return emptyList()
        val recognizer = recognizers.getOrPut(tag) { DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(m).build()) }
        val result = Tasks.await(recognizer.recognize(ink), 10, TimeUnit.SECONDS)
        return result.candidates.map { it.text }
    }

    private val binder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            // only the keyboard (same signing key) may use this
            val uid = getCallingUid()
            if (packageManager.checkSignatures(uid, Process.myUid()) != PackageManager.SIGNATURE_MATCH) {
                Log.w(TAG, "rejected call from uid $uid")
                return false
            }
            when (code) {
                HandwritingProtocol.TRANSACTION_LANGUAGES -> {
                    reply?.writeNoException()
                    reply?.writeStringList(downloadedLanguages())
                    return true
                }
                HandwritingProtocol.TRANSACTION_RECOGNIZE -> {
                    val tag = data.readString() ?: return false
                    val strokes = data.readInt()
                    val ink = Ink.builder()
                    repeat(strokes) {
                        val n = data.readInt()
                        val xs = FloatArray(n).also { data.readFloatArray(it) }
                        val ys = FloatArray(n).also { data.readFloatArray(it) }
                        val ts = LongArray(n).also { data.readLongArray(it) }
                        val stroke = Ink.Stroke.builder()
                        for (i in 0 until n) stroke.addPoint(Ink.Point.create(xs[i], ys[i], ts[i]))
                        ink.addStroke(stroke.build())
                    }
                    val candidates = try {
                        recognize(tag, ink.build())
                    } catch (e: Exception) {
                        Log.e(TAG, "recognition failed", e)
                        emptyList()
                    }
                    reply?.writeNoException()
                    reply?.writeStringList(candidates)
                    return true
                }
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    companion object {
        private const val TAG = "InkService"
    }
}
