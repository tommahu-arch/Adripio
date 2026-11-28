// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings.Global
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json

fun customIconNames(prefs: SharedPreferences) = runCatching {
    Json.decodeFromString<Map<String, String>>(prefs.getString(Settings.PREF_CUSTOM_ICON_NAMES, Defaults.PREF_CUSTOM_ICON_NAMES)!!)
}.getOrElse { emptyMap() }

@SuppressLint("DiscouragedApi")
fun customIconIds(context: Context, prefs: SharedPreferences) = customIconNames(prefs)
    .mapNotNull { entry ->
        val id = runCatching { context.resources.getIdentifier(entry.value, "drawable", context.packageName) }.getOrNull()
        id?.let { entry.key to it }
    }

/** Derive an index from a number of boolean [settingValues], used to access the matching default value in a defaults arraY */
fun findIndexOfDefaultSetting(vararg settingValues: Boolean): Int {
    var i = -1
    return settingValues.sumOf { i++; if (it) 1.shl(i) else 0 }
}

/** Create pref key that is derived from a [number] of boolean conditions. The [index] is as created by [findIndexOfDefaultSetting]. */
fun createPrefKeyForBooleanSettings(prefix: String, index: Int, number: Int): String =
    "${prefix}_${Array(number) { index.shr(it) % 2 == 1 }.joinToString("_")}"

fun getTransitionAnimationScale(context: Context) =
    Global.getFloat(context.contentResolver, Global.TRANSITION_ANIMATION_SCALE, 1f)

fun isFloatingKeyboardEnabled(context: Context) =
    context.prefs().getBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + context.resources.displayMetrics.widthPixels, false)

fun setFloatingKeyboardEnabled(context: Context, enabled: Boolean) =
    context.prefs().edit { putBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + context.resources.displayMetrics.widthPixels, enabled) }

/** Adripio: while the handwriting pad is showing, the floating frame has its own size (see HandwritingPadView) */
fun isHandwritingPadActive(context: Context) = context.prefs().getBoolean(Settings.PREF_HANDWRITING_PAD_ACTIVE, false)

fun setHandwritingPadActive(context: Context, active: Boolean) =
    context.prefs().edit { putBoolean(Settings.PREF_HANDWRITING_PAD_ACTIVE, active) }

/** the keys are shown below the pad, so the pad area and the keys both have their own saved size */
fun isHandwritingPadWithKeys(context: Context) =
    isHandwritingPadActive(context) && context.prefs().getBoolean(Settings.PREF_HANDWRITING_PAD_KEYS, false)

fun setHandwritingPadKeys(context: Context, keys: Boolean) =
    context.prefs().edit { putBoolean(Settings.PREF_HANDWRITING_PAD_KEYS, keys) }

fun readHandwritingPadHeight(context: Context) = context.prefs().getInt(
    Settings.PREF_HANDWRITING_PAD_HEIGHT_PREFIX + context.resources.displayMetrics.widthPixels,
    context.resources.displayMetrics.heightPixels * 3 / 10)

fun readHandwritingPadWidth(context: Context) = context.prefs().getInt(
    Settings.PREF_HANDWRITING_PAD_WIDTH_PREFIX + context.resources.displayMetrics.widthPixels,
    context.resources.displayMetrics.widthPixels * 6 / 10)

/** height of the keys: only the pad is showing -> the keys have the size of the pad (and are hidden below it) */
fun readFloatingHeight(context: Context): Int {
    val screenWidth = context.resources.displayMetrics.widthPixels
    return if (isHandwritingPadActive(context) && !isHandwritingPadWithKeys(context)) readHandwritingPadHeight(context)
    else context.prefs().getInt(Settings.PREF_FLOATING_HEIGHT_PREFIX + screenWidth, context.resources.displayMetrics.heightPixels / 3)
}

fun readFloatingWidth(context: Context): Int {
    val screenWidth = context.resources.displayMetrics.widthPixels
    return if (isHandwritingPadActive(context) && !isHandwritingPadWithKeys(context)) readHandwritingPadWidth(context)
    else context.prefs().getInt(Settings.PREF_FLOATING_WIDTH_PREFIX + screenWidth, screenWidth / 2)
}

/** width of the whole floating frame: with the keys below the pad it is the wider one of the two */
fun readFloatingFrameWidth(context: Context): Int =
    if (isHandwritingPadWithKeys(context)) maxOf(readFloatingWidth(context), readHandwritingPadWidth(context))
    else readFloatingWidth(context)

/** height the pad area adds above the keys, 0 if the pad is not shown with the keys */
fun readFloatingExtraPadHeight(context: Context) = if (isHandwritingPadWithKeys(context)) readHandwritingPadHeight(context) else 0

fun setFloatingSize(context: Context, width: Int, height: Int) {
    val screenWidth = context.resources.displayMetrics.widthPixels
    val (widthPrefix, heightPrefix) = if (isHandwritingPadActive(context))
        Settings.PREF_HANDWRITING_PAD_WIDTH_PREFIX to Settings.PREF_HANDWRITING_PAD_HEIGHT_PREFIX
    else Settings.PREF_FLOATING_WIDTH_PREFIX to Settings.PREF_FLOATING_HEIGHT_PREFIX
    context.prefs().edit {
        putInt(widthPrefix + screenWidth, width)
        putInt(heightPrefix + screenWidth, height)
    }
}
