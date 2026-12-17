package com.personeltakip.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.domain.QrMatrixGenerator
import com.personeltakip.app.ui.theme.AppColors
import java.io.File

fun normalizeClockTime(raw: String): String? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    val parts = clean.split(":")
    if (parts.size != 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return "%02d:%02d".format(h, m)
}

fun parseMinutesFromTime(raw: String, fallback: Int = 480): Int {
    val norm = normalizeClockTime(raw) ?: return fallback
    val parts = norm.split(":")
    return parts[0].toInt() * 60 + parts[1].toInt()
}

fun formatMinutesToTime(minutes: Int): String {
    val safe = minutes.coerceIn(0, 1439)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

fun Modifier.trackUserActivity(onActivity: () -> Unit): Modifier = this.pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onActivity()
    }
}

@Composable
fun FeatureToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badgeText: String? = null,
    badgeColor: Color = AppColors.Cyan
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.InputSurface)
            .border(1.dp, if (checked) AppColors.Cyan.copy(alpha = 0.45f) else AppColors.Border, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    color = AppColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (!badgeText.isNullOrBlank()) {
                    StatusPill(text = badgeText, color = badgeColor)
                }
            }
            Text(
                text = subtitle,
                color = AppColors.TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun QrPreviewBox(
    qrContent: String,
    size: Dp = 84.dp
) {
    val bmp = remember(qrContent) {
        qrContent.trim().takeIf { it.isNotEmpty() }?.let {
            QrMatrixGenerator.renderBitmap(it, 160).asImageBitmap()
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = "QR Kodu",
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(1.dp, AppColors.Border, RoundedCornerShape(8.dp))
                .padding(4.dp)
        )
    }
}

@Composable
fun SmartTimeInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialParts = remember(value) {
        val parts = value.split(":")
        val h = parts.getOrNull(0)?.filter { it.isDigit() }?.take(2).orEmpty()
        val m = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2).orEmpty()
        h to m
    }

    var hourText by remember { mutableStateOf(initialParts.first) }
    var minuteText by remember { mutableStateOf(initialParts.second) }
    var hourFocused by remember { mutableStateOf(false) }
    var minuteFocused by remember { mutableStateOf(false) }

    val hourFocusRequester = remember { FocusRequester() }
    val minuteFocusRequester = remember { FocusRequester() }

    LaunchedEffect(value) {
        val parts = value.split(":")
        val extH = parts.getOrNull(0)?.filter { it.isDigit() }?.take(2).orEmpty()
        val extM = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2).orEmpty()
        if (!hourFocused && extH != hourText) hourText = extH
        if (!minuteFocused && extM != minuteText) minuteText = extM
    }

    fun emitCombined(hRaw: String, mRaw: String) {
        val hNorm = when {
            hRaw.isEmpty() -> "00"
            hRaw.length == 1 -> "0$hRaw"
            else -> hRaw
        }
        val mNorm = when {
            mRaw.isEmpty() -> "00"
            mRaw.length == 1 -> "0$mRaw"
            else -> mRaw
        }
        onValueChange("$hNorm:$mNorm")
    }

    val isFocused = hourFocused || minuteFocused

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = if (isFocused) AppColors.Cyan else AppColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(AppColors.InputSurface)
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) AppColors.Cyan else AppColors.Border,
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { hourFocusRequester.requestFocus() }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            BasicTextField(
                value = hourText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(2)
                    val validHour = if (digits.length == 2) {
                        val num = digits.toIntOrNull() ?: 0
                        if (num > 23) "23" else digits
                    } else {
                        digits
                    }
                    hourText = validHour
                    emitCombined(validHour, minuteText)
                    if (validHour.length == 2) {
                        minuteFocusRequester.requestFocus()
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(AppColors.Cyan),
                textStyle = TextStyle(
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (hourText.isEmpty()) {
                            Text("08", color = AppColors.TextMuted, fontSize = 16.sp, textAlign = TextAlign.Center)
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .width(34.dp)
                    .focusRequester(hourFocusRequester)
                    .onFocusChanged { state ->
                        hourFocused = state.isFocused
                        if (!state.isFocused && hourText.length == 1) {
                            hourText = "0$hourText"
                            emitCombined(hourText, minuteText)
                        }
                    }
            )

            Text(
                text = ":",
                color = AppColors.Cyan,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            BasicTextField(
                value = minuteText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(2)
                    val validMin = if (digits.length == 2) {
                        val num = digits.toIntOrNull() ?: 0
                        if (num > 59) "59" else digits
                    } else {
                        digits
                    }
                    minuteText = validMin
                    emitCombined(hourText, validMin)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(AppColors.Cyan),
                textStyle = TextStyle(
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (minuteText.isEmpty()) {
                            Text("00", color = AppColors.TextMuted, fontSize = 16.sp, textAlign = TextAlign.Center)
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .width(34.dp)
                    .focusRequester(minuteFocusRequester)
                    .onFocusChanged { state ->
                        minuteFocused = state.isFocused
                        if (!state.isFocused && minuteText.length == 1) {
                            minuteText = "0$minuteText"
                            emitCombined(hourText, minuteText)
                        }
                    }
            )
        }
    }
}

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
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = "Kurum Logosu",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.InputSurface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.Cyan.copy(alpha = 0.16f))
                    .border(1.dp, AppColors.Cyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = institutionName.trim().take(2).uppercase().ifEmpty { "PT" },
                    color = AppColors.Cyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
        Column {
            Text(
                text = institutionName.ifBlank { "PERSONEL TAKİP SİSTEMİ" }.uppercase(),
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = AppColors.TextSecondary,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
            maxLines = 1,
            softWrap = false,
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

@Composable
fun eventDisplayLabelAndColor(eventType: EventType): Pair<String, Color> = when (eventType) {
    EventType.IN -> "GİRİŞ YAPILDI" to AppColors.Green
    EventType.OUT -> "ÇIKIŞ YAPILDI" to AppColors.Red
    EventType.BREAK_START -> "MOLA BAŞLADI" to AppColors.Amber
    EventType.BREAK_END -> "MOLA BİTTİ" to AppColors.Blue
    EventType.TASK_OUT -> "GÖREVLİ ÇIKIŞ" to AppColors.Purple
    EventType.TASK_IN -> "GÖREV DÖNÜŞ" to AppColors.Cyan
}
