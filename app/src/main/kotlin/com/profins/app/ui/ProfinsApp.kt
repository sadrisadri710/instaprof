package com.profins.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import com.profins.core.domain.model.LoginProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.profins.app.MainUiState
import com.profins.app.MainViewModel
import com.profins.app.R
import com.profins.app.navigation.TopLevelDestination
import com.profins.core.domain.model.LoginProgress
import com.profins.feature.downloads.MediaViewerRoute
import com.profins.feature.downloads.downloadsScreens
import com.profins.feature.favorites.FavoritesRoute
import com.profins.feature.favorites.favoritesScreen
import com.profins.feature.home.HomeRoute
import com.profins.feature.home.homeScreen
import com.profins.feature.onboarding.AuthErrorDialog
import com.profins.feature.onboarding.OnboardingEntry
import com.profins.feature.onboarding.openLoginPage
import com.profins.feature.search.SearchRoute
import com.profins.feature.search.searchScreen
import com.profins.feature.profile.ProfileRoute
import com.profins.feature.profile.profileScreen
import com.profins.feature.settings.LegalRoute
import com.profins.feature.settings.settingsScreens

@Composable
fun ProfinsApp(state: MainUiState.Ready, viewModel: MainViewModel, appVersion: String) {
    val context = LocalContext.current
    val browserMissing = stringResource(R.string.browser_missing)
    val progress by viewModel.loginProgress.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.openLoginEvents.collect { url -> openLoginPage(context, url, browserMissing) }
    }

    AnimatedContent(
        targetState = state.showOnboarding,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "rootContent",
    ) { onboarding ->
        if (onboarding) {
            OnboardingEntry()
        } else {
            val pendingProfile by viewModel.pendingProfile.collectAsStateWithLifecycle()
            var chooseProvider by rememberSaveable { mutableStateOf(false) }
            MainScaffold(
                appVersion = appVersion,
                onConnect = {
                    if (viewModel.instagramAvailable) chooseProvider = true else viewModel.connect(LoginProvider.FACEBOOK)
                },
                onConnectFacebook = { viewModel.connect(LoginProvider.FACEBOOK) },
                pendingProfile = pendingProfile,
                onPendingProfileConsumed = viewModel::consumePendingProfile,
            )
            if (chooseProvider) {
                ConnectChooserDialog(
                    onChoose = {
                        chooseProvider = false
                        viewModel.connect(it)
                    },
                    onDismiss = { chooseProvider = false },
                )
            }
            val failed = progress as? LoginProgress.Failed
            if (failed != null) AuthErrorDialog(failed.error, viewModel::dismissLoginError)
        }
    }

    if (progress is LoginProgress.InProgress && !state.showOnboarding) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            LinearProgressIndicator(Modifier.fillMaxWidth().testTag("loginProgress"))
        }
    }
}

@Composable
private fun MainScaffold(
    appVersion: String,
    onConnect: () -> Unit,
    onConnectFacebook: () -> Unit,
    pendingProfile: String? = null,
    onPendingProfileConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    LaunchedEffect(pendingProfile) {
        if (pendingProfile != null) {
            navController.navigate(ProfileRoute(pendingProfile)) { launchSingleTop = true }
            onPendingProfileConsumed()
        }
    }
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBottomBar = destination?.hasRoute(LegalRoute::class) != true && destination?.hasRoute(MediaViewerRoute::class) != true
    NotificationPermissionRequest()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { item ->
                        val selected = destination?.hierarchy?.any { it.hasRoute(item.routeClass) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTopLevel(item) },
                            icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                            modifier = Modifier.testTag("nav_${item.name}"),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController = navController, startDestination = HomeRoute) {
            homeScreen(
                contentPadding = padding,
                onSearchClick = { navController.navigateToTopLevel(TopLevelDestination.SEARCH) },
                onConnectClick = onConnect,
                onFavoritesClick = { navController.navigateToTopLevel(TopLevelDestination.FAVORITES) },
                onDownloadsClick = { navController.navigateToTopLevel(TopLevelDestination.DOWNLOADS) },
                onOpenMedia = { navController.navigate(MediaViewerRoute(it)) },
                onOpenProfile = { navController.navigate(ProfileRoute(it)) },
            )
            searchScreen(padding, onOpenProfile = { navController.navigate(ProfileRoute(it)) })
            favoritesScreen(padding, onOpenProfile = { navController.navigate(ProfileRoute(it)) })
            // Başka hesapları görmek yalnızca Facebook girişiyle mümkün: profil ekranı doğrudan onu başlatır.
            profileScreen(padding, onBack = { navController.popBackStack() }, onConnect = onConnectFacebook)
            downloadsScreens(
                contentPadding = padding,
                onOpenMedia = { navController.navigate(MediaViewerRoute(it)) },
                onBack = { navController.popBackStack() },
            )
            settingsScreens(
                appVersion = appVersion,
                contentPadding = padding,
                onConnectClick = onConnect,
                onOpenLegal = { navController.navigate(LegalRoute(it)) },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/** "Bağlan": iki resmi giriş yolu ve farkları. */
@Composable
private fun ConnectChooserDialog(onChoose: (LoginProvider) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.connect_choose_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.connect_choose_facebook_body))
                Text(stringResource(R.string.connect_choose_instagram_body))
            }
        },
        confirmButton = {
            TextButton(onClick = { onChoose(LoginProvider.FACEBOOK) }, modifier = Modifier.testTag("choose_facebook")) {
                Text(stringResource(R.string.connect_choose_facebook))
            }
        },
        dismissButton = {
            TextButton(onClick = { onChoose(LoginProvider.INSTAGRAM) }, modifier = Modifier.testTag("choose_instagram")) {
                Text(stringResource(R.string.connect_choose_instagram))
            }
        },
    )
}

/** Android 13+: indirme bildirimleri için izin bir kez istenir; reddedilirse uygulama çalışmaya devam eder. */
@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
