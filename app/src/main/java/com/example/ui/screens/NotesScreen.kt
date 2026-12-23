package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.JournalPrompts
import com.example.data.Note
import com.example.data.NoteType
import com.example.ui.UiState
import com.example.ui.components.CompactTagBadge
import com.example.ui.components.EmptyDeskState
import com.example.ui.components.SearchInputBar
import com.example.ui.components.UserAvatarButton
import com.example.util.DateUtil

@Composable
fun NotesScreen(
    notesState: UiState<List<Note>>,
    filteredNotes: List<Note>,
    searchQuery: String,
    selectedFolder: String?,
    showArchived: Boolean,
    userName: String?,
    userPhotoUrl: String?,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onToggleShowArchived: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
    onNewNote: (NoteType) -> Unit,
    onEditNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onToggleArchive: (Note) -> Unit,
    onToggleChecklistItem: (Note, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val folders = remember(allNotes) {
        (JournalPrompts.defaultFolders + allNotes.map { it.folder }.filter { it.isNotBlank() })
            .distinctBy { it.lowercase() }
    }
    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.pinned } }
    val otherNotes = remember(filteredNotes) { filteredNotes.filterNot { it.pinned } }
    val hasActiveFilter = searchQuery.isNotBlank() || selectedFolder != null

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showArchived) "Archived notes" else "Notes",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val countLabel = if (showArchived) {
                            "${allNotes.count { it.archived }} archived"
                        } else {
                            "${allNotes.count { !it.archived }} active notes & lists"
                        }
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onToggleShowArchived(!showArchived) },
                        modifier = Modifier.testTag("toggle_archive_view_button")
                    ) {
                        Icon(
                            imageVector = if (showArchived) Icons.Rounded.Archive else Icons.Outlined.Archive,
                            contentDescription = if (showArchived) "Show active notes" else "Show archived notes",
                            tint = if (showArchived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UserAvatarButton(
                        photoUrl = userPhotoUrl,
                        displayName = userName,
                        onClick = onOpenAccount
                    )
                }
            }

            item(key = "search_and_folders") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchInputBar(
                        query = searchQuery,
                        onQueryChange = onSearchChange,
                        placeholder = "Search notes, lists, or folders…",
                        testTag = "notes_search_input"
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedFolder == null,
                            onClick = { onSelectFolder(null) },
                            label = { Text("All", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("folder_chip_all")
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolder.equals(folder, ignoreCase = true),
                                onClick = { onSelectFolder(folder) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(folder, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("folder_chip_${folder.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (notesState) {
                UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Couldn't load your notes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notesState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (filteredNotes.isEmpty()) {
                        item(key = "empty") {
                            if (hasActiveFilter) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp)
                                ) {
                                    Text(
                                        text = "No matching notes",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(onClick = {
                                        onSearchChange("")
                                        onSelectFolder(null)
                                    }) {
                                        Text("Clear filters")
                                    }
                                }
                            } else if (showArchived) {
                                EmptyDeskState(
                                    title = "Archive is empty",
                                    body = "Notes you archive stay tucked away here for safe keeping without cluttering your desk."
                                )
                            } else {
                                EmptyDeskState(
                                    title = stringResource(R.string.empty_notes_title),
                                    body = stringResource(R.string.empty_notes_body),
                                    actionLabel = stringResource(R.string.new_note),
                                    onAction = { onNewNote(NoteType.TEXT) }
                                )
                            }
                        }
                    } else {
                        if (pinnedNotes.isNotEmpty() && !showArchived) {
                            item(key = "pinned_label") {
                                Text(
                                    text = "PINNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                                )
                            }
                            items(
                                items = pinnedNotes,
                                key = { "pinned_${it.id}" }
                            ) { note ->
                                NoteCard(
                                    note = note,
                                    isDarkTheme = isDarkTheme,
                                    onClick = { onEditNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleArchive = { onToggleArchive(note) },
                                    onToggleChecklistItem = { idx -> onToggleChecklistItem(note, idx) }
                                )
                            }
                        }
                        if (otherNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty() && !showArchived) {
                                item(key = "others_label") {
                                    Text(
                                        text = "OTHERS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp, top = 8.dp)
                                    )
                                }
                            }
                            items(
                                items = otherNotes,
                                key = { it.id }
                            ) { note ->
                                NoteCard(
                                    note = note,
                                    isDarkTheme = isDarkTheme,
                                    onClick = { onEditNote(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleArchive = { onToggleArchive(note) },
                                    onToggleChecklistItem = { idx -> onToggleChecklistItem(note, idx) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: Note,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleChecklistItem: (Int) -> Unit
) {
    val bgColor = note.tintEnum.color(isDarkTheme)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title.ifBlank {
                        if (note.typeEnum == NoteType.CHECKLIST) "Untitled list" else "Untitled note"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!note.archived) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                            tint = if (note.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(onClick = onToggleArchive) {
                    Icon(
                        imageVector = if (note.archived) Icons.Rounded.Unarchive else Icons.Outlined.Archive,
                        contentDescription = if (note.archived) "Restore note" else "Archive note",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (note.typeEnum == NoteType.CHECKLIST && note.checklistItems.isNotEmpty()) {
                val previewItems = note.checklistItems.take(5)
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(end = 12.dp, top = 2.dp, bottom = 6.dp)
                ) {
                    previewItems.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleChecklistItem(idx) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (item.checked) {
                                    Icons.Rounded.CheckBox
                                } else {
                                    Icons.Rounded.CheckBoxOutlineBlank
                                },
                                contentDescription = if (item.checked) "Mark incomplete" else "Mark complete",
                                tint = if (item.checked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.checked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (note.checklistItems.size > previewItems.size) {
                        Text(
                            text = "+${note.checklistItems.size - previewItems.size} more items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 28.dp, top = 2.dp)
                        )
                    }
                }
            } else if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 12.dp, bottom = 10.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 12.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                if (note.folder.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = note.folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                note.tags.take(3).forEach { tag ->
                    CompactTagBadge(tag = tag)
                }
                Text(
                    text = DateUtil.formatRelativeTime(note.updatedAt?.seconds ?: note.createdAt?.seconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
    }
}
