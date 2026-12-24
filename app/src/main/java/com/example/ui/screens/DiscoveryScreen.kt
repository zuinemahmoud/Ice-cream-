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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DiscoveredModelEntity
import com.example.data.local.ProviderEntity
import com.example.ui.DiscoveryUiState
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun DiscoveryScreen(
    providers: List<ProviderEntity>,
    allModels: List<DiscoveredModelEntity>,
    state: DiscoveryUiState,
    onSelectProvider: (Long) -> Unit,
    onRefreshModels: () -> Unit,
    onAddManualModel: (Long, String) -> Unit,
    onTestModel: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalIceSemanticColors.current
    val selectedProvider = providers.firstOrNull { it.id == state.selectedProviderId }
        ?: providers.firstOrNull()
    val providerModels = selectedProvider?.let { p ->
        allModels.filter { it.providerId == p.id }
    }.orEmpty()
    var manualModelId by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Découverte automatique des modèles",
                subtitle = "Catalogue /v1/models ou /v1beta/models · Ne suppose jamais qu'un modèle répond sans test réel"
            )
        }

        if (providers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(providers.sortedBy { it.priority }, key = { it.id }) { p ->
                        FilterChip(
                            selected = selectedProvider?.id == p.id,
                            onClick = { onSelectProvider(p.id) },
                            label = { Text("P${p.priority} · ${p.name}", maxLines = 1) }
                        )
                    }
                }
            }
        }

        selectedProvider?.let { provider ->
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = provider.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Endpoint : ${provider.baseUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Dernier modèle vérifié : ${provider.lastVerifiedModel.ifBlank { "aucun" }} · Actif : ${provider.modelId.ifBlank { "non défini" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRefreshModels,
                            enabled = !state.isDiscovering,
                            modifier = Modifier.testTag("refresh_models_button")
                        ) {
                            if (state.isDiscovering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Actualiser catalogue")
                        }
                        if (provider.modelId.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onTestModel(provider.id, provider.modelId) },
                                enabled = state.isTestingModel == null,
                                modifier = Modifier.testTag("test_active_model_button")
                            ) {
                                Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tester actif")
                            }
                        }
                    }

                    if (state.statusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = if (state.isError) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isError) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Manual Model ID addition
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Ajout manuel (Manual Model ID)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualModelId,
                            onValueChange = { manualModelId = it },
                            placeholder = { Text("ex: gemini-2.0-flash / gpt-4o-mini") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_model_input")
                        )
                        Button(
                            onClick = {
                                if (manualModelId.isNotBlank()) {
                                    onAddManualModel(provider.id, manualModelId)
                                    manualModelId = ""
                                }
                            },
                            modifier = Modifier.testTag("add_manual_model_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ajouter")
                        }
                    }
                }
            }

            item {
                Text(
                    "Modèles enregistrés (${providerModels.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (providerModels.isEmpty()) {
                item {
                    IceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Aucun modèle découvert pour ce fournisseur. Actualisez le catalogue ou saisissez un Model ID manuel ci-dessus.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(providerModels, key = { it.id }) { model ->
                    val isTesting = state.isTestingModel == model.modelId
                    val isSelected = provider.modelId == model.modelId
                    IceCard(
                        borderColor = if (model.isVerified) semantic.local.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (model.isVerified) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Vérifié",
                                            tint = semantic.local,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = model.modelId,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append("Source : ${model.source}")
                                        if (model.isVerified) append(" · Vérifié (${model.lastLatencyMs} ms)")
                                        else if (model.lastError.isNotBlank()) append(" · Échec : ${model.lastError.take(50)}")
                                        else append(" · Non testé")
                                        if (isSelected) append(" · ACTIF")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onTestModel(provider.id, model.modelId) },
                                enabled = !isTesting && state.isTestingModel == null
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(if (model.isVerified) "Retester" else "Tester & Activer")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
