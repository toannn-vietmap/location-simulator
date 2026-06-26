package com.mapzone.locationsimulator

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import com.mapzone.locationsimulator.model.GeoPoint
import com.mapzone.locationsimulator.util.GeoMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Một bước cập nhật vị trí giả: vị trí nội suy + hướng di chuyển.
 */
data class SimulationTick(
    val position: GeoPoint,
    val bearing: Float,
    val finished: Boolean,
)

/**
 * Engine giả lập GPS: đẩy vị trí mock vào LocationManager (GPS + Network + Fused)
 * để mọi LocationEngine của thiết bị/SDK navigation đều "thấy" vị trí giả.
 *
 * YÊU CẦU RUNTIME: app này phải được chọn làm "Mock location app" trong Developer Options,
 * nếu không [installTestProviders]/đẩy vị trí sẽ ném SecurityException.
 *
 * Cách di chuyển: tốc độ không đổi (km/h) + nội suy điểm trung gian, cập nhật mỗi [updateIntervalMs].
 */
@RequiresApi(Build.VERSION_CODES.S)
class LocationSimulatorEngine(
    private val context: Context,
    private val updateIntervalMs: Long = 1_000L,
) {
    private val locationManager: LocationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    /** Các provider sẽ được mock. Fused chỉ có từ API 31. */
    private val providers: List<String> = buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.FUSED_PROVIDER)
    }

    private val installedProviders = mutableListOf<String>()
    private var scope: CoroutineScope? = null
    private var job: Job? = null
    private var providersReady = false
    private var currentSpeedMs: Float = 0f

    /**
     * Đăng ký test provider cho từng provider. Gọi một lần trước khi [start].
     * @throws SecurityException nếu app chưa được set làm mock location app.
     */
    fun installTestProviders() {
        if (providersReady) return
        for (provider in providers) {
            try {
                locationManager.addTestProvider(
                    provider,
                    false, false, false, false,
                    true, true, true,
                    ProviderProperties.POWER_USAGE_LOW,
                    ProviderProperties.ACCURACY_FINE,
                )
                locationManager.setTestProviderEnabled(provider, true)
                installedProviders.add(provider)
            } catch (e: SecurityException) {
                // App chưa phải mock location app → báo lên trên để hướng dẫn người dùng.
                throw e
            } catch (e: IllegalArgumentException) {
                // Provider không tồn tại trên thiết bị này → bỏ qua, dùng các provider còn lại.
                Log.w(TAG, "Bỏ qua provider $provider: ${e.message}")
            }
        }
        if (installedProviders.isEmpty()) {
            throw IllegalStateException("Không đăng ký được test provider nào.")
        }
        providersReady = true
    }

    /**
     * Bắt đầu giả lập di chuyển dọc [points] với [speedKmh].
     * [onTick] được gọi từ background thread mỗi bước; caller tự marshal về main thread nếu cần.
     */
    fun start(
        points: List<GeoPoint>,
        speedKmh: Int,
        onTick: (SimulationTick) -> Unit,
    ) {
        require(points.size >= 2) { "Cần ít nhất 2 điểm để giả lập." }
        installTestProviders()
        stopJob()

        val newScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        scope = newScope
        job = newScope.launch {
            runSimulation(points, speedKmh, onTick)
        }
    }

    private suspend fun CoroutineScope.runSimulation(
        points: List<GeoPoint>,
        speedKmh: Int,
        onTick: (SimulationTick) -> Unit,
    ) {
        val speedMs = (speedKmh.coerceAtLeast(1)) / 3.6 // km/h -> m/s
        currentSpeedMs = speedMs.toFloat()
        val segLengths = DoubleArray(points.size - 1) { i ->
            GeoMath.distanceMeters(points[i], points[i + 1])
        }

        var segIndex = 0
        var distIntoSeg = 0.0

        // Phát điểm xuất phát ngay lập tức.
        emit(points, segIndex, distIntoSeg, segLengths, finished = false, onTick)

        while (isActive) {
            delay(updateIntervalMs)
            ensureActive()

            var remaining = speedMs * (updateIntervalMs / 1000.0)
            var finished = false

            // Tiến dọc các segment, bỏ qua segment độ dài 0 (điểm trùng).
            while (remaining > 0.0) {
                val segLen = segLengths[segIndex]
                if (segLen <= 0.0) {
                    if (segIndex >= segLengths.size - 1) { finished = true; break }
                    segIndex++; distIntoSeg = 0.0; continue
                }
                if (distIntoSeg + remaining < segLen) {
                    distIntoSeg += remaining
                    remaining = 0.0
                } else {
                    remaining -= (segLen - distIntoSeg)
                    if (segIndex >= segLengths.size - 1) {
                        segIndex = segLengths.size - 1
                        distIntoSeg = segLen
                        finished = true
                        break
                    }
                    segIndex++
                    distIntoSeg = 0.0
                }
            }

            emit(points, segIndex, distIntoSeg, segLengths, finished, onTick)
            if (finished) break
        }
    }

    private fun emit(
        points: List<GeoPoint>,
        segIndex: Int,
        distIntoSeg: Double,
        segLengths: DoubleArray,
        finished: Boolean,
        onTick: (SimulationTick) -> Unit,
    ) {
        val a = points[segIndex]
        val b = points[segIndex + 1]
        val segLen = segLengths[segIndex]
        val t = if (segLen > 0.0) (distIntoSeg / segLen).coerceIn(0.0, 1.0) else 0.0
        val pos = if (finished) points.last() else GeoMath.interpolate(a, b, t)
        val bearing = GeoMath.bearing(a, b)

        pushMockLocation(pos, bearing, if (finished) 0f else currentSpeedMs)
        onTick(SimulationTick(pos, bearing, finished))
    }

    private fun pushMockLocation(point: GeoPoint, bearing: Float, speed: Float) {
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtimeNanos()
        for (provider in installedProviders) {
            val location = Location(provider).apply {
                latitude = point.lat
                longitude = point.lng
                accuracy = 3f
                this.bearing = bearing
                this.speed = speed
                altitude = 0.0
                time = now
                elapsedRealtimeNanos = elapsed
            }
            try {
                locationManager.setTestProviderLocation(provider, location)
            } catch (e: Exception) {
                Log.w(TAG, "Đẩy mock vào $provider lỗi: ${e.message}")
            }
        }
    }

    /** Dừng vòng lặp giả lập (giữ nguyên test provider để có thể start lại). */
    fun stop() {
        stopJob()
    }

    private fun stopJob() {
        job?.cancel()
        job = null
        scope?.cancel()
        scope = null
    }

    /** Giải phóng toàn bộ tài nguyên: dừng job + gỡ test provider. Gọi khi huỷ/thoát app. */
    fun release() {
        stopJob()
        for (provider in installedProviders.toList()) {
            try {
                locationManager.setTestProviderEnabled(provider, false)
                locationManager.removeTestProvider(provider)
            } catch (e: Exception) {
                Log.w(TAG, "Gỡ test provider $provider lỗi: ${e.message}")
            }
        }
        installedProviders.clear()
        providersReady = false
    }

    companion object {
        private const val TAG = "LocationSimEngine"
    }
}
