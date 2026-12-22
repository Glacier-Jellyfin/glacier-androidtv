package io.github.glacier_jellyfin.androidtv.navigation

/**
 * The name of a destination's screen for the log, such as "Detail": the route's class without its package,
 * arguments and "Route". Arguments are left out as they can hold titles.
 */
internal fun screenName(route: String?): String = route
    ?.substringBefore('/')
    ?.substringBefore('?')
    ?.substringAfterLast('.')
    ?.removeSuffix("Route")
    ?: "unknown"
