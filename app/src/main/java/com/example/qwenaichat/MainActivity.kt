package com.example.qwenaichat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class ChatMessage(val text: String, val fromUser: Boolean)

private enum class AppTab(val title: String, val symbol: String) {
    CHAT("Chat", "✦"),
    MODELS("Models", "▣"),
    LIBRARY("Library", "▤"),
    SETTINGS("Settings", "⚙")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QwenChatApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QwenChatApp() {
    var selectedTab by remember { mutableStateOf(AppTab.CHAT) }
    var prompt by remember { mutableStateOf("") }
    var modelChoice by remember { mutableStateOf("Both models") }
    var embeddingChoice by remember { mutableStateOf("Both embedding options") }
    var languageChoice by remember { mutableStateOf("Both languages") }
    var status by remember { mutableStateOf("Local AI engine is not connected yet.") }
    val messages = remember { mutableStateListOf<ChatMessage>() }

    MaterialTheme(colorScheme = lightColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Qwen AI Chat", fontWeight = FontWeight.Bold)
                            Text("Private • Offline-first", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    AppTab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.symbol, style = MaterialTheme.typography.titleMedium) },
                            label = { Text(tab.title) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                AppTab.CHAT -> ChatScreen(
                    padding = padding,
                    messages = messages,
                    prompt = prompt,
                    onPromptChange = { prompt = it },
                    onSend = {
                        val text = prompt.trim()
                        if (text.isNotEmpty()) {
                            messages.add(ChatMessage(text, true))
                            messages.add(ChatMessage(
                                "The local Qwen engine has not been connected yet. Your message is shown in this preview; no AI response was generated.",
                                false
                            ))
                            prompt = ""
                        }
                    }
                )
                AppTab.MODELS -> ModelsScreen(padding, status, onStatusChange = { status = it })
                AppTab.LIBRARY -> LibraryScreen(padding)
                AppTab.SETTINGS -> SettingsScreen(
                    padding, modelChoice, { modelChoice = it },
                    embeddingChoice, { embeddingChoice = it },
                    languageChoice, { languageChoice = it }
                )
            }
        }
    }
}

@Composable
private fun ChatScreen(
    padding: PaddingValues,
    messages: List<ChatMessage>,
    prompt: String,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (messages.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your AI, on your device.", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text("Chat, explore your local models, and keep your data on this device after the AI runtime is integrated.")
                    AssistChip(onClick = {}, label = { Text("Offline-first workspace") })
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Start a conversation", style = MaterialTheme.typography.titleMedium)
            Text("The chat interface is ready. Model inference will be enabled in a later phase.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 310.dp),
                        color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(message.text, Modifier.padding(14.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Qwen anything…") },
                maxLines = 5,
                shape = MaterialTheme.shapes.extraLarge
            )
            Button(onClick = onSend, enabled = prompt.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) {
                Text("Send")
            }
        }
    }
}

@Composable
private fun ModelsScreen(padding: PaddingValues, status: String, onStatusChange: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Model centre", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Manage the Qwen models you plan to run locally.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        ModelCard("Qwen small model", "Lower storage and memory needs. Recommended for trying the app.",
            "Small model")
        ModelCard("Qwen large model", "Higher resource requirements. Device compatibility must be checked.",
            "Large model")
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Model manager status", fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text("Downloads and on-device inference are not implemented in this UI phase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { onStatusChange("Model manager setup is planned; no model was downloaded.") }) {
                    Text("Check setup status")
                }
            }
        }
    }
}

@Composable
private fun ModelCard(title: String, description: String, tag: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(tag, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(description, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Not downloaded", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun LibraryScreen(padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Knowledge library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Keep documents organised for future offline search and retrieval.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("▤", style = MaterialTheme.typography.displayMedium)
                Text("Your library is empty", fontWeight = FontWeight.SemiBold)
                Text("PDF and document importing will be added in a later phase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {}) { Text("Import documents — coming soon") }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    padding: PaddingValues,
    modelChoice: String, onModelChange: (String) -> Unit,
    embeddingChoice: String, onEmbeddingChange: (String) -> Unit,
    languageChoice: String, onLanguageChange: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Choose the resources and language options for this app.")
        ChoiceField("Model download", modelChoice,
            listOf("Both models", "Small model", "Large model"), onModelChange)
        ChoiceField("Embeddings", embeddingChoice,
            listOf("Both embedding options", "Local embeddings", "No embeddings"), onEmbeddingChange)
        ChoiceField("App language", languageChoice,
            listOf("Both languages", "বাংলা", "English"), onLanguageChange)
        HorizontalDivider()
        Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("The app is being designed for on-device use. Network access will only be added where required for model downloads.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Settings persistence is part of the next implementation phase.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selected,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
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
