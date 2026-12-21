package com.example.shutup.ui.location

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lightweight, privacy-friendly OpenStreetMap tile loader with bounded memory + disk cache.
 * No WebView or third-party map SDK required; respects OSM User-Agent policy.
 */
class OsmTileLoader(context: Context) {

    private val cacheDir = File(context.applicationContext.cacheDir, "osm_tiles").apply {
        mkdirs()
    }

    private val memoryCache = object : LruCache<String, Bitmap>(MAX_MEMORY_TILES) {}

    suspend fun loadTile(zoom: Int, x: Int, y: Int): Bitmap? = withContext(Dispatchers.IO) {
        val maxIndex = 1 shl zoom
        if (zoom !in 1..19 || y < 0 || y >= maxIndex) return@withContext null
        val wrappedX = ((x % maxIndex) + maxIndex) % maxIndex
        val key = "${zoom}_${wrappedX}_${y}"

        memoryCache.get(key)?.let { return@withContext it }

        val diskFile = File(cacheDir, "$key.png")
        if (diskFile.exists() && diskFile.length() > 0) {
            val cached = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
            if (cached != null) {
                memoryCache.put(key, cached)
                return@withContext cached
            }
        }

        val urlString = "https://tile.openstreetmap.org/$zoom/$wrappedX/$y.png"
        val conn = runCatching {
            (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "ShutUp-Android/1.0 (https://github.com/Maya-69/Auto-Silent-Phone)")
                doInput = true
            }
        }.getOrNull() ?: return@withContext null

        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val bytes = conn.inputStream.use { stream ->
                val buffer = ByteArray(MAX_TILE_BYTES + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read == -1) break
                    total += read
                }
                if (total > MAX_TILE_BYTES) return@withContext null
                buffer.copyOf(total)
            }
            if (bytes.isEmpty()) return@withContext null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            runCatching {
                diskFile.writeBytes(bytes)
                trimDiskCacheIfNeeded()
            }
            memoryCache.put(key, bitmap)
            bitmap
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun trimDiskCacheIfNeeded() {
        val files = cacheDir.listFiles() ?: return
        if (files.size <= MAX_DISK_TILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_DISK_TILES)
            .forEach { runCatching { it.delete() } }
    }

    private companion object {
        const val MAX_MEMORY_TILES = 48
        const val MAX_DISK_TILES = 160
        const val MAX_TILE_BYTES = 512 * 1024
    }
}
