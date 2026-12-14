package com.personeltakip.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.ui.theme.AppColors
import java.io.File

@Composable
fun BrandHeaderBlock(
    institutionName: String,
    institutionLogoPath: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val logoBitmap = remember(institutionLogoPath) {
        institutionLogoPath
            .takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = "Kurum Logosu",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.InputSurface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.Cyan.copy(alpha = 0.16f))
                    .border(1.dp, AppColors.Cyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = institutionName.trim().take(2).uppercase().ifEmpty { "PT" },
                    color = AppColors.Cyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
        Column {
            Text(
                text = institutionName.ifBlank { "PERSONEL TAKİP SİSTEMİ" }.uppercase(),
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = 0.5.sp
            )
            Text(
                text = subtitle,
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmployeeAvatar(
    fullName: String,
    photoPath: String?,
    size: Dp = 44.dp
) {
    val bitmap = remember(photoPath) {
        photoPath
            ?.takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = fullName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(1.5.dp, AppColors.Cyan.copy(alpha = 0.6f), CircleShape)
        )
    } else {
        val initials = fullName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "P" }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(AppColors.InputSurface)
                .border(1.5.dp, AppColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

fun eventDisplayLabelAndColor(eventType: EventType): Pair<String, Color> = when (eventType) {
    EventType.IN -> "GİRİŞ YAPILDI" to AppColors.Green
    EventType.OUT -> "ÇIKIŞ YAPILDI" to AppColors.Red
    EventType.BREAK_START -> "MOLA BAŞLADI" to AppColors.Amber
    EventType.BREAK_END -> "MOLA BİTTİ" to AppColors.Blue
    EventType.TASK_OUT -> "GÖREVLİ ÇIKIŞ" to AppColors.Purple
    EventType.TASK_IN -> "GÖREV DÖNÜŞ" to AppColors.Cyan
}
