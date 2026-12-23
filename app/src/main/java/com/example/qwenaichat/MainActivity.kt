package com.example.qwenaichat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private val LocalAppLanguage = staticCompositionLocalOf { "Both languages" }

@Composable
private fun tx(english: String, bengali: String): String =
    if (LocalAppLanguage.current == "বাংলা") bengali else english

private enum class AppTab(val title: String, val bengaliTitle: String, val symbol: String) {
    CHAT("Chat", "চ্যাট", "✦"), MODELS("Models", "মডেল", "▣"), LIBRARY("Library", "লাইব্রেরি", "▤"), SETTINGS("Settings", "সেটিংস", "⚙")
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { LlamaCppRuntime() }
    val modelManager = remember { ModelManager(context) }
    val documentImporter = remember { DocumentImportManager(context) }
    var selectedTab by remember { mutableStateOf(AppTab.CHAT) }
    var prompt by remember { mutableStateOf("") }
    var runtimeStatus by remember {
        mutableStateOf(if (runtime.isAvailable) "Native llama.cpp engine is packaged." else "Native engine is unavailable in this build.")
    }
    var loadedModelId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val messages by repository.messages.collectAsState(initial = emptyList())
    val settings by repository.settings.collectAsState(initial = UserSettings())
    val downloadStates by modelManager.states.collectAsState()
    val documents by repository.documents.collectAsState(initial = emptyList())
    var libraryError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(runtime, modelManager) {
        onDispose {
            scope.launch { runtime.unload() }
            modelManager.close()
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides settings.languageChoice) {
    MaterialTheme(colorScheme = lightColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("Qwen AI Chat", fontWeight = FontWeight.Bold)
                        Text(tx("Private • Offline-first", "ব্যক্তিগত • অফলাইন-প্রথম"), style = MaterialTheme.typography.labelSmall,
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
                            label = { Text(tx(tab.title, tab.bengaliTitle)) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                AppTab.CHAT -> ChatScreen(
                    padding, messages, prompt, { prompt = it }, busy,
                    onSend = {
                        val question = prompt.trim()
                        if (question.isNotEmpty() && !busy) {
                            prompt = ""
                            busy = true
                            scope.launch {
                                try {
                                    repository.addMessage("user", question)
                                    if (loadedModelId == null) {
                                        repository.addMessage("system", "No model is loaded. Open Models, download a Qwen model, then tap Load model.")
                                    } else {
                                        val knowledgeContext = repository.retrieveKnowledgeContext(question, settings.embeddingChoice)
                                        val chatPrompt = QwenChatPromptFormatter.format(messages, question, knowledgeContext)
                                        val languagePrompt = when (settings.languageChoice) {
                                            "বাংলা" -> "\n\nRespond naturally in Bengali (বাংলা). Keep code, identifiers, and technical terms unchanged when appropriate."
                                            "English" -> "\n\nRespond in clear English."
                                            else -> ""
                                        }
                                        val answer = runtime.generate(chatPrompt + languagePrompt, 512)
                                        repository.addMessage("assistant", answer)
                                    }
                                } catch (error: Exception) {
                                    repository.addMessage("system", error.message ?: "Local generation failed.")
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    onClear = { scope.launch { repository.clearChat() } }
                )
                AppTab.MODELS -> ModelsScreen(
                    padding = padding,
                    manager = modelManager,
                    downloadStates = downloadStates,
                    runtimeStatus = runtimeStatus,
                    loadedModelId = loadedModelId,
                    busy = busy,
                    onDownload = { modelManager.startDownload(it) },
                    onPause = { modelManager.pauseDownload(it) },
                    onDelete = {
                        if (loadedModelId == it.id) {
                            scope.launch {
                                runtime.unload()
                                loadedModelId = null
                                modelManager.deleteModel(it)
                                runtimeStatus = "Model deleted from this device."
                            }
                        } else modelManager.deleteModel(it)
                    },
                    onLoad = { spec ->
                        scope.launch {
                            busy = true
                            runtimeStatus = "Loading ${spec.name}…"
                            try {
                                runtime.unload()
                                runtime.loadModel(spec.localFile(modelManager.modelDirectory), 4096)
                                loadedModelId = spec.id
                                runtimeStatus = "${spec.name} loaded and ready for offline use."
                            } catch (error: Exception) {
                                loadedModelId = null
                                runtimeStatus = error.message ?: "Model load failed."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    onUnload = {
                        scope.launch {
                            runtime.unload()
                            loadedModelId = null
                            runtimeStatus = "Model unloaded."
                        }
                    }
                )
                AppTab.LIBRARY -> LibraryScreen(
                    padding = padding,
                    documents = documents,
                    errorMessage = libraryError,
                    onImport = { uri ->
                        scope.launch {
                            libraryError = null
                            try {
                                val document = documentImporter.importDocument(uri)
                                repository.saveDocument(document)
                                repository.indexDocument(document)
                            } catch (error: Exception) {
                                libraryError = error.message ?: "Document import failed."
                            }
                        }
                    },
                    onDelete = { document -> scope.launch { repository.deleteDocument(document.id) } }
                )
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
}

@Composable
private fun ChatScreen(
    padding: PaddingValues,
    messages: List<StoredMessage>,
    prompt: String,
    onPromptChange: (String) -> Unit,
    busy: Boolean,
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
                    Text(tx("Your AI, on your device.", "আপনার AI, আপনার ডিভাইসে।"), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text(tx("Download a Qwen GGUF model once, then use it locally. Chat history stays on this device.", "একবার Qwen GGUF মডেল ডাউনলোড করুন, এরপর অফলাইনে ব্যবহার করুন। চ্যাটের ইতিহাস এই ডিভাইসেই থাকবে।"))
                    AssistChip(onClick = {}, label = { Text(tx("On-device inference", "ডিভাইসেই AI চালনা")) })
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(tx("Start a conversation", "কথোপকথন শুরু করুন"), style = MaterialTheme.typography.titleMedium)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClear) { Text(tx("Clear chat history", "চ্যাটের ইতিহাস মুছুন")) }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                val fromUser = message.role == "user"
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start) {
                    Surface(
                        modifier = Modifier.widthIn(max = 310.dp),
                        color = if (fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) { Text(message.content, Modifier.padding(14.dp)) }
                }
            }
            if (busy) item {
                Text(tx("Working on your device…", "আপনার ডিভাইসে কাজ চলছে…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt, onValueChange = onPromptChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(tx("Ask Qwen anything…", "Qwen-কে যেকোনো প্রশ্ন করুন…")) },
                maxLines = 5, shape = MaterialTheme.shapes.extraLarge
            )
            Button(onClick = onSend, enabled = prompt.isNotBlank() && !busy,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) { Text(tx("Send", "পাঠান")) }
        }
    }
}

@Composable
private fun ModelsScreen(
    padding: PaddingValues,
    manager: ModelManager,
    downloadStates: Map<String, ModelDownloadStatus>,
    runtimeStatus: String,
    loadedModelId: String?,
    busy: Boolean,
    onDownload: (ModelSpec) -> Unit,
    onPause: (ModelSpec) -> Unit,
    onDelete: (ModelSpec) -> Unit,
    onLoad: (ModelSpec) -> Unit,
    onUnload: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tx("Model centre", "মডেল কেন্দ্র"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(tx("Download both Qwen models while online. Once downloaded, model files stay in app storage and can be used offline.", "ইন্টারনেট থাকা অবস্থায় Qwen-এর দুটি মডেল ডাউনলোড করুন। ডাউনলোডের পর অ্যাপের স্টোরেজে থাকবে এবং অফলাইনে ব্যবহার করা যাবে।"),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tx("Available models", "উপলভ্য মডেল"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(QwenModelCatalog.models, key = { it.id }) { spec ->
                val status = downloadStates[spec.id] ?: manager.status(spec)
                ModelDownloadCard(
                    spec = spec,
                    status = status,
                    isLoaded = loadedModelId == spec.id,
                    busy = busy,
                    onDownload = { onDownload(spec) },
                    onPause = { onPause(spec) },
                    onDelete = { onDelete(spec) },
                    onLoad = { onLoad(spec) }
                )
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tx("Runtime", "রানটাইম"), fontWeight = FontWeight.SemiBold)
                Text(runtimeStatus, style = MaterialTheme.typography.bodySmall)
                if (loadedModelId != null) {
                    OutlinedButton(onClick = onUnload, enabled = !busy) { Text(tx("Unload active model", "চালু মডেল বন্ধ করুন")) }
                }
            }
        }
    }
}

@Composable
private fun ModelDownloadCard(
    spec: ModelSpec,
    status: ModelDownloadStatus,
    isLoaded: Boolean,
    busy: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit,
    onLoad: () -> Unit
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(spec.name, fontWeight = FontWeight.SemiBold)
            Text(spec.description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (status) {
                ModelDownloadStatus.NotDownloaded -> Text(tx("Not downloaded", "ডাউনলোড করা হয়নি"), style = MaterialTheme.typography.labelMedium)
                is ModelDownloadStatus.Downloading -> {
                    val fraction = if (status.total != null && status.total > 0L)
                        (status.downloaded.toFloat() / status.total).coerceIn(0f, 1f) else null
                    if (fraction == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = fraction, modifier = Modifier.fillMaxWidth())
                    Text("${formatBytes(status.downloaded)} / ${status.total?.let(::formatBytes) ?: tx("size unknown", "আকার অজানা")}",
                        style = MaterialTheme.typography.labelSmall)
                }
                is ModelDownloadStatus.Paused -> Text(tx("Paused • ${formatBytes(status.downloaded)} downloaded", "বিরতিতে • ${formatBytes(status.downloaded)} ডাউনলোড হয়েছে"),
                    style = MaterialTheme.typography.labelMedium)
                is ModelDownloadStatus.Downloaded -> Text(tx("Downloaded • ${formatBytes(status.file.length())}", "ডাউনলোড সম্পন্ন • ${formatBytes(status.file.length())}"),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                is ModelDownloadStatus.Failed -> Text(tx("Download error: ${status.message}", "ডাউনলোডে সমস্যা: ${status.message}"),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when (status) {
                    is ModelDownloadStatus.Downloading -> OutlinedButton(onClick = onPause) { Text(tx("Pause", "বিরতি")) }
                    is ModelDownloadStatus.Downloaded -> {
                        Button(onClick = onLoad, enabled = !busy && !isLoaded) {
                            Text(if (isLoaded) tx("Loaded", "লোড হয়েছে") else tx("Load", "লোড"))
                        }
                        OutlinedButton(onClick = onDelete, enabled = !busy) { Text(tx("Delete", "মুছুন")) }
                    }
                    else -> {
                        Button(onClick = onDownload, enabled = !busy) {
                            Text(if (status is ModelDownloadStatus.Paused) tx("Resume", "আবার শুরু") else tx("Download", "ডাউনলোড"))
                        }
                        if (status is ModelDownloadStatus.Paused || status is ModelDownloadStatus.Failed) {
                            OutlinedButton(onClick = onDelete, enabled = !busy) { Text(tx("Remove", "সরান")) }
                        }
                    }
                }
            }
            if (isLoaded) {
                Text(tx("Currently loaded in memory", "বর্তমানে মেমোরিতে লোড আছে"), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024f * 1024f)
    return if (mb >= 1024f) "${"%.2f".format(mb / 1024f)} GB"
    else "${mb.roundToInt()} MB"
}

@Composable
private fun LibraryScreen(
    padding: PaddingValues,
    documents: List<ImportedDocument>,
    errorMessage: String?,
    onImport: (android.net.Uri) -> Unit,
    onDelete: (ImportedDocument) -> Unit
) {
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImport(uri) }

    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tx("Knowledge library", "জ্ঞানভান্ডার"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(tx("Import PDF or text documents. Text is extracted and stored locally on this device.", "PDF বা টেক্সট ডকুমেন্ট যোগ করুন। লেখা বের করে এই ডিভাইসেই সংরক্ষণ করা হবে।"),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            picker.launch(arrayOf("application/pdf", "text/plain", "text/markdown", "text/csv", "text/*"))
        }, modifier = Modifier.fillMaxWidth()) { Text(tx("Import document", "ডকুমেন্ট যোগ করুন")) }
        if (errorMessage != null) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (documents.isEmpty()) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("▤", style = MaterialTheme.typography.displayMedium)
                    Text(tx("Your library is empty", "আপনার লাইব্রেরি খালি"), fontWeight = FontWeight.SemiBold)
                    Text(tx("Choose a PDF, TXT, Markdown or CSV file to begin.", "শুরু করতে PDF, TXT, Markdown অথবা CSV ফাইল বেছে নিন।"), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(documents, key = { it.id }) { document ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(document.title, fontWeight = FontWeight.SemiBold)
                            Text("${document.mimeType} • ${document.characterCount} characters",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(document.extractedText.take(220) +
                                if (document.extractedText.length > 220) "…" else "",
                                style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onDelete(document) }) { Text(tx("Delete", "মুছুন")) }
                            }
                        }
                    }
                }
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
        Text(tx("Settings", "সেটিংস"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(tx("These preferences are saved on this device.", "এই পছন্দগুলো এই ডিভাইসেই সংরক্ষিত থাকে।"))
        ChoiceField(tx("Model download", "মডেল ডাউনলোড"), settings.modelChoice,
            listOf("Both models", "Small model", "Large model"), onModelChange)
        ChoiceField(tx("Embeddings", "এমবেডিং"), settings.embeddingChoice,
            listOf("Both local methods", "Dense local vectors", "Sparse token vectors", "Disabled"), onEmbeddingChange)
        ChoiceField(tx("App language", "অ্যাপের ভাষা"), settings.languageChoice,
            listOf("Both languages", "বাংলা", "English"), onLanguageChange)
        HorizontalDivider()
        Text(tx("Privacy", "গোপনীয়তা"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Chat history uses a local Room database. Preferences use Android DataStore. Model files are stored in app-private storage. Prompts are processed on-device when a local model is loaded.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(label: String, selected: String, options: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    @Composable
    fun display(value: String): String = when (value) {
        "Both models" -> tx("Both models", "দুটি মডেল")
        "Small model" -> tx("Small model", "ছোট মডেল")
        "Large model" -> tx("Large model", "বড় মডেল")
        "Both local methods" -> tx("Both local methods", "দুটি স্থানীয় পদ্ধতি")
        "Dense local vectors" -> tx("Dense local vectors", "ডেন্স স্থানীয় ভেক্টর")
        "Sparse token vectors" -> tx("Sparse token vectors", "স্পার্স টোকেন ভেক্টর")
        "Disabled" -> tx("Disabled", "বন্ধ")
        "Both languages" -> tx("Both languages", "দুই ভাষা")
        "English" -> tx("English", "ইংরেজি")
        else -> value
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = display(selected), onValueChange = {}, readOnly = true,
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(display(option)) },
                        onClick = { onSelected(option); expanded = false })
                }
            }
        }
    }
}
