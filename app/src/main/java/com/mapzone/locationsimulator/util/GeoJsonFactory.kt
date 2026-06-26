package com.mapzone.locationsimulator.util

import com.mapzone.locationsimulator.model.GeoPoint

/**
 * Sinh chuỗi GeoJSON tối giản để nạp vào GeoJsonSource của bản đồ
 * (không cần phụ thuộc lớp model geojson của SDK).
 * Lưu ý: GeoJSON dùng thứ tự [longitude, latitude].
 */
object GeoJsonFactory {

    fun lineString(points: List<GeoPoint>): String {
        val coords = points.joinToString(",") { "[${it.lng},${it.lat}]" }
        return """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coords]}}"""
    }

    fun point(p: GeoPoint): String =
        """{"type":"Feature","geometry":{"type":"Point","coordinates":[${p.lng},${p.lat}]}}"""

    /** FeatureCollection rỗng — dùng để khởi tạo source trước khi có dữ liệu. */
    fun empty(): String =
        """{"type":"FeatureCollection","features":[]}"""
}
