package io.github.glacier_jellyfin.androidtv.activity

import io.github.glacier_jellyfin.androidtv.core.data.media.ActivityEntry
import java.time.LocalDate
import java.util.UUID

/**
 * The entries without the users the profile excluded in Settings › Activity ([hidden], user ids).
 * The profile's own entries ([self]) always stay.
 */
fun List<ActivityEntry>.withoutHidden(hidden: Set<String>, self: UUID?): List<ActivityEntry> =
    if (hidden.isEmpty()) this else filterNot { it.user.id != self && it.user.id.toString() in hidden }
