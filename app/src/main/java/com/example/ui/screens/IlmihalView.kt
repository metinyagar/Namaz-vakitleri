package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.IlmihalEntryEntity
import com.example.ilmihal.IlmihalCatalog
import com.example.ui.GuideUiState

@Composable
fun IlmihalView(
    uiState: GuideUiState,
    onSearchChanged: (String) -> Unit,
    onToggleBookmarksOnly: (Boolean) -> Unit,
    onToggleBookmark: (IlmihalEntryEntity) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onOpenReader: (String) -> Unit,
    onCloseReader: () -> Unit,
    onImportPackJson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    val activeEntry = uiState.activeReaderEntry
    if (activeEntry != null && !activeEntry.offlineContent.isNullOrBlank()) {
        IlmihalOfflineReaderView(
            entry = activeEntry,
            fontSizeSp = uiState.readerFontSizeSp,
            onBack = onCloseReader,
            onToggleBookmark = { onToggleBookmark(activeEntry) },
            onAdjustFontSize = onAdjustFontSize,
            onOpenOfficialLink = { openExternalUrl(context, activeEntry.officialUrl) },
            modifier = modifier,
        )
        return
    }

    // Zero-permission SAF JSON pack picker for licensed offline Ilmihal bundles
    val packPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                onImportPackJson(content)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ilmihal_list_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Copyright transparency notice
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.7f)),
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.ilmihal_copyright_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurface,
                )
                OutlinedButton(
                    onClick = { packPickerLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ilmihal_import_pack_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.ilmihal_import_pack_cta))
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChanged,
            placeholder = { Text(stringResource(R.string.ilmihal_search_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ilmihal_search_input"),
        )

        // Filter + Font size toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !uiState.bookmarksOnly,
                    onClick = { onToggleBookmarksOnly(false) },
                    label = { Text("Tümü") },
                )
                FilterChip(
                    selected = uiState.bookmarksOnly,
                    onClick = { onToggleBookmarksOnly(true) },
                    label = { Text("Yer İmleri") },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onAdjustFontSize(-2) },
                    modifier = Modifier.testTag("ilmihal_font_decrease_button"),
                ) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Yazıyı küçült")
                }
                Text(
                    text = "${uiState.readerFontSizeSp}sp",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = { onAdjustFontSize(2) },
                    modifier = Modifier.testTag("ilmihal_font_increase_button"),
                ) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Yazıyı büyüt")
                }
            }
        }

        if (uiState.ilmihalEntries.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            ) {
                Text(
                    text = "Aramanıza veya yer imi filtrenize uygun başlık bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp),
                )
            }
        } else {
            uiState.ilmihalEntries.forEach { entry ->
                IlmihalTopicCard(
                    entry = entry,
                    onToggleBookmark = { onToggleBookmark(entry) },
                    onOpenOfflineReader = { onOpenReader(entry.id) },
                    onOpenOfficialPdf = { openExternalUrl(context, IlmihalCatalog.DIYANET_ILMIHAL_PDF_URL) },
                    onOpenOfficialEbook = { openExternalUrl(context, IlmihalCatalog.DIYANET_ILMIHAL_EBOOK_URL) },
                )
            }
        }
    }
}

@Composable
private fun IlmihalTopicCard(
    entry: IlmihalEntryEntity,
    onToggleBookmark: () -> Unit,
    onOpenOfflineReader: () -> Unit,
    onOpenOfficialPdf: () -> Unit,
    onOpenOfficialEbook: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ilmihal_card_${entry.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "${entry.sourceName} · ${entry.volume} · ${entry.pageRange}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("ilmihal_bookmark_${entry.id}"),
                ) {
                    Icon(
                        imageVector = if (entry.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (entry.isBookmarked) "Yer iminden çıkar" else "Yer imine ekle",
                        tint = if (entry.isBookmarked) colorScheme.primary else colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!entry.offlineContent.isNullOrBlank()) {
                Button(
                    onClick = onOpenOfflineReader,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text("Çevrimdışı Oku")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenOfficialPdf,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp),
                    )
                    Text("Resmî PDF")
                }
                OutlinedButton(
                    onClick = onOpenOfficialEbook,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp),
                    )
                    Text("E-Kitap")
                }
            }
        }
    }
}

@Composable
private fun IlmihalOfflineReaderView(
    entry: IlmihalEntryEntity,
    fontSizeSp: Int,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onOpenOfficialLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ilmihal_offline_reader"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onAdjustFontSize(-2) }) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Yazıyı küçült")
                }
                IconButton(onClick = { onAdjustFontSize(2) }) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Yazıyı büyüt")
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (entry.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Yer imi",
                        tint = if (entry.isBookmarked) colorScheme.primary else colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = entry.title,
            style = MaterialTheme.typography.headlineSmall,
            color = colorScheme.onBackground,
        )

        // Mandatory source, volume, and page citation badge
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colorScheme.primaryContainer.copy(alpha = 0.6f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Kaynak: ${entry.sourceName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "Cilt: ${entry.volume} · Sayfa: ${entry.pageRange}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                )
            }
        }

        Text(
            text = entry.offlineContent.orEmpty(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 8).sp,
            ),
            color = colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedButton(
            onClick = onOpenOfficialLink,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp),
            )
            Text("Resmî Kaynağı Aç")
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
