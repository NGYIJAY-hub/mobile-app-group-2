package com.example.umdisasteralert.map

import android.content.Context
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil
import java.io.File

object CampusMapTiles {
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        val application = context.applicationContext
        MapLibre.getInstance(application)
        val client = OkHttpClient.Builder()
            .cache(Cache(File(application.cacheDir, "osm_tiles"), 24L * 1024 * 1024))
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "AwasUM-Android/1.0 (UM student project; com.example.umdisasteralert)")
                    .build()
                chain.proceed(request)
            }
            .build()
        HttpRequestUtil.setOkHttpClient(client)
        initialized = true
    }

    // Standard raster map. MapLibre and the HTTP cache fetch tiles only as users navigate.
    const val STYLE = """{
      "version": 8,
      "name": "Universiti Malaya - OpenStreetMap",
      "sources": {
        "osm": {
          "type": "raster",
          "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
          "tileSize": 256,
          "maxzoom": 19,
          "attribution": "© OpenStreetMap contributors"
        }
      },
      "layers": [{"id": "osm-basemap", "type": "raster", "source": "osm"}]
    }"""
}
