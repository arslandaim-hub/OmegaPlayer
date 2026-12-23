/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object Main : Screen("main?tab={tab}") {
        fun createRoute(tab: String? = null) = if (tab != null) "main?tab=$tab" else "main"
    }

    data object Player : Screen("player/{videoUri}?from={from}") {
        fun createRoute(rawVideoUri: String, from: String? = null): String {
            val encoded = Uri.encode(rawVideoUri)
            return "player/$encoded" + (if (from != null) "?from=${Uri.encode(from)}" else "")
        }
    }

    data object AudioPlayer : Screen("audio_player/{audioUri}") {
        fun createRoute(rawAudioUri: String): String {
            val encoded = Uri.encode(rawAudioUri)
            return "audio_player/$encoded"
        }
    }

    data object History : Screen("history")
}
