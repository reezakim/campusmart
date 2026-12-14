package id.campusmart.app.feature.location

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.core.location.DeviceLocationHelper
import id.campusmart.app.core.location.GeocodingPlace
import id.campusmart.app.core.location.GeocodingProvider
import id.campusmart.app.core.location.GeocodingResult
import id.campusmart.app.core.location.LocationConfig
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import java.util.Locale

data class PickedLocation(
    val lat: Double,
    val lng: Double,
    val coordinateSource: String,
    val suggestedAddress: String? = null,
)

@Composable
fun MapLocationPickerDialog(
    title: String,
    initialLat: Double?,
    initialLng: Double?,
    initialSource: String?,
    geocodingProvider: GeocodingProvider,
    onDismiss: () -> Unit,
    onConfirm: (PickedLocation) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var selectedLat by remember { mutableDoubleStateOf(initialLat ?: LocationConfig.DEFAULT_LAT) }
    var selectedLng by remember { mutableDoubleStateOf(initialLng ?: LocationConfig.DEFAULT_LNG) }
    var coordinateSource by remember { mutableStateOf(initialSource ?: "manual_pin") }
    var resolvedAddress by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<GeocodingPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var reversing by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var mapLoadFailed by remember { mutableStateOf(false) }
    var mapReady by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }

    fun moveMapTo(lat: Double, lng: Double, zoom: Double = 15.5) {
        selectedLat = lat
        selectedLng = lng
        mapRef?.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder().target(LatLng(lat, lng)).zoom(zoom).build(),
            ),
        )
    }

    fun triggerCurrentLocation() {
        scope.launch {
            locating = true
            statusNotice = null
            val fix = DeviceLocationHelper.fetchBestFix(context, requirePrecise = false)
            locating = false
            if (fix != null) {
                coordinateSource = "gps"
                moveMapTo(fix.lat, fix.lng, zoom = 16.0)
                val accuracyInfo = if (fix.accuracyMeters <= 35f) {
                    "Posisi presisi (±${fix.accuracyMeters.toInt()} m) ditemukan."
                } else {
                    "Posisi perkiraan (±${fix.accuracyMeters.toInt()} m) ditemukan. Geser peta bila ingin lebih tepat."
                }
                statusNotice = accuracyInfo
            } else {
                statusNotice = "Lokasi perangkat belum tersedia atau kurang akurat. Kamu tetap bisa geser pin secara manual."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerCurrentLocation()
        } else {
            statusNotice = "Izin lokasi ditolak. Kamu tetap bisa memilih titik secara manual di peta."
        }
    }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = CsColors.Kertas,
        ) {
            Column(Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = CsSpacing.m, vertical = CsSpacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                    Text(title, style = CsType.heading, color = CsColors.Tinta, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (DeviceLocationHelper.hasLocationPermission(context)) {
                                triggerCurrentLocation()
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            }
                        },
                        enabled = !locating,
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp), tint = CsColors.Subuh)
                        Spacer(Modifier.width(4.dp))
                        Text(if (locating) "Mencari..." else "Lokasi saya", style = CsType.caption, color = CsColors.Subuh)
                    }
                }

                // Explicit address search (Photon open geocoding)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = CsSpacing.screen, vertical = CsSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(120) },
                            label = { Text("Cari alamat / jalan (opsional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            color = CsColors.Subuh,
                            shape = CsShape.button,
                            modifier = Modifier
                                .height(52.dp)
                                .clickable(enabled = !searching && searchQuery.trim().length >= LocationConfig.GEOCODING_MIN_QUERY_LENGTH) {
                                    scope.launch {
                                        searching = true
                                        statusNotice = null
                                        when (val result = geocodingProvider.search(searchQuery)) {
                                            is GeocodingResult.Success -> {
                                                searchResults = result.data
                                                if (result.data.isEmpty()) {
                                                    statusNotice = "Alamat tidak ditemukan. Geser pin peta secara manual."
                                                }
                                            }

                                            is GeocodingResult.Unavailable -> {
                                                searchResults = emptyList()
                                                statusNotice = result.message
                                            }
                                        }
                                        searching = false
                                    }
                                },
                        ) {
                            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                if (searching) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Icon(Icons.Rounded.Search, contentDescription = "Cari alamat", tint = Color.White)
                                }
                            }
                        }
                    }
                    Text(
                        "Pencarian alamat memakai layanan terbuka Photon/OpenStreetMap saat kamu menekan Cari. Kamu tetap bisa geser pin manual.",
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )

                    if (searchResults.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 160.dp)
                                .clip(CsShape.card)
                                .border(1.dp, CsColors.Garis, CsShape.card),
                        ) {
                            items(searchResults) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            coordinateSource = "photon"
                                            resolvedAddress = item.address
                                            searchResults = emptyList()
                                            moveMapTo(item.lat, item.lng, zoom = 16.0)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(item.title, style = CsType.bodyStrong, color = CsColors.Tinta)
                                    Text(item.address, style = CsType.caption, color = CsColors.Tinta2)
                                }
                                HorizontalDivider(color = CsColors.Garis)
                            }
                        }
                    }
                }

                // MapLibre MapView + Center Draggable/Tappable Pin
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(CsColors.Garis),
                ) {
                    if (mapView != null && !mapLoadFailed) {
                        AndroidView(
                            factory = {
                                mapView.apply {
                                    getMapAsync { map ->
                                        mapRef = map
                                        map.cameraPosition = CameraPosition.Builder()
                                            .target(LatLng(selectedLat, selectedLng))
                                            .zoom(if (initialLat != null) 15.5 else LocationConfig.DEFAULT_ZOOM)
                                            .build()
                                        map.setStyle(LocationConfig.MAP_STYLE_URL) {
                                            mapReady = true
                                        }
                                        map.addOnCameraIdleListener {
                                            val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                                            if (kotlin.math.abs(target.latitude - selectedLat) > 0.00001 ||
                                                kotlin.math.abs(target.longitude - selectedLng) > 0.00001
                                            ) {
                                                selectedLat = target.latitude
                                                selectedLng = target.longitude
                                                if (coordinateSource != "photon" && coordinateSource != "gps") {
                                                    coordinateSource = "manual_pin"
                                                }
                                            }
                                        }
                                        map.addOnMapClickListener { point ->
                                            coordinateSource = "manual_pin"
                                            moveMapTo(point.latitude, point.longitude, zoom = maxOf(map.cameraPosition.zoom, 15.0))
                                            true
                                        }
                                    }
                                    addOnDidFailLoadingMapListener {
                                        mapLoadFailed = true
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Center pin marker (pan map or tap anywhere to reposition)
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Pin lokasi",
                            tint = CsColors.Telat,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = 32.dp)
                                .size(44.dp),
                        )

                        if (!mapReady) {
                            Surface(
                                color = Color.White.copy(alpha = 0.92f),
                                shape = CsShape.chip,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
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
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Peta belum bisa dimuat (cek koneksi internet). Kamu tetap bisa pakai koordinat yang ada atau kembali mengisi alamat secara manual.",
                                style = CsType.body,
                                color = CsColors.Tinta2,
                            )
                        }
                    }
                }

                // Required attribution bar (never obscured by map controls)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CsColors.Kertas)
                        .padding(horizontal = CsSpacing.screen, vertical = 6.dp),
                ) {
                    Text(
                        LocationConfig.MAP_ATTRIBUTION,
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )
                }

                // Selected coordinate summary & confirm
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = CsSpacing.screen, vertical = CsSpacing.m),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val coordLabel = String.format(Locale.US, "%.5f, %.5f", selectedLat, selectedLng)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Titik terpilih: $coordLabel", style = CsType.bodyStrong, color = CsColors.Tinta)
                            resolvedAddress?.let {
                                Text(it, style = CsType.caption, color = CsColors.Tinta2)
                            }
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    reversing = true
                                    statusNotice = null
                                    when (val res = geocodingProvider.reverse(selectedLat, selectedLng)) {
                                        is GeocodingResult.Success -> {
                                            resolvedAddress = res.data?.address
                                            if (res.data == null) {
                                                statusNotice = "Nama alamat untuk titik ini tidak ditemukan. Kamu tetap bisa simpan titiknya."
                                            }
                                        }

                                        is GeocodingResult.Unavailable -> statusNotice = res.message
                                    }
                                    reversing = false
                                }
                            },
                            enabled = !reversing,
                        ) {
                            Text(if (reversing) "Mengecek..." else "Ambil alamat", style = CsType.caption, color = CsColors.Subuh)
                        }
                    }

                    statusNotice?.let { notice ->
                        Text(notice, style = CsType.caption, color = CsColors.Uji)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CsSecondaryButton("Batal", onDismiss, modifier = Modifier.weight(1f))
                        CsPrimaryButton(
                            text = "Gunakan titik ini",
                            onClick = {
                                onConfirm(
                                    PickedLocation(
                                        lat = selectedLat,
                                        lng = selectedLng,
                                        coordinateSource = coordinateSource,
                                        suggestedAddress = resolvedAddress,
                                    ),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
