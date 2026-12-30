package com.mlmove.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.IOException

object JsonSaver {
    private val collection: Uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI

    private fun displayName(date: String): String = "MLmove-$date.json"

    private fun relativePath(): String = Environment.DIRECTORY_DOWNLOADS + "/MLmove"

    fun folderLabel(treeUri: Uri): String {
        val raw = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return treeUri.toString()
        }
        val path = when {
            raw.startsWith("primary:") -> "Internal storage/" + raw.removePrefix("primary:").trim('/')
            raw.startsWith("raw:") -> raw.removePrefix("raw:")
            else -> raw
        }
        return path.trimEnd('/').ifBlank { "Selected folder" }
    }

    fun exists(context: Context, date: String, treeUriString: String?): Boolean {
        if (!treeUriString.isNullOrBlank()) {
            return try {
                findDocumentId(context, Uri.parse(treeUriString), displayName(date)) != null
            } catch (_: Exception) {
                false
            }
        }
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

    fun save(context: Context, date: String, body: String, treeUriString: String?): String {
        if (!treeUriString.isNullOrBlank()) {
            return saveToTree(context, date, body, Uri.parse(treeUriString))
        }
        return saveToDownloads(context, date, body)
    }

    private fun findDocumentId(context: Context, treeUri: Uri, name: String): String? {
        val parentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) {
                    return cursor.getString(idIndex)
                }
            }
        }
        return null
    }

    private fun saveToTree(context: Context, date: String, body: String, treeUri: Uri): String {
        val resolver = context.contentResolver
        val name = displayName(date)
        val parentId = DocumentsContract.getTreeDocumentId(treeUri)
        val existingId = findDocumentId(context, treeUri, name)
        val documentUri = if (existingId != null) {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, existingId)
        } else {
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
            DocumentsContract.createDocument(resolver, parentUri, "application/json", name)
                ?: throw IOException("Unable to create file in selected folder")
        }

        try {
            val stream = resolver.openOutputStream(documentUri, "wt")
                ?: throw IOException("Unable to open file in selected folder")
            stream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        } catch (e: Exception) {
            if (existingId == null) {
                runCatching { DocumentsContract.deleteDocument(resolver, documentUri) }
            }
            throw e
        }

        return "${folderLabel(treeUri)}/$name"
    }

    private fun saveToDownloads(context: Context, date: String, body: String): String {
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
