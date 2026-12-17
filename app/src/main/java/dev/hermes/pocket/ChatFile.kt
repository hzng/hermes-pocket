package dev.hermes.pocket

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.IOException

internal const val FILE_UPLOAD = "/api/chat/file-upload"
internal const val MAX_FILE_MIB = 16
internal const val MAX_FILE_BYTES = MAX_FILE_MIB * 1024L * 1024L
internal class FileTooLarge : IOException()

data class ChatFile(val uri:Uri, val name:String) {
    internal fun uploadBody(resolver:ContentResolver):RequestBody {
        val file = this
        val contents = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun isOneShot() = true

            override fun writeTo(sink:BufferedSink) {
                val input = resolver.openInputStream(file.uri) ?: throw IOException("Missing document")
                input.use {
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val count = it.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_FILE_BYTES) throw FileTooLarge()
                        sink.write(buffer, 0, count)
                    }
                }
            }
        }
        return MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", name, contents).build()
    }
}

internal fun readChatFile(resolver:ContentResolver,uri:Uri):ChatFile {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null, null, null)?.use { row ->
        if (!row.moveToFirst()) return@use null
        val size = row.getColumnIndex(OpenableColumns.SIZE)
        if (size >= 0 && !row.isNull(size) && row.getLong(size) > MAX_FILE_BYTES) throw FileTooLarge()
        val name = row.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (name >= 0) row.getString(name) else null
    }
    val name = displayName.orEmpty().filterNot { it.isISOControl() }.trim().take(240)
    return ChatFile(uri,name.ifBlank { "attachment" })
}

internal fun stagedFile(result:JSONObject):JSONObject {
    require(result.optBoolean("ok"))
    val receipt = result.getJSONObject("staged_upload")
    require(receipt.str("install_id").isNotBlank() && receipt.str("profile_home").isNotBlank() &&
        receipt.str("path").isNotBlank() && receipt.str("path") == result.str("path"))
    return receipt
}

internal fun fileReference(result:JSONObject):String {
    val path = result.str("ref_path")
    require(result.optBoolean("attached") && path.isNotBlank() && path.length <= 4096 &&
        path.none(Char::isISOControl))
    val reference = result.str("ref_text")
    val raw = reference.removePrefix("@file:")
    require(reference.startsWith("@file:") && (raw == path ||
        listOf('`','"','\'').any { quote -> quote !in path && raw == "$quote$path$quote" }))
    return reference
}
