package com.mapzone.locationsimulator.util

import com.mapzone.locationsimulator.model.GeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Các phép toán trên mặt cầu để nội suy vị trí dọc theo route.
 */
object GeoMath {

    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Khoảng cách Haversine (mét) giữa hai điểm. */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLat = lat2 - lat1
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(1 - h))
    }

    /** Hướng di chuyển (độ, 0..360, 0 = Bắc) từ [from] tới [to]. */
    fun bearing(from: GeoPoint, to: GeoPoint): Float {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        val deg = Math.toDegrees(atan2(y, x))
        return ((deg + 360) % 360).toFloat()
    }

    /**
     * Nội suy tuyến tính giữa [a] và [b] theo tỉ lệ [t] (0..1).
     * Đủ chính xác cho khoảng cách ngắn giữa hai vertex liền kề của polyline.
     */
    fun interpolate(a: GeoPoint, b: GeoPoint, t: Double): GeoPoint =
        GeoPoint(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)
}
