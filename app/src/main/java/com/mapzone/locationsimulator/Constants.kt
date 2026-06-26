package com.mapzone.locationsimulator

import com.mapzone.locationsimulator.model.GeoPoint

object Constants {
    /** Style bản đồ VietMap (cần apikey). */
    fun styleUrl(apiKey: String): String =
        "https://maps.vietmap.vn/maps/styles/dm/style.json?apikey=$apiKey"

    /** Vị trí mặc định khi chưa lấy được GPS thật (trung tâm TP.HCM). */
    val DEFAULT_CENTER = GeoPoint(10.762622, 106.660172)

    const val DEFAULT_SPEED_KMH = 50
    const val MIN_SPEED_KMH = 5
    const val MAX_SPEED_KMH = 120

    /** Khoảng thời gian giữa hai lần đẩy vị trí mock (ms). Nhỏ hơn = mượt hơn. */
    const val DEFAULT_UPDATE_INTERVAL_MS = 1_000L
    const val MIN_UPDATE_INTERVAL_MS = 100L
    const val MAX_UPDATE_INTERVAL_MS = 1_000L
}
