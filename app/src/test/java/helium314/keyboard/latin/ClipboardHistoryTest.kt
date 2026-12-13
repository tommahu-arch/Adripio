// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Robolectric needs Java 21 for newer versions
@Config(sdk = [35])
class ClipboardHistoryTest {

    private fun clip(text: String, sensitive: Boolean) = ClipData.newPlainText("", text).apply {
        if (sensitive)
            description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
    }

    @Test
    fun sensitiveClipsAreNotKeptInTheHistory() {
        val latinIME = Robolectric.setupService(LatinIME::class.java)
        val clipboard = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val dao = ClipboardDao.getInstance(latinIME)!!
        val history = ClipboardHistoryManager(latinIME)
        history.onCreate()
        dao.clear()

        clipboard.setPrimaryClip(clip("hunter2", sensitive = true))
        history.onPrimaryClipChanged()
        assertEquals(0, dao.count())

        // The history itself still works
        clipboard.setPrimaryClip(clip("hello", sensitive = false))
        history.onPrimaryClipChanged()
        assertEquals(listOf("hello"), (0 until dao.count()).map { dao.getAt(it).text })
        history.onDestroy()
    }
}
