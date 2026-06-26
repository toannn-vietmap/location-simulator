package com.mapzone.locationsimulator.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import com.mapzone.locationsimulator.model.GeoPoint

object LocationUtils {

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Lấy vị trí GPS thật gần nhất (last known) làm điểm xuất phát.
     * Trả về null nếu chưa có fix nào.
     */
    @RequiresPermission(anyOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
    fun lastKnownLocation(context: Context): GeoPoint? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                return GeoPoint(loc.latitude, loc.longitude)
            } catch (_: SecurityException) {
                // bỏ qua provider không truy cập được
            } catch (_: IllegalArgumentException) {
                // provider không tồn tại
            }
        }
        return null
    }
}
