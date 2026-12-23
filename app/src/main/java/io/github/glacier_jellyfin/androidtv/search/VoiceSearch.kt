package io.github.glacier_jellyfin.androidtv.search

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform

private const val TAG = "VoiceSearch"

/**
 * Opens the system's speech dialog and hands the recognised text to [onResult].
 * The dialog records itself, so Glacier needs no microphone permission.
 * Null if this TV cannot do it.
 */
@Composable
fun rememberVoiceSearch(onResult: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val available = remember { canRecognizeSpeech(context) }
    if (!available) return null

    // The interface language, which can differ from the TV's.
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    val prompt = stringResource(R.string.search_placeholder)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // A cancelled dialog carries no results.
        voiceQuery(result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS))?.let(onResult)
    }
    return {
        try {
            launcher.launch(speechIntent(language, prompt))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Opening the speech dialog failed", e)
        }
    }
}

/** The best match of the dialog's [results] as a search query, or null if there is none. */
internal fun voiceQuery(results: List<String>?): String? = results?.firstOrNull { it.isNotBlank() }?.trim()

private fun speechIntent(language: String, prompt: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

/** Amazon documents that Fire TV has no speech recogniser for apps. */
private fun canRecognizeSpeech(context: Context): Boolean {
    if (TvPlatform.of(context) == TvPlatform.FireTv) return false
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    val packages = context.packageManager
    val activity = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        packages.resolveActivity(intent, flags)
    } else {
        @Suppress("DEPRECATION")
        packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    return activity != null
}
