package com.mlmove.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException

object JsonSaver {
    private val collection: Uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI

    private fun displayName(date: String): String = "MLmove-$date.json"

    private fun relativePath(): String = Environment.DIRECTORY_DOWNLOADS + "/MLmove"

    fun exists(context: Context, date: String): Boolean {
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(displayName(date), "${relativePath()}%")
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            args,
            null,
        )?.use { cursor ->
            return cursor.moveToFirst()
        }
        return false
    }

    fun save(context: Context, date: String, body: String): String {
        val resolver = context.contentResolver
        val name = displayName(date)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(name, "${relativePath()}%")

        var existingUri: Uri? = null
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            args,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                existingUri = ContentUris.withAppendedId(collection, cursor.getLong(0))
            }
        }

        val bytes = body.toByteArray(Charsets.UTF_8)
        val targetUri = existingUri
        if (targetUri != null) {
            val stream = resolver.openOutputStream(targetUri, "wt")
                ?: throw IOException("Unable to open existing file")
            stream.use { it.write(bytes) }
        } else {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath())
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val newUri = resolver.insert(collection, values)
                ?: throw IOException("Unable to create file")
            try {
                val stream = resolver.openOutputStream(newUri)
                    ?: throw IOException("Unable to open new file")
                stream.use { it.write(bytes) }
                resolver.update(
                    newUri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
            } catch (e: Exception) {
                resolver.delete(newUri, null, null)
                throw e
            }
        }

        return "Download/MLmove/$name"
    }
}
