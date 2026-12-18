package com.example.data.ai

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

private class WipeableByteArrayOutputStream : ByteArrayOutputStream() {
    /** Overwrites the backing array in place before resetting the write cursor. */
    fun wipe() {
        buf.fill(0)
        reset()
    }
}

const val MAX_REPORT_BYTES = 5 * 1024 * 1024 // 5 MB strict cap
const val MIME_PDF = "application/pdf"
const val MIME_JPEG = "image/jpeg"
const val MIME_PNG = "image/png"

val ALLOWED_REPORT_MIME_TYPES = arrayOf(MIME_PDF, MIME_JPEG, MIME_PNG)

class InMemoryReport(
    val bytes: ByteArray,
    val mimeType: String,
) {
    /** Overwrites raw bytes in memory once processing finishes. */
    fun wipe() {
        bytes.fill(0)
    }
}

sealed class ReportReadResult {
    data class Success(val report: InMemoryReport) : ReportReadResult()
    data class Failure(val reason: ReportReadError) : ReportReadResult()
}

enum class ReportReadError {
    UNREADABLE,
    EMPTY,
    TOO_LARGE,
    UNSUPPORTED_TYPE,
}

/**
 * Reads a user-selected medical report strictly into memory with a 5 MB cap
 * and magic-byte verification. Never writes to disk, cache, or logs.
 */
object ReportFileReader {

    suspend fun readInMemory(
        contentResolver: ContentResolver,
        uri: Uri,
    ): ReportReadResult = withContext(Dispatchers.IO) {
        val reportedMime = contentResolver.getType(uri)?.lowercase(Locale.US)
        if (reportedMime != null && reportedMime !in ALLOWED_REPORT_MIME_TYPES && reportedMime != "application/octet-stream") {
            return@withContext ReportReadResult.Failure(ReportReadError.UNSUPPORTED_TYPE)
        }

        val buffer = WipeableByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        val bytes = try {
            val stream = contentResolver.openInputStream(uri)
                ?: return@withContext ReportReadResult.Failure(ReportReadError.UNREADABLE)
            stream.use { input ->
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > MAX_REPORT_BYTES) {
                        return@withContext ReportReadResult.Failure(ReportReadError.TOO_LARGE)
                    }
                    buffer.write(chunk, 0, read)
                }
            }
            buffer.toByteArray()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withContext ReportReadResult.Failure(ReportReadError.UNREADABLE)
        } finally {
            chunk.fill(0)
            buffer.wipe()
        }
        if (bytes.isEmpty()) {
            return@withContext ReportReadResult.Failure(ReportReadError.EMPTY)
        }

        val detected = detectMimeTypeFromMagicBytes(bytes)
        if (detected == null) {
            bytes.fill(0)
            return@withContext ReportReadResult.Failure(ReportReadError.UNSUPPORTED_TYPE)
        }
        // Reject mismatched MIME claims (e.g. a PNG renamed and served as PDF).
        if (reportedMime in ALLOWED_REPORT_MIME_TYPES && reportedMime != detected) {
            bytes.fill(0)
            return@withContext ReportReadResult.Failure(ReportReadError.UNSUPPORTED_TYPE)
        }

        ReportReadResult.Success(InMemoryReport(bytes = bytes, mimeType = detected))
    }

    /** Identifies PDF, JPEG, or PNG purely from leading file magic bytes. */
    fun detectMimeTypeFromMagicBytes(bytes: ByteArray): String? {
        if (bytes.size >= 5 &&
            bytes[0] == 0x25.toByte() && // %
            bytes[1] == 0x50.toByte() && // P
            bytes[2] == 0x44.toByte() && // D
            bytes[3] == 0x46.toByte() && // F
            bytes[4] == 0x2D.toByte() // -
        ) {
            return MIME_PDF
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return MIME_JPEG
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return MIME_PNG
        }
        return null
    }
}
