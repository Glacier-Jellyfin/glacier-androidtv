package io.github.glacier_jellyfin.androidtv.core.data

import java.util.UUID
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.systemApi

/** The version the server reports now; [Session.server] holds the one stored with it. */
suspend fun Session.serverVersion(): String? = api.systemApi.getPublicSystemInfo().content.version

/** Uploads [text] as a client log. Returns the file name the server gave it. */
suspend fun Session.uploadLog(text: String): String = api.systemApi.logFile(text).content.fileName

/** The address of the signed-in user's picture with the image [tag]. */
fun Session.userImageUrl(tag: String): String = api.imageApi.getUserImageUrl(UUID.fromString(user.userId), tag = tag)
