package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Copies a picked image URI (from Android Photo Picker) into app-private storage
 * so receipt & transfer proofs stay permanently readable after app restarts
 * without requiring broad storage permissions.
 */
object ProofStorageHelper {
    fun copyProofImage(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val dir = File(context.filesDir, "proofs").apply { mkdirs() }
        val target = File(dir, "bukti_${System.currentTimeMillis()}.jpg")
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: throw IllegalStateException("Tidak dapat membuka gambar bukti.")
        input.use { inStream ->
            FileOutputStream(target).use { outStream ->
                inStream.copyTo(outStream)
            }
        }
        Uri.fromFile(target).toString()
    }
}
