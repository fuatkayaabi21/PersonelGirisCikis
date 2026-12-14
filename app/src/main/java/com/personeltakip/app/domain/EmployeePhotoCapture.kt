package com.personeltakip.app.domain

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream

object EmployeePhotoCapture {

    fun saveBitmapToInternalStorage(
        context: Context,
        tcLast4: String,
        bitmap: Bitmap
    ): String {
        val photosDir = File(context.filesDir, "employee_photos").apply {
            if (!exists()) mkdirs()
        }
        val fileName = "emp_${tcLast4}_${System.currentTimeMillis()}.jpg"
        val outFile = File(photosDir, fileName)

        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            stream.flush()
        }

        return outFile.absolutePath
    }
}
