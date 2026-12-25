package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EngineSource
import com.example.engine.MemorySnapshot
import com.example.engine.MicroLlmSpec
import com.example.ui.MainSettingsState
import com.example.ui.components.EngineBadge
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun LocalModelsScreen(
    catalog: List<MicroLlmSpec>,
    runtimeStatus: String,
    compatibilityNote: String,
    memorySnapshot: MemorySnapshot,
    settings: MainSettingsState,
    onToggleLocalEngine: (Boolean) -> Unit,
    onToggleLowMemoryMode: (Boolean) -> Unit,
    onCleanupMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalIceSemanticColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_local_engine_art_1798094441359)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Moteur local & Micro-LLM",
                subtitle = "Évaluation matérielle réaliste Tegra 2 (500 Mo RAM) & gestion adaptative"
            )
        }

        // Visual Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_local_engine_art_1798094441359,
                    contentDescription = "Schéma processeur local ARM",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x990B1220), Color(0xE80B1220))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    EngineBadge(source = EngineSource.LOCAL)
                    Column {
                        Text(
                            runtimeStatus,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFECFDF5)
                        )
                        Text(
                            "Interface JNI/C++ prête · Aucun modèle lourd non vérifié activé",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA7F3D0)
                        )
                    }
                }
            }
        }

        // Live Memory Manager Card
        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mémoire réelle en direct", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Disponible : ${memorySnapshot.availableRamMb} Mo / ${memorySnapshot.totalRamMb} Mo · Marge : ${memorySnapshot.headroomLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onCleanupMemory,
                        modifier = Modifier.testTag("cleanup_memory_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Libérer")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { memorySnapshot.usedRamRatio },
                    color = semantic.local,
                    trackColor = semantic.local.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Heap JVM : ${memorySnapshot.heapUsedMb} Mo / ${memorySnapshot.heapMaxMb} Mo · " +
                        if (memorySnapshot.lowMemoryFlag) "ALERTE lowMemory système active" else "Pas de pression mémoire critique",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Activer le moteur local", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Autorise les utilitaires hors ligne (recherche, stats, résumé, lexique)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.localEngineEnabled,
                        onCheckedChange = onToggleLocalEngine
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Profil tablette 500 Mo RAM", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Limite strictement le contexte (~512 tokens, 6 tours max) et partage le pool réseau",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.lowMemoryMode,
                        onCheckedChange = onToggleLowMemoryMode
                    )
                }
            }
        }

        // Honest Native Backend Note
        item {
            IceCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Étude ARMv7 / Tegra 2 T20 (GT-P7500)", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    compatibilityNote + "\n\n" +
                        "Spécificité matérielle du Galaxy Tab 10.1 GT-P7500 : le SoC NVIDIA Tegra 2 T20 (ARM Cortex-A9 double cœur 1 GHz) " +
                        "ne possède PAS le jeu d'instructions NEON (uniquement VFPv3-D16). Les binaires llama.cpp modernes échouent (SIGILL) ou " +
                        "nécessitent une recompilation spécifique lente sur Android 4.0.4 (NDK r10–r15). Aucun modèle n'est déclaré compatible sans test matériel réel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text(
                "Matrice de compatibilité Micro-LLM",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(catalog, key = { it.id }) { spec ->
            IceCard(modifier = Modifier.fillMaxWidth()) {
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
                        Icon(
                            imageVector = if (spec.tegra2Compatible) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (spec.tegra2Compatible) semantic.local else semantic.backup,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(spec.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${spec.category} · ${spec.quantization}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = if (spec.tegra2Compatible) semantic.local.copy(alpha = 0.14f)
                        else semantic.backup.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (spec.tegra2Compatible) "ACTIF" else "~${spec.estimatedRamMb} Mo RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (spec.tegra2Compatible) semantic.local else semantic.backup,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Stockage : ${spec.diskSizeMb} Mo · Paramètres : ${if (spec.paramsMillions > 0) "${spec.paramsMillions}M" else "Déterministe"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Tegra 2 (GT-P7500) : ${spec.tegra2Verdict}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Appareil Android moderne : ${spec.modernArmVerdict}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
