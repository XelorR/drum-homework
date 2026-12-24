package app.drumhomework.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_BYTES = 1_000_000

fun exportFileName(): String = "drum-homework-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".toml"

fun shareToml(context: Context, content: String) {
    val dir = File(context.cacheDir, "export").apply { mkdirs() }
    val file = File(dir, exportFileName()).apply { writeText(content) }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri)
    context.startActivity(Intent.createChooser(send, "Export exercises"))
}

fun writeToml(context: Context, uri: Uri, content: String): Boolean = try {
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(content.toByteArray()) }
    true
} catch (e: Exception) {
    false
}

/** null if the file cannot be read or is too large to be a list of exercises. */
fun readToml(context: Context, uri: Uri): String? = try {
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() <= MAX_BYTES) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        if (out.size() > MAX_BYTES) null else out.toString("UTF-8")
    }
} catch (e: Exception) {
    null
}
