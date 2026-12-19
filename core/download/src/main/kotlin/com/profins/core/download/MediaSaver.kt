package com.profins.core.download

import android.Manifest
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

data class SaveTarget(
    val displayName: String,
    val mimeType: String,
    val type: MediaType,
    val category: MediaCategory,
)

data class SavedMedia(val uri: String, val displayName: String, val bytes: Long)

/** Galeri izni eksik (yalnızca Android 8-9). */
class StoragePermissionException : IOException("WRITE_EXTERNAL_STORAGE gerekli")

/** Medyayı galeriye yazar. Yazma yarıda kalırsa yarım dosyayı siler. */
interface MediaSaver {
    /** [write] çıkış akışına yazar ve yazdığı bayt sayısını döndürür. */
    suspend fun save(target: SaveTarget, write: suspend (OutputStream) -> Long): SavedMedia

    suspend fun delete(uri: String): Boolean

    suspend fun exists(uri: String): Boolean
}

object MediaFolders {
    const val ROOT = "Profins"

    fun categoryFolder(category: MediaCategory) = when (category) {
        MediaCategory.STORIES -> "Stories"
        MediaCategory.REELS -> "Reels"
        MediaCategory.PHOTOS -> "Photos"
        MediaCategory.VIDEOS -> "Videos"
        MediaCategory.HIGHLIGHTS -> "Highlights"
    }

    /** Pictures/Profins/Photos veya Movies/Profins/Reels gibi. */
    fun relativePath(type: MediaType, category: MediaCategory): String {
        val base = if (type == MediaType.VIDEO) "Movies" else "Pictures" // Environment.DIRECTORY_MOVIES / DIRECTORY_PICTURES
        return "$base/$ROOT/${categoryFolder(category)}"
    }
}

/**
 * Android 10+: MediaStore'a IS_PENDING ile yazar; dosya tamamlanana kadar galeride görünmez.
 * Android 8-9: genel klasöre yazar ve MediaStore'a kaydeder (yazma izni gerekir).
 */
class MediaStoreSaver @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : MediaSaver {
    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun save(target: SaveTarget, write: suspend (OutputStream) -> Long): SavedMedia =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveScoped(target, write) else saveLegacy(target, write)
        }

    private suspend fun saveScoped(target: SaveTarget, write: suspend (OutputStream) -> Long): SavedMedia {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, target.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, target.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, MediaFolders.relativePath(target.type, target.category))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection(target.type), values) ?: throw IOException("MediaStore kaydı oluşturulamadı")
        try {
            val bytes = resolver.openOutputStream(uri, "w")?.use { write(it) } ?: throw IOException("Dosya açılamadı")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return SavedMedia(uri.toString(), target.displayName, bytes)
        } catch (e: Throwable) {
            withContext(NonCancellable) { runCatching { resolver.delete(uri, null, null) } }
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveLegacy(target: SaveTarget, write: suspend (OutputStream) -> Long): SavedMedia {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) throw StoragePermissionException()
        val dir = File(Environment.getExternalStorageDirectory(), MediaFolders.relativePath(target.type, target.category))
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Klasör oluşturulamadı")
        val file = uniqueFile(dir, target.displayName)
        try {
            val bytes = FileOutputStream(file).use { write(it) }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, target.mimeType)
                put(MediaStore.MediaColumns.DATA, file.absolutePath)
            }
            val uri = resolver.insert(collection(target.type), values) ?: Uri.fromFile(file)
            return SavedMedia(uri.toString(), file.name, bytes)
        } catch (e: Throwable) {
            file.delete()
            throw e
        }
    }

    override suspend fun delete(uri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { resolver.delete(Uri.parse(uri), null, null) > 0 }.getOrDefault(false)
    }

    override suspend fun exists(uri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            resolver.query(Uri.parse(uri), arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }

    private fun collection(type: MediaType): Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        if (type == MediaType.VIDEO) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
    } else {
        if (type == MediaType.VIDEO) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    private fun uniqueFile(dir: File, name: String): File {
        var file = File(dir, name)
        var index = 1
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        while (file.exists()) {
            file = File(dir, "$base ($index)${if (ext.isEmpty()) "" else ".$ext"}")
            index++
        }
        return file
    }
}

/** Kaydedilecek dosya adı ve MIME türü kuralları. */
object MediaNaming {
    private val unsafe = Regex("[^A-Za-z0-9._-]")

    fun mimeType(contentType: String?, type: MediaType): String {
        val clean = contentType?.substringBefore(';')?.trim()?.lowercase()
        val expectedPrefix = if (type == MediaType.VIDEO) "video/" else "image/"
        return if (clean != null && clean.startsWith(expectedPrefix)) clean else if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
    }

    fun extension(mimeType: String): String = when (mimeType) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/gif" -> "gif"
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        "video/webm" -> "webm"
        else -> mimeType.substringAfter('/', "bin")
    }

    fun displayName(ownerUsername: String?, mediaId: String, variant: String, mimeType: String): String {
        val parts = listOfNotNull("profins", ownerUsername, mediaId, variant.takeIf { it != "original" })
        val base = parts.joinToString("_").replace(unsafe, "_").take(120)
        return "$base.${extension(mimeType)}"
    }
}

