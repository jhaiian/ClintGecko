package com.jhaiian.clint.blocker

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume

object WebsiteBlockerDownloader {
    private val client = OkHttpClient()

    sealed class Result {
        data class Success(val etag: String?, val lastModified: String?, val bytesWritten: Long) : Result()
        object NotModified : Result()
        data class Failure(val message: String) : Result()
    }

    suspend fun download(
        url: String,
        destination: File,
        etag: String?,
        lastModified: String?,
        onProgress: (bytesRead: Long, contentLength: Long) -> Unit
    ): Result = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder().url(url)
            if (!etag.isNullOrBlank()) requestBuilder.header("If-None-Match", etag)
            if (!lastModified.isNullOrBlank()) requestBuilder.header("If-Modified-Since", lastModified)

            val call = client.newCall(requestBuilder.build())
            // Job cancellation alone cannot interrupt a blocking socket read.
            // Keep the handler installed until the response body is closed.
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { call.cancel() }
                val result = call.execute().use { response ->
                    saveResponse(response, destination, continuation.context, onProgress)
                }
                continuation.resume(result)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Result.Failure(e.message ?: "Download failed")
        }
    }

    private fun saveResponse(
        response: Response,
        destination: File,
        context: CoroutineContext,
        onProgress: (Long, Long) -> Unit
    ): Result {
        if (response.code == 304) return Result.NotModified
        if (!response.isSuccessful) return Result.Failure("HTTP ${response.code}")

        val body = response.body
        val contentLength = body.contentLength()
        val tempFile = File.createTempFile("blocker-", ".tmp", destination.absoluteFile.parentFile)
        try {
            var bytesRead = 0L
            body.byteStream().use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        context.ensureActive()
                        output.write(buffer, 0, read)
                        bytesRead += read
                        onProgress(bytesRead, contentLength)
                    }
                }
            }

            // Rename within the same directory so a failed replacement leaves
            // the previously installed list intact.
            context.ensureActive()
            if (!tempFile.renameTo(destination)) return Result.Failure("Failed to save file")
            return Result.Success(
                etag = response.header("ETag"),
                lastModified = response.header("Last-Modified"),
                bytesWritten = bytesRead
            )
        } finally {
            tempFile.delete()
        }
    }
}
