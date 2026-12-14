package com.personeltakip.app.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object EmployeePhotoCapture {

    fun saveBitmapToInternalStorage(
        context: Context,
        prefix: String,
        bitmap: Bitmap,
        folderName: String = "employee_photos"
    ): String {
        val photosDir = File(context.filesDir, folderName).apply {
            if (!exists()) mkdirs()
        }
        val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
        val outFile = File(photosDir, fileName)

        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            stream.flush()
        }
        return outFile.absolutePath
    }

    fun saveUriToInternalStorage(
        context: Context,
        prefix: String,
        uri: Uri,
        folderName: String = "employee_photos"
    ): String? = runCatching {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return@runCatching null
        saveBitmapToInternalStorage(context, prefix, bitmap, folderName)
    }.getOrNull()
}
