package com.personeltakip.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personeltakip.app.data.model.EventType
import java.io.File

data class CandidatePreview(
    val id: Long,
    val fullName: String,
    val department: String,
    val photoPath: String?
)

@Composable
fun KioskClockScreen(
    institutionName: String,
    institutionLogoPath: String,
    candidates: List<CandidatePreview>,
    selectedCandidateId: Long?,
    breakTrackingEnabled: Boolean,
    statusMessage: String?,
    onSubmitTc4AndPin: (tcLast4: String, pin: String, explicitEvent: EventType?) -> Unit,
    onSubmitQrCode: (qrCode: String, explicitEvent: EventType?) -> Unit,
    onSelectCandidate: (employeeId: Long) -> Unit,
    onConfirmSelectedCandidatePin: (employeeId: Long, pin: String) -> Unit,
    onClearKiosk: () -> Unit,
    onOpenRoleLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tcLast4 by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var qrInput by remember { mutableStateOf("") }
    var candidatePin by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf<EventType?>(null) }

    val logoBitmap = remember(institutionLogoPath) {
        institutionLogoPath
            .takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            modifier = Modifier.weight(0.58f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = "Kurum Logosu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp)
                    )
                }
                Column {
                    if (institutionName.isNotBlank()) {
                        Text(
                            text = institutionName,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Personel Giriş / Çıkış",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }

            OutlinedTextField(
                value = tcLast4,
                onValueChange = { input ->
                    tcLast4 = input.filter { it.isDigit() }.take(4)
                },
                label = { Text("T.C. Kimlik Son 4 Hane") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = pin,
                onValueChange = { input ->
                    pin = input.filter { it.isDigit() }.take(8)
                },
                label = { Text("PIN Kodu") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedEvent == null,
                    onClick = { selectedEvent = null },
                    label = { Text("Otomatik") }
                )
                FilterChip(
                    selected = selectedEvent == EventType.IN,
                    onClick = { selectedEvent = EventType.IN },
                    label = { Text("Giriş") }
                )
                FilterChip(
                    selected = selectedEvent == EventType.OUT,
                    onClick = { selectedEvent = EventType.OUT },
                    label = { Text("Çıkış") }
                )
                if (breakTrackingEnabled) {
                    FilterChip(
                        selected = selectedEvent == EventType.BREAK_START,
                        onClick = { selectedEvent = EventType.BREAK_START },
                        label = { Text("Mola Başla") }
                    )
                    FilterChip(
                        selected = selectedEvent == EventType.BREAK_END,
                        onClick = { selectedEvent = EventType.BREAK_END },
                        label = { Text("Mola Bitir") }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        onSubmitTc4AndPin(tcLast4, pin, selectedEvent)
                        tcLast4 = ""
                        pin = ""
                        selectedEvent = null
                    },
                    enabled = tcLast4.length == 4 && pin.isNotEmpty()
                ) {
                    Text("İşlemi Kaydet")
                }

                OutlinedButton(
                    onClick = {
                        tcLast4 = ""
                        pin = ""
                        qrInput = ""
                        candidatePin = ""
                        selectedEvent = null
                        onClearKiosk()
                    }
                ) {
                    Text("Temizle")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = qrInput,
                    onValueChange = { qrInput = it },
                    label = { Text("QR / Barkod Okut veya Gir") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onSubmitQrCode(qrInput, selectedEvent)
                        qrInput = ""
                    },
                    enabled = qrInput.isNotBlank()
                ) {
                    Text("QR Kaydet")
                }
            }

            if (selectedCandidateId != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Seçilen Personel İçin PIN Onayı",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = candidatePin,
                            onValueChange = { candidatePin = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("PIN Kodunuz") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onConfirmSelectedCandidatePin(selectedCandidateId, candidatePin)
                                candidatePin = ""
                            },
                            enabled = candidatePin.isNotEmpty()
                        ) {
                            Text("PIN Doğrula ve Kaydet")
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = statusMessage,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(0.42f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Eşleşen Personeller",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedButton(onClick = onOpenRoleLogin) {
                    Text("İK / Yönetici")
                }
            }

            if (candidates.isNotEmpty()) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(candidates, key = { it.id }) { candidate ->
                        val bitmap = remember(candidate.photoPath) {
                            candidate.photoPath
                                ?.takeIf { it.isNotBlank() && File(it).exists() }
                                ?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
                        }
                        Card(
                            onClick = { onSelectCandidate(candidate.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = candidate.fullName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = candidate.fullName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = candidate.department,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Aynı T.C. son 4 hanesine sahip birden fazla kayıt bulunduğunda ad ve profil fotoğrafları burada listelenir. NFC kart okutma bu ekranda otomatik aktiftir.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
