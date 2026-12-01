package app.sparebirds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.auth.AuthRoute
import app.sparebirds.ui.auth.GateSheetHost
import app.sparebirds.ui.community.CommunityRoute
import app.sparebirds.ui.explore.ExploreRoute
import app.sparebirds.ui.gallery.DebugGallery
import app.sparebirds.ui.gallery.GalleryItemScreen
import app.sparebirds.ui.gallery.GalleryScreen
import app.sparebirds.ui.gate.GateReason
import app.sparebirds.ui.gate.GateRequest
import app.sparebirds.ui.myslots.MySlotsRoute
import app.sparebirds.ui.myslots.PostedDetailRoute
import app.sparebirds.ui.nav.Routes
import app.sparebirds.ui.nav.Tab
import app.sparebirds.ui.nav.TabBar
import app.sparebirds.ui.notconfigured.NotConfiguredScreen
import app.sparebirds.ui.post.PostRoute
import app.sparebirds.ui.prefs.PrefsRoute
import app.sparebirds.ui.profile.ProfileRoute
import app.sparebirds.ui.slot.SlotDetailRoute
import app.sparebirds.ui.theme.SpareBirdsTheme
import kotlinx.coroutines.launch

@Composable
fun SpareBirdsRoot(preview: Int? = null, vm: RootViewModel = hiltViewModel()) {
    SpareBirdsTheme {
        val start by vm.start.collectAsStateWithLifecycle()
        val gateRequest by vm.gateRequest.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

        Box(Modifier.fillMaxSize().background(C.ground)) {
            val first = start
            if (preview != null && DebugGallery.entries.isNotEmpty()) {
                GalleryItemScreen(preview)
            } else if (first == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
            } else {
                val nav = rememberNavController()
                AppNav(nav, first, vm)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) { data ->
                Snackbar(containerColor = C.ink, contentColor = C.surface, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                    Text(data.visuals.message)
                }
            }
            GateSheetHost(gateRequest, vm::dismissGate)
        }
    }
}

@Composable
private fun AppNav(nav: NavHostController, start: String, vm: RootViewModel) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val scope = rememberCoroutineScope()

    fun goTab(tab: Tab) {
        if (tab == Tab.Post) {
            vm.gate.runOrGate(GateRequest(GateReason.POST)) { nav.navigate(Routes.POST) { launchSingleTop = true } }
            return
        }
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val toAuth = { nav.navigate(Routes.AUTH) { launchSingleTop = true } }
    val afterAuth: () -> Unit = {
        scope.launch {
            if (!vm.onboarded()) nav.navigate(Routes.prefs(true)) { popUpTo(Routes.AUTH) { inclusive = true } }
            else if (!nav.popBackStack()) nav.navigate(Routes.EXPLORE)
        }
    }
    val openSlot = { id: String -> nav.navigate(Routes.slot(id)) }
    val openPosted = { id: String -> nav.navigate(Routes.posted(id)) }

    Column(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = start, modifier = Modifier.weight(1f)) {
            composable(Routes.NOT_CONFIGURED) {
                NotConfiguredScreen(
                    onLookAround = { nav.navigate(Routes.EXPLORE) },
                    onGallery = if (DebugGallery.entries.isNotEmpty()) ({ nav.navigate(Routes.GALLERY) }) else null,
                )
            }
            composable(Routes.AUTH) {
                AuthRoute(onSignedIn = afterAuth, onSkip = {
                    scope.launch {
                        if (!vm.onboarded()) nav.navigate(Routes.prefs(true)) { popUpTo(Routes.AUTH) { inclusive = true } }
                        else if (!nav.popBackStack()) nav.navigate(Routes.EXPLORE)
                    }
                })
            }
            composable(Routes.PREFS) { e ->
                val onboarding = e.arguments?.getString("mode") == "onboarding"
                PrefsRoute(
                    onboarding = onboarding,
                    onDone = {
                        if (onboarding) nav.navigate(Routes.EXPLORE) { popUpTo(0) { inclusive = true } } else nav.popBackStack()
                    },
                    onBack = { if (!nav.popBackStack()) nav.navigate(Routes.AUTH) },
                )
            }
            composable(Routes.EXPLORE) { ExploreRoute(onOpenSlot = openSlot, onFilters = { nav.navigate(Routes.prefs(false)) }, onSignIn = toAuth) }
            composable(Routes.MY_SLOTS) {
                MySlotsRoute(onOpenSlot = openSlot, onOpenPosted = openPosted, onSignIn = toAuth, onExplore = { goTab(Tab.Explore) }, onPost = { goTab(Tab.Post) })
            }
            composable(Routes.POST) {
                PostRoute(onClose = { nav.popBackStack() }, onPosted = { id -> nav.navigate(Routes.posted(id)) { popUpTo(Routes.POST) { inclusive = true } } })
            }
            composable(Routes.COMMUNITY) { CommunityRoute(onOpenSlot = openSlot) }
            composable(Routes.PROFILE) { ProfileRoute(onSignIn = toAuth, onPrefs = { nav.navigate(Routes.prefs(false)) }) }
            composable(Routes.SLOT) { SlotDetailRoute(onBack = { nav.popBackStack() }, onManage = openPosted) }
            composable(Routes.POSTED) { PostedDetailRoute(onBack = { nav.popBackStack() }) }
            composable(Routes.GALLERY) { GalleryScreen(onOpen = { i -> nav.navigate("gallery/$i") }, onBack = { nav.popBackStack() }) }
            composable(Routes.GALLERY_ITEM) { e -> GalleryItemScreen(e.arguments?.getString("i")?.toIntOrNull() ?: 0) }
        }
        if (route in Routes.tabs) {
            TabBar(Tab.entries.firstOrNull { it.route == route }, ::goTab)
        }
    }
}
