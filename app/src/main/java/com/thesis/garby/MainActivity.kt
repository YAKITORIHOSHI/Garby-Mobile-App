package com.thesis.garby

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.thesis.garby.firestore.AuthState
import com.thesis.garby.firestore.AuthViewModel
import com.thesis.garby.network.NetworkConnectivityManager
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.realtime.GarbyRealtimeDb
import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.OperatorDb
import com.thesis.garby.ui.FloatingDockMetrics
import com.thesis.garby.ui.GarbyBottomBar
import com.thesis.garby.ui.GarbyTab
import com.thesis.garby.ui.HelpScreen
import com.thesis.garby.ui.LocalFloatingDockInset
import com.thesis.garby.ui.LocalKeyboardDockInset
import com.thesis.garby.ui.glass.Backdrop
import com.thesis.garby.ui.glass.GlassBackdrop
import com.thesis.garby.ui.glass.tabEnter
import com.thesis.garby.ui.glass.tabExit
import com.thesis.garby.ui.hideSystemBars
import com.thesis.garby.ui.theme.GarbyTheme
import com.thesis.garby.update.AppUpdateViewModel
import com.thesis.garby.update.UpdateState
import com.thesis.garby.update.installIntent
import java.io.File

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Notifications are optional; the dashboard works either way.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The glass UI is always dark, so the system bars use light icons whatever the theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.hideSystemBars()
        if (savedInstanceState == null) requestNotificationPermission()

        setContent {
            GarbyTheme {
                GarbyApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Re-enter immersive mode after Home/resume, permission prompts and modal windows.
        if (hasFocus) window.hideSystemBars()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
fun GarbyApp() {
    val reducedEffects = LocalPerformanceProfile.current.reducedEffects
    val authViewModel: AuthViewModel = viewModel()
    val updateViewModel: AppUpdateViewModel = viewModel()
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val update by updateViewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(authViewModel) {
        authViewModel.setOnScreen(true)
        onStopOrDispose { authViewModel.setOnScreen(false) }
    }
    val authenticated = authState is AuthState.Authenticated
    // Every start goes through the start page: the update check, then the day's login.
    LaunchedEffect(authenticated) { if (!authenticated || update != UpdateState.Done) updateViewModel.check() }
    val entered = authenticated && update == UpdateState.Done

    if (reducedEffects) {
        // A transition with None still creates AnimatedContent's measurement/subcomposition
        // machinery. The light profile renders a single screen directly.
        Box(Modifier.fillMaxSize()) {
            GarbyAppContent(entered, authViewModel, updateViewModel)
        }
        return
    }

    AnimatedContent(
        targetState = entered,
        transitionSpec = {
            // Signing in: the app grows into place while the start screen lets go.
            (fadeIn(tween(320)) + scaleIn(tween(420), initialScale = 0.94f)) togetherWith
                (fadeOut(tween(200)) + scaleOut(tween(260), targetScale = 1.04f))
        },
        modifier = Modifier.fillMaxSize(),
        label = "entered"
    ) { open ->
        GarbyAppContent(open, authViewModel, updateViewModel)
    }
}

@Composable
private fun GarbyAppContent(entered: Boolean, authViewModel: AuthViewModel, updateViewModel: AppUpdateViewModel) {
    if (entered) {
        // Activity-scoped across tabs, but created only after sign-in. The start page
        // needs neither monitoring state machines nor their coroutine subscriptions.
        val returnViewModel: ReturnViewModel = viewModel()
        val operatorViewModel: OperatorViewModel = viewModel()
        DisposableEffect(authViewModel, returnViewModel, operatorViewModel) {
            val cleanup: () -> Unit = {
                returnViewModel.onSignedOut()
                operatorViewModel.onSignedOut()
            }
            authViewModel.addSessionEndListener(cleanup)
            onDispose { authViewModel.removeSessionEndListener(cleanup) }
        }
        GarbyNavHost(
            returnViewModel = returnViewModel,
            operatorViewModel = operatorViewModel,
            onSignOut = authViewModel::signOut
        )
    } else {
        val authState by authViewModel.authState.collectAsStateWithLifecycle()
        val signingIn by authViewModel.isSigningIn.collectAsStateWithLifecycle()
        val authError by authViewModel.signInError.collectAsStateWithLifecycle()
        val internetAvailable by authViewModel.internetAvailable.collectAsStateWithLifecycle()
        val update by updateViewModel.state.collectAsStateWithLifecycle()
        val context = LocalContext.current
        fun install(apk: File) {
            try {
                context.startActivity(installIntent(context, apk))
            } catch (error: ActivityNotFoundException) {
                Log.w("MainActivity", "This phone has no app installer", error)
                updateViewModel.skip()
            }
        }
        // Android's installer opens by itself once; a turned phone does not open it again.
        var installerShown by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(update) {
            (update as? UpdateState.Ready)?.takeIf { !installerShown }?.let {
                installerShown = true
                install(it.apk)
            }
        }
        StartScreen(
            loggedIn = authState is AuthState.Authenticated,
            isAuthenticating = signingIn,
            errorMessage = authError,
            internetAvailable = internetAvailable,
            update = update,
            onStart = authViewModel::signIn,
            onInstall = ::install,
            onSkipUpdate = updateViewModel::skip
        )
    }
}

/**
 * The five tabs share one dock and keep their own state. Back from any tab returns to Home.
 */
@Composable
private fun GarbyNavHost(
    returnViewModel: ReturnViewModel,
    operatorViewModel: OperatorViewModel,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val reducedEffects = LocalPerformanceProfile.current.reducedEffects
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, operatorViewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            operatorViewModel.observeWhileVisible()
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selected = GarbyTab.fromRoute(backStackEntry?.destination?.route)
    val tabOrder = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    fun tabIndex(route: String?): Int = GarbyTab.fromRoute(route).ordinal * tabOrder

    fun open(tab: GarbyTab) {
        if (navController.currentDestination?.route == tab.route) return
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun refresh(tab: GarbyTab) {
        if (navController.currentDestination?.route != tab.route) return
        if (!NetworkConnectivityManager.isInternetAvailable.value) {
            Toast.makeText(context, "This phone is offline", Toast.LENGTH_SHORT).show()
            return
        }
        when (tab) {
            GarbyTab.Home -> {
                GarbyRealtimeDb.dashboardRefresh.request()
                GarbyRealtimeDb.reportRefresh.request()
                OperatorDb.controlsRefresh.request()
            }
            GarbyTab.Status -> {
                GarbyRealtimeDb.reportRefresh.request()
                OperatorDb.controlsRefresh.request()
            }
            GarbyTab.Map -> operatorViewModel.refreshMap()
            GarbyTab.Help -> return
            GarbyTab.Developer -> {
                GarbyRealtimeDb.dashboardRefresh.request()
                OperatorDb.controlsRefresh.request()
                operatorViewModel.refreshMap()
                operatorViewModel.refreshLogs()
            }
        }
        Toast.makeText(context, "Refreshing ${tab.label}…", Toast.LENGTH_SHORT).show()
    }

    // Keyboard closed: screens pad their content by the whole dock and scroll under its glass.
    // Keyboard open: they end above the stop riding on it instead (BottomBar.kt).
    val dock = remember { FloatingDockMetrics() }
    val density = LocalDensity.current
    val dockInset by remember(density) {
        derivedStateOf { with(density) { if (dock.keyboardPx > 0) 0.dp else dock.restingPx.toDp() } }
    }
    val keyboardDockInset = remember(dock) { { dock.keyboardPx } }
    CompositionLocalProvider(
        LocalFloatingDockInset provides dockInset,
        LocalKeyboardDockInset provides keyboardDockInset
    ) {
        GlassBackdrop(Backdrop.Vivid, Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = GarbyTab.Home.route,
                modifier = Modifier.fillMaxSize()
                    .clipToBounds()
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                enterTransition = {
                    tabEnter(tabIndex(initialState.destination.route), tabIndex(targetState.destination.route), reducedEffects)
                },
                exitTransition = {
                    tabExit(tabIndex(initialState.destination.route), tabIndex(targetState.destination.route), reducedEffects)
                },
                popEnterTransition = {
                    tabEnter(tabIndex(initialState.destination.route), tabIndex(targetState.destination.route), reducedEffects)
                },
                popExitTransition = {
                    tabExit(tabIndex(initialState.destination.route), tabIndex(targetState.destination.route), reducedEffects)
                }
            ) {
                composable(GarbyTab.Home.route) {
                    MainDashboard(returnViewModel = returnViewModel, operatorViewModel = operatorViewModel,
                        onHelp = { open(GarbyTab.Help) }, onSignOut = onSignOut)
                }
                composable(GarbyTab.Status.route) {
                    StatusScreen(viewModel = returnViewModel, operatorViewModel = operatorViewModel)
                }
                composable(GarbyTab.Map.route) { MapScreen(viewModel = operatorViewModel) }
                composable(GarbyTab.Help.route) { HelpScreen() }
                composable(GarbyTab.Developer.route) { DeveloperScreen(viewModel = operatorViewModel) }
            }
            FloatingOperatorDock(
                viewModel = operatorViewModel,
                selected = selected,
                onSelect = ::open,
                onRefresh = ::refresh,
                metrics = dock,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/** Clock and map updates stay outside navigation; only a changed stop state redraws this dock. */
@Composable
private fun FloatingOperatorDock(
    viewModel: OperatorViewModel,
    selected: GarbyTab,
    onSelect: (GarbyTab) -> Unit,
    onRefresh: (GarbyTab) -> Unit,
    metrics: FloatingDockMetrics,
    modifier: Modifier = Modifier
) {
    val stopState by viewModel.stopState.collectAsStateWithLifecycle()
    GarbyBottomBar(selected = selected, onSelect = onSelect, stopState = stopState,
        onStop = { viewModel.send(OperatorAction.Estop) }, modifier = modifier, metrics = metrics,
        onRefresh = onRefresh)
}
