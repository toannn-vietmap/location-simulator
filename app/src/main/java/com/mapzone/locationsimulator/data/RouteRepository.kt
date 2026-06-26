package com.mapzone.locationsimulator.data

import com.mapzone.locationsimulator.model.GeoPoint
import com.mapzone.locationsimulator.util.PolylineDecoder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Kết quả build route đã giải mã sẵn sang danh sách toạ độ. */
data class RouteResult(
    val points: List<GeoPoint>,
    val encodedGeometry: String,
    val distanceMeters: Double,
)

/** Gọi Route API, kiểm tra lỗi và giải mã geometry. */
class RouteRepository(
    private val apiKey: String,
) {
    private val api: RouteApi by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()
        Retrofit.Builder()
            .baseUrl(RouteApi.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(RouteApi::class.java)
    }

    /** Build route từ [origin] tới [destination]. Trả về geometry đã giải mã. */
    suspend fun buildRoute(origin: GeoPoint, destination: GeoPoint): RouteResult {
        val response = api.getRoute(
            apiKey = apiKey,
            points = listOf(
                RouteApi.point(origin.lat, origin.lng),
                RouteApi.point(destination.lat, destination.lng),
            ),
        )

        if (response.code != null && response.code != "OK") {
            throw RouteException("Route API trả về mã: ${response.code} ${response.messages ?: ""}".trim())
        }
        val path = response.paths.firstOrNull()
            ?: throw RouteException("Không tìm được tuyến đường (paths rỗng).")
        val encoded = path.points
            ?: throw RouteException("Response không có geometry (points).")

        val decoded = PolylineDecoder.decode(encoded)
        if (decoded.size < 2) {
            throw RouteException("Geometry quá ngắn để giả lập.")
        }
        return RouteResult(
            points = decoded,
            encodedGeometry = encoded,
            distanceMeters = path.distance,
        )
    }
}

class RouteException(message: String) : Exception(message)
