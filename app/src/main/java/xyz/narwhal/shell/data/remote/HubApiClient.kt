package xyz.narwhal.shell.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import xyz.narwhal.shell.data.model.BootstrapResponse
import xyz.narwhal.shell.data.model.NarwhalJson
import xyz.narwhal.shell.data.model.SyncRequest
import xyz.narwhal.shell.data.model.SyncResponse
import java.io.IOException
import java.util.concurrent.TimeUnit

class HubApiClient(
    private val baseUrl: String,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchBootstrap(): BootstrapResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/v1/bootstrap")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Hub /v1/bootstrap failed with HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty bootstrap body")
            NarwhalJson.decodeFromString<BootstrapResponse>(body)
        }
    }

    suspend fun sync(payload: SyncRequest): SyncResponse = withContext(Dispatchers.IO) {
        val encoded = NarwhalJson.encodeToString(payload)
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/v1/sync")
            .post(encoded.toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Hub /v1/sync failed with HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Empty sync body")
            NarwhalJson.decodeFromString<SyncResponse>(body)
        }
    }
}
