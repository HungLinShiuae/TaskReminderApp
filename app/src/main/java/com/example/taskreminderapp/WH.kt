package com.example.taskreminderapp

import com.google.gson.annotations.SerializedName

//API最外層
data class WH(
    val success: String?,
    val records: WeatherRecords?,

    @SerializedName("cwaopendata")
    val cwaopendata: CwaOpenData?
) {
    fun getStations(): List<WeatherStation> {
        return records?.Station
            ?: cwaopendata?.dataset?.Station
            ?: emptyList()
    }
}
// 檔案格式
data class CwaOpenData(
    val dataset: WeatherRecords?
)
// 所有氣象站
data class WeatherRecords(
    val Station: List<WeatherStation>?
)
// 單一氣象站
data class WeatherStation(
    val StationName: String?,
    val GeoInfo: WeatherGeoInfo?,
    val WeatherElement: WeatherElement?
)
// 氣象站地理資訊
data class WeatherGeoInfo(
    val Coordinates: List<WeatherCoordinates>?
)
// 氣象站座標
data class WeatherCoordinates(
    val CoordinateName: String?,
    val StationLatitude: String?,
    val StationLongitude: String?
)
// 天氣資訊
data class WeatherElement(
    val Weather: String?,
    val AirTemperature: String?
)