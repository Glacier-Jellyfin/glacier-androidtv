package io.github.glacier_jellyfin.androidtv.ui

import io.github.glacier_jellyfin.androidtv.core.data.media.ActivityUser
import io.github.glacier_jellyfin.androidtv.core.designsystem.AvatarPerson

fun ActivityUser.toAvatar() = AvatarPerson(name = name, initials = initials, imageUrl = imageUrl)
