package app.silo.notes.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.scale
import app.silo.notes.domain.model.ImageAttachment
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class AttachmentStorageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val attachmentsDir: File
        get() = File(context.filesDir, ATTACHMENTS_FOLDER).apply { mkdirs() }

    private val thumbnailsDir: File
        get() = File(context.filesDir, THUMBNAILS_FOLDER).apply { mkdirs() }

    fun resolveFile(relativePath: String): File =
        File(context.filesDir, relativePath)

    suspend fun importFromUri(uri: Uri): Result<ImageAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "image/jpeg"
            val ext = when {
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }

            val originalName = queryDisplayName(uri)
            val id = UUID.randomUUID().toString()
            val relativePath = "$ATTACHMENTS_FOLDER/$id.$ext"
            val destFile = resolveFile(relativePath)
            destFile.parentFile?.mkdirs()

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to read selected image URI")

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                error("Imported image is empty")
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, bounds)
            val width = bounds.outWidth.coerceAtLeast(0)
            val height = bounds.outHeight.coerceAtLeast(0)

            val thumbnailRelPath = generateThumbnail(id, destFile, width, height)

            ImageAttachment(
                id = id,
                relativePath = relativePath,
                thumbnailPath = thumbnailRelPath,
                mimeType = mimeType,
                width = width,
                height = height,
                sizeBytes = destFile.length(),
                originalName = originalName,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    private fun generateThumbnail(
        id: String,
        sourceFile: File,
        width: Int,
        height: Int
    ): String? = runCatching {
        if (width <= 0 || height <= 0) return@runCatching null
        val maxDim = max(width, height)
        val sampleSize = calculateInSampleSize(width, height, MAX_THUMB_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return@runCatching null
        val scaled = if (maxDim > MAX_THUMB_DIMENSION) {
            val scale = MAX_THUMB_DIMENSION.toFloat() / max(decoded.width, decoded.height).toFloat()
            if (scale < 1f) {
                val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                decoded.scale(targetW, targetH).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        } else {
            decoded
        }

        val thumbRel = "$THUMBNAILS_FOLDER/${id}_thumb.jpg"
        val thumbFile = resolveFile(thumbRel)
        thumbFile.parentFile?.mkdirs()
        FileOutputStream(thumbFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        scaled.recycle()
        thumbRel
    }.getOrNull()

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while ((largest / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    suspend fun deleteAttachmentFiles(relativePaths: Collection<String>): Int =
        withContext(Dispatchers.IO) {
            var deleted = 0
            for (rel in relativePaths) {
                val file = resolveFile(rel)
                if (file.exists() && file.delete()) {
                    deleted++
                }
            }
            deleted
        }

    /**
     * Sweeps physical files inside `attachments/` and `thumbnails/` that are not in
     * [activeRelativePaths], returning the count of removed orphan files.
     */
    suspend fun sweepUnlistedDiskFiles(activeRelativePaths: Set<String>): Int =
        withContext(Dispatchers.IO) {
            var removed = 0
            listOf(ATTACHMENTS_FOLDER to attachmentsDir, THUMBNAILS_FOLDER to thumbnailsDir)
                .forEach { (prefix, dir) ->
                    dir.listFiles()?.forEach { file ->
                        val rel = "$prefix/${file.name}"
                        if (rel !in activeRelativePaths && file.delete()) {
                            removed++
                        }
                    }
                }
            removed
        }

    fun calculateTotalMediaBytes(): Long {
        val mainBytes = attachmentsDir.listFiles()?.sumOf { it.length() } ?: 0L
        val thumbBytes = thumbnailsDir.listFiles()?.sumOf { it.length() } ?: 0L
        return mainBytes + thumbBytes
    }

    companion object {
        const val ATTACHMENTS_FOLDER = "attachments"
        const val THUMBNAILS_FOLDER = "thumbnails"
        private const val MAX_THUMB_DIMENSION = 540
    }
}
