package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.DiagnosticReport
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun DiagnosticScreen(
    report: DiagnosticReport?,
    isRunning: Boolean,
    onRunDiagnostic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalIceSemanticColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Mode Diagnostic",
                subtitle = "Matériel, Android, CPU, RAM, Wi-Fi, DNS, HTTPS/TLS strict et fournisseurs"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRunDiagnostic,
                    enabled = !isRunning,
                    modifier = Modifier.testTag("run_diagnostic_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (report == null) "Lancer le diagnostic" else "Relancer")
                }

                if (report != null) {
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Rapport diagnostic ICE AI Hybrid")
                                putExtra(Intent.EXTRA_TEXT, report.plainTextReport)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Exporter le rapport texte"))
                        },
                        modifier = Modifier.testTag("export_diagnostic_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exporter rapport")
                    }
                }
            }
        }

        if (report == null && !isRunning) {
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Appuyez sur « Lancer le diagnostic » pour inspecter l'appareil réel, résoudre le DNS, tester la poignée de main TLS/HTTPS stricte (sans jamais désactiver la validation des certificats) et vérifier vos fournisseurs configurés.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (report != null) {
            val grouped = report.items.groupBy { it.category }
            grouped.forEach { (category, list) ->
                item {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(list) { item ->
                    IceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (item.ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                contentDescription = if (item.ok) "OK" else "Alerte",
                                tint = if (item.ok) semantic.local else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    item.value,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.ok) semantic.local else MaterialTheme.colorScheme.error
                                )
                                if (item.detail.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        item.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
