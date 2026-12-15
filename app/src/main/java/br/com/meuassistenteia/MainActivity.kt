package br.com.meuassistenteia

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale("pt", "BR")
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val assistantViewModel: AssistantViewModel = viewModel()
                AssistantApp(assistantViewModel) { text ->
                    if (ttsReady) tts?.speak(text.take(4000), TextToSpeech.QUEUE_FLUSH, null, "assistant-response")
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssistantApp(vm: AssistantViewModel, onSpeak: (String) -> Unit) {
    val state by vm.state.collectAsState()
    var tab by remember { mutableStateOf("chat") }
    var draft by remember { mutableStateOf("") }
    val context = LocalContext.current
    val documentsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addAttachments(uris)
    }
    val speechResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) draft = listOf(draft, spoken).filter { it.isNotBlank() }.joinToString(" ")
    }
    val speechPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            }
            runCatching { speechResult.launch(intent) }
        }
    }
    val startSpeech: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            }
            runCatching { speechResult.launch(intent) }
        } else speechPermission.launch(Manifest.permission.RECORD_AUDIO)
        Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Meu Assistente IA", fontWeight = FontWeight.SemiBold)
                        Text(
                            state.modelId.ifBlank { ProviderPresets.get(state.providerId).name + " · configure um modelo" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = { IconButton(onClick = { tab = "settings" }) { Icon(Icons.Default.Settings, contentDescription = "Configurações") } }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == "chat", onClick = { tab = "chat" },
                    icon = { Icon(Icons.Default.Send, contentDescription = null) }, label = { Text("Chat") })
                NavigationBarItem(selected = tab == "history", onClick = { tab = "history" },
                    icon = { Icon(Icons.Default.History, contentDescription = null) }, label = { Text("Histórico") })
                NavigationBarItem(selected = tab == "mcp", onClick = { tab = "mcp" },
                    icon = { Icon(Icons.Default.Extension, contentDescription = null) }, label = { Text("MCP") })
                NavigationBarItem(selected = tab == "settings", onClick = { tab = "settings" },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) }, label = { Text("Ajustes") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.error?.let { message ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        IconButton(onClick = vm::clearError) { Icon(Icons.Default.Close, contentDescription = "Fechar") }
                    }
                }
            }
            when (tab) {
                "history" -> HistoryPanel(state, vm)
                "mcp" -> McpPanel(state, vm)
                "settings" -> SettingsPanel(state, vm)
                else -> ChatPanel(
                    state, vm, draft, { draft = it },
                    { vm.send(draft); draft = "" },
                    { documentsPicker.launch(arrayOf(
                        "text/*", "application/json", "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )) },
                    startSpeech, onSpeak
                )
            }
        }
    }
}

@Composable
private fun ChatPanel(
    state: AssistantUiState, vm: AssistantViewModel, draft: String,
    onDraftChange: (String) -> Unit, onSend: () -> Unit,
    onPickFiles: () -> Unit, onStartSpeech: () -> Unit, onSpeak: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize()) {
        state.status?.let {
            Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            state = listState, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.messages.isEmpty() && state.streamingText.isBlank()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Como posso ajudar?", style = MaterialTheme.typography.headlineMedium)
                        Text("Conecte um provedor em Ajustes e comece uma conversa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(state.messages, key = { it.id }) { message ->
                val isUser = message.role == "user"
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
                    Surface(
                        color = when (message.role) {
                            "user" -> MaterialTheme.colorScheme.primaryContainer
                            "tool" -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(if (isUser) 0.90f else 1f)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            if (message.role == "tool") Text(
                                "Resultado da ferramenta · " + (message.name ?: "MCP"),
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold
                            )
                            Text(message.content.ifBlank {
                                if (message.toolCallsJson != "[]") "Solicitação de ferramenta." else ""
                            })
                            parseSourcesJson(message.sourcesJson).forEachIndexed { index, source ->
                                TextButton(onClick = { runCatching { uriHandler.openUri(source.url) } }) {
                                    Text("[" + (index + 1) + "] " + source.title.take(70))
                                }
                            }
                        }
                    }
                    if (message.role == "assistant" && message.content.isNotBlank()) {
                        TextButton(onClick = { onSpeak(message.content) }) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null); Text(" Ouvir")
                        }
                    }
                }
            }
            if (state.streamingText.isNotBlank()) {
                item {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
                        Text(state.streamingText, Modifier.fillMaxWidth().padding(14.dp))
                    }
                }
            }
            if (state.loading) item { Text("Pensando…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        state.pendingApprovals.firstOrNull()?.let { pending ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Confirmação necessária", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(pending.serverName + " · " + pending.toolName)
                    Text(pending.argumentsJson.take(2000), style = MaterialTheme.typography.bodySmall)
                    Text("A ferramenta só será executada depois de sua aprovação.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::approvePendingTool, enabled = !state.executingTool) {
                            Icon(Icons.Default.Check, contentDescription = null); Text(" Aprovar")
                        }
                        OutlinedButton(onClick = vm::rejectPendingTool, enabled = !state.executingTool) {
                            Icon(Icons.Default.Close, contentDescription = null); Text(" Recusar")
                        }
                    }
                }
            }
        }

        if (state.attachments.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                state.attachments.forEachIndexed { index, file ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Anexo: " + file.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { vm.removeAttachment(index) }) { Icon(Icons.Default.Close, contentDescription = "Remover anexo") }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            IconButton(onClick = onPickFiles) { Icon(Icons.Default.AttachFile, contentDescription = "Anexar documento") }
            IconButton(onClick = onStartSpeech) { Icon(Icons.Default.Mic, contentDescription = "Transcrever voz") }
            IconButton(onClick = { vm.setWebSearch(!state.webSearchEnabled) }) {
                Icon(Icons.Default.Search, contentDescription = "Alternar pesquisa web",
                    tint = if (state.webSearchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = draft, onValueChange = onDraftChange, modifier = Modifier.weight(1f),
                placeholder = { Text("Escreva ou dite…") }, maxLines = 5
            )
            IconButton(onClick = onSend,
                enabled = (draft.isNotBlank() || state.attachments.isNotEmpty()) && !state.loading && state.pendingApprovals.isEmpty()) {
                Icon(Icons.Default.Send, contentDescription = "Enviar")
            }
        }
        if (state.webSearchEnabled) Text(
            "Pesquisa web ativada para as mensagens enviadas", modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun HistoryPanel(state: AssistantUiState, vm: AssistantViewModel) {
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Conversas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(onClick = vm::newConversation) { Icon(Icons.Default.Add, contentDescription = null); Text(" Nova") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.conversations, key = { it.id }) { conversation ->
                Card(colors = CardDefaults.cardColors(
                    containerColor = if (conversation.id == state.selectedConversationId)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                )) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(conversation.title, fontWeight = FontWeight.SemiBold)
                            Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(conversation.updatedAt)),
                                style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = { vm.selectConversation(conversation.id) }) { Text("Abrir") }
                        IconButton(onClick = { vm.deleteConversation(conversation) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir conversa")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun McpPanel(state: AssistantUiState, vm: AssistantViewModel) {
    var name by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Servidores MCP", style = MaterialTheme.typography.titleLarge)
        Text("Conecte servidores remotos por HTTPS. Cada chamada sugerida pelo modelo exige aprovação.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Nome do servidor") }, singleLine = true)
        OutlinedTextField(endpoint, { endpoint = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Endpoint HTTPS, por exemplo https://host/mcp") }, singleLine = true)
        OutlinedTextField(token, { token = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Token Bearer (opcional)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.addMcpServer(name, endpoint, token); token = "" }) { Text("Adicionar servidor") }
            OutlinedButton(onClick = vm::refreshMcpServers) {
                Icon(Icons.Default.Refresh, contentDescription = null); Text(" Atualizar")
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(state.mcpServers.size.toString() + " servidores · " + state.mcpTools.size + " ferramentas",
            style = MaterialTheme.typography.labelMedium)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.mcpServers, key = { it.id }) { server ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(server.name, fontWeight = FontWeight.SemiBold)
                            Text(server.endpoint, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { vm.removeMcpServer(server) }) { Icon(Icons.Default.Delete, contentDescription = "Remover servidor") }
                    }
                }
            }
            items(state.mcpTools, key = { it.functionName }) { tool ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(tool.serverName + " · " + tool.toolName, fontWeight = FontWeight.Medium)
                    Text(tool.description, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(state: AssistantUiState, vm: AssistantViewModel) {
    var providerMenu by remember { mutableStateOf(false) }
    var engineMenu by remember { mutableStateOf(false) }
    var baseUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var model by remember(state.modelId) { mutableStateOf(state.modelId) }
    var apiKey by remember(state.providerId) { mutableStateOf("") }
    var searchKey by remember(state.searchEngine) { mutableStateOf("") }
    var memoryDraft by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Provedor de IA", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { providerMenu = true }) { Text("Provedor atual: " + ProviderPresets.get(state.providerId).name) }
        DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }) {
            ProviderPresets.all.forEach { provider ->
                DropdownMenuItem(text = { Text(provider.name) }, onClick = {
                    vm.setProvider(provider.id); baseUrl = provider.baseUrl; model = ""; apiKey = ""; providerMenu = false
                })
            }
        }
        OutlinedTextField(baseUrl, { baseUrl = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Base URL HTTPS") }, singleLine = true)
        OutlinedTextField(model, { model = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("ID do modelo") }, singleLine = true)
        OutlinedTextField(apiKey, { apiKey = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Chave da API (não é exibida novamente)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.saveProviderSettings(baseUrl, model)
                if (apiKey.isNotBlank()) vm.saveProviderKey(apiKey)
                apiKey = ""
            }) { Text("Salvar") }
            OutlinedButton(onClick = vm::refreshModels, enabled = !state.loading) {
                Icon(Icons.Default.Refresh, contentDescription = null); Text(" Modelos")
            }
        }
        state.availableModels.take(20).forEach { option ->
            TextButton(onClick = { model = option.id; vm.selectModel(option.id) }) { Text(option.name + " · " + option.id) }
        }

        Spacer(Modifier.height(8.dp))
        Text("Pesquisa na internet", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ativar pesquisa web antes de responder", modifier = Modifier.weight(1f))
            Switch(checked = state.webSearchEnabled, onCheckedChange = { vm.setWebSearch(it) })
        }
        TextButton(onClick = { engineMenu = true }) {
            Text("Serviço: " + if (state.searchEngine == "brave") "Brave Search" else "Tavily")
        }
        DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
            DropdownMenuItem(text = { Text("Tavily") }, onClick = { vm.setWebSearch(state.webSearchEnabled, "tavily"); engineMenu = false })
            DropdownMenuItem(text = { Text("Brave Search") }, onClick = { vm.setWebSearch(state.webSearchEnabled, "brave"); engineMenu = false })
        }
        OutlinedTextField(searchKey, { searchKey = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Chave de pesquisa (opcional)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        OutlinedButton(onClick = { vm.saveSearchKey(searchKey); searchKey = "" }) { Text("Salvar chave de pesquisa") }

        Spacer(Modifier.height(8.dp))
        Text("Memória local", style = MaterialTheme.typography.titleLarge)
        Text("Notas que o assistente pode usar como contexto. Permanecem no banco local do aplicativo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(memoryDraft, { memoryDraft = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Adicionar uma memória") }, maxLines = 3)
        Button(onClick = { vm.addMemory(memoryDraft); memoryDraft = "" }) { Text("Guardar memória") }
        state.memories.forEach { memory ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(memory.content, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = { vm.deleteMemory(memory) }) { Icon(Icons.Default.Delete, contentDescription = "Excluir memória") }
            }
        }
        Text("Credenciais protegidas por AES-GCM com chave no Android Keystore. Conversas e documentos permanecem no armazenamento privado do app.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
