package br.com.meuassistenteia

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { AssistantScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssistantScreen(vm: AssistantViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    var draft by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) draft = listOf(draft, spoken).filter { it.isNotBlank() }.joinToString(" ")
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Configurar OpenRouter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = state.apiKey, onValueChange = vm::setApiKey,
                        label = { Text("Chave da API") }, singleLine = true)
                    Button(onClick = vm::loadModels, enabled = state.apiKey.isNotBlank() && !state.loading) {
                        Text("Carregar modelos")
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    state.models.take(30).forEach { model ->
                        TextButton(onClick = { vm.setModel(model.id); showSettings = false }) {
                            Text("${model.name} · ${model.id}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Fechar") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("Meu Assistente IA")
                    Text(state.modelId.ifBlank { "Configure um modelo para começar" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }, actions = {
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Configurações") }
            })
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                    }
                    runCatching { speech.launch(intent) }
                        .onFailure { vm.setError("Reconhecimento de voz indisponível neste aparelho.") }
                }) { Icon(Icons.Default.Mic, "Transcrever voz") }
                OutlinedTextField(value = draft, onValueChange = { draft = it },
                    modifier = Modifier.weight(1f), placeholder = { Text("Escreva ou dite uma mensagem…") },
                    maxLines = 4)
                IconButton(onClick = { vm.send(draft); draft = "" },
                    enabled = draft.isNotBlank() && !state.loading) { Icon(Icons.Default.Send, "Enviar") }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
            if (state.messages.isEmpty()) {
                Spacer(Modifier.height(48.dp))
                Text("Como posso ajudar?", style = MaterialTheme.typography.headlineMedium)
                Text("Conecte o OpenRouter nas configurações para começar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.messages) { message ->
                    Surface(
                        color = if (message.role == "user") MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(if (message.role == "user") .88f else 1f)
                    ) {
                        Text(message.content, Modifier.padding(14.dp),
                            color = if (message.role == "user") MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                state.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
}
