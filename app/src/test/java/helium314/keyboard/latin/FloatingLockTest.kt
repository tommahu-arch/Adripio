// SPDX-License-Identifier: GPL-3.0-only
// Adripio
package helium314.keyboard.latin

import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import android.app.KeyguardManager
import android.content.Context
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.isFloatingKeyboardEnabled
import helium314.keyboard.latin.settings.setFloatingKeyboardEnabled
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** the view of a floating keyboard is reused on the lock screen, where the keyboard is always docked */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class FloatingLockTest {
    private val ime = Robolectric.setupService(LatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()

    private fun reloadSettings(locked: Boolean) {
        shadowOf(ime.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setIsDeviceLocked(locked)
        Settings.getInstance().loadSettings(ime, ime.resources.configuration.locales[0],
            InputAttributes(EditorInfo(), false, ime.packageName))
    }

    @Test fun lockedKeyboardLeavesTheFloatingFrame() {
        ime.prefs().edit { clear() }
        setFloatingKeyboardEnabled(ime, true)
        reloadSettings(false)
        ime.setInputView(ime.onCreateInputView())
        switcher.onWindowShown()
        val root = switcher.inputViewRoot!!
        assert(isFloatingKeyboardEnabled(ime))
        assertNotEquals(ViewGroup.LayoutParams.MATCH_PARENT, root.layoutParams.width)

        reloadSettings(true)
        switcher.onWindowShown()
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, root.layoutParams.width)
    }
}
