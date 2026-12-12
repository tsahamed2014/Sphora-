package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ProcessedMedia(
    val mediaUrl: String,
    val thumbnailUrl: String = "",
    val mediaType: String, // "image" or "video"
    val durationSec: Long = 0L,
    val sizeBytes: Long = 0L
)

object MediaHelper {

    private val allowedImageMimeTypes = setOf(
        "image/jpeg", "image/jpg", "image/png", "image/webp", "image/heic"
    )
    private val allowedVideoMimeTypes = setOf(
        "video/mp4", "video/quicktime", "video/webm", "video/3gpp", "video/x-matroska"
    )

    suspend fun processPickedMedia(
        context: Context,
        uri: Uri,
        maxUploadMb: Long = 50L,
        onProgress: (Float) -> Unit = {}
    ): Result<ProcessedMedia> = withContext(Dispatchers.IO) {
        try {
            onProgress(0.1f)
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri)
                ?: MimeTypeMap.getFileExtensionFromUrl(uri.toString())
                    ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.lowercase()) }
                ?: ""

            val isImage = mimeType in allowedImageMimeTypes || mimeType.startsWith("image/")
            val isVideo = mimeType in allowedVideoMimeTypes || mimeType.startsWith("video/")
            if (!isImage && !isVideo) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported file type ($mimeType). Choose a JPEG, PNG, WebP, or MP4/MOV video.")
                )
            }

            val sizeBytes = queryFileSize(context, uri)
            val maxBytes = maxUploadMb * 1024L * 1024L
            if (sizeBytes > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File exceeds ${maxUploadMb}MB upload limit.")
                )
            }

            onProgress(0.35f)
            val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
            val fileId = UUID.randomUUID().toString().take(12)

            if (isImage) {
                val outFile = File(mediaDir, "img_$fileId.jpg")
                val inputStream = contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open selected image."))
                val originalBitmap = inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: return@withContext Result.failure(IllegalStateException("Failed to decode image."))

                onProgress(0.65f)
                val scaled = scaleBitmapDown(originalBitmap, maxDimension = 1440)
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                if (scaled !== originalBitmap) scaled.recycle()
                originalBitmap.recycle()

                onProgress(1f)
                Result.success(
                    ProcessedMedia(
                        mediaUrl = Uri.fromFile(outFile).toString(),
                        thumbnailUrl = Uri.fromFile(outFile).toString(),
                        mediaType = "image",
                        sizeBytes = outFile.length()
                    )
                )
            } else {
                val outVideo = File(mediaDir, "vid_$fileId.mp4")
                val inputStream = contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open selected video."))
                inputStream.use { input ->
                    FileOutputStream(outVideo).use { output ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            copied += read
                            if (sizeBytes > 0) {
                                onProgress(0.35f + 0.45f * (copied.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }

                onProgress(0.85f)
                val retriever = MediaMetadataRetriever()
                var durationSec = 15L
                var thumbUrl = ""
                try {
                    retriever.setDataSource(outVideo.absolutePath)
                    val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 15_000L
                    durationSec = (durationMs / 1000L).coerceIn(1L, 600L)

                    val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L)
                    if (frame != null) {
                        val thumbFile = File(mediaDir, "thumb_$fileId.jpg")
                        val scaledThumb = scaleBitmapDown(frame, maxDimension = 720)
                        FileOutputStream(thumbFile).use { fos ->
                            scaledThumb.compress(Bitmap.CompressFormat.JPEG, 80, fos)
                        }
                        if (scaledThumb !== frame) scaledThumb.recycle()
                        frame.recycle()
                        thumbUrl = Uri.fromFile(thumbFile).toString()
                    }
                } catch (_: Exception) {
                    // Metadata extraction fallback
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }

                delay(120)
                onProgress(1f)
                Result.success(
                    ProcessedMedia(
                        mediaUrl = Uri.fromFile(outVideo).toString(),
                        thumbnailUrl = thumbUrl,
                        mediaType = "video",
                        durationSec = durationSec,
                        sizeBytes = outVideo.length()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteLocalMediaIfOwned(context: Context, urlString: String) {
        try {
            if (urlString.startsWith("file://")) {
                val path = Uri.parse(urlString).path ?: return
                val mediaRoot = File(context.filesDir, "media").canonicalPath
                val target = File(path)
                if (target.canonicalPath.startsWith(mediaRoot + File.separator) && target.exists()) {
                    target.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    fun getMediaCacheSizeMb(context: Context): Double {
        val dir = File(context.filesDir, "media")
        if (!dir.exists()) return 0.0
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return bytes / (1024.0 * 1024.0)
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) cursor.getLong(idx) else 0L
                } else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimension && h <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / w.toFloat(), maxDimension.toFloat() / h.toFloat())
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
