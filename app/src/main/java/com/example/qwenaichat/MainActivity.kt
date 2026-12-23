package com.example.qwenaichat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QwenChatApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QwenChatApp() {
    var prompt by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var modelChoice by remember { mutableStateOf("Both models") }
    var embeddingChoice by remember { mutableStateOf("Both embedding options") }
    var languageChoice by remember { mutableStateOf("Both languages") }
    val messages = remember { mutableStateListOf<ChatMessage>() }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Qwen AI Chat") },
                    actions = {
                        TextButton(onClick = { showSettings = !showSettings }) {
                            Text(if (showSettings) "Chat" else "Settings")
                        }
                    }
                )
            }
        ) { padding ->
            if (showSettings) {
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Offline setup", style = MaterialTheme.typography.headlineSmall)
                    Text("Choose which resources the app should support.")
                    ChoiceField("Model download", modelChoice,
                        listOf("Both models", "Small model", "Large model")) { modelChoice = it }
                    ChoiceField("Embeddings", embeddingChoice,
                        listOf("Both embedding options", "Local embeddings", "No embeddings")) { embeddingChoice = it }
                    ChoiceField("App language", languageChoice,
                        listOf("Both languages", "বাংলা", "English")) { languageChoice = it }
                    Text(
                        "Model download and on-device inference will be connected in the next integration step.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
                    if (messages.isEmpty()) {
                        Text(
                            "Welcome to Qwen AI Chat",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text("Your conversation stays on this device once a local model runtime is integrated.")
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages) { message ->
                            Surface(
                                color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(message.text, Modifier.padding(12.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Write a message…") },
                            maxLines = 4
                        )
                        Button(
                            onClick = {
                                val text = prompt.trim()
                                if (text.isNotEmpty()) {
                                    messages.add(ChatMessage(text, true))
                                    messages.add(ChatMessage(
                                        "Local Qwen runtime is not connected yet. Add a model to enable offline replies.",
                                        false
                                    ))
                                    prompt = ""
                                }
                            },
                            enabled = prompt.isNotBlank()
                        ) { Text("Send") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selected,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = { onSelected(option); expanded = false }
                    )
                }
            }
        }
    }
}
