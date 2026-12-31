package io.github.glacier_jellyfin.androidtv.navigation

import android.annotation.SuppressLint
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.glacier_jellyfin.androidtv.activity.ActivityPersonScreen
import io.github.glacier_jellyfin.androidtv.activity.ActivityScreen
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.detail.DetailScreen
import io.github.glacier_jellyfin.androidtv.detail.PersonScreen
import io.github.glacier_jellyfin.androidtv.favorites.FavoritesScreen
import io.github.glacier_jellyfin.androidtv.home.HomeScreen
import io.github.glacier_jellyfin.androidtv.library.FolderScreen
import io.github.glacier_jellyfin.androidtv.library.LibraryScreen
import io.github.glacier_jellyfin.androidtv.library.PhotoScreen
import io.github.glacier_jellyfin.androidtv.livetv.LiveTvPlayerScreen
import io.github.glacier_jellyfin.androidtv.livetv.LiveTvScreen
import io.github.glacier_jellyfin.androidtv.music.MusicPlayerScreen
import io.github.glacier_jellyfin.androidtv.player.PlayerScreen
import io.github.glacier_jellyfin.androidtv.profiles.ProfilesScreen
import io.github.glacier_jellyfin.androidtv.requests.RequestsScreen
import io.github.glacier_jellyfin.androidtv.search.SearchScreen
import io.github.glacier_jellyfin.androidtv.seerr.SeerrScreen
import io.github.glacier_jellyfin.androidtv.settings.SettingsScreen
import io.github.glacier_jellyfin.androidtv.setup.QuickConnectScreen
import io.github.glacier_jellyfin.androidtv.setup.ServerAddressScreen
import io.github.glacier_jellyfin.androidtv.setup.ServerListScreen
import io.github.glacier_jellyfin.androidtv.setup.SignInScreen
import io.github.glacier_jellyfin.androidtv.trailer.TrailerScreen
import io.github.glacier_jellyfin.androidtv.ui.UiEvent

/** Screens without arguments; navigating to one that is already on top does nothing. */
private val SingleScreens = setOf(
    ServerListRoute,
    ServerAddressRoute,
    HomeRoute,
    SettingsRoute,
    FavoritesRoute,
    ActivityRoute,
    RequestsRoute,
    LiveTvRoute,
)

/** Pages about one title or person, which a jump to another title through "More like this" leaves. */
private val TitlePages = listOf(DetailRoute::class, PersonRoute::class, SeerrRoute::class)

private const val TAG = "Navigation"

/** Saved state key of a library entry whose route's title to focus was used. */
private const val OPEN_FOCUS_TAKEN = "openFocusTaken"

/** The route a back stack entry shows, for the kinds of page a breadcrumb leads to or passes; null for any other. */
private fun routeOf(entry: NavBackStackEntry): Any? = with(entry.destination) {
    when {
        hasRoute(DetailRoute::class) -> entry.toRoute<DetailRoute>()
        hasRoute(PersonRoute::class) -> entry.toRoute<PersonRoute>()
        hasRoute(SeerrRoute::class) -> entry.toRoute<SeerrRoute>()
        hasRoute(LibraryRoute::class) -> entry.toRoute<LibraryRoute>()
        hasRoute(FolderRoute::class) -> entry.toRoute<FolderRoute>()
        hasRoute(RequestsRoute::class) -> RequestsRoute
        else -> null
    }
}

/**
 * A breadcrumb level to [target]: when the page is on the back stack with only title pages (or folders) above it,
 * Back goes to it, so the way back stays what it was. A show gets the season and episode to show, a library the
 * title to focus. Returns false when [target] is to replace the current page instead.
 */
@SuppressLint("RestrictedApi")
private fun goBackTo(navController: NavHostController, target: Any): Boolean {
    val entries = navController.currentBackStack.value.filter { it.destination !is NavGraph }
    val routes = entries.map(::routeOf)
    val index = upwardPopIndex(routes, target) ?: return false
    val handle = entries[index].savedStateHandle
    when (target) {
        is DetailRoute -> if (target.seasonId != null && target.focusEpisodeId != null) {
            handle[FOCUS_EPISODE] = target.seasonId to target.focusEpisodeId
        }

        is LibraryRoute -> (routes[index + 1] as? DetailRoute)?.let { handle[RETURN_FOCUS] = it.itemId }
    }
    repeat(entries.size - 1 - index) { navController.popBackStack() }
    return true
}

@Composable
fun GlacierNavHost(
    navController: NavHostController,
    startDestination: Any,
    folderMemory: () -> FolderMemory,
) {
    // The whole back stack is readable only through currentBackStack, which lint reports as
    // library-restricted although Navigation offers no public way to it.
    @SuppressLint("RestrictedApi")
    val navigate: (UiEvent.Navigate) -> Unit = navigate@{ event ->
        Log.d(TAG, "Open ${event.route}")
        if (event.upward && goBackTo(navController, event.route)) return@navigate
        val current = navController.currentDestination?.id
        // The screen under the title and cast pages on top, such as a library or search.
        // It learns the title opened last, to focus that one when Back returns to it.
        val base = if (event.leaveTitles) {
            navController.currentBackStack.value.lastOrNull { entry ->
                TitlePages.none {
                    entry.destination.hasRoute(it)
                }
            }
                ?.also { entry ->
                    (event.route as? DetailRoute)?.let { entry.savedStateHandle[RETURN_FOCUS] = it.itemId }
                }
                ?.destination?.id
        } else {
            null
        }
        // "Fotos & Videos" from the bar opens where the user left it: the top and each folder below it get
        // their screen on the back stack, in one go, so only the last one shows.
        val trail = folderMemory().takeIf {
            event.route == FolderRoute() && !event.clearBackStack && !event.replace &&
                navController.currentDestination?.hasRoute(FolderRoute::class) != true
        }?.takeIf { it.path.isNotEmpty() }
        val route = if (trail != null) FolderRoute(focus = trail.path.first().id.toString()) else event.route
        navController.navigate(route) {
            when {
                event.clearBackStack -> popUpTo(0) { inclusive = true }
                base != null -> popUpTo(base)
                (event.replace || event.leaveTitles) && current != null -> popUpTo(current) { inclusive = true }
            }
            // Only parameterless screens are kept single: a library, genre or
            // detail page with other arguments is a new screen of the same kind.
            launchSingleTop = event.route in SingleScreens
        }
        trail?.path?.forEachIndexed { index, folder ->
            val focus = trail.path.getOrNull(index + 1)?.id?.toString() ?: trail.focusId
            navController.navigate(FolderRoute(folder.id.toString(), folder.name, focus))
        }
        if (event.focusNav) navController.currentBackStackEntry?.savedStateHandle?.set(FOCUS_NAV, true)
    }
    val back: () -> Unit = {
        Log.d(TAG, "Back")
        navController.popBackStack()
    }
    // So the log line before a crash names the screen.
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            Log.i(TAG, "Screen: ${screenName(destination.route)}")
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // The design's screen entrance (gScreen): fade in while rising 14px.
        enterTransition = { fadeIn() + slideInVertically { 14 } },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() },
    ) {
        composable<ServerListRoute> {
            ServerListScreen(onNavigate = navigate, onManualAddress = { navController.navigate(ServerAddressRoute) })
        }
        composable<ServerAddressRoute> { ServerAddressScreen(onNavigate = navigate, onBack = back) }
        composable<SignInRoute> { SignInScreen(onNavigate = navigate) }
        composable<QuickConnectRoute> { QuickConnectScreen(onNavigate = navigate, onBack = back) }
        composable<ProfilesRoute> { ProfilesScreen(onNavigate = navigate) }
        composable<HomeRoute> { entry ->
            HomeScreen(
                onNavigate = navigate,
                takeFocusNav = { entry.savedStateHandle.remove<Boolean>(FOCUS_NAV) == true },
            )
        }
        composable<LibraryRoute> { entry ->
            LibraryScreen(
                onNavigate = navigate,
                takeReturnFocus = { entry.savedStateHandle.remove<String>(RETURN_FOCUS) },
                // Once: coming back to the library later keeps the title the user left it on.
                takeOpenFocus = {
                    val handle = entry.savedStateHandle
                    if (handle.get<Boolean>(OPEN_FOCUS_TAKEN) == true) {
                        null
                    } else {
                        handle[OPEN_FOCUS_TAKEN] = true
                        entry.toRoute<LibraryRoute>().focusId
                    }
                },
            )
        }
        composable<FolderRoute> { FolderScreen(onNavigate = navigate) }
        composable<PhotoRoute> { PhotoScreen(onNavigate = navigate, onBack = back) }
        composable<DetailRoute> { entry ->
            DetailScreen(
                onNavigate = navigate,
                onBack = back,
                takeEpisodeFocus = { entry.savedStateHandle.remove<Pair<String, String>>(FOCUS_EPISODE) },
            )
        }
        composable<PersonRoute> { PersonScreen(onNavigate = navigate) }

        // Later development steps; placeholders keep the navigation testable.
        composable<TrailerRoute> { TrailerScreen(onNavigate = navigate, onBack = back) }
        composable<PlayerRoute> { PlayerScreen(onBack = back) }
        composable<MusicRoute> { MusicPlayerScreen(onBack = back) }
        composable<SearchRoute> { SearchScreen(onNavigate = navigate) }
        composable<SeerrRoute> { SeerrScreen(onNavigate = navigate) }
        composable<SettingsRoute> { SettingsScreen(onNavigate = navigate) }
        composable<FavoritesRoute> { FavoritesScreen(onNavigate = navigate) }
        composable<ActivityRoute> { ActivityScreen(onNavigate = navigate) }
        composable<ActivityPersonRoute> { ActivityPersonScreen(onNavigate = navigate, onBack = back) }
        composable<RequestsRoute> { RequestsScreen(onNavigate = navigate) }
        composable<LiveTvRoute> { LiveTvScreen(onNavigate = navigate) }
        composable<LiveTvPlayerRoute> { LiveTvPlayerScreen(onNavigate = navigate, onBack = back) }
    }
}
