package com.profins.core.download

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import javax.inject.Inject

data class SharedContent(val mimeType: String?, val displayName: String?, val size: Long?)

/** Paylaşım menüsünden gelen content:// adreslerini okur. */
interface SharedContentReader {
    fun describe(uri: String): SharedContent?

    fun open(uri: String): InputStream?
}

class ContentResolverReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SharedContentReader {
    override fun describe(uri: String): SharedContent? = runCatching {
        val parsed = Uri.parse(uri)
        val resolver = context.contentResolver
        var name: String? = null
        var size: Long? = null
        resolver.query(parsed, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(c::getString)
                size = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getLong)
            }
        }
        SharedContent(resolver.getType(parsed), name, size)
    }.getOrNull()

    override fun open(uri: String): InputStream? = runCatching { context.contentResolver.openInputStream(Uri.parse(uri)) }.getOrNull()
}
