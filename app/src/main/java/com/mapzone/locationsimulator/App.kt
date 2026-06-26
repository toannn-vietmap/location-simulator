package com.mapzone.locationsimulator

import android.app.Application
import vn.vietmap.vietmapsdk.Vietmap
import vn.vietmap.vietmapsdk.WellKnownTileServer

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Khởi tạo SDK bản đồ VietMap (bắt buộc trước khi tạo MapView).
        // Nếu chưa cấu hình key thì khởi tạo không key để tránh crash khi mở app;
        // bản đồ chỉ tải được khi đã điền VIETMAP_API_KEY trong local.properties.
        if (BuildConfig.VIETMAP_API_KEY.isNotBlank()) {
            Vietmap.getInstance(this, BuildConfig.VIETMAP_API_KEY, WellKnownTileServer.MapLibre)
        } else {
            Vietmap.getInstance(this)
        }
    }
}
