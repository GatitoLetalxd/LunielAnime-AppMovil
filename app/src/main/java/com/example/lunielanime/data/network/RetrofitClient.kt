package com.example.lunielanime.data.network

import android.content.Context
import android.util.Log
import com.example.lunielanime.data.repository.AuthRepository
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private const val TAG = "RetrofitClient"
    const val BASE_URL = "http://209.145.59.115:3001"
    const val API_KEY = "luniel_api_secure_key_2026_9b8c7d6e5a4f3c2b" // Debe coincidir con API_KEYS en el .env del backend

    private var retrofit: Retrofit? = null
    private var apiService: ApiService? = null
    private lateinit var cookieJar: PersistentCookieJar

    fun initialize(context: Context) {
        if (retrofit != null) return

        cookieJar = PersistentCookieJar(context)
        val authRepository = AuthRepository.getInstance(context)

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val requestBuilder = originalRequest.newBuilder()
                    .header("x-api-key", API_KEY)

                val token = authRepository.getAccessToken()
                if (!token.isNullOrBlank()) {
                    requestBuilder.header("Authorization", "Bearer $token")
                }

                val response = chain.proceed(requestBuilder.build())

                if (response.code == 403) {
                    NetworkEventBus.emit(NetworkEventBus.Event.AccountExpired)
                }

                if (response.code == 401) {
                    Log.d(TAG, "401 Unauthorized para URL: ${originalRequest.url}")
                    val path = originalRequest.url.encodedPath
                    if (path != "/api/auth/refresh" && path != "/api/auth/login") {
                        val refreshed = refreshSessionSync(authRepository)
                        if (refreshed) {
                            val newRequest = originalRequest.newBuilder()
                                .header("x-api-key", API_KEY)
                                .header("Authorization", "Bearer ${authRepository.getAccessToken()}")
                                .build()
                            response.close()
                            return@addInterceptor chain.proceed(newRequest)
                        } else {
                            NetworkEventBus.emit(NetworkEventBus.Event.Unauthorized)
                        }
                    } else {
                        NetworkEventBus.emit(NetworkEventBus.Event.Unauthorized)
                    }
                }

                response
            }
            .build()

        retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        apiService = retrofit!!.create(ApiService::class.java)
    }

    fun getApiService(): ApiService {
        return apiService ?: throw IllegalStateException("RetrofitClient debe ser inicializado primero")
    }

    fun getCookieJar(): PersistentCookieJar {
        return cookieJar
    }

    private fun refreshSessionSync(authRepository: AuthRepository): Boolean {
        synchronized(this) {
            Log.d(TAG, "Iniciando refresco síncrono de sesión...")
            try {
                val loggingInterceptor = HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.NONE
                }
                val refreshClient = OkHttpClient.Builder()
                    .cookieJar(cookieJar)
                    .addInterceptor(loggingInterceptor)
                    .build()

                val response = refreshClient.newCall(
                    okhttp3.Request.Builder()
                        .url("$BASE_URL/api/auth/refresh")
                        .header("x-api-key", API_KEY)
                        .post(okhttp3.RequestBody.create(null as okhttp3.MediaType?, ByteArray(0)))
                        .build()
                ).execute()

                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    val json = bodyString?.let { org.json.JSONObject(it) }
                    val newAccessToken = json?.optString("accessToken")
                    if (!newAccessToken.isNullOrBlank()) {
                        authRepository.saveAccessToken(newAccessToken)
                        Log.d(TAG, "Sesión refrescada con éxito.")
                        response.close()
                        return true
                    }
                }
                response.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error refrescando sesión: ${e.message}")
            }
            Log.d(TAG, "Fallo al refrescar sesión.")
            authRepository.clearSession()
            return false
        }
    }
}
