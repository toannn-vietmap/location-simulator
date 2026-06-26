package com.mapzone.locationsimulator.data

import com.google.gson.annotations.SerializedName

/** Response của VietMap Route v3 (chỉ map các trường cần dùng). */
data class RouteResponse(
    @SerializedName("license") val license: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("messages") val messages: String? = null,
    @SerializedName("paths") val paths: List<RoutePath> = emptyList(),
)

data class RoutePath(
    @SerializedName("distance") val distance: Double = 0.0,
    @SerializedName("time") val time: Long = 0L,
    @SerializedName("points_encoded") val pointsEncoded: Boolean = true,
    @SerializedName("bbox") val bbox: List<Double>? = null,
    /** Geometry dạng chuỗi (Google polyline, precision 5) khi points_encoded=true. */
    @SerializedName("points") val points: String? = null,
)
