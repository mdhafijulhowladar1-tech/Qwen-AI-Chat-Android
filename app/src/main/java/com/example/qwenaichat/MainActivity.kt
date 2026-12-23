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
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val symbol: String) {
    CHAT("Chat", "✦"), MODELS("Models", "▣"), LIBRARY("Library", "▤"), SETTINGS("Settings", "⚙")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QwenChatApp(AppRepository(applicationContext)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QwenChatApp(repository: AppRepository) {
    var selectedTab by remember { mutableStateOf(AppTab.CHAT) }
    var prompt by remember { mutableStateOf("") }
    var runtimeStatus by remember { mutableStateOf("") }
    val messages by repository.messages.collectAsState(initial = emptyList())
    val settings by repository.settings.collectAsState(initial = UserSettings())
    val scope = rememberCoroutineScope()
    val runtime = remember { LlamaCppRuntime() }

    LaunchedEffect(runtime.isAvailable) {
        runtimeStatus = if (runtime.isAvailable) {
            "Native runtime library found. A compatible model still needs to be loaded."
        } else {
            "Runtime bridge is ready, but libqwen_llama.so has not been packaged yet."
        }
    }

    MaterialTheme(colorScheme = lightColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("Qwen AI Chat", fontWeight = FontWeight.Bold)
                        Text("Private • Offline-first", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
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
                    padding, messages, prompt, { prompt = it },
                    onSend = {
                        val text = prompt.trim()
                        if (text.isNotEmpty()) {
                            scope.launch {
                                repository.addMessage("user", text)
                                if (!runtime.isAvailable) {
                                    repository.addMessage(
                                        "system",
                                        "Local AI is not ready: the llama.cpp native library is not installed in this build. Your message was saved on this device."
                                    )
                                } else {
                                    repository.addMessage(
                                        "system",
                                        "Runtime library detected. Load a compatible local Qwen model from the model manager before chatting."
                                    )
                                }
                            }
                            prompt = ""
                        }
                    },
                    onClear = { scope.launch { repository.clearChat() } }
                )
                AppTab.MODELS -> ModelsScreen(padding, runtimeStatus, settings.modelChoice)
                AppTab.LIBRARY -> LibraryScreen(padding)
                AppTab.SETTINGS -> SettingsScreen(
                    padding, settings,
                    onModelChange = { value -> scope.launch { repository.saveModelChoice(value) } },
                    onEmbeddingChange = { value -> scope.launch { repository.saveEmbeddingChoice(value) } },
                    onLanguageChange = { value -> scope.launch { repository.saveLanguageChoice(value) } }
                )
            }
        }
    }
}

@Composable
private fun ChatScreen(
    padding: PaddingValues,
    messages: List<StoredMessage>,
    prompt: String,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onClear: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (messages.isEmpty()) {
            Spacer(Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your AI, on your device.", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text("Your chat history is stored locally. Offline AI replies will work after the native model runtime is packaged.")
                    AssistChip(onClick = {}, label = { Text("Local chat storage enabled") })
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Start a conversation", style = MaterialTheme.typography.titleMedium)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClear) { Text("Clear chat history") }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                val fromUser = message.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 310.dp),
                        color = if (fromUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(message.content, Modifier.padding(14.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt, onValueChange = onPromptChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Qwen anything…") },
                maxLines = 5, shape = MaterialTheme.shapes.extraLarge
            )
            Button(onClick = onSend, enabled = prompt.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) { Text("Send") }
        }
    }
}

@Composable
private fun ModelsScreen(padding: PaddingValues, status: String, modelChoice: String) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Model centre", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Selected setting: $modelChoice", color = MaterialTheme.colorScheme.onSurfaceVariant)
        ModelCard("Qwen small model", "Lower storage and memory needs. Model file and device compatibility still need verification.")
        ModelCard("Qwen large model", "Higher resource requirements. Check device RAM and free storage before installing.")
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Runtime status", fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text("No model has been downloaded or loaded by this build.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ModelCard(title: String, description: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Not installed", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun LibraryScreen(padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Knowledge library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("PDF and document importing will connect to the local embedding and retrieval pipeline in a later phase.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("▤", style = MaterialTheme.typography.displayMedium)
                Text("Your library is empty", fontWeight = FontWeight.SemiBold)
                Text("Document import is not enabled yet.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    padding: PaddingValues,
    settings: UserSettings,
    onModelChange: (String) -> Unit,
    onEmbeddingChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("These preferences are saved on this device.")
        ChoiceField("Model download", settings.modelChoice,
            listOf("Both models", "Small model", "Large model"), onModelChange)
        ChoiceField("Embeddings", settings.embeddingChoice,
            listOf("Both embedding options", "Local embeddings", "No embeddings"), onEmbeddingChange)
        ChoiceField("App language", settings.languageChoice,
            listOf("Both languages", "বাংলা", "English"), onLanguageChange)
        HorizontalDivider()
        Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Chat history uses a local Room database. Preferences use Android DataStore. No chat prompt is sent to a server.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(label: String, selected: String, options: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selected, onValueChange = {}, readOnly = true,
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option) },
                        onClick = { onSelected(option); expanded = false })
                }
            }
        }
    }
}
