package com.mapzone.locationsimulator.data

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * VietMap Route v3 — https://maps.vietmap.vn/docs/map-api/route-version/route-v3/
 *
 * GET https://maps.vietmap.vn/api/route/v3?apikey=...&point=lat,lng&point=lat,lng&...
 *
 * `point` lặp lại nhiều lần (điểm đầu, [via...], điểm cuối), định dạng "lat,lng".
 * Giữ points_encoded=true để nhận geometry dạng chuỗi rồi tự giải mã ở client.
 */
interface RouteApi {

    @GET("api/route/v3")
    suspend fun getRoute(
        @Query("apikey") apiKey: String,
        @Query("point") points: List<String>,
        @Query("vehicle") vehicle: String = "car",
        @Query("points_encoded") pointsEncoded: Boolean = true,
    ): RouteResponse

    companion object {
        const val BASE_URL = "https://maps.vietmap.vn/"

        /** Định dạng một điểm theo yêu cầu API: "lat,lng". */
        fun point(lat: Double, lng: Double): String = "$lat,$lng"
    }
}
