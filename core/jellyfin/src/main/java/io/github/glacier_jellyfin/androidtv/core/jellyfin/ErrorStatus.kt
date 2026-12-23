package io.github.glacier_jellyfin.androidtv.core.jellyfin

import org.jellyfin.sdk.api.client.exception.InvalidStatusException

private const val HTTP_FORBIDDEN = 403

/** Whether the server refused the request (HTTP 403). */
fun Throwable.isForbidden(): Boolean = (this as? InvalidStatusException)?.status == HTTP_FORBIDDEN
