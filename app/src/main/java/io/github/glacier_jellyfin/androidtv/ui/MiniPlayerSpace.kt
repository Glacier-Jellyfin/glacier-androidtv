package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Height of the mini player; toasts move below it while it shows. */
const val MINI_PLAYER_HEIGHT = 84

/** The mini player's distance from the top of the screen, where the navigation pill sits too. */
const val MINI_PLAYER_TOP = 34

/** Whether a mini player is on screen; pages without the top navigation show none. */
object MiniPlayerOnScreen {
    var count by mutableIntStateOf(0)
        private set

    val shown: Boolean get() = count > 0

    internal fun enter() {
        count++
    }

    internal fun leave() {
        count--
    }
}

/** The mini player's distance from the right edge of the screen: the same as from the top. */
const val MINI_PLAYER_END = MINI_PLAYER_TOP
