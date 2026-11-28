// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.handwriting

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import helium314.keyboard.latin.utils.Log
import java.util.concurrent.Executors

/** One stroke of ink: x, y and time in ms of each point. */
class InkStroke {
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    val ts = ArrayList<Long>()
    fun add(x: Float, y: Float, t: Long) { xs.add(x); ys.add(y); ts.add(t) }
    val size get() = xs.size
}

/**
 * Talks to the companion app "Adripio Ink" (io.adrip.keyboard.ink), which has the handwriting models and the recognizer.
 * The keyboard itself has no INTERNET permission, only the companion has (to download models).
 * The companion only answers apps that are signed with the same key.
 * Handwriting is available if the companion is installed and at least one language model is downloaded.
 */
object HandwritingClient {
    private const val TAG = "HandwritingClient"
    const val PACKAGE = "io.adrip.keyboard.ink"
    // transaction codes, see HandwritingProtocol in the companion
    private const val TRANSACTION_LANGUAGES = 1
    private const val TRANSACTION_RECOGNIZE = 2

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var binder: IBinder? = null
    private var binding = false
    private val whenConnected = ArrayList<(IBinder) -> Unit>()

    /** language tags (e.g. en-US) with a downloaded model, empty if the companion is missing */
    @Volatile var languages: List<String> = emptyList()
        private set
    val available get() = languages.isNotEmpty()

    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    /** [listener] is called on the main thread when [available] or [languages] changed */
    fun addListener(listener: () -> Unit) { listeners.add(listener) }
    fun removeListener(listener: () -> Unit) { listeners.remove(listener) }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            binder = service
            binding = false
            val callbacks = ArrayList(whenConnected)
            whenConnected.clear()
            callbacks.forEach { it(service) }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            binder = null
        }

        override fun onBindingDied(name: ComponentName) {
            binder = null
            binding = false
        }
    }

    private fun withBinder(context: Context, action: (IBinder) -> Unit, onFailure: () -> Unit) {
        binder?.let { return action(it) }
        whenConnected.add(action)
        if (binding) return
        binding = true
        val intent = Intent().setComponent(ComponentName(PACKAGE, "$PACKAGE.InkService"))
        val ok = try {
            context.applicationContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (e: SecurityException) {
            Log.w(TAG, "bind failed", e)
            false
        }
        if (!ok) { // companion not installed
            binding = false
            whenConnected.clear()
            onFailure()
        }
    }

    /** (re)reads the downloaded languages from the companion, notifies the listeners on changes */
    fun refresh(context: Context) {
        withBinder(context, { b ->
            executor.execute {
                val result = try { transactLanguages(b) } catch (e: Exception) {
                    Log.w(TAG, "languages query failed", e)
                    emptyList()
                }
                main.post { setLanguages(result) }
            }
        }, { setLanguages(emptyList()) })
    }

    private fun setLanguages(new: List<String>) {
        Log.i(TAG, "downloaded languages: $new")
        if (new == languages) return
        languages = new
        listeners.forEach { it() }
    }

    private fun transactLanguages(b: IBinder): List<String> {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            b.transact(TRANSACTION_LANGUAGES, data, reply, 0)
            reply.readException()
            return reply.createStringArrayList() ?: emptyList()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /** Recognizes [strokes] with the model of [language], [callback] is called on the main thread, with an empty list on failure. */
    fun recognize(context: Context, language: String, strokes: List<InkStroke>, callback: (List<String>) -> Unit) {
        withBinder(context, { b ->
            executor.execute {
                val start = System.currentTimeMillis()
                val result = try { transactRecognize(b, language, strokes) } catch (e: Exception) {
                    Log.w(TAG, "recognition failed", e)
                    emptyList()
                }
                Log.i(TAG, "recognized $language, ${strokes.size} strokes, ${System.currentTimeMillis() - start} ms: ${result.take(3)}")
                main.post { callback(result) }
            }
        }, { callback(emptyList()) })
    }

    private fun transactRecognize(b: IBinder, language: String, strokes: List<InkStroke>): List<String> {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeString(language)
            data.writeInt(strokes.size)
            for (s in strokes) {
                data.writeInt(s.size)
                data.writeFloatArray(s.xs.toFloatArray())
                data.writeFloatArray(s.ys.toFloatArray())
                data.writeLongArray(s.ts.toLongArray())
            }
            if (!b.transact(TRANSACTION_RECOGNIZE, data, reply, 0)) return emptyList() // e.g. rejected (wrong signature)
            reply.readException()
            return reply.createStringArrayList() ?: emptyList()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }
}
