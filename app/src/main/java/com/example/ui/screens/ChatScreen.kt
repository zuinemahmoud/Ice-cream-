package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.ConversationEntity
import com.example.data.local.EngineSource
import com.example.data.local.MessageEntity
import com.example.engine.MemorySnapshot
import com.example.ui.MainSettingsState
import com.example.ui.PendingFallbackPrompt
import com.example.ui.PendingLocalOffer
import com.example.ui.components.EngineBadge
import com.example.ui.components.RamStatusPill
import com.example.ui.components.containsArabic

@Composable
fun ChatScreen(
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    messages: List<MessageEntity>,
    isGenerating: Boolean,
    lastUsedEngine: EngineSource,
    chatNotice: String?,
    settings: MainSettingsState,
    memorySnapshot: MemorySnapshot,
    pendingFallback: PendingFallbackPrompt?,
    pendingLocalOffer: PendingLocalOffer?,
    onSelectConversation: (Long) -> Unit,
    onNewChat: () -> Unit,
    onSendMessage: (String, String?) -> Unit,
    onStopGeneration: () -> Unit,
    onDismissNotice: () -> Unit,
    onApproveFallback: () -> Unit,
    onDeclineFallback: () -> Unit,
    onAcceptLocal: () -> Unit,
    onDeclineLocal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showSystemPromptDialog by remember { mutableStateOf(false) }
    var customSystemPrompt by remember(settings.defaultSystemPrompt) {
        mutableStateOf(settings.defaultSystemPrompt)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Explicit Fallback Consent Dialog (privacy / cost protection)
    if (pendingFallback != null) {
        AlertDialog(
            onDismissRequest = onDeclineFallback,
            title = { Text("Autoriser le basculement ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Le fournisseur « ${pendingFallback.failedProviderName} » a renvoyé une erreur temporaire :",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        pendingFallback.failureReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Souhaitez-vous transférer votre message vers ${pendingFallback.nextSource.badge} (${pendingFallback.nextProvider.name}) ? Ce changement peut modifier la confidentialité ou la facturation.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(onClick = onApproveFallback, modifier = Modifier.testTag("confirm_fallback_button")) {
                    Text("Utiliser ${pendingFallback.nextSource.badge}")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDeclineFallback) {
                    Text("Annuler")
                }
            }
        )
    }

    // Propose Local Engine Dialog
    if (pendingLocalOffer != null) {
        AlertDialog(
            onDismissRequest = onDeclineLocal,
            title = { Text("Passer au moteur LOCAL ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pendingLocalOffer.reason, style = MaterialTheme.typography.bodyMedium)
                    if (pendingLocalOffer.errorDetails.isNotBlank()) {
                        Text(
                            pendingLocalOffer.errorDetails,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Le moteur local déterministe peut vérifier votre mémoire, chercher dans l'historique, résumer ou consulter le lexique FR/EN/AR sans réseau.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = onAcceptLocal, modifier = Modifier.testTag("accept_local_button")) {
                    Text("Utiliser LOCAL")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDeclineLocal) {
                    Text("Ignorer")
                }
            }
        )
    }

    if (showSystemPromptDialog) {
        AlertDialog(
            onDismissRequest = { showSystemPromptDialog = false },
            title = { Text("Instructions personnalisées") },
            text = {
                OutlinedTextField(
                    value = customSystemPrompt,
                    onValueChange = { customSystemPrompt = it },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { showSystemPromptDialog = false }) {
                    Text("Appliquer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSystemPromptDialog = false }) {
                    Text("Fermer")
                }
            }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showSidePane = maxWidth >= 820.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Side Conversation List on wide tablets (e.g. 1280x800 landscape)
            if (showSidePane) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .width(250.dp)
                        .fillMaxHeight()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Conversations",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = onNewChat,
                                modifier = Modifier.testTag("chat_side_new_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Nouveau Chat")
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(conversations, key = { it.id }) { conv ->
                                val selected = conv.id == activeConversationId
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectConversation(conv.id) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${conv.messageCount} msg",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }

            // Main Chat Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Header Status Strip
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EngineBadge(source = lastUsedEngine)
                            Text(
                                text = settings.routingMode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RamStatusPill(snapshot = memorySnapshot)
                            IconButton(
                                onClick = { showSystemPromptDialog = true },
                                modifier = Modifier.testTag("chat_system_prompt_button")
                            ) {
                                Icon(
                                    Icons.Filled.Tune,
                                    contentDescription = "Instructions personnalisées"
                                )
                            }
                            if (!showSidePane) {
                                IconButton(
                                    onClick = onNewChat,
                                    modifier = Modifier.testTag("chat_new_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Nouveau Chat")
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Notice Banner
                AnimatedVisibility(visible = !chatNotice.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = chatNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissNotice) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Fermer",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Messages List
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            EngineBadge(source = lastUsedEngine)
                            Text(
                                text = "Prêt à démarrer",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Envoyez un message pour interroger votre fournisseur Cloud prioritaire (avec secours et consentement) ou tester les commandes hors ligne.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickPrompts = listOf(
                                    "mémoire",
                                    "traduis : bonjour",
                                    "analyse : Architecture hybride légère pour tablette",
                                    "résume : Cette tablette dispose de 1 Go de RAM. Il faut limiter le contexte et éviter les traitements simultanés. L'approche hybride garantit la stabilité."
                                )
                                items(quickPrompts) { prompt ->
                                    AssistChip(
                                        onClick = { onSendMessage(prompt, customSystemPrompt) },
                                        label = { Text(prompt.take(26), maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageBubble(
                                message = msg,
                                onCopy = {
                                    copyToClipboard(context, msg.content)
                                    Toast.makeText(context, "Texte copié", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                        if (isGenerating) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            "Génération en cours…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Input Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Écrire un message ou une commande locale…") },
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input_field"),
                            shape = RoundedCornerShape(16.dp)
                        )
                        if (isGenerating) {
                            Button(
                                onClick = onStopGeneration,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("chat_stop_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = "Arrêter")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Arrêter")
                            }
                        } else {
                            Button(
                                onClick = {
                                    val txt = inputText.trim()
                                    if (txt.isNotEmpty()) {
                                        onSendMessage(txt, customSystemPrompt)
                                        inputText = ""
                                    }
                                },
                                enabled = inputText.isNotBlank(),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("chat_send_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Envoyer",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Envoyer", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: MessageEntity,
    onCopy: () -> Unit
) {
    val isUser = message.role == "user"
    val source = runCatching { EngineSource.valueOf(message.engineSource) }
        .getOrDefault(EngineSource.LOCAL)
    val layoutDir = if (containsArabic(message.content)) LayoutDirection.Rtl else LayoutDirection.Ltr

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = when {
                isUser -> MaterialTheme.colorScheme.primaryContainer
                message.isError -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
            border = if (!isUser) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 620.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            EngineBadge(source = source, compact = true)
                            if (message.modelUsed.isNotBlank()) {
                                Text(
                                    text = message.modelUsed,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (message.latencyMs > 0) {
                                Text(
                                    text = "${message.latencyMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "Copier le message",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = when {
                            isUser -> MaterialTheme.colorScheme.onPrimaryContainer
                            message.isError -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("ICE AI", text))
}
