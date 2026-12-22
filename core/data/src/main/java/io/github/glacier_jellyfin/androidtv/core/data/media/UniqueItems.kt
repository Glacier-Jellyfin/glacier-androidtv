package io.github.glacier_jellyfin.androidtv.core.data.media

import io.github.glacier_jellyfin.androidtv.core.log.Log
import org.jellyfin.sdk.model.api.BaseItemDto

private const val TAG = "Lists"

/** How many duplicated ids a log line names. */
private const val NAMED_IDS = 5

/** The ids that occur more than once in [ids] with how often, in order of first appearance. */
internal fun <T> duplicateIds(ids: List<T>): List<Pair<T, Int>> =
    ids.groupingBy { it }.eachCount().filterValues { it > 1 }.toList()

/**
 * This list with each [id] once, the first one winning. Compose lazy lists crash on a repeated key, and a server
 * may list a title twice. Dropped entries are logged under [source], by id only.
 */
internal fun <T> List<T>.uniqueBy(source: String, id: (T) -> Any): List<T> {
    val duplicates = duplicateIds(map(id))
    if (duplicates.isEmpty()) return this
    val named = duplicates.take(NAMED_IDS).joinToString { (key, count) -> "$key (${count}x)" }
    val more = if (duplicates.size > NAMED_IDS) " and ${duplicates.size - NAMED_IDS} more" else ""
    Log.w(TAG, "The server listed titles twice in $source: $named$more")
    return distinctBy(id)
}

/** [uniqueBy] the item id. */
internal fun List<BaseItemDto>.uniqueBy(source: String): List<BaseItemDto> = uniqueBy(source) { it.id }
