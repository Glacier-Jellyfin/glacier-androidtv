package io.github.glacier_jellyfin.androidtv.ui.info

/** The decoders Media3 picked and what reaches the audio output; see [DecoderListener]. */
data class DecoderInfo(
    val video: String? = null,
    val audio: String? = null,
    val output: AudioOutput? = null,
)
