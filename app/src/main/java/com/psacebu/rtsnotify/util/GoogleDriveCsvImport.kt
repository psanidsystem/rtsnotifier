package com.psacebu.rtsnotify.util

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class DriveCsvFile(
    val id: String,
    val name: String,
    val description: String,
)

fun defaultDriveCsvFiles(): List<DriveCsvFile> {
    return listOf(
        DriveCsvFile(
            id = "1aW7J7ZNp61O-Ur8YT1aV3oK7HxpimPnq",
            name = "Replacement NID CSV",
            description = "Replacement National ID return-to-sender records",
        ),
        DriveCsvFile(
            id = "1GyFGw4UFT7mb6nDfJLbos2BvAOEjifDr",
            name = "RTS PhilIDs CSV",
            description = "RTS PhilID / National ID notification records",
        ),
    )
}

fun downloadDriveCsvFile(file: DriveCsvFile): ByteArray {
    val url = "https://drive.google.com/uc?export=download&id=${urlEncode(file.id)}"
    val bytes = httpGetBytes(url)
    val prefix = bytes.copyOfRange(0, minOf(bytes.size, 120))
        .toString(StandardCharsets.UTF_8)
        .trimStart()
        .lowercase()

    if (prefix.startsWith("<!doctype") || prefix.startsWith("<html")) {
        error("Unable to download ${file.name}. Make sure the Drive file is shared as Anyone with the link can view.")
    }

    return bytes
}

private fun httpGetBytes(url: String): ByteArray {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept", "text/csv,*/*")
    }

    try {
        val responseCode = connection.responseCode
        val responseBody = if (responseCode in 200..299) {
            connection.inputStream.use { it.readBytes() }
        } else {
            connection.errorStream?.use { it.readBytes() } ?: ByteArray(0)
        }

        if (responseCode !in 200..299) {
            val errorBody = responseBody.toString(StandardCharsets.UTF_8)
            error("Google Drive download failed ($responseCode): ${errorBody.take(240)}")
        }

        return responseBody
    } finally {
        connection.disconnect()
    }
}

private fun urlEncode(value: String): String {
    return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
