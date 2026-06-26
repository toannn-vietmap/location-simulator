package com.mapzone.locationsimulator.util

import com.mapzone.locationsimulator.model.GeoPoint

/**
 * Giải mã chuỗi geometry của Route API (trường `points`) sang danh sách toạ độ.
 *
 * VietMap Route v3 mã hoá theo Google Encoded Polyline Algorithm Format, precision = 5
 * (mặc định `points_encoded=true`). Đây là cài đặt tự viết theo đúng thuật toán đó —
 * không phụ thuộc thư viện ngoài.
 *
 * Tham khảo thuật toán:
 * https://developers.google.com/maps/documentation/utilities/polylinealgorithm
 */
object PolylineDecoder {

    private const val DEFAULT_PRECISION = 5

    fun decode(encoded: String, precision: Int = DEFAULT_PRECISION): List<GeoPoint> {
        if (encoded.isEmpty()) return emptyList()

        val factor = Math.pow(10.0, precision.toDouble())
        val result = ArrayList<GeoPoint>()

        var index = 0
        var lat = 0
        var lng = 0
        val len = encoded.length

        while (index < len) {
            lat += decodeDelta(encoded, index).also { index = it.nextIndex }.delta
            lng += decodeDelta(encoded, index).also { index = it.nextIndex }.delta
            result.add(GeoPoint(lat / factor, lng / factor))
        }
        return result
    }

    private data class Delta(val delta: Int, val nextIndex: Int)

    /** Đọc một số đã mã hoá (zig-zag + base64 5-bit) bắt đầu từ [start]. */
    private fun decodeDelta(encoded: String, start: Int): Delta {
        var index = start
        var shift = 0
        var value = 0
        var b: Int
        do {
            b = encoded[index++].code - 63
            value = value or ((b and 0x1f) shl shift)
            shift += 5
        } while (b >= 0x20)
        val delta = if (value and 1 != 0) (value shr 1).inv() else value shr 1
        return Delta(delta, index)
    }
}
