// © 2026 Craig. All rights reserved.
package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.model.ItemKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class ProcessedMedia(
    val kind: ItemKind,
    val fileName: String,
    val mimeType: String,
    val localUri: String,
    val sizeBytes: Long,
    val thumbBase64: String?,
    val durationSeconds: Int,
    val exifStripped: Boolean
)

data class PendingFileInfo(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val kind: ItemKind,
    val sizeBytes: Long
)

class MediaVaultManager(context: Context) {
    private val appContext = context.applicationContext
    private val mediaRoot = File(appContext.filesDir, "tunza_media").apply { mkdirs() }

    private val maxSingleFileBytes = 200L * 1024L * 1024L // 200 MB safety guard

    fun inspectUri(uri: Uri): PendingFileInfo {
        val resolver = appContext.contentResolver
        val name = queryFileName(uri) ?: "file_${System.currentTimeMillis()}"
        val mime = resolveMimeType(uri, name, resolver.getType(uri))
        val kind = detectKind(mime, name)
        val size = queryFileSize(uri)
        return PendingFileInfo(
            uri = uri,
            displayName = name,
            mimeType = mime,
            kind = kind,
            sizeBytes = size
        )
    }

    suspend fun importAnyFile(
        sourceUri: Uri,
        userId: String,
        folderId: String,
        itemId: String
    ): Result<ProcessedMedia> = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val rawName = queryFileName(sourceUri) ?: "file_${itemId.take(6)}"
            val safeName = rawName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().take(120)
                .ifBlank { "file_${itemId.take(6)}" }
            val mimeType = resolveMimeType(sourceUri, safeName, resolver.getType(sourceUri))
            val kind = detectKind(mimeType, safeName)

            val reportedSize = queryFileSize(sourceUri)
            if (reportedSize > maxSingleFileBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File is larger than 200 MB.")
                )
            }

            return@withContext when (kind) {
                ItemKind.PHOTO -> importPhotoOrFallback(sourceUri, userId, folderId, itemId, safeName, mimeType)
                ItemKind.VIDEO -> importVideo(sourceUri, userId, folderId, itemId, safeName, mimeType)
                else -> importDocument(sourceUri, userId, folderId, itemId, safeName, mimeType)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun importPhotoOrFallback(
        sourceUri: Uri,
        userId: String,
        folderId: String,
        itemId: String,
        displayName: String,
        mimeType: String
    ): Result<ProcessedMedia> {
        val resolver = appContext.contentResolver
        val targetDir = File(mediaRoot, "$userId/$folderId").apply { mkdirs() }

        val orientation = resolver.openInputStream(sourceUri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            val maxInputDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxInputDim / sampleSize > 3200) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            if (rawBitmap != null) {
                val upright = rotateBitmapIfNeeded(rawBitmap, orientation)
                if (upright !== rawBitmap) rawBitmap.recycle()

                val resized = scaleBitmapMaxSide(upright, 1600)
                if (resized !== upright) upright.recycle()

                val targetFile = File(targetDir, "${itemId}.jpg")
                FileOutputStream(targetFile).use { out ->
                    // Re-encoding strips GPS / device EXIF metadata
                    resized.compress(Bitmap.CompressFormat.JPEG, 84, out)
                }

                val thumb = scaleBitmapMaxSide(resized, 360)
                val thumbBytes = ByteArrayOutputStream().use { baos ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                    baos.toByteArray()
                }
                if (thumb !== resized) thumb.recycle()
                resized.recycle()

                val thumbB64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)
                    .takeIf { it.length <= 120_000 }

                return Result.success(
                    ProcessedMedia(
                        kind = ItemKind.PHOTO,
                        fileName = displayName,
                        mimeType = "image/jpeg",
                        localUri = Uri.fromFile(targetFile).toString(),
                        sizeBytes = targetFile.length(),
                        thumbBase64 = thumbB64,
                        durationSeconds = 0,
                        exifStripped = true
                    )
                )
            }
        }

        // Fallback raw copy if image format isn't decodable by BitmapFactory
        val storageName = "${itemId}_${displayName.replace(" ", "_")}"
        val targetFile = File(targetDir, storageName)
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output -> input.copyTo(output) }
        } ?: return Result.failure(IllegalArgumentException("Unable to read image file."))

        return Result.success(
            ProcessedMedia(
                kind = ItemKind.PHOTO,
                fileName = displayName,
                mimeType = mimeType,
                localUri = Uri.fromFile(targetFile).toString(),
                sizeBytes = targetFile.length(),
                thumbBase64 = null,
                durationSeconds = 0,
                exifStripped = false
            )
        )
    }

    private fun importVideo(
        sourceUri: Uri,
        userId: String,
        folderId: String,
        itemId: String,
        displayName: String,
        mimeType: String
    ): Result<ProcessedMedia> {
        val resolver = appContext.contentResolver
        val targetDir = File(mediaRoot, "$userId/$folderId").apply { mkdirs() }

        var durationSec = 0
        var frameThumbB64: String? = null
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(appContext, sourceUri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
            durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                val scaled = scaleBitmapMaxSide(frame, 360)
                val bytes = ByteArrayOutputStream().use { baos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 68, baos)
                    baos.toByteArray()
                }
                if (scaled !== frame) scaled.recycle()
                frame.recycle()
                frameThumbB64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    .takeIf { it.length <= 120_000 }
            }
        }
        runCatching { retriever.release() }

        val ext = displayName.substringAfterLast('.', "mp4")
            .lowercase()
            .takeIf { it.length in 2..5 && it.all { ch -> ch.isLetterOrDigit() } } ?: "mp4"
        val targetFile = File(targetDir, "${itemId}.$ext")
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output -> input.copyTo(output) }
        } ?: return Result.failure(IllegalArgumentException("Unable to read video file."))

        if (targetFile.length() > maxSingleFileBytes) {
            targetFile.delete()
            return Result.failure(IllegalArgumentException("Video is larger than 200 MB."))
        }

        return Result.success(
            ProcessedMedia(
                kind = ItemKind.VIDEO,
                fileName = displayName,
                mimeType = mimeType,
                localUri = Uri.fromFile(targetFile).toString(),
                sizeBytes = targetFile.length(),
                thumbBase64 = frameThumbB64,
                durationSeconds = durationSec,
                exifStripped = true
            )
        )
    }

    private fun importDocument(
        sourceUri: Uri,
        userId: String,
        folderId: String,
        itemId: String,
        displayName: String,
        mimeType: String
    ): Result<ProcessedMedia> {
        val resolver = appContext.contentResolver
        val targetDir = File(mediaRoot, "$userId/$folderId").apply { mkdirs() }
        val storageName = "${itemId}_${displayName.replace(" ", "_")}"
        val targetFile = File(targetDir, storageName)
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output -> input.copyTo(output) }
        } ?: return Result.failure(IllegalArgumentException("Unable to read document."))

        if (targetFile.length() > maxSingleFileBytes) {
            targetFile.delete()
            return Result.failure(IllegalArgumentException("File is larger than 200 MB."))
        }

        return Result.success(
            ProcessedMedia(
                kind = ItemKind.DOCUMENT,
                fileName = displayName,
                mimeType = mimeType,
                localUri = Uri.fromFile(targetFile).toString(),
                sizeBytes = targetFile.length(),
                thumbBase64 = null,
                durationSeconds = 0,
                exifStripped = true
            )
        )
    }

    fun getShareableUri(localUri: String): Uri? {
        if (localUri.isBlank()) return null
        return runCatching {
            val parsed = Uri.parse(localUri)
            if (parsed.scheme == "file") {
                val file = File(parsed.path ?: return null)
                if (!file.exists()) return null
                FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file
                )
            } else {
                parsed
            }
        }.getOrNull()
    }

    suspend fun readTextPreview(localUri: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val path = Uri.parse(localUri).path ?: return@runCatching null
            val file = File(path)
            if (!file.exists() || !file.canonicalPath.startsWith(mediaRoot.canonicalPath)) {
                return@runCatching null
            }
            if (file.length() > 512_000L) {
                file.bufferedReader().use { reader ->
                    val buffer = CharArray(8192)
                    val read = reader.read(buffer)
                    if (read > 0) String(buffer, 0, read) + "\n\n…" else ""
                }
            } else {
                file.readText(Charsets.UTF_8)
            }
        }.getOrNull()
    }

    fun deleteLocalUri(localUri: String) {
        if (localUri.isBlank()) return
        runCatching {
            val path = Uri.parse(localUri).path ?: return
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(mediaRoot.canonicalPath)) {
                file.delete()
            }
        }
    }

    fun deleteFolderMedia(userId: String, folderId: String) {
        runCatching {
            File(mediaRoot, "$userId/$folderId").deleteRecursively()
        }
    }

    private fun resolveMimeType(uri: Uri, name: String, reported: String?): String {
        if (!reported.isNullOrBlank() && reported != "application/octet-stream") {
            return reported
        }
        val lower = name.lowercase()
        return when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".mov") -> "video/quicktime"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".3gp") -> "video/3gpp"
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".doc") -> "application/msword"
            lower.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            lower.endsWith(".ppt") -> "application/vnd.ms-powerpoint"
            lower.endsWith(".pptx") -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            lower.endsWith(".xls") -> "application/vnd.ms-excel"
            lower.endsWith(".xlsx") -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            lower.endsWith(".txt") -> "text/plain"
            lower.endsWith(".csv") -> "text/csv"
            lower.endsWith(".md") -> "text/markdown"
            else -> reported ?: "application/octet-stream"
        }
    }

    private fun detectKind(mimeType: String, fileName: String): ItemKind {
        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime.startsWith("image/") ||
                listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic").any { lowerName.endsWith(it) } -> ItemKind.PHOTO
            lowerMime.startsWith("video/") ||
                listOf(".mp4", ".mov", ".mkv", ".webm", ".3gp", ".avi").any { lowerName.endsWith(it) } -> ItemKind.VIDEO
            else -> ItemKind.DOCUMENT
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            return File(uri.path ?: "").length()
        }
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else 0L
                } else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun queryFileName(uri: Uri): String? {
        if (uri.scheme == "file") {
            return File(uri.path ?: "").name
        }
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun scaleBitmapMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxSide) return src
        val ratio = maxSide.toFloat() / longest.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
}
