package com.example.campusflow.data.remote.erp

import com.example.campusflow.BuildConfig
import com.google.gson.Gson
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class ErpUnauthorizedException(message: String) : Exception(message)

class ErpApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

/**
 * Attaches the development bearer token dynamically without leaking credentials into logs
 * and keeps Firebase Authentication completely separate from Mock ERP API requests.
 */
class ErpAuthInterceptor(
    private val tokenProvider: () -> String
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val original = chain.request()
        val token = tokenProvider().trim()
        val builder = original.newBuilder()
            .header("Accept", "application/json")
        if (token.isNotEmpty()) {
            builder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(builder.build())
    }
}

class ErpClientFactory {

    private val gson = Gson()
    private var cachedBaseUrl: String? = null
    private var cachedService: ErpApiService? = null

    @Volatile
    private var currentToken: String = BuildConfig.DEV_MOCK_ERP_TOKEN

    fun updateToken(token: String) {
        currentToken = token.trim()
    }

    @Synchronized
    fun getService(baseUrl: String): ErpApiService {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val existing = cachedService
        if (existing != null && cachedBaseUrl == normalized) {
            return existing
        }

        val okHttpBuilder = OkHttpClient.Builder()
            .addInterceptor(ErpAuthInterceptor { currentToken })
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
            }
            okHttpBuilder.addInterceptor(logging)
        }

        val service = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpBuilder.build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ErpApiService::class.java)

        cachedBaseUrl = normalized
        cachedService = service
        return service
    }

    fun mapException(error: Throwable): Throwable {
        return when (error) {
            is ErpUnauthorizedException, is ErpApiException -> error
            is HttpException -> {
                val code = error.code()
                val detail = runCatching {
                    error.response()?.errorBody()?.string()?.let { body ->
                        gson.fromJson(body, ErpErrorResponse::class.java)?.detail
                    }
                }.getOrNull()

                if (code == 401) {
                    ErpUnauthorizedException(
                        detail ?: "Unauthorized (401): Check the mock ERP bearer token."
                    )
                } else {
                    ErpApiException(
                        code,
                        detail ?: "ERP API error ($code): ${error.message()}"
                    )
                }
            }
            is SocketTimeoutException -> IOException(
                "Connection timed out. Verify FastAPI mock-erp-api is running on port 8000.",
                error
            )
            is ConnectException, is UnknownHostException -> IOException(
                "Unable to reach ERP server. Ensure uvicorn is running (--host 0.0.0.0 --port 8000) and the base URL is valid.",
                error
            )
            else -> error
        }
    }
}
