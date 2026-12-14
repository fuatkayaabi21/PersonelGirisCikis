package com.personeltakip.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personeltakip.app.data.model.AiAssistantMode

@Composable
fun ManagerAiScreen(
    mode: AiAssistantMode,
    assistantOutput: String,
    isLoading: Boolean,
    onSelectMode: (AiAssistantMode) -> Unit,
    onAskQuestion: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var question by remember {
        mutableStateOf("Bu ay geç kalma oranı yüksek personelleri ve eksik çıkışları özetle.")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Yönetici AI Asistanı",
                style = MaterialTheme.typography.headlineMedium
            )
            OutlinedButton(onClick = onBack) {
                Text("Geri")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = mode == AiAssistantMode.LOCAL_RULE_ENGINE,
                onClick = { onSelectMode(AiAssistantMode.LOCAL_RULE_ENGINE) },
                label = { Text("Yerel / Çevrimdışı AI") }
            )
            FilterChip(
                selected = mode == AiAssistantMode.EXTERNAL_LLM,
                onClick = { onSelectMode(AiAssistantMode.EXTERNAL_LLM) },
                label = { Text("Harici AI Bağlantısı") }
            )
        }

        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            label = { Text("Yönetici Sorusu veya Özet Talebi") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onAskQuestion(question) },
            enabled = !isLoading
        ) {
            Text(if (isLoading) "Analiz Ediliyor..." else "Özet ve Analiz Üret")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = assistantOutput.ifBlank { "Analiz çıktısı burada görüntülenecek." },
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
