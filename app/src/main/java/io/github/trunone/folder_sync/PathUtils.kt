package io.github.trunone.folder_sync

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File

object PathUtils {
    fun getPath(context: Context, uri: Uri): String? {
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            return uri.path
        }

        try {
            if (!DocumentsContract.isTreeUri(uri)) {
                return null
            }
            val docId = DocumentsContract.getTreeDocumentId(uri)
            return getPathFromDocId(context, docId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    internal fun getPathFromDocId(context: Context, docId: String): String? {
        val (type, path) = parseDocId(docId)
        if (type.isEmpty()) {
            return null
        }

        // Some providers (for example the Downloads provider) expose raw filesystem paths.
        if (type.equals("raw", ignoreCase = true) && path.startsWith("/")) {
            return path
        }

        if (type.equals("primary", ignoreCase = true)) {
            return joinPath(Environment.getExternalStorageDirectory().absolutePath, path)
        }

        // Try to find the volume by UUID using StorageManager
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val volumes = storageManager?.storageVolumes ?: emptyList()
        for (volume in volumes) {
            val uuid = volume.uuid
            if (uuid != null && uuid == type) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val dir = volume.directory
                    if (dir != null) {
                        return joinPath(dir.absolutePath, path)
                    }
                } else {
                    // Reflection for API 24-29, where StorageVolume.getPath() is hidden.
                    try {
                        val getPathMethod = volume.javaClass.getMethod("getPath")
                        val volumePath = getPathMethod.invoke(volume) as? String
                        if (volumePath != null) {
                            return joinPath(volumePath, path)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        // Fallback to /storage/<volume-id> if not found in StorageManager
        val storageDir = File("/storage/$type")
        if (storageDir.exists() && storageDir.isDirectory) {
            return joinPath(storageDir.absolutePath, path)
        }
        return null
    }

    /**
     * Splits a SAF document id into its root type and path. Only the first colon
     * separates the two parts, so colons inside folder names are preserved:
     * "primary:Download/foo:bar" -> ("primary", "Download/foo:bar")
     */
    internal fun parseDocId(docId: String): Pair<String, String> {
        val separator = docId.indexOf(':')
        return if (separator < 0) {
            docId to ""
        } else {
            docId.substring(0, separator) to docId.substring(separator + 1)
        }
    }

    internal fun joinPath(root: String, relativePath: String): String {
        val cleanRelative = relativePath.trimStart('/')
        val cleanRoot = root.trimEnd('/')
        return if (cleanRelative.isEmpty()) cleanRoot else "$cleanRoot/$cleanRelative"
    }
}
