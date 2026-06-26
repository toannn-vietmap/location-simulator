package com.mapzone.locationsimulator.map

import com.mapzone.locationsimulator.model.GeoPoint
import com.mapzone.locationsimulator.util.GeoJsonFactory
import vn.vietmap.vietmapsdk.maps.Style
import vn.vietmap.vietmapsdk.style.layers.CircleLayer
import vn.vietmap.vietmapsdk.style.layers.LineLayer
import vn.vietmap.vietmapsdk.style.layers.PropertyFactory
import vn.vietmap.vietmapsdk.style.sources.GeoJsonSource

/**
 * Quản lý các source/layer dùng để vẽ route, điểm đích và "chấm đỏ" vị trí hiện tại.
 * Toàn bộ thao tác đi qua [Style]; gọi lại [setup] mỗi khi style được nạp lại.
 */
class RouteMapRenderer {

    fun setup(style: Style) {
        if (style.getSource(ROUTE_SOURCE) != null) return

        // Route line (vẽ dưới các điểm).
        style.addSource(GeoJsonSource(ROUTE_SOURCE, GeoJsonFactory.empty()))
        style.addLayer(
            LineLayer(ROUTE_LAYER, ROUTE_SOURCE).withProperties(
                PropertyFactory.lineColor("#1E88E5"),
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineCap("round"),
                PropertyFactory.lineJoin("round"),
            )
        )

        // Điểm đích (chấm xanh).
        style.addSource(GeoJsonSource(DEST_SOURCE, GeoJsonFactory.empty()))
        style.addLayer(
            CircleLayer(DEST_LAYER, DEST_SOURCE).withProperties(
                PropertyFactory.circleColor("#2E7D32"),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2f),
            )
        )

        // Vị trí hiện tại (chấm đỏ, nằm trên cùng).
        style.addSource(GeoJsonSource(POS_SOURCE, GeoJsonFactory.empty()))
        style.addLayer(
            CircleLayer(POS_LAYER, POS_SOURCE).withProperties(
                PropertyFactory.circleColor("#E53935"),
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2f),
            )
        )
    }

    fun setRoute(style: Style, points: List<GeoPoint>) {
        val json = if (points.isEmpty()) GeoJsonFactory.empty() else GeoJsonFactory.lineString(points)
        style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE)?.setGeoJson(json)
    }

    fun setDestination(style: Style, point: GeoPoint?) {
        val json = if (point == null) GeoJsonFactory.empty() else GeoJsonFactory.point(point)
        style.getSourceAs<GeoJsonSource>(DEST_SOURCE)?.setGeoJson(json)
    }

    fun setCurrentPosition(style: Style, point: GeoPoint?) {
        val json = if (point == null) GeoJsonFactory.empty() else GeoJsonFactory.point(point)
        style.getSourceAs<GeoJsonSource>(POS_SOURCE)?.setGeoJson(json)
    }

    companion object {
        private const val ROUTE_SOURCE = "route-src"
        private const val ROUTE_LAYER = "route-layer"
        private const val DEST_SOURCE = "dest-src"
        private const val DEST_LAYER = "dest-layer"
        private const val POS_SOURCE = "pos-src"
        private const val POS_LAYER = "pos-layer"
    }
}
