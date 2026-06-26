package com.mapzone.locationsimulator.model

import vn.vietmap.vietmapsdk.geometry.LatLng

/**
 * Toạ độ đơn giản, độc lập với SDK bản đồ.
 * Dùng làm "ngôn ngữ chung" giữa util giải mã polyline, engine giả lập và lớp hiển thị.
 */
data class GeoPoint(
    val lat: Double,
    val lng: Double,
) {
    fun toLatLng(): LatLng = LatLng(lat, lng)
}

fun LatLng.toGeoPoint(): GeoPoint = GeoPoint(latitude, longitude)
