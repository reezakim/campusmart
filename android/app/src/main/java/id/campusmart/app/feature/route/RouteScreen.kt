package id.campusmart.app.feature.route

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.asUserClock
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.BannerType
import id.campusmart.app.core.designsystem.components.CsBanner
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.core.designsystem.components.CsTimePickerDialog
import id.campusmart.app.core.location.DeviceLocationHelper
import id.campusmart.app.core.location.GeocodingProvider
import id.campusmart.app.core.location.LocationConfig
import id.campusmart.app.core.location.LocationQuality
import id.campusmart.app.core.network.dto.RouteOptionDto
import id.campusmart.app.core.network.dto.RouteTripDto
import id.campusmart.app.domain.GeoPoint
import id.campusmart.app.domain.NavigationEngine
import id.campusmart.app.feature.location.MapLocationPickerDialog
import id.campusmart.app.feature.location.PickedLocation
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

private const val SRC_ALT_ROUTES = "cs-alt-routes-src"
private const val SRC_PRIMARY_ROUTE = "cs-primary-route-src"
private const val SRC_ORIGIN = "cs-origin-src"
private const val SRC_DEST = "cs-dest-src"
private const val SRC_USER = "cs-user-src"

private const val LAYER_ALT_ROUTES = "cs-alt-routes-layer"
private const val LAYER_PRIMARY_ROUTE = "cs-primary-route-layer"
private const val LAYER_ORIGIN = "cs-origin-layer"
private const val LAYER_DEST = "cs-dest-layer"
private const val LAYER_USER = "cs-user-layer"

private data class TransportModeUi(val key: String, val label: String, val icon: ImageVector)

private val transportModes = listOf(
    TransportModeUi("motorcycle", "Motor", Icons.Rounded.TwoWheeler),
    TransportModeUi("car", "Mobil", Icons.Rounded.DirectionsCar),
    TransportModeUi("bicycle", "Sepeda", Icons.AutoMirrored.Rounded.DirectionsBike),
    TransportModeUi("walking", "Jalan kaki", Icons.AutoMirrored.Rounded.DirectionsWalk),
)

@Composable
fun RouteRoute(
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as CampuSmartApp
    val c = app.container
    val vm: RouteViewModel = viewModel {
        RouteViewModel(
            routeRepository = c.routeRepository,
            settingsRepository = c.settingsRepository,
            dao = c.dao,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    RouteScreen(
        state = state,
        geocodingProvider = c.geocodingProvider,
        onSetOrigin = vm::setOrigin,
        onSetDestination = vm::setDestination,
        onUseSavedHome = vm::useSavedHomeAsOrigin,
        onUseSavedCampus = vm::useSavedCampusAsDestination,
        onSwapEndpoints = vm::swapEndpoints,
        onSelectMode = vm::setTransportMode,
        onSetDepartNow = vm::setDepartNow,
        onSetDepartTime = vm::setDepartTime,
        onLocateOrigin = { vm.locateCurrentOrigin(context) },
        onPlanRoute = vm::planRoute,
        onSelectRoute = vm::selectRoute,
        onStartNavigation = { vm.startNavigation(context) },
        onEndNavigation = { vm.endNavigation(context, arrived = false) },
        onSubmitFinishedTrip = vm::submitFinishedTrip,
        onDismissFinishedTrip = vm::dismissFinishedTripPrompt,
        onOpenHistory = vm::openHistory,
        onCloseHistory = vm::closeHistory,
        onDeleteTrip = vm::deleteTrip,
        onDeleteAllTrips = vm::deleteAllTrips,
        onOpenSettings = onOpenSettings,
        onMessageShown = vm::messageShown,
    )
}

@Composable
fun RouteScreen(
    state: RouteUiState,
    geocodingProvider: GeocodingProvider,
    onSetOrigin: (RouteEndpoint) -> Unit,
    onSetDestination: (RouteEndpoint) -> Unit,
    onUseSavedHome: () -> Unit,
    onUseSavedCampus: () -> Unit,
    onSwapEndpoints: () -> Unit,
    onSelectMode: (String) -> Unit,
    onSetDepartNow: (Boolean) -> Unit,
    onSetDepartTime: (java.time.LocalTime) -> Unit,
    onLocateOrigin: () -> Unit,
    onPlanRoute: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onStartNavigation: () -> Unit,
    onEndNavigation: () -> Unit,
    onSubmitFinishedTrip: (Boolean) -> Unit,
    onDismissFinishedTrip: () -> Unit,
    onOpenHistory: () -> Unit,
    onCloseHistory: () -> Unit,
    onDeleteTrip: (Long) -> Unit,
    onDeleteAllTrips: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var pickingTarget by remember { mutableStateOf<String?>(null) } // "origin" | "destination"
    var showDepartPicker by remember { mutableStateOf(false) }
    var pendingPermissionAction by remember { mutableStateOf<String?>(null) } // "origin" | "navigate"

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val action = pendingPermissionAction
        pendingPermissionAction = null
        when (action) {
            "origin" -> if (fineGranted || coarseGranted) onLocateOrigin()
            "navigate" -> if (fineGranted || coarseGranted) onStartNavigation()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        containerColor = CsColors.Kertas,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = CsSpacing.screen, vertical = CsSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (state.isNavigating) "Navigasi aktif" else "Rute & ETA",
                        style = CsType.title,
                        color = CsColors.Tinta,
                    )
                    if (state.regionLabel.isNotBlank()) {
                        Text(state.regionLabel, style = CsType.caption, color = CsColors.Tinta2)
                    }
                }
                if (!state.isNavigating) {
                    TextButton(onClick = onOpenHistory) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = CsColors.Subuh)
                        Spacer(Modifier.width(4.dp))
                        Text("Riwayat", style = CsType.caption, color = CsColors.Subuh)
                    }
                }
            }

            // MapLibre Route Canvas (real road polyline6 + markers)
            RouteMapCanvas(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (state.isNavigating) 280.dp else 230.dp),
            )

            // Permanent OpenStreetMap / OpenFreeMap attribution bar (never obscured)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CsColors.Kertas)
                    .padding(horizontal = CsSpacing.screen, vertical = 4.dp),
            ) {
                Text(LocationConfig.MAP_ATTRIBUTION, style = CsType.caption, color = CsColors.Tinta2)
            }

            // Content panel below map
            if (state.isNavigating) {
                ActiveNavigationPanel(
                    state = state,
                    onEndNavigation = onEndNavigation,
                    modifier = Modifier.weight(1f),
                )
            } else {
                RoutePlannerPanel(
                    state = state,
                    onPickOrigin = { pickingTarget = "origin" },
                    onPickDestination = { pickingTarget = "destination" },
                    onUseSavedHome = onUseSavedHome,
                    onUseSavedCampus = onUseSavedCampus,
                    onSwapEndpoints = onSwapEndpoints,
                    onLocateOrigin = {
                        if (DeviceLocationHelper.hasLocationPermission(context)) {
                            onLocateOrigin()
                        } else {
                            pendingPermissionAction = "origin"
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                    onSelectMode = onSelectMode,
                    onSetDepartNow = onSetDepartNow,
                    onOpenDepartPicker = { showDepartPicker = true },
                    onPlanRoute = onPlanRoute,
                    onSelectRoute = onSelectRoute,
                    onStartNavigation = {
                        if (DeviceLocationHelper.hasFinePermission(context)) {
                            onStartNavigation()
                        } else {
                            pendingPermissionAction = "navigate"
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (pickingTarget != null) {
        val isOrigin = pickingTarget == "origin"
        val current = if (isOrigin) state.origin else state.destination
        MapLocationPickerDialog(
            title = if (isOrigin) "Pilih titik berangkat" else "Pilih titik tujuan",
            initialLat = current.lat,
            initialLng = current.lng,
            initialSource = "manual_pin",
            geocodingProvider = geocodingProvider,
            onDismiss = { pickingTarget = null },
            onConfirm = { picked: PickedLocation ->
                val ep = RouteEndpoint(
                    label = if (isOrigin) "Titik berangkat" else "Titik tujuan",
                    address = picked.suggestedAddress ?: String.format(Locale.US, "%.5f, %.5f", picked.lat, picked.lng),
                    lat = picked.lat,
                    lng = picked.lng,
                )
                if (isOrigin) onSetOrigin(ep) else onSetDestination(ep)
                pickingTarget = null
            },
        )
    }

    if (showDepartPicker) {
        CsTimePickerDialog(
            title = "Jam berangkat",
            initialTime = state.departTime,
            onDismiss = { showDepartPicker = false },
            onConfirm = { picked ->
                onSetDepartTime(picked)
                showDepartPicker = false
            },
        )
    }

    state.finishedTripPrompt?.let { prompt ->
        FinishedTripConsentDialog(
            prompt = prompt,
            saving = state.savingTrip,
            onConfirm = onSubmitFinishedTrip,
            onDismiss = onDismissFinishedTrip,
        )
    }

    if (state.showHistorySheet) {
        TripHistoryDialog(
            loading = state.historyLoading,
            trips = state.tripHistory,
            onDeleteTrip = onDeleteTrip,
            onDeleteAll = onDeleteAllTrips,
            onDismiss = onCloseHistory,
        )
    }
}

@Composable
private fun RouteMapCanvas(
    state: RouteUiState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapLoadFailed by remember { mutableStateOf(false) }
    var mapReady by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember { mutableStateOf<Style?>(null) }

    val mapView = remember(context) {
        runCatching {
            MapLibre.getInstance(context)
            MapView(context).apply { onCreate(null) }
        }.onFailure {
            mapLoadFailed = true
        }.getOrNull()
    }

    DisposableEffect(lifecycleOwner, mapView) {
        var destroyed = false
        val observer = LifecycleEventObserver { _, event ->
            val mv = mapView ?: return@LifecycleEventObserver
            if (destroyed) return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mv.onStart()
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    Lifecycle.Event.ON_STOP -> mv.onStop()
                    Lifecycle.Event.ON_DESTROY -> {
                        destroyed = true
                        styleRef = null
                        mapRef = null
                        mv.onDestroy()
                    }
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            styleRef = null
            mapRef = null
            if (!destroyed) {
                destroyed = true
                runCatching {
                    mapView?.onPause()
                    mapView?.onStop()
                    mapView?.onDestroy()
                }
            }
        }
    }

    // Update GeoJSON sources whenever routes, selection, endpoints, or live GPS changes
    LaunchedEffect(
        styleRef,
        state.routes,
        state.selectedRouteIndex,
        state.origin,
        state.destination,
        state.currentFix,
        state.isNavigating,
    ) {
        val style = styleRef ?: return@LaunchedEffect
        val map = mapRef ?: return@LaunchedEffect

        val selectedId = state.selectedRoute?.routeId
        val altFeatures = state.routes
            .filter { it.routeId != selectedId }
            .mapNotNull { route ->
                val pts = state.decodedPolylines[route.routeId].orEmpty()
                if (pts.size >= 2) {
                    Feature.fromGeometry(LineString.fromLngLats(pts.map { Point.fromLngLat(it.lng, it.lat) }))
                } else {
                    null
                }
            }
        style.getSourceAs<GeoJsonSource>(SRC_ALT_ROUTES)?.setGeoJson(FeatureCollection.fromFeatures(altFeatures))

        val primaryPts = state.selectedPolyline
        val primaryFeature = if (primaryPts.size >= 2) {
            FeatureCollection.fromFeature(
                Feature.fromGeometry(LineString.fromLngLats(primaryPts.map { Point.fromLngLat(it.lng, it.lat) })),
            )
        } else {
            FeatureCollection.fromFeatures(emptyList())
        }
        style.getSourceAs<GeoJsonSource>(SRC_PRIMARY_ROUTE)?.setGeoJson(primaryFeature)

        val originCollection = if (state.origin.lat != null && state.origin.lng != null) {
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(state.origin.lng, state.origin.lat)))
        } else {
            FeatureCollection.fromFeatures(emptyList())
        }
        style.getSourceAs<GeoJsonSource>(SRC_ORIGIN)?.setGeoJson(originCollection)

        val destCollection = if (state.destination.lat != null && state.destination.lng != null) {
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(state.destination.lng, state.destination.lat)))
        } else {
            FeatureCollection.fromFeatures(emptyList())
        }
        style.getSourceAs<GeoJsonSource>(SRC_DEST)?.setGeoJson(destCollection)

        val userFix = state.currentFix
        val userCollection = if (userFix != null) {
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(userFix.lng, userFix.lat)))
        } else {
            FeatureCollection.fromFeatures(emptyList())
        }
        style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(userCollection)

        // Camera framing
        if (state.isNavigating && userFix != null) {
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(userFix.lat, userFix.lng))
                        .zoom(16.0)
                        .build(),
                ),
            )
        } else if (primaryPts.size >= 2) {
            val boundsBuilder = LatLngBounds.Builder()
            primaryPts.forEach { boundsBuilder.include(LatLng(it.lat, it.lng)) }
            runCatching {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 64))
            }
        } else if (state.origin.lat != null && state.origin.lng != null && state.destination.lat != null && state.destination.lng != null) {
            runCatching {
                val bounds = LatLngBounds.Builder()
                    .include(LatLng(state.origin.lat, state.origin.lng))
                    .include(LatLng(state.destination.lat, state.destination.lng))
                    .build()
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 64))
            }
        }
    }

    Box(modifier = modifier.background(CsColors.Garis)) {
        if (mapView != null && !mapLoadFailed) {
            AndroidView(
                factory = {
                    mapView.apply {
                        getMapAsync { map ->
                            mapRef = map
                            val initialLat = state.origin.lat ?: state.destination.lat ?: LocationConfig.DEFAULT_LAT
                            val initialLng = state.origin.lng ?: state.destination.lng ?: LocationConfig.DEFAULT_LNG
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(initialLat, initialLng))
                                .zoom(12.5)
                                .build()
                            map.setStyle(LocationConfig.MAP_STYLE_URL) { loadedStyle ->
                                ensureRouteLayers(loadedStyle)
                                styleRef = loadedStyle
                                mapReady = true
                            }
                        }
                        addOnDidFailLoadingMapListener { mapLoadFailed = true }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (!mapReady) {
                Surface(
                    color = Color.White.copy(alpha = 0.92f),
                    shape = CsShape.chip,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                ) {
                    Text(
                        "Memuat peta OpenFreeMap...",
                        style = CsType.caption,
                        color = CsColors.Tinta,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        } else {
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Peta belum bisa dimuat (cek koneksi internet). Rute dan panduan teks tetap bisa dipakai.",
                    style = CsType.caption,
                    color = CsColors.Tinta2,
                )
            }
        }
    }
}

private fun ensureRouteLayers(style: Style) {
    if (style.getSource(SRC_ALT_ROUTES) == null) {
        style.addSource(GeoJsonSource(SRC_ALT_ROUTES))
        style.addLayer(
            LineLayer(LAYER_ALT_ROUTES, SRC_ALT_ROUTES).withProperties(
                lineColor("#94A3B8"),
                lineWidth(4.5f),
                lineOpacity(0.75f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getSource(SRC_PRIMARY_ROUTE) == null) {
        style.addSource(GeoJsonSource(SRC_PRIMARY_ROUTE))
        style.addLayer(
            LineLayer(LAYER_PRIMARY_ROUTE, SRC_PRIMARY_ROUTE).withProperties(
                lineColor("#1D4ED8"),
                lineWidth(6.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getSource(SRC_ORIGIN) == null) {
        style.addSource(GeoJsonSource(SRC_ORIGIN))
        style.addLayer(
            CircleLayer(LAYER_ORIGIN, SRC_ORIGIN).withProperties(
                circleRadius(7f),
                circleColor("#16A34A"),
                circleStrokeWidth(2.5f),
                circleStrokeColor("#FFFFFF"),
            ),
        )
    }
    if (style.getSource(SRC_DEST) == null) {
        style.addSource(GeoJsonSource(SRC_DEST))
        style.addLayer(
            CircleLayer(LAYER_DEST, SRC_DEST).withProperties(
                circleRadius(7f),
                circleColor("#DC2626"),
                circleStrokeWidth(2.5f),
                circleStrokeColor("#FFFFFF"),
            ),
        )
    }
    if (style.getSource(SRC_USER) == null) {
        style.addSource(GeoJsonSource(SRC_USER))
        style.addLayer(
            CircleLayer(LAYER_USER, SRC_USER).withProperties(
                circleRadius(8f),
                circleColor("#2563EB"),
                circleStrokeWidth(3f),
                circleStrokeColor("#FFFFFF"),
            ),
        )
    }
}

@Composable
private fun RoutePlannerPanel(
    state: RouteUiState,
    onPickOrigin: () -> Unit,
    onPickDestination: () -> Unit,
    onUseSavedHome: () -> Unit,
    onUseSavedCampus: () -> Unit,
    onSwapEndpoints: () -> Unit,
    onLocateOrigin: () -> Unit,
    onSelectMode: (String) -> Unit,
    onSetDepartNow: (Boolean) -> Unit,
    onOpenDepartPicker: () -> Unit,
    onPlanRoute: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onStartNavigation: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = CsSpacing.screen,
            vertical = CsSpacing.m,
        ),
        verticalArrangement = Arrangement.spacedBy(CsSpacing.m),
    ) {
        if (!state.origin.hasCoords || !state.destination.hasCoords) {
            item {
                CsBanner(
                    message = "Titik rumah atau kampus belum punya koordinat. Pilih langsung di peta di bawah atau lengkapi di menu Saya.",
                    type = BannerType.INFO,
                    actionLabel = "Atur alamat",
                    onAction = onOpenSettings,
                )
            }
        }

        // Origin & Destination selector card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CsShape.card)
                    .background(Color.White)
                    .border(1.dp, CsColors.Garis, CsShape.card)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EndpointRow(
                            dotColor = CsColors.Tepat,
                            caption = "Dari",
                            endpoint = state.origin,
                            onClick = onPickOrigin,
                        )
                        HorizontalDivider(color = CsColors.Garis)
                        EndpointRow(
                            dotColor = CsColors.Telat,
                            caption = "Ke",
                            endpoint = state.destination,
                            onClick = onPickDestination,
                        )
                    }
                    IconButton(onClick = onSwapEndpoints) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = "Tukar titik", tint = CsColors.Subuh)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = state.origin.isCurrentLocation,
                        onClick = onLocateOrigin,
                        enabled = !state.locatingOrigin,
                        leadingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (state.locatingOrigin) "Mencari GPS..." else "Lokasi saya", style = CsType.caption) },
                    )
                    if (state.savedHome?.lat != null) {
                        FilterChip(
                            selected = state.origin.placeKind == "home",
                            onClick = onUseSavedHome,
                            leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(state.savedHome.label.ifBlank { "Rumah" }, style = CsType.caption) },
                        )
                    }
                    if (state.savedCampus?.lat != null) {
                        FilterChip(
                            selected = state.destination.placeKind == "campus",
                            onClick = onUseSavedCampus,
                            leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(state.savedCampus.label.ifBlank { "Kampus" }, style = CsType.caption) },
                        )
                    }
                }
            }
        }

        // Transport mode selector + Departure time
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    transportModes.forEach { mode ->
                        FilterChip(
                            selected = state.transportMode == mode.key,
                            onClick = { onSelectMode(mode.key) },
                            leadingIcon = { Icon(mode.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(mode.label, style = CsType.caption) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.departNow,
                        onClick = { onSetDepartNow(true) },
                        label = { Text("Berangkat sekarang", style = CsType.caption) },
                    )
                    FilterChip(
                        selected = !state.departNow,
                        onClick = onOpenDepartPicker,
                        leadingIcon = { Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (state.departNow) "Pilih jam" else "Jam ${state.departTime.asUserClock()}",
                                style = CsType.caption,
                            )
                        },
                    )
                }
                CsPrimaryButton(
                    text = "Cari rute",
                    onClick = onPlanRoute,
                    loading = state.planning,
                    enabled = state.origin.hasCoords && state.destination.hasCoords,
                )
            }
        }

        state.errorMessage?.let { err ->
            item {
                CsBanner(message = err, type = BannerType.WARNING, actionLabel = "Coba lagi", onAction = onPlanRoute)
            }
        }

        // Route options
        if (state.routes.isNotEmpty()) {
            item {
                Text(
                    "Pilihan rute (${state.routes.size})",
                    style = CsType.heading,
                    color = CsColors.Tinta,
                )
            }
            itemsIndexed(state.routes) { index, route ->
                RouteOptionCard(
                    route = route,
                    selected = index == state.selectedRouteIndex,
                    timezone = state.timezone,
                    onClick = { onSelectRoute(index) },
                )
            }
            item {
                CsPrimaryButton(
                    text = "Mulai navigasi",
                    onClick = onStartNavigation,
                    enabled = state.selectedRoute != null,
                )
            }
        }
    }
}

@Composable
private fun EndpointRow(
    dotColor: Color,
    caption: String,
    endpoint: RouteEndpoint,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
        Column(Modifier.weight(1f)) {
            Text("$caption · ${endpoint.label}", style = CsType.bodyStrong, color = CsColors.Tinta)
            Text(
                endpoint.address?.takeIf { it.isNotBlank() }
                    ?: if (endpoint.hasCoords) {
                        String.format(Locale.US, "%.5f, %.5f", endpoint.lat, endpoint.lng)
                    } else {
                        "Ketuk untuk pilih titik di peta"
                    },
                style = CsType.caption,
                color = if (endpoint.hasCoords) CsColors.Tinta2 else CsColors.Uji,
            )
        }
        Text("Ubah", style = CsType.caption, color = CsColors.Subuh)
    }
}

@Composable
private fun RouteOptionCard(
    route: RouteOptionDto,
    selected: Boolean,
    timezone: String,
    onClick: () -> Unit,
) {
    val avgSpeed = route.averageSpeedKmh
        ?: NavigationEngine.plannedAverageSpeedKmh(route.distanceMeters, route.durationSeconds)
    val arrivalLabel = route.arrivalAt?.let { iso ->
        runCatching {
            val zdt = ZonedDateTime.ofInstant(Instant.parse(iso), ZoneId.of(timezone))
            zdt.toLocalTime().asUserClock()
        }.getOrNull()
    }
    val (sourceLabel, sourceBg, sourceFg) = when (route.estimateSource) {
        "historical_personal" -> Triple("Riwayat rute (${route.sampleCount} data)", CsColors.TepatBg, CsColors.Tepat)
        else -> Triple("Estimasi rute", CsColors.UjiBg, CsColors.Uji)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) CsColors.Subuh else CsColors.Garis, CsShape.card)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                "${formatDuration(route.durationSeconds)} · ${formatDistance(route.distanceMeters)}",
                style = CsType.heading,
                color = CsColors.Tinta,
            )
            Surface(color = sourceBg, shape = CsShape.chip) {
                Text(sourceLabel, style = CsType.caption, color = sourceFg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            arrivalLabel?.let {
                Text("Estimasi tiba $it", style = CsType.body, color = CsColors.Tinta)
            }
            avgSpeed?.let {
                Text("Kecepatan rata-rata estimasi: $it km/j", style = CsType.caption, color = CsColors.Tinta2)
            }
        }

        if (route.estimateSource == "historical_personal" && route.historicalP80Seconds != null) {
            Text(
                "Estimasi pribadi dari ${route.sampleCount} perjalanan (P80 untuk alarm: ${formatDuration(route.historicalP80Seconds)}).",
                style = CsType.caption,
                color = CsColors.Tepat,
            )
        } else {
            Text(
                "Berdasarkan jaringan jalan OpenStreetMap tanpa data macet langsung.",
                style = CsType.caption,
                color = CsColors.Tinta2,
            )
        }

        val badges = buildList {
            if (route.hasToll) add("Ada tol")
            if (route.hasHighway) add("Jalan utama")
            if (route.hasFerry) add("Feri")
        }
        if (badges.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                badges.forEach { badge ->
                    Surface(
                        color = CsColors.Kertas,
                        shape = CsShape.chip,
                        border = BorderStroke(1.dp, CsColors.Garis),
                    ) {
                        Text(badge, style = CsType.caption, color = CsColors.Tinta2, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
        }

        route.warnings.forEach { warn ->
            Text(warn, style = CsType.caption, color = CsColors.Uji)
        }
    }
}

@Composable
private fun ActiveNavigationPanel(
    state: RouteUiState,
    onEndNavigation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = state.navProgress
    val (gpsLabel, gpsBg, gpsFg) = when (nav.gpsQuality) {
        LocationQuality.ACCURATE -> Triple("GPS akurat", CsColors.TepatBg, CsColors.Tepat)
        LocationQuality.DEGRADED -> Triple("Lokasi kurang akurat", CsColors.UjiBg, CsColors.Uji)
        LocationQuality.STALE, LocationQuality.UNUSABLE -> Triple("Mencari GPS...", CsColors.TelatBg, CsColors.Telat)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(CsSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(CsSpacing.m),
    ) {
        // Maneuver card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CsShape.card)
                .background(CsColors.Subuh)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.rerouting) "Mencari rute baru..." else nav.currentInstruction,
                    style = CsType.heading,
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dalam ${formatDistance(nav.distanceToNextManeuverMeters)}",
                    style = CsType.body,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        // Remaining stats + truthful current GPS speed (hidden when unreliable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CsShape.card)
                .background(Color.White)
                .border(1.dp, CsColors.Garis, CsShape.card)
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(formatDuration(nav.remainingDurationSeconds), style = CsType.title, color = CsColors.Tinta)
                Text("Sisa ${formatDistance(nav.remainingDistanceMeters)}", style = CsType.caption, color = CsColors.Tinta2)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(color = gpsBg, shape = CsShape.chip) {
                    Text(gpsLabel, style = CsType.caption, color = gpsFg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                nav.currentSpeedKmh?.let { speed ->
                    Text(
                        String.format(Locale.US, "Kecepatan GPS: %.0f km/j", speed),
                        style = CsType.bodyStrong,
                        color = CsColors.Tinta,
                    )
                }
            }
        }

        if (nav.gpsQuality != LocationQuality.ACCURATE) {
            Text(
                "Kecepatan saat ini dan reroute otomatis ditahan sampai sinyal GPS cukup akurat.",
                style = CsType.caption,
                color = CsColors.Tinta2,
            )
        }

        Spacer(Modifier.weight(1f))

        CsSecondaryButton("Akhiri navigasi", onEndNavigation)
    }
}

@Composable
private fun FinishedTripConsentDialog(
    prompt: FinishedTripPrompt,
    saving: Boolean,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var consentChecked by remember(prompt.tripId) { mutableStateOf(prompt.defaultConsent) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (prompt.arrived) "Kamu tiba di tujuan" else "Navigasi selesai", style = CsType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Durasi aktual: ${formatDuration(prompt.actualDurationSeconds)} (rencana awal ${formatDuration(prompt.plannedDurationSeconds)}).",
                    style = CsType.body,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { consentChecked = !consentChecked },
                ) {
                    Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it })
                    Text(
                        "Simpan ringkasan perjalanan ini untuk melatih ETA pribadi (tanpa menyimpan jejak titik GPS).",
                        style = CsType.caption,
                        color = CsColors.Tinta,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(consentChecked) }, enabled = !saving) {
                Text(if (saving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Lewati") }
        },
    )
}

@Composable
private fun TripHistoryDialog(
    loading: Boolean,
    trips: List<RouteTripDto>,
    onDeleteTrip: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmClearAll by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Riwayat perjalanan rute", style = CsType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Hanya menyimpan ringkasan durasi & jarak (tanpa titik GPS). ETA pribadi aktif setelah minimal 5 perjalanan terkonfirmasi.",
                    style = CsType.caption,
                    color = CsColors.Tinta2,
                )
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (trips.isEmpty()) {
                    Text(
                        "Belum ada riwayat perjalanan tersimpan.",
                        style = CsType.body,
                        color = CsColors.Tinta2,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(trips, key = { it.id }) { trip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CsShape.card)
                                    .background(CsColors.Kertas)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${trip.originLabel ?: "Asal"} → ${trip.destinationLabel ?: "Tujuan"}",
                                        style = CsType.bodyStrong,
                                        color = CsColors.Tinta,
                                    )
                                    val actual = trip.actualDurationSeconds?.let { formatDuration(it) } ?: "Belum selesai"
                                    Text(
                                        "${trip.transportMode} · ${formatDistance(trip.plannedDistanceMeters)} · Aktual $actual",
                                        style = CsType.caption,
                                        color = CsColors.Tinta2,
                                    )
                                }
                                IconButton(onClick = { onDeleteTrip(trip.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus riwayat", tint = CsColors.Telat)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
        dismissButton = {
            if (trips.isNotEmpty()) {
                TextButton(onClick = { confirmClearAll = true }) {
                    Text("Hapus semua", color = CsColors.Telat)
                }
            }
        },
    )

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Hapus semua riwayat rute?", style = CsType.title) },
            text = { Text("Semua ringkasan perjalanan akan dihapus dan estimasi kembali ke rute dasar.", style = CsType.body) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    onDeleteAll()
                }) { Text("Hapus semua", color = CsColors.Telat) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Batal") }
            },
        )
    }
}
