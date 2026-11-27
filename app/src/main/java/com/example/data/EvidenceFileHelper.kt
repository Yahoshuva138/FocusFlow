package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class EncodedEvidence(
    val evidenceType: EvidenceType,
    val fileName: String,
    val mimeType: String,
    val base64Data: String,
    val sizeBytes: Long
)

object EvidenceFileHelper {
    private const val MAX_RAW_BYTES = 240_000
    private const val MAX_IMAGE_DIM = 800

    fun encodeImageUri(context: Context, uri: Uri): Result<EncodedEvidence> = runCatching {
        val resolver = context.contentResolver
        val fileName = queryFileName(context, uri) ?: "screenshot_${System.currentTimeMillis()}.jpg"
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected image.")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: error("Unsupported image format.")

        val maxSide = max(decoded.width, decoded.height)
        val scaled = if (maxSide > MAX_IMAGE_DIM) {
            val scale = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }

        var quality = 78
        var jpegBytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            jpegBytes = out.toByteArray()
            quality -= 12
        } while (jpegBytes.size > MAX_RAW_BYTES && quality >= 24)

        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        require(jpegBytes.size <= MAX_RAW_BYTES) {
            "Image is too large even after compression. Please pick a smaller screenshot."
        }

        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        EncodedEvidence(
            evidenceType = EvidenceType.IMAGE,
            fileName = fileName.take(150),
            mimeType = "image/jpeg",
            base64Data = b64,
            sizeBytes = jpegBytes.size.toLong()
        )
    }

    fun encodeDocumentUri(context: Context, uri: Uri): Result<EncodedEvidence> = runCatching {
        val resolver = context.contentResolver
        val fileName = queryFileName(context, uri) ?: "document_${System.currentTimeMillis()}.pdf"
        val mimeType = resolver.getType(uri) ?: "application/pdf"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected document.")

        require(bytes.isNotEmpty()) { "Selected file is empty." }
        require(bytes.size <= MAX_RAW_BYTES) {
            "Document exceeds 240 KB direct sync limit (${bytes.size / 1024} KB). Attach a cloud document link instead."
        }

        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        EncodedEvidence(
            evidenceType = EvidenceType.DOCUMENT,
            fileName = fileName.take(150),
            mimeType = mimeType.take(90),
            base64Data = b64,
            sizeBytes = bytes.size.toLong()
        )
    }

    fun decodeBase64ToImageBitmap(base64Data: String): ImageBitmap? = runCatching {
        if (base64Data.isBlank()) return null
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()

    fun exportAndShareEvidence(context: Context, submission: ProofSubmission): Result<Unit> = runCatching {
        if (submission.parsedEvidenceType == EvidenceType.LINK) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(submission.evidenceData)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return@runCatching
        }

        val bytes = Base64.decode(submission.evidenceData, Base64.DEFAULT)
        val dir = File(context.cacheDir, "proofs").apply { mkdirs() }
        val safeName = submission.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "proof_file" }
        val file = File(dir, "${submission.id.take(8)}_$safeName")
        file.writeBytes(bytes)

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = submission.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "FocusFlow Proof: ${submission.taskTitle}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Open or Save ${submission.fileName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
