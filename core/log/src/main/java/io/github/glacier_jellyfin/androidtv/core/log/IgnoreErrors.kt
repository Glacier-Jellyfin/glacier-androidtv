package io.github.glacier_jellyfin.androidtv.core.log

/**
 * Runs [block] and drops its result and any exception it throws. For best-effort work whose failure has no
 * consequence, like asking for focus on a view that is gone or writing a log line.
 */
inline fun <T> ignoreErrors(block: () -> T) {
    val _ = runCatching(block)
}
