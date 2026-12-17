package com.personeltakip.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personeltakip.app.domain.PdfAssetHelper
import com.personeltakip.app.domain.ReportExporter
import com.personeltakip.app.ui.theme.AppColors

@Composable
fun InAppPdfViewerDialog(
    title: String,
    assetFileName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cachedFile = remember(assetFileName) {
        PdfAssetHelper.extractAssetToCache(context, assetFileName)
    }

    var pageIndex by remember { mutableIntStateOf(0) }

    val rendererHolder = remember(cachedFile) {
        if (cachedFile != null && cachedFile.exists()) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(cachedFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                pfd to renderer
            }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    val pageCount = rendererHolder?.second?.pageCount ?: 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(14.dp),
            color = AppColors.CardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = AppColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (pageCount > 0) "Sayfa ${pageIndex + 1} / $pageCount" else "Belge yüklenemedi",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (cachedFile != null) {
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.shareReportFile(context, cachedFile, "application/pdf")
                                }
                            ) {
                                Text("Paylaş / Dışa Aktar", color = AppColors.Cyan)
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                        ) {
                            Text("Kapat")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(AppColors.InputSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val pageBitmap = remember(rendererHolder, pageIndex) {
                        val renderer = rendererHolder?.second ?: return@remember null
                        if (pageIndex !in 0 until renderer.pageCount) return@remember null
                        runCatching {
                            renderer.openPage(pageIndex).use { page ->
                                val scale = 2
                                val bmp = Bitmap.createBitmap(
                                    page.width * scale,
                                    page.height * scale,
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp.asImageBitmap()
                            }
                        }.getOrNull()
                    }

                    if (pageBitmap != null) {
                        Image(
                            bitmap = pageBitmap,
                            contentDescription = "PDF Sayfa ${pageIndex + 1}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "PDF sayfası görüntülenemedi. 'Paylaş / Dışa Aktar' butonu ile açabilirsiniz.",
                            color = AppColors.TextSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }

                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (pageIndex > 0) pageIndex-- },
                            enabled = pageIndex > 0
                        ) {
                            Text("← Önceki Sayfa")
                        }
                        Text(
                            text = "${pageIndex + 1} / $pageCount",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                            enabled = pageIndex < pageCount - 1,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                        ) {
                            Text("Sonraki Sayfa →")
                        }
                    }
                }
            }
        }
    }
}
