package com.soluna.weather.data.remote

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Một OkHttpClient dùng chung cho cả tiến trình. Trước đây mỗi WeatherRepository
 * (widget, receiver, worker...) tự tạo client riêng, kéo theo nhóm luồng và kết nối riêng.
 */
object HttpClient {
    const val USER_AGENT = "SolunaWeatherAndroid/2.0"

    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }
}
