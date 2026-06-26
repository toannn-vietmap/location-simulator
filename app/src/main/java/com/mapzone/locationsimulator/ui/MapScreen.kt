package com.mapzone.locationsimulator.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mapzone.locationsimulator.BuildConfig
import com.mapzone.locationsimulator.Constants
import com.mapzone.locationsimulator.MainViewModel
import com.mapzone.locationsimulator.map.RouteMapRenderer
import com.mapzone.locationsimulator.model.GeoPoint
import com.mapzone.locationsimulator.model.toGeoPoint
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mapzone.locationsimulator.util.LocationUtils
import vn.vietmap.vietmapsdk.camera.CameraUpdateFactory
import vn.vietmap.vietmapsdk.geometry.LatLng
import vn.vietmap.vietmapsdk.geometry.LatLngBounds
import vn.vietmap.vietmapsdk.maps.MapView
import vn.vietmap.vietmapsdk.maps.Style
import vn.vietmap.vietmapsdk.maps.VietMapGL

@Composable
fun MapScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val mapView = rememberMapViewWithLifecycle()
    val renderer = remember { RouteMapRenderer() }

    val mapRef = remember { mutableStateOf<VietMapGL?>(null) }
    val styleRef = remember { mutableStateOf<Style?>(null) }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { gl ->
            mapRef.value = gl
            gl.uiSettings.isCompassEnabled = true
            gl.uiSettings.isAttributionEnabled = false
            gl.uiSettings.isLogoEnabled = false

            gl.setStyle(
                Style.Builder().fromUri(Constants.styleUrl(BuildConfig.VIETMAP_TILEMAP_KEY))
            ) { style ->
                renderer.setup(style)
                renderer.setDestination(style, vm.uiState.value.destination)
                renderer.setRoute(style, vm.uiState.value.routePoints)
                renderer.setCurrentPosition(style, vm.uiState.value.currentPosition)
                styleRef.value = style
            }

            if (vm.hasLocationPermission()) {
                val location = LocationUtils.lastKnownLocation(context)
                gl.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(
                            location?.lat ?: 10.762622,
                            location?.lng ?: 106.660172
                        ),
                        16.0
                    ), CAMERA_FOLLOW_MS
                )
            }

            gl.addOnMapLongClickListener { latLng ->
                vm.setDestination(latLng.toGeoPoint())
                true
            }
        }
    }

    LaunchedEffect(state.destination, styleRef.value) {
        styleRef.value?.let { renderer.setDestination(it, state.destination) }
    }

    LaunchedEffect(state.routePoints, styleRef.value) {
        val style = styleRef.value ?: return@LaunchedEffect
        renderer.setRoute(style, state.routePoints)
        if (state.routePoints.size >= 2) {
            fitToRoute(mapRef.value, state.routePoints)
        }
    }

    LaunchedEffect(state.currentPosition, styleRef.value) {
        val style = styleRef.value ?: return@LaunchedEffect
        val pos = state.currentPosition
        renderer.setCurrentPosition(style, pos)
        if (pos != null && state.isRunning) {
            mapRef.value?.animateCamera(
                CameraUpdateFactory.newLatLngZoom(pos.toLatLng(), 16.0), CAMERA_FOLLOW_MS
            )
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize(),
    )
}

private fun fitToRoute(gl: VietMapGL?, points: List<GeoPoint>) {
    gl ?: return
    try {
        val bounds = LatLngBounds.Builder()
            .includes(points.map { it.toLatLng() })
            .build()
        gl.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, ROUTE_PADDING_PX))
    } catch (_: Exception) {
        // bounds không hợp lệ (các điểm trùng nhau) → bỏ qua
    }
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }
    return mapView
}

private const val CAMERA_FOLLOW_MS = 800
private const val ROUTE_PADDING_PX = 120
