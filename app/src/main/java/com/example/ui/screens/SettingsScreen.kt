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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.RoutingMode
import com.example.ui.MainSettingsState
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThemeSwatchRow
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    settings: MainSettingsState,
    onRoutingModeChange: (RoutingMode) -> Unit,
    onFallbackConsentChange: (Boolean) -> Unit,
    onLocalEngineToggle: (Boolean) -> Unit,
    onLowMemoryToggle: (Boolean) -> Unit,
    onMaxHistoryChange: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onReaderFontSizeChange: (Int) -> Unit = {},
    onShowTranslationChange: (Boolean) -> Unit = {},
    onSaveSystemPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var systemPromptDraft by remember(settings.defaultSystemPrompt) {
        mutableStateOf(settings.defaultSystemPrompt)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Réglages & Routage IA",
                subtitle = "Contrôle du routeur hybride, confidentialité, mémoire et apparence"
            )
        }

        // Engine Routing Mode
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Mode du routeur intelligent", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RoutingMode.entries) { mode ->
                        FilterChip(
                            selected = settings.routingMode == mode,
                            onClick = { onRoutingModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    settings.routingMode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Safety & Consent Toggles
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Confidentialité, secours & mémoire", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))

                SettingSwitchRow(
                    title = "Demander confirmation avant basculement",
                    subtitle = "Évite tout transfert silencieux vers un autre fournisseur (coût / confidentialité).",
                    checked = settings.requireFallbackConsent,
                    onCheckedChange = onFallbackConsentChange
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "Activer le moteur local",
                    subtitle = "Permet les utilitaires hors ligne lorsque le Cloud est indisponible.",
                    checked = settings.localEngineEnabled,
                    onCheckedChange = onLocalEngineToggle
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "Mode mémoire faible (profil 500 Mo RAM)",
                    subtitle = "Plafonne le contexte (~512 tokens) et la sortie (384 tokens) pour prévenir les OOM.",
                    checked = settings.lowMemoryMode,
                    onCheckedChange = onLowMemoryToggle
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Historique envoyé par requête : ${settings.maxHistoryMessages} messages",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.maxHistoryMessages.toFloat(),
                    onValueChange = { onMaxHistoryChange(it.toInt()) },
                    valueRange = 4f..24f,
                    steps = 4
                )
            }
        }

        // Theme Picker (All 7 Themes) & Reader Comfort
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Apparence (${ThemeMode.entries.size} thèmes)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Thème actif : ${settings.themeMode.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                ThemeSwatchRow(selected = settings.themeMode, onSelect = onThemeModeChange)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    "Taille de lecture (Coran, Hadith, Livres) : ${settings.readerFontSizeSp} sp",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.readerFontSizeSp.toFloat(),
                    onValueChange = { onReaderFontSizeChange(it.toInt()) },
                    valueRange = 14f..26f,
                    steps = 5
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingSwitchRow(
                    title = "Afficher la traduction française",
                    subtitle = "Masquez-la pour une lecture concentrée en arabe uniquement.",
                    checked = settings.showTranslation,
                    onCheckedChange = onShowTranslationChange
                )
            }
        }

        // Default System Prompt
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Instructions système par défaut", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = systemPromptDraft,
                    onValueChange = { systemPromptDraft = it },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSaveSystemPrompt(systemPromptDraft) },
                    modifier = Modifier.testTag("save_system_prompt_button")
                ) {
                    Text("Enregistrer")
                }
            }
        }

        // Transparent Platform Compatibility Note
        item {
            IceCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("À propos de la cible Galaxy Tab 10.1 (GT-P7500)", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "• Cet environnement cloud compile une application Android moderne en Kotlin & Jetpack Compose (minSdk 24, TLS 1.2/1.3 natif).\n" +
                        "• Android 4.0.4 (API 15) nécessite un projet Java/XML historique séparé (AGP ancien / OpenSSL 1.0.0) ainsi qu'une passerelle HTTPS personnelle côté serveur pour dialoguer en toute sécurité avec les API OpenAI/Gemini actuelles.\n" +
                        "• Aucune validation de certificat TLS n'est désactivée dans cette application et aucun test physique sur GT-P7500 n'a été effectué ici.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
