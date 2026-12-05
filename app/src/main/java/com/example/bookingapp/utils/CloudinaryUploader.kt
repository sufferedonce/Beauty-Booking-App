package com.example.bookingapp.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Загружает изображения в Cloudinary через unsigned upload preset.
 * Не требует Firebase Storage — работает на бесплатном тарифе.
 */
object CloudinaryUploader {

    private const val CLOUD_NAME    = "dryjwyrts"
    private const val UPLOAD_PRESET = "gmwb4hgg"
    private const val UPLOAD_URL    =
        "https://api.cloudinary.com/v1_1/$CLOUD_NAME/image/upload"

    suspend fun upload(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                // Читаем байты из URI
                val bytes = context.contentResolver
                    .openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(
                        Exception("Не удалось прочитать изображение")
                    )

                val boundary = "----FormBoundary${System.currentTimeMillis()}"
                val conn = (URL(UPLOAD_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput      = true
                    setRequestProperty(
                        "Content-Type",
                        "multipart/form-data; boundary=$boundary"
                    )
                    connectTimeout = 30_000
                    readTimeout    = 60_000
                }

                conn.outputStream.use { out ->
                    val nl = "\r\n"

                    // ── поле upload_preset ──
                    out.write("--$boundary$nl".toByteArray())
                    out.write(
                        "Content-Disposition: form-data; name=\"upload_preset\"$nl$nl"
                            .toByteArray()
                    )
                    out.write("$UPLOAD_PRESET$nl".toByteArray())

                    // ── поле file ──
                    out.write("--$boundary$nl".toByteArray())
                    out.write(
                        "Content-Disposition: form-data; name=\"file\"; filename=\"img.jpg\"$nl"
                            .toByteArray()
                    )
                    out.write("Content-Type: image/jpeg$nl$nl".toByteArray())
                    out.write(bytes)
                    out.write(nl.toByteArray())

                    // ── закрывающая граница ──
                    out.write("--$boundary--$nl".toByteArray())
                }

                return@withContext if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val json = conn.inputStream.bufferedReader().readText()
                    conn.disconnect()
                    val url = json
                        .substringAfter("\"secure_url\":\"")
                        .substringBefore("\"")
                    if (url.startsWith("https://"))
                        Result.success(url)
                    else
                        Result.failure(Exception("Не удалось получить URL изображения"))
                } else {
                    val err = conn.errorStream
                        ?.bufferedReader()?.readText() ?: "Ошибка загрузки"
                    conn.disconnect()
                    Result.failure(Exception(err))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
