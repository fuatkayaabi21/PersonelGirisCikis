package com.personeltakip.app.domain

import android.content.Context
import java.io.File
import java.io.FileOutputStream

object PdfAssetHelper {

    const val ASSET_USER_MANUAL = "KULLANIM_KILAVUZU.pdf"
    const val ASSET_FEATURE_GUIDE = "OZELLIK_TANITIMI.pdf"

    fun extractAssetToCache(context: Context, assetFileName: String): File? = runCatching {
        val dir = File(context.cacheDir, "docs").apply { mkdirs() }
        val target = File(dir, assetFileName)
        context.assets.open(assetFileName).use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
                output.flush()
            }
        }
        target
    }.getOrNull()
}
