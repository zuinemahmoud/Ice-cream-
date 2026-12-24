package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.EngineSource
import com.example.data.local.MessageEntity
import com.example.engine.LocalAiEngine
import com.example.ui.ModuleTaskState
import com.example.ui.components.EngineBadge
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.containsArabic

@Composable
fun ModulesScreen(
    translatorState: ModuleTaskState,
    writingState: ModuleTaskState,
    offlineSearchResults: List<MessageEntity>,
    localEngine: LocalAiEngine,
    onTranslate: (String, String, String) -> Unit,
    onWriteAssist: (String, String) -> Unit,
    onSearchOfflineHistory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Traducteur", "Rédaction", "Hors ligne")

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> TranslatorTab(translatorState, localEngine, onTranslate)
            1 -> WritingAssistantTab(writingState, localEngine, onWriteAssist)
            else -> OfflineAssistantTab(offlineSearchResults, localEngine, onSearchOfflineHistory)
        }
    }
}

@Composable
private fun TranslatorTab(
    state: ModuleTaskState,
    localEngine: LocalAiEngine,
    onTranslate: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val langs = listOf("Français", "Anglais", "Arabe")
    var sourceLang by remember { mutableStateOf("Français") }
    var targetLang by remember { mutableStateOf("Arabe") }
    var input by remember { mutableStateOf("") }
    val detected = remember(input) { localEngine.detectLanguageHeuristic(input) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Traducteur FR · AR · EN",
                subtitle = "Détection heuristique locale + support complet de l'arabe (RTL)"
            )
        }

        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Langue source", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Auto") + langs) { lang ->
                        FilterChip(
                            selected = sourceLang == lang,
                            onClick = { sourceLang = lang },
                            label = { Text(lang) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Langue cible", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(langs) { lang ->
                        FilterChip(
                            selected = targetLang == lang,
                            onClick = { targetLang = lang },
                            label = { Text(lang) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Texte à traduire") },
                    supportingText = { if (input.isNotBlank()) Text("Détecté : $detected") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onTranslate(input, sourceLang, targetLang) },
                    enabled = input.isNotBlank() && !state.isRunning,
                    modifier = Modifier.testTag("translator_run_button")
                ) {
                    if (state.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Traduire")
                }
            }
        }

        if (state.resultText.isNotBlank()) {
            item {
                val rtl = containsArabic(state.resultText)
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EngineBadge(source = state.engineSource ?: EngineSource.LOCAL, compact = true)
                            Text(
                                state.modelInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            copyText(context, state.resultText)
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copier")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            state.resultText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WritingAssistantTab(
    state: ModuleTaskState,
    localEngine: LocalAiEngine,
    onWriteAssist: (String, String) -> Unit
) {
    val context = LocalContext.current
    val modes = listOf("Rédaction", "Correction", "Reformulation", "Résumé", "Explication")
    var selectedMode by remember { mutableStateOf("Correction") }
    var text by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Assistant de rédaction",
                subtitle = "Rédaction, correction, reformulation, résumé et explication"
            )
        }
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(modes) { m ->
                        FilterChip(
                            selected = selectedMode == m,
                            onClick = { selectedMode = m },
                            label = { Text(m) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texte ou consigne") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("writing_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Longueur : ${text.length} car. (~${(text.length / 4).coerceAtLeast(if (text.isBlank()) 0 else 1)} tokens)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onWriteAssist(text, selectedMode) },
                        enabled = text.isNotBlank() && !state.isRunning,
                        modifier = Modifier.testTag("writing_run_button")
                    ) {
                        if (state.isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exécuter : $selectedMode")
                    }
                    OutlinedButton(
                        onClick = { onWriteAssist(text, "Résumé") },
                        enabled = text.isNotBlank() && !state.isRunning
                    ) {
                        Text("Résumé rapide")
                    }
                }
            }
        }

        if (state.resultText.isNotBlank()) {
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EngineBadge(source = state.engineSource ?: EngineSource.LOCAL, compact = true)
                            Text(
                                state.modelInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { copyText(context, state.resultText) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copier")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        state.resultText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineAssistantTab(
    results: List<MessageEntity>,
    localEngine: LocalAiEngine,
    onSearch: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var textToAnalyze by remember { mutableStateOf("") }
    var localOutput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Assistant hors ligne",
                subtitle = "100 % local · Recherche dans l'historique SQLite et outils texte déterministes"
            )
        }

        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Rechercher dans les messages enregistrés", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Mot-clé…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSearch(query) },
                        modifier = Modifier.testTag("offline_search_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Chercher")
                    }
                }
                if (results.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    results.take(8).forEach { msg ->
                        Text(
                            text = "• [${msg.role}] ${msg.content.replace("\n", " ").take(140)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }

        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Text("Analyse & Résumé extractif local", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = textToAnalyze,
                    onValueChange = { textToAnalyze = it },
                    placeholder = { Text("Collez un texte à analyser sans Internet…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { localOutput = localEngine.analyzeTextStats(textToAnalyze) },
                        enabled = textToAnalyze.isNotBlank()
                    ) {
                        Text("Statistiques")
                    }
                    OutlinedButton(
                        onClick = { localOutput = localEngine.extractiveSummary(textToAnalyze) },
                        enabled = textToAnalyze.isNotBlank()
                    ) {
                        Text("Résumer")
                    }
                }
                if (localOutput.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        localOutput,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("ICE AI", text))
    Toast.makeText(context, "Copié", Toast.LENGTH_SHORT).show()
}
