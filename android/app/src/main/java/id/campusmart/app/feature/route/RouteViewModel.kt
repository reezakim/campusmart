package id.campusmart.app.feature.route

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.location.DeviceLocationHelper
import id.campusmart.app.core.location.LocationFix
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.dto.RouteManeuverDto
import id.campusmart.app.core.network.dto.RouteOptionDto
import id.campusmart.app.core.network.dto.RouteTripDto
import id.campusmart.app.core.network.dto.StartRouteTripRequest
import id.campusmart.app.data.RouteRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.domain.GeoPoint
import id.campusmart.app.domain.NavigationEngine
import id.campusmart.app.domain.NavigationProgressState
import id.campusmart.app.domain.Polyline6Decoder
import id.campusmart.app.domain.RouteManeuver
import id.campusmart.app.navigation.NavigationForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class RouteEndpoint(
    val label: String,
    val address: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val placeKind: String? = null,
    val isCurrentLocation: Boolean = false,
) {
    val hasCoords: Boolean get() = lat != null && lng != null
}

data class FinishedTripPrompt(
    val tripId: Long,
    val arrived: Boolean,
    val actualDurationSeconds: Int,
    val plannedDurationSeconds: Int,
    val defaultConsent: Boolean,
)

data class RouteUiState(
    val origin: RouteEndpoint = RouteEndpoint(label = "Rumah"),
    val destination: RouteEndpoint = RouteEndpoint(label = "Kampus"),
    val savedHome: PlaceEntity? = null,
    val savedCampus: PlaceEntity? = null,
    val transportMode: String = "motorcycle",
    val departNow: Boolean = true,
    val departTime: LocalTime = LocalTime.of(7, 0),
    val timezone: String = "Asia/Jakarta",
    val routeHistoryOptIn: Boolean = false,
    val planning: Boolean = false,
    val locatingOrigin: Boolean = false,
    val routes: List<RouteOptionDto> = emptyList(),
    val decodedPolylines: Map<String, List<GeoPoint>> = emptyMap(),
    val selectedRouteIndex: Int = 0,
    val regionLabel: String = "",
    val errorMessage: String? = null,
    val isNavigating: Boolean = false,
    val rerouting: Boolean = false,
    val navProgress: NavigationProgressState = NavigationProgressState(),
    val currentFix: LocationFix? = null,
    val activeTripId: Long? = null,
    val finishedTripPrompt: FinishedTripPrompt? = null,
    val savingTrip: Boolean = false,
    val showHistorySheet: Boolean = false,
    val historyLoading: Boolean = false,
    val tripHistory: List<RouteTripDto> = emptyList(),
    val message: String? = null,
) {
    val selectedRoute: RouteOptionDto? get() = routes.getOrNull(selectedRouteIndex)
    val selectedPolyline: List<GeoPoint>
        get() = selectedRoute?.let { decodedPolylines[it.routeId] }.orEmpty()
}

class RouteViewModel(
    private val routeRepository: RouteRepository,
    private val settingsRepository: SettingsRepository,
    private val dao: CsDao,
) : ViewModel() {

    private val _state = MutableStateFlow(RouteUiState())
    val state: StateFlow<RouteUiState> = _state.asStateFlow()

    private var user: UserEntity? = null
    private var endpointsInitialized = false
    private var planJob: Job? = null
    private var navLocationJob: Job? = null
    private var navStopObserverJob: Job? = null
    private var rerouteJob: Job? = null
    private var navStartedAtMs: Long = 0L
    private var activeNavAppContext: Context? = null

    init {
        viewModelScope.launch {
            dao.observeUser().collect { u ->
                user = u
                if (u != null) {
                    _state.value = _state.value.copy(timezone = u.timezone)
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.observeSettings().collect { settings ->
                _state.value = _state.value.copy(routeHistoryOptIn = settings.routeHistoryOptIn)
            }
        }
        viewModelScope.launch {
            dao.observeCommute().collect { commutes ->
                val primary = commutes.firstOrNull { it.isPrimary }
                val mapped = when (primary?.transport) {
                    "motorcycle" -> "motorcycle"
                    "car" -> "car"
                    "bicycle" -> "bicycle"
                    "walk", "walking" -> "walking"
                    else -> null
                }
                if (mapped != null && !endpointsInitialized) {
                    _state.value = _state.value.copy(transportMode = mapped)
                }
            }
        }
        viewModelScope.launch {
            dao.observePlaces().collect { places ->
                val home = places.firstOrNull { it.kind == "home" }
                val campus = places.firstOrNull { it.kind == "campus" }
                val prev = _state.value
                if (!endpointsInitialized && (home != null || campus != null)) {
                    endpointsInitialized = true
                    _state.value = prev.copy(
                        savedHome = home,
                        savedCampus = campus,
                        origin = home?.toEndpoint("Rumah") ?: prev.origin,
                        destination = campus?.toEndpoint("Kampus") ?: prev.destination,
                    )
                } else {
                    _state.value = prev.copy(savedHome = home, savedCampus = campus)
                }
            }
        }
    }

    fun setOrigin(endpoint: RouteEndpoint) {
        _state.value = _state.value.copy(
            origin = endpoint,
            routes = emptyList(),
            decodedPolylines = emptyMap(),
            selectedRouteIndex = 0,
            errorMessage = null,
        )
    }

    fun setDestination(endpoint: RouteEndpoint) {
        _state.value = _state.value.copy(
            destination = endpoint,
            routes = emptyList(),
            decodedPolylines = emptyMap(),
            selectedRouteIndex = 0,
            errorMessage = null,
        )
    }

    fun useSavedHomeAsOrigin() {
        val home = _state.value.savedHome ?: return
        setOrigin(home.toEndpoint("Rumah"))
    }

    fun useSavedCampusAsDestination() {
        val campus = _state.value.savedCampus ?: return
        setDestination(campus.toEndpoint("Kampus"))
    }

    fun swapEndpoints() {
        val s = _state.value
        _state.value = s.copy(
            origin = s.destination,
            destination = s.origin,
            routes = emptyList(),
            decodedPolylines = emptyMap(),
            selectedRouteIndex = 0,
            errorMessage = null,
        )
    }

    fun setTransportMode(mode: String) {
        if (_state.value.transportMode == mode) return
        _state.value = _state.value.copy(transportMode = mode, errorMessage = null)
        if (_state.value.origin.hasCoords && _state.value.destination.hasCoords && _state.value.routes.isNotEmpty()) {
            planRoute()
        }
    }

    fun setDepartNow(now: Boolean) {
        _state.value = _state.value.copy(departNow = now)
    }

    fun setDepartTime(time: LocalTime) {
        _state.value = _state.value.copy(departNow = false, departTime = time)
    }

    fun selectRoute(index: Int) {
        if (index in _state.value.routes.indices) {
            _state.value = _state.value.copy(selectedRouteIndex = index)
        }
    }

    fun locateCurrentOrigin(context: Context) = viewModelScope.launch {
        _state.value = _state.value.copy(locatingOrigin = true, errorMessage = null)
        val fix = DeviceLocationHelper.fetchBestFix(context, requirePrecise = false)
        if (fix != null) {
            _state.value = _state.value.copy(
                locatingOrigin = false,
                currentFix = fix,
                origin = RouteEndpoint(
                    label = "Lokasi saya",
                    address = "Posisi GPS (±${fix.accuracyMeters.toInt()} m)",
                    lat = fix.lat,
                    lng = fix.lng,
                    isCurrentLocation = true,
                ),
                routes = emptyList(),
                decodedPolylines = emptyMap(),
            )
        } else {
            _state.value = _state.value.copy(
                locatingOrigin = false,
                message = "Lokasi perangkat belum tersedia atau kurang akurat. Kamu tetap bisa pilih titik di peta.",
            )
        }
    }

    fun planRoute() {
        val s = _state.value
        val oLat = s.origin.lat
        val oLng = s.origin.lng
        val dLat = s.destination.lat
        val dLng = s.destination.lng
        if (oLat == null || oLng == null || dLat == null || dLng == null) {
            _state.value = s.copy(
                errorMessage = "Pilih titik asal dan tujuan di peta terlebih dahulu sebelum mencari rute.",
            )
            return
        }

        planJob?.cancel()
        planJob = viewModelScope.launch {
            _state.value = _state.value.copy(planning = true, errorMessage = null)
            val zone = runCatching { ZoneId.of(_state.value.timezone) }.getOrDefault(ZoneId.of("Asia/Jakarta"))
            val departIso = if (s.departNow) {
                null
            } else {
                ZonedDateTime.of(LocalDate.now(zone), s.departTime, zone)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            }

            // Only cache for home -> campus alarm planning when matching saved places
            val matchesHomeToCampus = s.savedHome?.lat != null && s.savedCampus?.lat != null &&
                s.origin.placeKind == "home" && s.destination.placeKind == "campus"

            when (
                val res = routeRepository.planRoute(
                    originLat = oLat,
                    originLng = oLng,
                    destLat = dLat,
                    destLng = dLng,
                    transportMode = s.transportMode,
                    departAtIso = departIso,
                    alternatives = 2,
                    cacheForAlarmPlanning = matchesHomeToCampus || (!s.origin.isCurrentLocation),
                )
            ) {
                is ApiResult.Success -> {
                    val decoded = res.data.routes.associate { route ->
                        route.routeId to Polyline6Decoder.decode(route.polyline6)
                    }
                    _state.value = _state.value.copy(
                        planning = false,
                        routes = res.data.routes,
                        decodedPolylines = decoded,
                        selectedRouteIndex = 0,
                        regionLabel = res.data.regionLabel,
                        errorMessage = if (res.data.routes.isEmpty()) {
                            "Tidak ada rute yang cocok untuk titik dan moda tersebut."
                        } else {
                            null
                        },
                    )
                }

                is ApiResult.HttpError -> {
                    _state.value = _state.value.copy(
                        planning = false,
                        errorMessage = res.message,
                    )
                }

                is ApiResult.NetworkError -> {
                    _state.value = _state.value.copy(
                        planning = false,
                        errorMessage = "Tidak ada koneksi ke server rute. Coba lagi saat online.",
                    )
                }
            }
        }
    }

    fun startNavigation(context: Context) {
        val appContext = context.applicationContext
        val s = _state.value
        val route = s.selectedRoute ?: return
        val polyline = s.decodedPolylines[route.routeId].orEmpty()
        if (polyline.size < 2) {
            _state.value = s.copy(message = "Geometri rute belum tersedia.")
            return
        }

        val maneuvers = route.maneuvers.map { it.toDomain() }
        val initialNav = NavigationEngine.initialState(
            totalDistanceMeters = route.distanceMeters,
            totalDurationSeconds = route.durationSeconds,
            maneuvers = maneuvers,
        )

        activeNavAppContext = appContext
        navStartedAtMs = System.currentTimeMillis()
        _state.value = s.copy(
            isNavigating = true,
            rerouting = false,
            navProgress = initialNav,
            activeTripId = null,
            finishedTripPrompt = null,
        )

        NavigationForegroundService.start(
            context = appContext,
            title = initialNav.currentInstruction,
            detail = "Sisa ${formatDistance(initialNav.remainingDistanceMeters)} · ${formatDuration(initialNav.remainingDurationSeconds)}",
        )

        // Start backend trip summary record (metadata only; no raw GPS breadcrumb track stored)
        viewModelScope.launch {
            val res = routeRepository.startTrip(
                StartRouteTripRequest(
                    transportMode = route.transportMode,
                    routeFingerprint = route.routeFingerprint,
                    originPlaceId = null,
                    destinationPlaceId = null,
                    originLabel = s.origin.label,
                    destinationLabel = s.destination.label,
                    plannedDistanceMeters = route.distanceMeters,
                    plannedDurationSeconds = route.durationSeconds,
                    estimateSource = route.estimateSource,
                    consentForEta = s.routeHistoryOptIn,
                ),
            )
            if (res is ApiResult.Success && _state.value.isNavigating) {
                _state.value = _state.value.copy(activeTripId = res.data.id)
            }
        }

        navStopObserverJob?.cancel()
        navStopObserverJob = viewModelScope.launch {
            NavigationForegroundService.stopEvents.collect {
                if (_state.value.isNavigating) {
                    endNavigation(appContext, arrived = false, triggeredByService = true)
                }
            }
        }

        navLocationJob?.cancel()
        navLocationJob = viewModelScope.launch {
            DeviceLocationHelper.observeNavigationFixes(appContext).collect { fix ->
                handleNavigationFix(appContext, fix)
            }
        }
    }

    private fun handleNavigationFix(appContext: Context, fix: LocationFix) {
        val s = _state.value
        if (!s.isNavigating) return
        val route = s.selectedRoute ?: return
        val polyline = s.decodedPolylines[route.routeId].orEmpty()
        val maneuvers = route.maneuvers.map { it.toDomain() }

        val updated = NavigationEngine.onLocationFix(
            previous = s.navProgress,
            fix = fix,
            nowMs = System.currentTimeMillis(),
            polyline = polyline,
            maneuvers = maneuvers,
            totalDistanceMeters = route.distanceMeters,
            totalDurationSeconds = route.durationSeconds,
        )

        _state.value = s.copy(
            currentFix = fix,
            navProgress = updated,
        )

        NavigationForegroundService.update(
            context = appContext,
            title = updated.currentInstruction,
            detail = "Sisa ${formatDistance(updated.remainingDistanceMeters)} · ${formatDuration(updated.remainingDurationSeconds)}",
        )

        if (updated.arrived) {
            endNavigation(appContext, arrived = true, triggeredByService = false)
            return
        }

        if (updated.shouldReroute && !s.rerouting) {
            triggerReroute(appContext, fix)
        }
    }

    private fun triggerReroute(appContext: Context, fix: LocationFix) {
        val destLat = _state.value.destination.lat ?: return
        val destLng = _state.value.destination.lng ?: return
        val mode = _state.value.transportMode

        rerouteJob?.cancel()
        rerouteJob = viewModelScope.launch {
            _state.value = _state.value.copy(rerouting = true)
            NavigationForegroundService.update(
                context = appContext,
                title = "Mencari rute baru...",
                detail = "Menyesuaikan jalur dari posisimu saat ini",
            )
            when (
                val res = routeRepository.planRoute(
                    originLat = fix.lat,
                    originLng = fix.lng,
                    destLat = destLat,
                    destLng = destLng,
                    transportMode = mode,
                    alternatives = 1,
                    cacheForAlarmPlanning = false,
                )
            ) {
                is ApiResult.Success -> {
                    if (!_state.value.isNavigating) return@launch
                    val newPrimary = res.data.routes.firstOrNull()
                    if (newPrimary != null) {
                        val decoded = res.data.routes.associate { it.routeId to Polyline6Decoder.decode(it.polyline6) }
                        val initial = NavigationEngine.initialState(
                            totalDistanceMeters = newPrimary.distanceMeters,
                            totalDurationSeconds = newPrimary.durationSeconds,
                            maneuvers = newPrimary.maneuvers.map { it.toDomain() },
                        )
                        _state.value = _state.value.copy(
                            rerouting = false,
                            routes = res.data.routes,
                            decodedPolylines = decoded,
                            selectedRouteIndex = 0,
                            navProgress = initial.copy(gpsQuality = _state.value.navProgress.gpsQuality),
                            message = "Rute diperbarui.",
                        )
                    } else {
                        _state.value = _state.value.copy(rerouting = false)
                    }
                }

                else -> {
                    _state.value = _state.value.copy(
                        rerouting = false,
                        message = "Gagal memperbarui rute. Tetap mengikuti rute terakhir.",
                    )
                }
            }
        }
    }

    fun endNavigation(context: Context, arrived: Boolean = false, triggeredByService: Boolean = false) {
        val appContext = context.applicationContext
        navLocationJob?.cancel()
        navLocationJob = null
        rerouteJob?.cancel()
        rerouteJob = null
        navStopObserverJob?.cancel()
        navStopObserverJob = null

        if (!triggeredByService) {
            NavigationForegroundService.stop(appContext)
        }

        val s = _state.value
        val elapsedSeconds = ((System.currentTimeMillis() - navStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
        val tripId = s.activeTripId
        val plannedSeconds = s.selectedRoute?.durationSeconds ?: elapsedSeconds

        val prompt = if (tripId != null && elapsedSeconds >= 30) {
            FinishedTripPrompt(
                tripId = tripId,
                arrived = arrived,
                actualDurationSeconds = elapsedSeconds,
                plannedDurationSeconds = plannedSeconds,
                defaultConsent = s.routeHistoryOptIn,
            )
        } else {
            // Cancel very short test sessions silently without polluting history
            if (tripId != null) {
                viewModelScope.launch {
                    routeRepository.completeTrip(tripId, status = "cancelled", actualDurationSeconds = null, consentForEta = false)
                }
            }
            null
        }

        _state.value = s.copy(
            isNavigating = false,
            rerouting = false,
            activeTripId = null,
            finishedTripPrompt = prompt,
            message = if (arrived) "Kamu tiba di tujuan!" else "Navigasi diakhiri.",
        )
    }

    fun submitFinishedTrip(saveForEta: Boolean) = viewModelScope.launch {
        val prompt = _state.value.finishedTripPrompt ?: return@launch
        _state.value = _state.value.copy(savingTrip = true)
        val status = if (prompt.arrived || saveForEta) "completed" else "cancelled"
        val res = routeRepository.completeTrip(
            id = prompt.tripId,
            status = status,
            actualDurationSeconds = if (status == "completed") prompt.actualDurationSeconds else null,
            consentForEta = saveForEta,
        )
        _state.value = _state.value.copy(
            savingTrip = false,
            finishedTripPrompt = null,
            message = when (res) {
                is ApiResult.Success -> if (saveForEta) {
                    "Ringkasan perjalanan disimpan untuk melatih ETA pribadi."
                } else {
                    "Perjalanan selesai tanpa disimpan ke ETA pribadi."
                }
                is ApiResult.HttpError -> res.message
                is ApiResult.NetworkError -> "Tidak ada koneksi. Ringkasan perjalanan belum tersimpan."
            },
        )
    }

    fun dismissFinishedTripPrompt() {
        val prompt = _state.value.finishedTripPrompt ?: return
        _state.value = _state.value.copy(finishedTripPrompt = null)
        viewModelScope.launch {
            routeRepository.completeTrip(prompt.tripId, status = "cancelled", actualDurationSeconds = null, consentForEta = false)
        }
    }

    fun openHistory() = viewModelScope.launch {
        _state.value = _state.value.copy(showHistorySheet = true, historyLoading = true)
        when (val res = routeRepository.fetchHistory()) {
            is ApiResult.Success -> _state.value = _state.value.copy(historyLoading = false, tripHistory = res.data)
            is ApiResult.HttpError -> _state.value = _state.value.copy(historyLoading = false, message = res.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(historyLoading = false, message = "Tidak ada koneksi untuk memuat riwayat.")
        }
    }

    fun closeHistory() {
        _state.value = _state.value.copy(showHistorySheet = false)
    }

    fun deleteTrip(id: Long) = viewModelScope.launch {
        when (val res = routeRepository.deleteTrip(id)) {
            is ApiResult.Success -> _state.value = _state.value.copy(
                tripHistory = _state.value.tripHistory.filterNot { it.id == id },
                message = "Riwayat perjalanan dihapus.",
            )
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = res.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Riwayat belum terhapus.")
        }
    }

    fun deleteAllTrips() = viewModelScope.launch {
        when (val res = routeRepository.deleteAllTrips()) {
            is ApiResult.Success -> _state.value = _state.value.copy(
                tripHistory = emptyList(),
                message = "Semua riwayat perjalanan dihapus. Estimasi kembali ke rute dasar.",
            )
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = res.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Riwayat belum terhapus.")
        }
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    override fun onCleared() {
        navLocationJob?.cancel()
        rerouteJob?.cancel()
        navStopObserverJob?.cancel()
        if (_state.value.isNavigating) {
            activeNavAppContext?.let { NavigationForegroundService.stop(it) }
        }
        super.onCleared()
    }

    private fun PlaceEntity.toEndpoint(defaultLabel: String) = RouteEndpoint(
        label = label.ifBlank { defaultLabel },
        address = address,
        lat = lat,
        lng = lng,
        placeKind = kind,
    )

    private fun RouteManeuverDto.toDomain() = RouteManeuver(
        instruction = instruction,
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
        type = type,
        beginShapeIndex = beginShapeIndex,
        endShapeIndex = endShapeIndex,
        streetNames = streetNames,
    )
}

internal fun formatDistance(meters: Int): String = when {
    meters < 1000 -> "$meters m"
    else -> String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
}

internal fun formatDuration(seconds: Int): String {
    val totalMinutes = (seconds + 30) / 60
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "$hours j $mins mnt"
        hours > 0 -> "$hours j"
        else -> "${totalMinutes.coerceAtLeast(1)} mnt"
    }
}
