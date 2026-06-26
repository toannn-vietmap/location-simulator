package com.mapzone.locationsimulator

import android.app.Application
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mapzone.locationsimulator.data.RouteException
import com.mapzone.locationsimulator.data.RouteRepository
import com.mapzone.locationsimulator.model.GeoPoint
import com.mapzone.locationsimulator.util.LocationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SimStatus { IDLE, BUILDING, RUNNING, FINISHED, ERROR }

data class UiState(
    val destination: GeoPoint? = null,
    val routePoints: List<GeoPoint> = emptyList(),
    val currentPosition: GeoPoint? = null,
    val currentBearing: Float = 0f,
    val routeDistanceMeters: Double? = null,
    val speedKmh: Int = Constants.DEFAULT_SPEED_KMH,
    val updateIntervalMs: Long = Constants.DEFAULT_UPDATE_INTERVAL_MS,
    val status: SimStatus = SimStatus.IDLE,
    val message: String? = null,
) {
    val isRunning: Boolean get() = status == SimStatus.RUNNING
    val canStart: Boolean get() = destination != null && status != SimStatus.RUNNING && status != SimStatus.BUILDING
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = RouteRepository(BuildConfig.VIETMAP_API_KEY)
    private var engine: LocationSimulatorEngine? = null

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val hasApiKey: Boolean get() = BuildConfig.VIETMAP_API_KEY.isNotBlank()
    val supportsMock: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun hasLocationPermission(): Boolean {
        return LocationUtils.hasLocationPermission(getApplication())
    }

    fun setDestination(point: GeoPoint) {
        if (_uiState.value.isRunning) return
        _uiState.update {
            it.copy(
                destination = point,
                routePoints = emptyList(),
                currentPosition = null,
                routeDistanceMeters = null,
                status = SimStatus.IDLE,
                message = null,
            )
        }
    }

    fun setSpeed(kmh: Int) {
        _uiState.update {
            it.copy(speedKmh = kmh.coerceIn(Constants.MIN_SPEED_KMH, Constants.MAX_SPEED_KMH))
        }
    }

    fun setUpdateInterval(intervalMs: Long) {
        _uiState.update {
            it.copy(
                updateIntervalMs = intervalMs.coerceIn(
                    Constants.MIN_UPDATE_INTERVAL_MS,
                    Constants.MAX_UPDATE_INTERVAL_MS,
                )
            )
        }
    }

    /**
     * Build route từ [origin] (GPS thật) tới destination đã chọn, rồi khởi động giả lập.
     */
    fun start(origin: GeoPoint) {
        val state = _uiState.value
        val destination = state.destination ?: return
        if (!supportsMock) {
            _uiState.update { it.copy(status = SimStatus.ERROR, message = "Thiết bị cần Android 12 (API 31) trở lên để mock vị trí.") }
            return
        }
        if (!hasApiKey) {
            _uiState.update { it.copy(status = SimStatus.ERROR, message = "Chưa cấu hình VIETMAP_API_KEY trong local.properties.") }
            return
        }

        _uiState.update { it.copy(status = SimStatus.BUILDING, message = "Đang tìm đường…") }
        viewModelScope.launch {
            try {
                val result = repository.buildRoute(origin, destination)
                _uiState.update {
                    it.copy(
                        routePoints = result.points,
                        currentPosition = result.points.first(),
                        routeDistanceMeters = result.distanceMeters,
                        status = SimStatus.RUNNING,
                        message = null,
                    )
                }
                startEngine(result.points, _uiState.value.speedKmh, _uiState.value.updateIntervalMs)
            } catch (e: RouteException) {
                _uiState.update { it.copy(status = SimStatus.ERROR, message = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(status = SimStatus.ERROR, message = "Lỗi gọi route: ${e.message}") }
            }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun startEngine(points: List<GeoPoint>, speedKmh: Int, updateIntervalMs: Long) {
        engine?.release()
        val eng = LocationSimulatorEngine(getApplication(), updateIntervalMs)
        engine = eng
        try {
            eng.start(points, speedKmh) { tick ->
                _uiState.update {
                    it.copy(
                        currentPosition = tick.position,
                        currentBearing = tick.bearing,
                        status = if (tick.finished) SimStatus.FINISHED else SimStatus.RUNNING,
                        message = if (tick.finished) "Đã tới đích." else it.message,
                    )
                }
            }
        } catch (e: SecurityException) {
            engine = null
            _uiState.update {
                it.copy(
                    status = SimStatus.ERROR,
                    message = "Chưa bật quyền mock: vào Developer Options → \"Select mock location app\" → chọn app này.",
                )
            }
        }
    }

    /** Dừng giả lập và giải phóng test provider (khôi phục GPS thật). */
    @RequiresApi(Build.VERSION_CODES.S)
    fun stop() {
        engine?.release()
        engine = null
        _uiState.update {
            val status = if (it.status == SimStatus.RUNNING || it.status == SimStatus.BUILDING) SimStatus.IDLE else it.status
            it.copy(status = status, message = null)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    override fun onCleared() {
        super.onCleared()
        engine?.release()
        engine = null
    }
}
