package com.example.taskreminderapp
import android.location.Location
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.Locale

class WeatherHelper {
    private val client = OkHttpClient()
    private val gson = Gson()
    private val mainHandler = Handler(Looper.getMainLooper())
    //單站的測站資料
    private data class StationData(
        val stationName: String,
        val weather: String?,
        val temperature: Double,
        val distanceKm: Float
    )
    //最終輸出資料
    data class WeatherData(
        val stationName: String,
        val weather: String,
        val temperature: String,
        val distanceKm: Float
    )
    fun getWeather(
        latitude: Double,
        longitude: Double,
        callback: (WeatherData?, String?) -> Unit
    ) {
        //檢查手機座標
        if (
            !latitude.isFinite() ||
            !longitude.isFinite() ||
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {
            returnResult(callback, null, "手機定位座標無效")
            return
        }
        var station0003: StationData? = null
        var station0001: StationData? = null
        var error0003: String? = null
        var error0001: String? = null
        var completedCount = 0
        val lock = Any()
        // 第一部分：取得 O-A0003-001
        getWeather0003(latitude, longitude) { data, error ->
            synchronized(lock) {
                station0003 = data
                error0003 = error
                completedCount++
                if (completedCount == 2) {
                    combineWeather(
                        station0003,
                        station0001,
                        error0003,
                        error0001,
                        callback
                    )
                }
            }
        }
        // 第二部分：取得 O-A0001-001
        getWeather0001(latitude, longitude) { data, error ->
            synchronized(lock) {
                station0001 = data
                error0001 = error
                completedCount++
                if (completedCount == 2) {
                    combineWeather(
                        station0003,
                        station0001,
                        error0003,
                        error0001,
                        callback
                    )
                }
            }
        }
    }
    private fun getWeather0003(
        latitude: Double,
        longitude: Double,
        callback: (StationData?, String?) -> Unit
    ) {
        requestWeather(
            API_10MIN,
            latitude,
            longitude,
            callback
        )
    }
    private fun getWeather0001(
        latitude: Double,
        longitude: Double,
        callback: (StationData?, String?) -> Unit
    ) {
        requestWeather(
            API_HOURLY,
            latitude,
            longitude,
            callback
        )
    }
    private fun requestWeather(
        apiId: String,
        latitude: Double,
        longitude: Double,
        callback: (StationData?, String?) -> Unit
    ) {

        val url = (
                "https://opendata.cwa.gov.tw/api/v1/rest/datastore/$apiId"
                ).toHttpUrl().newBuilder()
            .addQueryParameter("Authorization", API_KEY)
            .addQueryParameter("format", "JSON")
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(call: Call, e: IOException) {
                callback(null, e.message ?: "網路連線失敗")
            }

            override fun onResponse(call: Call, response: Response) {

                response.use {
                    try {

                        if (!response.isSuccessful) {
                            throw IOException("HTTP ${response.code}")
                        }

                        val json = response.body?.string()
                            ?: throw IOException("沒有取得 JSON 資料")

                        val myObject = gson.fromJson(
                            json,
                            WH::class.java
                        ) ?: throw IOException("JSON 解析失敗")

                        if (myObject.success == "false") {
                            throw IOException("API 回傳失敗")
                        }

                        val stations = myObject.getStations()

                        if (stations.isEmpty()) {
                            throw IOException("沒有氣象站資料")
                        }

                        val nearest = findNearestStation(
                            stations,
                            latitude,
                            longitude
                        ) ?: throw IOException("沒有有效測站")

                        callback(nearest, null)

                    } catch (e: Exception) {
                        callback(null, e.message ?: "資料處理失敗")
                    }
                }
            }
        })
    }
    private fun findNearestStation(
        stations: List<WeatherStation>,
        latitude: Double,
        longitude: Double
    ): StationData? {
        var nearest: StationData? = null
        var shortestDistance = Float.MAX_VALUE
        for (station in stations) {
            val coordinate = station.GeoInfo
                ?.Coordinates
                ?.find {
                    it.CoordinateName == "WGS84"
                } ?: continue
            val stationLat = coordinate
                .StationLatitude
                ?.toDoubleOrNull() ?: continue
            val stationLon = coordinate
                .StationLongitude
                ?.toDoubleOrNull() ?: continue
            if (
                !stationLat.isFinite() ||
                !stationLon.isFinite() ||
                stationLat !in -90.0..90.0 ||
                stationLon !in -180.0..180.0
            ) {
                continue
            }
            val weatherElement =
                station.WeatherElement ?: continue
            val temperature = weatherElement
                .AirTemperature
                ?.toDoubleOrNull() ?: continue
            if (
                !temperature.isFinite() ||
                temperature < -50 ||
                temperature > 60
            ) {
                continue
            }
            val rawWeather = weatherElement.Weather?.trim()
            val weather = rawWeather?.takeIf {
                it.isNotBlank() &&
                        it != "-99" &&
                        it != "X"
            }
            val results = FloatArray(1)
            Location.distanceBetween(
                latitude,
                longitude,
                stationLat,
                stationLon,
                results
            )
            val distance = results[0]
            if (distance < shortestDistance) {
                shortestDistance = distance
                nearest = StationData(
                    stationName = station.StationName
                        ?: "未知測站",
                    weather = weather,
                    temperature = temperature,
                    distanceKm = distance / 1000f
                )
            }
        }
        return nearest
    }
    private fun combineWeather(
        station0003: StationData?,
        station0001: StationData?,
        error0003: String?,
        error0001: String?,
        callback: (WeatherData?, String?) -> Unit
    ) {
        // 兩個 API 都沒有有效資料
        if (station0003 == null && station0001 == null) {
            val errorMessage = listOfNotNull(
                error0003,
                error0001
            ).joinToString("; ")
                .ifBlank { "兩個 API 都沒有有效氣象資料" }
            returnResult(callback, null, errorMessage)
            return
        }
        // 計算平均氣溫
        val averageTemperature = when {

            station0003 != null && station0001 != null -> {
                (station0003.temperature + station0001.temperature) / 2.0
            }

            station0003 != null -> station0003.temperature

            else -> station0001!!.temperature
        }
        // 天氣優先使用 O-A0003
        val weather = station0003?.weather
            ?: station0001?.weather
            ?: "未知"
        val mainStation = station0003 ?: station0001!!
        val temperatureText = String.format(
            Locale.TAIWAN,
            "%.1f",
            averageTemperature
        )
        val result = WeatherData(
            stationName = mainStation.stationName,
            weather = weather,
            temperature = temperatureText,
            distanceKm = mainStation.distanceKm
        )
        returnResult(callback, result, null)
    }
    private fun returnResult(
        callback: (WeatherData?, String?) -> Unit,
        data: WeatherData?,
        error: String?
    ) {
        mainHandler.post {
            callback(data, error)
        }
    }
}