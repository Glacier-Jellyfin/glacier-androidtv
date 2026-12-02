package io.github.glacier_jellyfin.androidtv.core.player

import android.os.Handler
import android.os.Looper
import android.view.View
import io.github.peerless2012.ass.media.AssHandler

/**
 * Moves ASS/SSA subtitles in time. libass-android has no subtitle delay: its view asks libass for the picture at the
 * media time it gets from [AssHandler.videoTimeCallback]. This hooks that callback and passes `time - offset` on, so a
 * positive offset shows the subtitles later.
 *
 * This is a workaround until libass-android offers a subtitle delay itself (an upstream change is planned). Then this
 * class goes away. With an offset of 0 the time is passed on as it is.
 */
internal class AssSubtitleDelay(private val ass: AssHandler) {

    /** How much later the subtitles are shown, in microseconds. */
    @Volatile
    var offsetUs = 0L

    @Volatile
    private var original: ((Long) -> Unit)? = null
    private var wrapper: ((Long) -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    /**
     * Hooks the callback once [view] is attached. The view sets the callback in its own `onAttachedToWindow`, which runs
     * before the listeners, and again on every attach, so the hook is renewed each time.
     */
    fun attach(view: View) {
        view.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = install()

                override fun onViewDetachedFromWindow(v: View) = Unit
            },
        )
        if (view.isAttachedToWindow) install()
    }

    private fun install() {
        val current = ass.videoTimeCallback
        // Not wrapped twice.
        if (current == null || current === wrapper) return
        original = current
        val hook: (Long) -> Unit = { timeUs -> original?.invoke(timeUs - offsetUs) }
        wrapper = hook
        ass.videoTimeCallback = hook
    }

    /** Draws again at the last time, so a new offset shows while the playback is paused. */
    fun redraw() {
        main.post { original?.invoke(ass.videoTime - offsetUs) }
    }
}
