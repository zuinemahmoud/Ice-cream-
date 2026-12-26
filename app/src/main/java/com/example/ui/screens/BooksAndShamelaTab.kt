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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.data.local.FREE_LIBRARY_PORTALS
import com.example.data.local.LibraryBookEntity
import com.example.ui.LibraryStatusState
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun BooksAndShamelaTab(
    books: List<LibraryBookEntity>,
    status: LibraryStatusState,
    onlyDownloaded: Boolean,
    onSearchBooks: (String) -> Unit,
    onDownloadBook: (LibraryBookEntity) -> Unit,
    onOpenBook: (LibraryBookEntity) -> Unit,
    onDeleteBook: (LibraryBookEntity) -> Unit,
    onImportBookUrl: (String, String) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalIceSemanticColors.current
    var searchQuery by remember { mutableStateOf("shamela islam quran") }
    var customTitle by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }

    val displayed = if (onlyDownloaded) books.filter { it.isDownloaded } else books

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!onlyDownloaded) {
            item {
                SectionHeader(
                    title = "Chamilia (الشاملة) & Bibliothèques gratuites",
                    subtitle = "Recherche et téléchargement direct Archive.org, Gutendex & portails libres"
                )
            }

            // Live search in free digital libraries
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Rechercher des livres gratuits (Archive.org & Gutendex)", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Ex: shamela, tafsir, seerah, histoire…") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("books_search_input")
                        )
                        Button(
                            onClick = { onSearchBooks(searchQuery) },
                            enabled = !status.isSearchingBooks,
                            modifier = Modifier.testTag("books_search_button")
                        ) {
                            if (status.isSearchingBooks) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Chercher")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Importer un lien direct (TXT / HTML / PDF HTTPS)", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            placeholder = { Text("Titre") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            placeholder = { Text("https://…") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedButton(onClick = {
                            if (customUrl.isNotBlank()) {
                                onImportBookUrl(customTitle, customUrl)
                                customTitle = ""
                                customUrl = ""
                            }
                        }) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Importer")
                        }
                    }
                }
            }

            // Free Library Portals (Shamela, Waqfeya, IslamHouse, Hindawi...)
            item {
                Text("Portails de bibliothèques gratuites", style = MaterialTheme.typography.titleMedium)
            }

            items(FREE_LIBRARY_PORTALS, key = { it.url }) { portal ->
                IceCard(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, portal.url.toUri()))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    portal.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(portal.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                portal.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Ouvrir le portail",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            item {
                SectionHeader(
                    title = "Livres téléchargés hors ligne",
                    subtitle = "Lecteur paginé léger (4 Ko/page, adapté à 500 Mo RAM)"
                )
            }
        }

        if (displayed.isNotEmpty()) {
            item {
                Text(
                    "Catalogue & Téléchargements (${displayed.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(displayed, key = { it.id }) { book ->
                val isDownloading = status.downloadingBookId == book.id
                IceCard(modifier = Modifier.fillMaxWidth()) {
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
                                if (book.isDownloaded) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "Hors ligne",
                                        tint = semantic.local,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    book.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                "${book.author} · ${book.sourceLibrary} · ${book.format}" +
                                    if (book.isDownloaded && book.sizeBytes > 0) " (${book.sizeBytes / 1024} Ko)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isDownloading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (status.downloadProgressPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (book.isDownloaded) {
                            Button(onClick = { onOpenBook(book) }) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lire hors ligne")
                            }
                            IconButton(onClick = { onDeleteBook(book) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                            }
                        } else if (book.format == "WEB") {
                            OutlinedButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, book.remoteUrl.toUri()))
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ouvrir")
                            }
                        } else {
                            Button(
                                onClick = { onDownloadBook(book) },
                                enabled = !isDownloading
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Télécharger (${book.format})")
                            }
                        }
                    }
                }
            }
        }
    }
}
