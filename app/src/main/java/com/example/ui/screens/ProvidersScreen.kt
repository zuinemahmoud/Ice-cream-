package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EngineSource
import com.example.data.local.ProviderEntity
import com.example.data.local.ProviderType
import com.example.data.local.maskApiKey
import com.example.ui.components.EngineBadge
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader

@Composable
fun ProvidersScreen(
    providers: List<ProviderEntity>,
    onSaveProvider: (ProviderEntity) -> Unit,
    onToggleEnabled: (ProviderEntity, Boolean) -> Unit,
    onDeleteProvider: (ProviderEntity) -> Unit,
    onGoToDiscovery: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProvider by remember { mutableStateOf<ProviderEntity?>(null) }

    editingProvider?.let { initial ->
        ProviderEditorDialog(
            initial = initial,
            onDismiss = { editingProvider = null },
            onSave = {
                onSaveProvider(it)
                editingProvider = null
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Fournisseurs IA (Multi-Provider)",
                subtitle = "Jusqu'à 3 profils Cloud : Principal, Secours 1 et Secours 2",
                trailing = {
                    if (providers.size < 3) {
                        Button(
                            onClick = {
                                editingProvider = ProviderEntity(
                                    name = "Nouveau fournisseur",
                                    baseUrl = "https://",
                                    priority = (providers.size + 1).coerceAtMost(3)
                                )
                            },
                            modifier = Modifier.testTag("add_provider_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ajouter")
                        }
                    }
                }
            )
        }

        // Security Disclosure Card (Android 4.0.4 KeyStore limitation + HTTPS Gateway advice)
        item {
            IceCard(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = stringResource(R.string.security_warning_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.security_warning_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(providers.sortedBy { it.priority }, key = { it.id }) { p ->
            val source = when (p.priority) {
                1 -> EngineSource.CLOUD
                2 -> EngineSource.BACKUP_1
                else -> EngineSource.BACKUP_2
            }
            val typeLabel = runCatching { ProviderType.valueOf(p.type).label }
                .getOrDefault(p.type)

            IceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EngineBadge(source = source, compact = true)
                            Text(
                                text = "Priorité ${p.priority}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$typeLabel · ${p.baseUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = p.enabled,
                        onCheckedChange = { onToggleEnabled(p, it) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Modèle : ${p.modelId.ifBlank { "non défini" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Clé : ${maskApiKey(p.apiKey)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Timeout ${p.timeoutSeconds}s · Max ${p.maxOutputTokens} tok · Contexte ${p.contextLimitTokens} tok · État : ${p.lastStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { editingProvider = p },
                        modifier = Modifier.testTag("edit_provider_${p.priority}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configurer")
                    }
                    OutlinedButton(onClick = { onGoToDiscovery(p.id) }) {
                        Text("Modèles")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteProvider(p) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Supprimer le fournisseur",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderEditorDialog(
    initial: ProviderEntity,
    onDismiss: () -> Unit,
    onSave: (ProviderEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var type by remember {
        mutableStateOf(
            runCatching { ProviderType.valueOf(initial.type) }.getOrDefault(ProviderType.OPENAI_COMPATIBLE)
        )
    }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var modelId by remember { mutableStateOf(initial.modelId) }
    var apiFormat by remember { mutableStateOf(initial.apiFormat) }
    var headersJson by remember { mutableStateOf(initial.customHeadersJson) }
    var timeout by remember { mutableStateOf(initial.timeoutSeconds.toString()) }
    var maxTokens by remember { mutableStateOf(initial.maxOutputTokens.toString()) }
    var contextLimit by remember { mutableStateOf(initial.contextLimitTokens.toString()) }
    var priority by remember { mutableStateOf(initial.priority) }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var urlError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nouveau fournisseur" else "Configurer le profil") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom du fournisseur") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Type d'API", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProviderType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == ProviderType.GEMINI_REST && baseUrl.contains("openai")) {
                                    baseUrl = "https://generativelanguage.googleapis.com"
                                    apiFormat = "generateContent"
                                } else if (t == ProviderType.OPENAI_COMPATIBLE && baseUrl.contains("googleapis")) {
                                    baseUrl = "https://api.openai.com"
                                    apiFormat = "chat/completions"
                                }
                            },
                            label = {
                                Text(
                                    when (t) {
                                        ProviderType.OPENAI_COMPATIBLE -> "OpenAI"
                                        ProviderType.GEMINI_REST -> "Gemini"
                                        ProviderType.PERSONAL_GATEWAY -> "Passerelle"
                                    },
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = {
                        baseUrl = it
                        urlError = if (it.isNotBlank() && !it.trim().startsWith("https://")) {
                            "HTTPS obligatoire (TLS strict)"
                        } else null
                    },
                    label = { Text("Base URL (HTTPS)") },
                    isError = urlError != null,
                    supportingText = urlError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (type == ProviderType.PERSONAL_GATEWAY) "Jeton appareil (optionnel)" else "Clé API (jamais journalisée)") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "Masquer" else "Voir")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    placeholder = { Text("ex: gpt-4o-mini ou gemini-2.0-flash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiFormat,
                    onValueChange = { apiFormat = it },
                    label = { Text("Format API") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = headersJson,
                    onValueChange = { headersJson = it },
                    label = { Text("En-têtes personnalisés (JSON)") },
                    placeholder = { Text("{\"X-Custom\": \"valeur\"}") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeout,
                        onValueChange = { timeout = it.filter(Char::isDigit) },
                        label = { Text("Timeout (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxTokens,
                        onValueChange = { maxTokens = it.filter(Char::isDigit) },
                        label = { Text("Max tokens") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contextLimit,
                        onValueChange = { contextLimit = it.filter(Char::isDigit) },
                        label = { Text("Contexte") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Priorité de routage", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "Principal", 2 to "Secours 1", 3 to "Secours 2").forEach { (p, label) ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Activer ce profil", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanUrl = baseUrl.trim()
                    if (!cleanUrl.startsWith("https://")) {
                        urlError = "HTTPS obligatoire pour sécuriser vos clés"
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            name = name.trim().ifEmpty { "Fournisseur" },
                            type = type.name,
                            baseUrl = cleanUrl,
                            apiKey = apiKey.trim(),
                            modelId = modelId.trim(),
                            apiFormat = apiFormat.trim().ifEmpty { "chat/completions" },
                            customHeadersJson = headersJson.trim().ifEmpty { "{}" },
                            timeoutSeconds = timeout.toIntOrNull()?.coerceIn(5, 120) ?: 30,
                            maxOutputTokens = maxTokens.toIntOrNull()?.coerceIn(32, 4096) ?: 512,
                            contextLimitTokens = contextLimit.toIntOrNull()?.coerceIn(256, 32768) ?: 2048,
                            priority = priority,
                            enabled = enabled
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_provider_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
