package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.TransitAiAssistant
import com.example.data.local.MueveTDatabase
import com.example.data.location.GpsLocationClient
import com.example.data.repository.TransitRepository
import com.example.ui.components.MueveTHeader
import com.example.ui.components.RouteDetailSheet
import com.example.ui.components.TripSearchSheet
import com.example.ui.screens.AssistantChatScreen
import com.example.ui.screens.ContributeScreen
import com.example.ui.screens.ExploraScreen
import com.example.ui.screens.SavedRoutesScreen
import com.example.ui.theme.CreamBg
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MueveTTheme
import com.example.ui.theme.SoftDivider
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.Terracotta
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MueveTViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Must run before setContent, ViewModels, or any Firebase operation
        configureAppCheck(this, intent)

        val database = MueveTDatabase.getInstance(applicationContext)
        val repository = TransitRepository(database.mueveTDao())
        val gpsClient = GpsLocationClient(applicationContext)
        val aiAssistant = TransitAiAssistant()

        setContent {
            MueveTTheme {
                val vm: MueveTViewModel = viewModel(
                    factory = MueveTViewModel.Factory(repository, gpsClient, aiAssistant)
                )
                MueveTApp(viewModel = vm, repository = repository)
            }
        }
    }
}

@Composable
fun MueveTApp(
    viewModel: MueveTViewModel,
    repository: TransitRepository,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = uiState.selectedTab != AppTab.EXPLORA) {
        viewModel.selectTab(AppTab.EXPLORA)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
        if (granted && uiState.selectedTab == AppTab.CONTRIBUIR) {
            viewModel.toggleGpsRouteRecording()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    val requestOrRefreshGps: () -> Unit = {
        if (uiState.hasLocationPermission) {
            viewModel.refreshGpsFix()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    val toggleContributeGps: () -> Unit = {
        if (uiState.hasLocationPermission) {
            viewModel.toggleGpsRouteRecording()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = CreamBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                MueveTHeader(
                    hasGpsFix = uiState.hasLocationPermission && uiState.currentGpsLocation != null,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    MueveTBottomBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    MueveTNavRail(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }

                when (uiState.selectedTab) {
                    AppTab.EXPLORA -> ExploraScreen(
                        uiState = uiState,
                        onSelectRouteOnMap = viewModel::selectRouteOnMap,
                        onOpenRouteDetail = viewModel::openRouteDetail,
                        onToggleSaveRoute = viewModel::toggleSavedRoute,
                        onSelectFilter = viewModel::selectFilter,
                        onOpenTripSearch = viewModel::openTripSearch,
                        onClearTripSearch = viewModel::clearTripSearch,
                        onRequestLocationOrRecenter = requestOrRefreshGps,
                        onReportClick = { viewModel.openContributeForRoute() },
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.GUARDADAS -> SavedRoutesScreen(
                        savedRoutes = uiState.savedRoutes,
                        onOpenRouteDetail = viewModel::openRouteDetail,
                        onToggleSaveRoute = viewModel::toggleSavedRoute,
                        onExploreClick = { viewModel.selectTab(AppTab.EXPLORA) },
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.CONTRIBUIR -> ContributeScreen(
                        uiState = uiState,
                        onSelectRoute = viewModel::selectContributeRoute,
                        onToggleNewRouteMode = viewModel::setContributeRouteMode,
                        onUpdateNewRouteCode = viewModel::updateNewRouteCode,
                        onUpdateNewRouteOrigin = viewModel::updateNewRouteOrigin,
                        onUpdateNewRouteDestination = viewModel::updateNewRouteDestination,
                        onUpdateNewRouteType = viewModel::updateNewRouteType,
                        onSelectCapacity = viewModel::selectContributeCapacity,
                        onUpdateFare = viewModel::updateFareText,
                        onAddStop = viewModel::addStopToContribution,
                        onRemoveStop = viewModel::removeStopFromContribution,
                        onToggleGpsTracking = toggleContributeGps,
                        onCaptureGpsWaypoint = {
                            if (uiState.hasLocationPermission) {
                                viewModel.captureCurrentGpsWaypoint()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        },
                        onSubmitReport = viewModel::submitContribution,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.ASISTENTE -> AssistantChatScreen(
                        messages = uiState.chatMessages,
                        selectedModel = uiState.selectedAiModel,
                        isSending = uiState.isChatSending,
                        errorMessage = uiState.chatErrorMessage,
                        onSelectModel = viewModel::selectAiModel,
                        onSendMessage = viewModel::sendChatMessage,
                        onClearChat = viewModel::clearChat,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (uiState.isTripSearchOpen) {
        TripSearchSheet(
            initialOrigin = uiState.originQuery,
            initialDestination = uiState.destinationQuery,
            onDismiss = viewModel::closeTripSearch,
            onApplySearch = viewModel::applyTripSearch,
            onClearSearch = viewModel::clearTripSearch,
        )
    }

    val detailRoute = uiState.detailSheetRouteId?.let { id ->
        uiState.allRoutes.firstOrNull { it.id == id }
    }
    if (detailRoute != null) {
        val routeReports by repository.observeReportsForRoute(detailRoute.id)
            .collectAsState(initial = emptyList())
        RouteDetailSheet(
            route = detailRoute,
            reports = routeReports,
            onDismiss = viewModel::closeRouteDetail,
            onToggleSave = { viewModel.toggleSavedRoute(detailRoute) },
            onMarkTraveled = { viewModel.markRouteAsTraveled(detailRoute) },
            onReportRoute = { viewModel.openContributeForRoute(detailRoute.id) },
        )
    }
}

@Composable
private fun MueveTBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Column(modifier = Modifier.background(SurfaceWhite)) {
        HorizontalDivider(color = SoftDivider, thickness = 1.dp)
        NavigationBar(
            containerColor = SurfaceWhite,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
        ) {
            NavigationBarItem(
                selected = selectedTab == AppTab.EXPLORA,
                onClick = { onSelectTab(AppTab.EXPLORA) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.EXPLORA) Icons.Filled.Map else Icons.Outlined.Map,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_explora),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selectedTab == AppTab.EXPLORA) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Terracotta,
                    selectedTextColor = Terracotta,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary,
                    indicatorColor = Color.Transparent,
                ),
                modifier = Modifier.testTag("nav_explora"),
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.GUARDADAS,
                onClick = { onSelectTab(AppTab.GUARDADAS) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.GUARDADAS) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_saved),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selectedTab == AppTab.GUARDADAS) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Terracotta,
                    selectedTextColor = Terracotta,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary,
                    indicatorColor = Color.Transparent,
                ),
                modifier = Modifier.testTag("nav_guardadas"),
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.CONTRIBUIR,
                onClick = { onSelectTab(AppTab.CONTRIBUIR) },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_contribute),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selectedTab == AppTab.CONTRIBUIR) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Terracotta,
                    selectedTextColor = Terracotta,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary,
                    indicatorColor = Color.Transparent,
                ),
                modifier = Modifier.testTag("nav_contribuir"),
            )

            NavigationBarItem(
                selected = selectedTab == AppTab.ASISTENTE,
                onClick = { onSelectTab(AppTab.ASISTENTE) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == AppTab.ASISTENTE) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_assistant),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selectedTab == AppTab.ASISTENTE) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Terracotta,
                    selectedTextColor = Terracotta,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary,
                    indicatorColor = Color.Transparent,
                ),
                modifier = Modifier.testTag("nav_asistente"),
            )
        }
    }
}

@Composable
private fun MueveTNavRail(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationRail(
        containerColor = SurfaceWhite,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        NavigationRailItem(
            selected = selectedTab == AppTab.EXPLORA,
            onClick = { onSelectTab(AppTab.EXPLORA) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppTab.EXPLORA) Icons.Filled.Map else Icons.Outlined.Map,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.tab_explora)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Terracotta,
                selectedTextColor = Terracotta,
                unselectedIconColor = InkSecondary,
                unselectedTextColor = InkSecondary,
                indicatorColor = Color.Transparent,
            ),
        )
        NavigationRailItem(
            selected = selectedTab == AppTab.GUARDADAS,
            onClick = { onSelectTab(AppTab.GUARDADAS) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppTab.GUARDADAS) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.tab_saved)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Terracotta,
                selectedTextColor = Terracotta,
                unselectedIconColor = InkSecondary,
                unselectedTextColor = InkSecondary,
                indicatorColor = Color.Transparent,
            ),
        )
        NavigationRailItem(
            selected = selectedTab == AppTab.CONTRIBUIR,
            onClick = { onSelectTab(AppTab.CONTRIBUIR) },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            label = { Text(stringResource(R.string.tab_contribute)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Terracotta,
                selectedTextColor = Terracotta,
                unselectedIconColor = InkSecondary,
                unselectedTextColor = InkSecondary,
                indicatorColor = Color.Transparent,
            ),
        )
        NavigationRailItem(
            selected = selectedTab == AppTab.ASISTENTE,
            onClick = { onSelectTab(AppTab.ASISTENTE) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppTab.ASISTENTE) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.tab_assistant)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = Terracotta,
                selectedTextColor = Terracotta,
                unselectedIconColor = InkSecondary,
                unselectedTextColor = InkSecondary,
                indicatorColor = Color.Transparent,
            ),
        )
    }
}
