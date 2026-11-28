// SPDX-License-Identifier: GPL-3.0-only
package io.adrip.keyboard.ink

/** Constants of the binder protocol, mirrored in the keyboard (HandwritingClient). */
object HandwritingProtocol {
    const val TRANSACTION_LANGUAGES = 1
    const val TRANSACTION_RECOGNIZE = 2

    /** languages the companion offers, the keyboard shows those whose model is downloaded */
    val SUPPORTED_LANGUAGES = listOf("en-US", "fr-FR", "de-DE", "es-ES")
}
