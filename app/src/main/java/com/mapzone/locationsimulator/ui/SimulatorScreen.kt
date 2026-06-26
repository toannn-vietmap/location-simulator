package com.mapzone.locationsimulator.ui

import android.annotation.SuppressLint
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mapzone.locationsimulator.Constants
import com.mapzone.locationsimulator.MainViewModel
import com.mapzone.locationsimulator.SimStatus
import com.mapzone.locationsimulator.util.LocationUtils
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Toàn bộ màn hình: bản đồ nền + thẻ điều khiển ở dưới.
 */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
fun SimulatorScreen(
    vm: MainViewModel,
    hasLocationPermission: Boolean,
) {

    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (vm.hasLocationPermission()) {
            val origin = LocationUtils.lastKnownLocation(context)
            if (origin != null) {
                vm.setDestination(origin)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MapScreen(vm = vm, modifier = Modifier.fillMaxSize())
        ControlsCard(
            vm = vm,
            hasLocationPermission = hasLocationPermission,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
        )
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@SuppressLint("MissingPermission")
@Composable
private fun ControlsCard(
    vm: MainViewModel,
    hasLocationPermission: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var panelHeightPx by remember { mutableStateOf(0f) }
    val peekPx = with(density) { 44.dp.toPx() }
    val maxOffset = (panelHeightPx - peekPx).coerceAtLeast(0f)
    val offsetY = remember { Animatable(0f) }

    // Giữ panel trong giới hạn khi đo lại kích thước.
    LaunchedEffect(maxOffset) {
        if (offsetY.value > maxOffset) offsetY.snapTo(maxOffset)
    }

    val dragState = rememberDraggableState { delta ->
        scope.launch { offsetY.snapTo((offsetY.value + delta).coerceIn(0f, maxOffset)) }
    }

    Card(
        modifier = modifier
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
            .onSizeChanged { panelHeightPx = it.height.toFloat() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Thanh kéo: kéo lên/xuống để mở/thu gọn bảng điều khiển (tránh che điểm vị trí).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = dragState,
                        onDragStopped = {
                            val target = if (offsetY.value > maxOffset / 2f) maxOffset else 0f
                            scope.launch { offsetY.animateTo(target) }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 6.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant),
                )
            }

            // Hàng trạng thái: pill có chấm màu + quãng đường route (nếu có).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(state.status)
                state.routeDistanceMeters?.let { d ->
                    Text(
                        text = formatDistance(d),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val hint = state.message ?: when {
                state.destination == null -> "Nhấn giữ trên bản đồ để chọn điểm đến."
                else -> "Đã chọn điểm đến. Nhấn Bắt đầu để giả lập di chuyển."
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val busy = state.status == SimStatus.RUNNING || state.status == SimStatus.BUILDING

            if (busy) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { vm.stop() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kết thúc")
                }
            } else {
                Spacer(Modifier.height(4.dp))

                SettingRow(
                    icon = Icons.Rounded.Speed,
                    label = "Tốc độ",
                    value = "${state.speedKmh} km/h",
                )
                Slider(
                    value = state.speedKmh.toFloat(),
                    onValueChange = { vm.setSpeed(it.toInt()) },
                    valueRange = Constants.MIN_SPEED_KMH.toFloat()..Constants.MAX_SPEED_KMH.toFloat(),
                    steps = ((Constants.MAX_SPEED_KMH - Constants.MIN_SPEED_KMH) / 5) - 1,
                )

                val hz = 1000.0 / state.updateIntervalMs
                SettingRow(
                    icon = Icons.Rounded.Bolt,
                    label = "Tần suất cập nhật",
                    value = "%.1f Hz".format(hz),
                )
                Slider(
                    value = state.updateIntervalMs.toFloat(),
                    onValueChange = { vm.setUpdateInterval(it.toLong()) },
                    valueRange = Constants.MIN_UPDATE_INTERVAL_MS.toFloat()..Constants.MAX_UPDATE_INTERVAL_MS.toFloat(),
                    steps = ((Constants.MAX_UPDATE_INTERVAL_MS - Constants.MIN_UPDATE_INTERVAL_MS) / 100).toInt() - 1,
                )

                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            if (!hasLocationPermission) {
                                Toast.makeText(context, "Cần cấp quyền vị trí.", Toast.LENGTH_SHORT)
                                    .show()
                                return@Button
                            }
                            val origin = LocationUtils.lastKnownLocation(context)
                            if (origin == null) {
                                Toast.makeText(
                                    context,
                                    "Chưa có GPS thật — dùng vị trí mặc định (TP.HCM) làm điểm đầu.",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            vm.start(origin ?: Constants.DEFAULT_CENTER)
                        },
                        enabled = state.canStart && hasLocationPermission,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bắt đầu")
                    }
                    OutlinedButton(
                        onClick = { vm.stop() },
                        enabled = state.status == SimStatus.FINISHED,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Đặt lại")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: SimStatus) {
    val color = when (status) {
        SimStatus.IDLE -> MaterialTheme.colorScheme.primary
        SimStatus.BUILDING -> MaterialTheme.colorScheme.primary
        SimStatus.RUNNING -> MaterialTheme.colorScheme.tertiary
        SimStatus.FINISHED -> MaterialTheme.colorScheme.tertiary
        SimStatus.ERROR -> MaterialTheme.colorScheme.error
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SettingRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.roundToInt()} m" else "%.1f km".format(meters / 1000)

private fun statusLabel(status: SimStatus): String = when (status) {
    SimStatus.IDLE -> "Sẵn sàng"
    SimStatus.BUILDING -> "Đang tìm đường…"
    SimStatus.RUNNING -> "Đang giả lập di chuyển…"
    SimStatus.FINISHED -> "Đã tới đích"
    SimStatus.ERROR -> "Có lỗi"
}
