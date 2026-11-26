package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiModelTier
import com.example.data.ai.ChatMessage
import com.example.data.ai.StreamChatEvent
import com.example.data.ai.TransitAiAssistant
import com.example.data.location.GpsLocationClient
import com.example.data.model.CapacityLevel
import com.example.data.model.GpsPoint
import com.example.data.model.RouteFilter
import com.example.data.model.RouteReport
import com.example.data.model.TransitRoute
import com.example.data.model.TransportType
import com.example.data.repository.TransitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppTab {
    EXPLORA,
    GUARDADAS,
    CONTRIBUIR,
    ASISTENTE,
}

data class ContributeFormState(
    val isNewRouteMode: Boolean = false,
    val selectedRouteId: String = "ruta_76",
    val newRouteCode: String = "",
    val newRouteOrigin: String = "",
    val newRouteDestination: String = "",
    val newRouteType: TransportType = TransportType.CAMION,
    val capacity: CapacityLevel = CapacityLevel.HAY_LUGAR,
    val fareText: String = "10",
    val addedStops: List<String> = emptyList(),
    val isSubmitting: Boolean = false,
)

data class MueveTUiState(
    val selectedTab: AppTab = AppTab.EXPLORA,
    val allRoutes: List<TransitRoute> = emptyList(),
    val filteredRoutes: List<TransitRoute> = emptyList(),
    val recentRoutes: List<TransitRoute> = emptyList(),
    val recommendedRoutes: List<TransitRoute> = emptyList(),
    val savedRoutes: List<TransitRoute> = emptyList(),
    val recentReports: List<RouteReport> = emptyList(),
    val originQuery: String = "",
    val destinationQuery: String = "",
    val selectedFilter: RouteFilter = RouteFilter.FASTEST,
    val selectedRouteId: String = "ruta_76",
    val detailSheetRouteId: String? = null,
    val isTripSearchOpen: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val currentGpsLocation: GpsPoint? = null,
    val isRecordingGpsPath: Boolean = false,
    val recordedGpsTrail: List<GpsPoint> = emptyList(),
    val contributeForm: ContributeFormState = ContributeFormState(),
    val snackbarMessage: String? = null,
    val chatMessages: List<ChatMessage> = emptyList(),
    val selectedAiModel: AiModelTier = AiModelTier.GENERAL,
    val isChatSending: Boolean = false,
    val chatErrorMessage: String? = null,
)

private data class LocalUiControls(
    val selectedTab: AppTab = AppTab.EXPLORA,
    val originQuery: String = "",
    val destinationQuery: String = "",
    val selectedFilter: RouteFilter = RouteFilter.FASTEST,
    val selectedRouteId: String = "ruta_76",
    val detailSheetRouteId: String? = null,
    val isTripSearchOpen: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val currentGpsLocation: GpsPoint? = null,
    val isRecordingGpsPath: Boolean = false,
    val recordedGpsTrail: List<GpsPoint> = emptyList(),
    val contributeForm: ContributeFormState = ContributeFormState(),
    val snackbarMessage: String? = null,
    val chatMessages: List<ChatMessage> = emptyList(),
    val selectedAiModel: AiModelTier = AiModelTier.GENERAL,
    val isChatSending: Boolean = false,
    val chatErrorMessage: String? = null,
)

class MueveTViewModel(
    private val repository: TransitRepository,
    private val gpsClient: GpsLocationClient,
    private val aiAssistant: TransitAiAssistant,
) : ViewModel() {

    private var chatJob: Job? = null

    private val controls = MutableStateFlow(
        LocalUiControls(hasLocationPermission = gpsClient.hasLocationPermission())
    )
    private var gpsTrackingJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            if (gpsClient.hasLocationPermission()) {
                refreshGpsFix()
            }
        }
    }

    val uiState: StateFlow<MueveTUiState> = combine(
        repository.allRoutes,
        repository.savedRoutes,
        repository.recentReports,
        controls,
    ) { routes, saved, reports, ctrl ->
        val hasQuery = ctrl.originQuery.isNotBlank() || ctrl.destinationQuery.isNotBlank()
        val matching = if (hasQuery) {
            routes.filter { route ->
                val oMatch = ctrl.originQuery.isBlank() ||
                    ctrl.originQuery.equals("Mi ubicación actual", ignoreCase = true) ||
                    route.matchesKeyword(ctrl.originQuery)
                val dMatch = ctrl.destinationQuery.isBlank() || route.matchesKeyword(ctrl.destinationQuery)
                oMatch && dMatch
            }
        } else {
            routes
        }

        val sorted = when (ctrl.selectedFilter) {
            RouteFilter.FASTEST -> matching.sortedBy { it.durationMinutes }
            RouteFilter.CHEAPEST -> matching.sortedBy { it.priceMxn }
            RouteFilter.LEAST_CROWDED -> matching.sortedWith(
                compareBy<TransitRoute> { it.capacity.activeBars }.thenBy { it.durationMinutes }
            )
        }

        val recent = routes
            .filter { it.lastTraveledAt != null }
            .sortedByDescending { it.lastTraveledAt }

        val preferredDestinations = recent.map { it.destination.lowercase() }.toSet()
        val recommended = routes
            .filter { route ->
                recent.none { it.id == route.id } &&
                    (preferredDestinations.contains(route.destination.lowercase()) ||
                        route.capacity == CapacityLevel.HAY_LUGAR)
            }
            .sortedBy { it.durationMinutes }
            .take(3)

        val validSelectedId = if (routes.any { it.id == ctrl.selectedRouteId }) {
            ctrl.selectedRouteId
        } else {
            routes.firstOrNull()?.id ?: "ruta_76"
        }

        val validContributeRouteId = if (routes.any { it.id == ctrl.contributeForm.selectedRouteId }) {
            ctrl.contributeForm.selectedRouteId
        } else {
            routes.firstOrNull()?.id ?: "ruta_76"
        }

        MueveTUiState(
            selectedTab = ctrl.selectedTab,
            allRoutes = routes,
            filteredRoutes = sorted,
            recentRoutes = recent,
            recommendedRoutes = recommended,
            savedRoutes = saved,
            recentReports = reports,
            originQuery = ctrl.originQuery,
            destinationQuery = ctrl.destinationQuery,
            selectedFilter = ctrl.selectedFilter,
            selectedRouteId = validSelectedId,
            detailSheetRouteId = ctrl.detailSheetRouteId,
            isTripSearchOpen = ctrl.isTripSearchOpen,
            hasLocationPermission = ctrl.hasLocationPermission,
            currentGpsLocation = ctrl.currentGpsLocation,
            isRecordingGpsPath = ctrl.isRecordingGpsPath,
            recordedGpsTrail = ctrl.recordedGpsTrail,
            contributeForm = ctrl.contributeForm.copy(selectedRouteId = validContributeRouteId),
            snackbarMessage = ctrl.snackbarMessage,
            chatMessages = ctrl.chatMessages,
            selectedAiModel = ctrl.selectedAiModel,
            isChatSending = ctrl.isChatSending,
            chatErrorMessage = ctrl.chatErrorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MueveTUiState(),
    )

    private fun TransitRoute.matchesKeyword(query: String): Boolean {
        val q = query.trim().lowercase()
        return title.lowercase().contains(q) ||
            origin.lowercase().contains(q) ||
            destination.lowercase().contains(q) ||
            code.lowercase().contains(q) ||
            stops.any { it.name.lowercase().contains(q) }
    }

    fun selectTab(tab: AppTab) {
        controls.update { it.copy(selectedTab = tab) }
    }

    fun openContributeForRoute(routeId: String? = null) {
        controls.update { ctrl ->
            val targetId = routeId ?: ctrl.selectedRouteId
            val routePrice = uiState.value.allRoutes.firstOrNull { it.id == targetId }?.priceMxn
            ctrl.copy(
                selectedTab = AppTab.CONTRIBUIR,
                detailSheetRouteId = null,
                contributeForm = ctrl.contributeForm.copy(
                    isNewRouteMode = false,
                    selectedRouteId = targetId,
                    fareText = routePrice?.toInt()?.toString() ?: ctrl.contributeForm.fareText,
                ),
            )
        }
    }

    fun selectFilter(filter: RouteFilter) {
        controls.update { it.copy(selectedFilter = filter) }
    }

    fun selectRouteOnMap(routeId: String) {
        controls.update { it.copy(selectedRouteId = routeId) }
    }

    fun openRouteDetail(routeId: String) {
        controls.update { it.copy(selectedRouteId = routeId, detailSheetRouteId = routeId) }
    }

    fun closeRouteDetail() {
        controls.update { it.copy(detailSheetRouteId = null) }
    }

    fun openTripSearch() {
        controls.update { it.copy(isTripSearchOpen = true) }
    }

    fun closeTripSearch() {
        controls.update { it.copy(isTripSearchOpen = false) }
    }

    fun applyTripSearch(origin: String, destination: String) {
        controls.update {
            it.copy(
                originQuery = origin.trim(),
                destinationQuery = destination.trim(),
                isTripSearchOpen = false,
            )
        }
    }

    fun clearTripSearch() {
        controls.update { it.copy(originQuery = "", destinationQuery = "") }
    }

    fun toggleSavedRoute(route: TransitRoute) {
        viewModelScope.launch {
            repository.toggleSavedRoute(route.id, route.isSaved)
            val msg = if (!route.isSaved) {
                "Ruta ${route.code} guardada en tus favoritas"
            } else {
                "Ruta ${route.code} quitada de guardadas"
            }
            controls.update { it.copy(snackbarMessage = msg) }
        }
    }

    fun markRouteAsTraveled(route: TransitRoute) {
        viewModelScope.launch {
            repository.recordRouteTraveled(route.id)
            controls.update {
                it.copy(
                    detailSheetRouteId = null,
                    snackbarMessage = "Viaje registrado en Ruta ${route.code}",
                )
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        controls.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            refreshGpsFix()
        } else {
            controls.update {
                it.copy(snackbarMessage = "Permiso de ubicación denegado. Puedes usar el mapa manualmente.")
            }
        }
    }

    fun refreshGpsFix() {
        viewModelScope.launch {
            val point = gpsClient.getLastKnownOrCurrentLocation()
            controls.update { ctrl ->
                ctrl.copy(
                    hasLocationPermission = gpsClient.hasLocationPermission(),
                    currentGpsLocation = point ?: ctrl.currentGpsLocation,
                )
            }
        }
    }

    fun toggleGpsRouteRecording() {
        val currentlyRecording = controls.value.isRecordingGpsPath
        if (currentlyRecording) {
            gpsTrackingJob?.cancel()
            gpsTrackingJob = null
            controls.update { it.copy(isRecordingGpsPath = false) }
            return
        }

        if (!gpsClient.hasLocationPermission()) {
            controls.update {
                it.copy(snackbarMessage = "Activa el permiso de ubicación para trazar la ruta con GPS.")
            }
            return
        }

        controls.update { it.copy(isRecordingGpsPath = true) }
        gpsTrackingJob = viewModelScope.launch {
            val initialFix = gpsClient.getLastKnownOrCurrentLocation()
            if (initialFix != null) {
                controls.update { ctrl ->
                    ctrl.copy(
                        currentGpsLocation = initialFix,
                        recordedGpsTrail = (ctrl.recordedGpsTrail + initialFix).takeLast(50),
                    )
                }
            }
            gpsClient.observeLocationUpdates().collect { point ->
                controls.update { ctrl ->
                    ctrl.copy(
                        currentGpsLocation = point,
                        recordedGpsTrail = (ctrl.recordedGpsTrail + point).takeLast(50),
                    )
                }
            }
        }
    }

    fun captureCurrentGpsWaypoint() {
        viewModelScope.launch {
            val fix = gpsClient.getLastKnownOrCurrentLocation() ?: controls.value.currentGpsLocation
            if (fix != null) {
                controls.update { ctrl ->
                    ctrl.copy(
                        currentGpsLocation = fix,
                        recordedGpsTrail = ctrl.recordedGpsTrail + fix,
                        snackbarMessage = "Punto GPS capturado (${String.format("%.4f, %.4f", fix.lat, fix.lng)})",
                    )
                }
            } else {
                // Fallback synthetic waypoint near current CDMX viewport when device GPS has no fix yet
                val fallback = GpsPoint(19.4285, -99.1615)
                controls.update { ctrl ->
                    ctrl.copy(
                        recordedGpsTrail = ctrl.recordedGpsTrail + fallback,
                        snackbarMessage = "Punto registrado en Cuauhtémoc (esperando señal GPS)",
                    )
                }
            }
        }
    }

    fun setContributeRouteMode(isNewRoute: Boolean) {
        controls.update { ctrl ->
            ctrl.copy(contributeForm = ctrl.contributeForm.copy(isNewRouteMode = isNewRoute))
        }
    }

    fun selectContributeRoute(route: TransitRoute) {
        controls.update { ctrl ->
            ctrl.copy(
                contributeForm = ctrl.contributeForm.copy(
                    isNewRouteMode = false,
                    selectedRouteId = route.id,
                    fareText = if (route.priceMxn % 1.0 == 0.0) {
                        route.priceMxn.toInt().toString()
                    } else {
                        route.priceMxn.toString()
                    },
                )
            )
        }
    }

    fun updateNewRouteCode(value: String) {
        controls.update { it.copy(contributeForm = it.contributeForm.copy(newRouteCode = value)) }
    }

    fun updateNewRouteOrigin(value: String) {
        controls.update { it.copy(contributeForm = it.contributeForm.copy(newRouteOrigin = value)) }
    }

    fun updateNewRouteDestination(value: String) {
        controls.update { it.copy(contributeForm = it.contributeForm.copy(newRouteDestination = value)) }
    }

    fun updateNewRouteType(type: TransportType) {
        controls.update { it.copy(contributeForm = it.contributeForm.copy(newRouteType = type)) }
    }

    fun selectContributeCapacity(capacity: CapacityLevel) {
        controls.update { it.copy(contributeForm = it.contributeForm.copy(capacity = capacity)) }
    }

    fun updateFareText(fare: String) {
        val sanitized = fare.filter { it.isDigit() || it == '.' }
        controls.update { it.copy(contributeForm = it.contributeForm.copy(fareText = sanitized)) }
    }

    fun addStopToContribution(stopName: String) {
        val clean = stopName.trim()
        if (clean.isBlank()) return
        controls.update { ctrl ->
            if (ctrl.contributeForm.addedStops.any { it.equals(clean, ignoreCase = true) }) {
                ctrl
            } else {
                ctrl.copy(
                    contributeForm = ctrl.contributeForm.copy(
                        addedStops = ctrl.contributeForm.addedStops + clean
                    )
                )
            }
        }
    }

    fun removeStopFromContribution(stopName: String) {
        controls.update { ctrl ->
            ctrl.copy(
                contributeForm = ctrl.contributeForm.copy(
                    addedStops = ctrl.contributeForm.addedStops - stopName
                )
            )
        }
    }

    fun submitContribution() {
        val state = controls.value
        val form = state.contributeForm
        val fare = form.fareText.toDoubleOrNull()?.coerceIn(1.0, 250.0) ?: 10.0

        viewModelScope.launch {
            controls.update { it.copy(contributeForm = it.contributeForm.copy(isSubmitting = true)) }
            val fix = state.currentGpsLocation
            if (form.isNewRouteMode) {
                val created = repository.createMappedRouteAndReport(
                    routeCode = form.newRouteCode,
                    origin = form.newRouteOrigin,
                    destination = form.newRouteDestination,
                    transportType = form.newRouteType,
                    capacity = form.capacity,
                    priceMxn = fare,
                    stopNames = form.addedStops,
                    gpsTrail = state.recordedGpsTrail,
                    currentLat = fix?.lat,
                    currentLng = fix?.lng,
                )
                gpsTrackingJob?.cancel()
                gpsTrackingJob = null
                controls.update {
                    it.copy(
                        selectedRouteId = created.id,
                        isRecordingGpsPath = false,
                        recordedGpsTrail = emptyList(),
                        contributeForm = ContributeFormState(selectedRouteId = created.id),
                        snackbarMessage = "¡Nueva ruta ${created.code} mapeada y publicada!",
                    )
                }
            } else {
                repository.submitReportForExistingRoute(
                    routeId = form.selectedRouteId,
                    capacity = form.capacity,
                    priceMxn = fare,
                    addedStopNames = form.addedStops,
                    gpsTrail = state.recordedGpsTrail,
                    currentLat = fix?.lat,
                    currentLng = fix?.lng,
                )
                gpsTrackingJob?.cancel()
                gpsTrackingJob = null
                controls.update {
                    it.copy(
                        isRecordingGpsPath = false,
                        recordedGpsTrail = emptyList(),
                        contributeForm = form.copy(
                            addedStops = emptyList(),
                            isSubmitting = false,
                        ),
                        snackbarMessage = "¡Reporte enviado! La ruta se actualizó en tiempo real.",
                    )
                }
            }
        }
    }

    fun selectAiModel(tier: AiModelTier) {
        controls.update { it.copy(selectedAiModel = tier) }
    }

    fun clearChat() {
        chatJob?.cancel()
        controls.update {
            it.copy(
                chatMessages = emptyList(),
                isChatSending = false,
                chatErrorMessage = null,
            )
        }
    }

    fun sendChatMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || controls.value.isChatSending) return

        val priorHistory = controls.value.chatMessages
        val selectedTier = controls.value.selectedAiModel
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = clean,
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = ChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true,
            modelLabel = "MueveT · ${selectedTier.labelEs}",
        )

        controls.update {
            it.copy(
                chatMessages = priorHistory + userMsg + placeholderMsg,
                isChatSending = true,
                chatErrorMessage = null,
            )
        }

        val routesSummary = uiState.value.allRoutes.joinToString("\n") { r ->
            "- Ruta ${r.code} (${r.title}, ${r.transportType.labelEs}, ${r.durationMinutes} min, ${r.formattedPrice}, ${r.capacity.labelEs})"
        }
        val gps = controls.value.currentGpsLocation

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            try {
                aiAssistant.sendMessageStream(
                    userMessage = clean,
                    history = priorHistory,
                    modelTier = selectedTier,
                    userLat = gps?.lat,
                    userLng = gps?.lng,
                    routesSummary = routesSummary,
                ).collect { event ->
                    when (event) {
                        is StreamChatEvent.PartialText -> {
                            controls.update { ctrl ->
                                ctrl.copy(
                                    chatMessages = ctrl.chatMessages.map { m ->
                                        if (m.id == assistantMsgId) m.copy(text = event.text) else m
                                    }
                                )
                            }
                        }

                        is StreamChatEvent.Completed -> {
                            controls.update { ctrl ->
                                ctrl.copy(
                                    chatMessages = ctrl.chatMessages.map { m ->
                                        if (m.id == assistantMsgId) {
                                            m.copy(
                                                text = event.fullText,
                                                isStreaming = false,
                                                mapsSources = event.mapsSources,
                                            )
                                        } else {
                                            m
                                        }
                                    },
                                    isChatSending = false,
                                )
                            }
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("MueveTChat", "Gemini chat timed out", e)
                controls.update { ctrl ->
                    ctrl.copy(
                        chatMessages = ctrl.chatMessages.filterNot { it.id == assistantMsgId && it.text.isBlank() },
                        isChatSending = false,
                        chatErrorMessage = "La consulta tardó más de 60 segundos. Intenta de nuevo.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MueveTChat", "Gemini chat failed", e)
                controls.update { ctrl ->
                    ctrl.copy(
                        chatMessages = ctrl.chatMessages.filterNot { it.id == assistantMsgId && it.text.isBlank() },
                        isChatSending = false,
                        chatErrorMessage = e.localizedMessage ?: "No se pudo conectar con Gemini.",
                    )
                }
            }
        }
    }

    fun dismissSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        gpsTrackingJob?.cancel()
        chatJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: TransitRepository,
        private val gpsClient: GpsLocationClient,
        private val aiAssistant: TransitAiAssistant,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MueveTViewModel(repository, gpsClient, aiAssistant) as T
        }
    }
}
