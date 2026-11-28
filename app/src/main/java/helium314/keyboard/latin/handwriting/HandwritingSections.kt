// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.handwriting

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings

/** The sections of the handwriting pad, in their default order. Names are string resources (see the settings dialog). */
val handwritingSections = listOf("handwriting_toolbar", "handwriting_punctuation", "handwriting_language", "handwriting_pad")

/**
 * The stored order of the sections (name to enabled), with sections that were added later put in at their default
 * place and switched on, and unknown ones removed.
 */
fun readHandwritingSections(prefs: SharedPreferences): List<Pair<String, Boolean>> {
    val stored = prefs.getString(Settings.PREF_HANDWRITING_SECTIONS, Defaults.PREF_HANDWRITING_SECTIONS)!!
        .split(Separators.ENTRY).mapNotNull {
            val split = it.split(Separators.KV)
            if (split.first() in handwritingSections) split.first() to split.last().toBoolean() else null
        }.toMutableList()
    handwritingSections.forEachIndexed { defaultIndex, name ->
        if (stored.none { it.first == name }) {
            // after the section that precedes it by default, if there is one
            val before = handwritingSections.take(defaultIndex).lastOrNull { n -> stored.any { it.first == n } }
            val index = if (before == null) 0 else stored.indexOfFirst { it.first == before } + 1
            stored.add(index, name to true)
        }
    }
    return stored
}

/** makes sure a stored section order contains all sections, so the settings dialog lists them too */
fun upgradeHandwritingSections(prefs: SharedPreferences) {
    if (!prefs.contains(Settings.PREF_HANDWRITING_SECTIONS)) return
    val sections = readHandwritingSections(prefs).joinToString(Separators.ENTRY) { it.first + Separators.KV + it.second }
    if (sections != prefs.getString(Settings.PREF_HANDWRITING_SECTIONS, null))
        prefs.edit { putString(Settings.PREF_HANDWRITING_SECTIONS, sections) }
}
