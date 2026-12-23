package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItem
import com.example.data.JournalPrompts
import com.example.data.Note
import com.example.data.NoteColorTint
import com.example.data.NoteType
import com.example.ui.components.TagPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    existingNote: Note?,
    initialNoteType: NoteType,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    isSaving: Boolean,
    onSave: (
        noteId: String?,
        title: String,
        body: String,
        noteType: NoteType,
        checklistItems: List<ChecklistItem>,
        colorTint: NoteColorTint,
        folder: String,
        tags: List<String>,
        pinned: Boolean,
        archived: Boolean
    ) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    var title by remember(existingNote?.id) { mutableStateOf(existingNote?.title.orEmpty()) }
    var body by remember(existingNote?.id) { mutableStateOf(existingNote?.body.orEmpty()) }
    var noteType by remember(existingNote?.id) {
        mutableStateOf(existingNote?.typeEnum ?: initialNoteType)
    }
    val checklistItems = remember(existingNote?.id) {
        mutableStateListOf<ChecklistItem>().apply {
            val existing = existingNote?.checklistItems.orEmpty()
            if (existing.isNotEmpty()) addAll(existing)
            else if (initialNoteType == NoteType.CHECKLIST) add(ChecklistItem(text = "", checked = false))
        }
    }
    var colorTint by remember(existingNote?.id) {
        mutableStateOf(existingNote?.tintEnum ?: NoteColorTint.CREAM)
    }
    var folder by remember(existingNote?.id) { mutableStateOf(existingNote?.folder.orEmpty()) }
    var customFolder by remember { mutableStateOf("") }
    var pinned by remember(existingNote?.id) { mutableStateOf(existingNote?.pinned ?: false) }
    var archived by remember(existingNote?.id) { mutableStateOf(existingNote?.archived ?: false) }
    val tags = remember(existingNote?.id) {
        mutableStateListOf<String>().apply { addAll(existingNote?.tags.orEmpty()) }
    }
    var newTagInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val pageColor = colorTint.color(isDarkTheme)
    val hasChecklistContent = noteType == NoteType.CHECKLIST && checklistItems.any { it.text.isNotBlank() }
    val canSave = (title.isNotBlank() || body.isNotBlank() || hasChecklistContent) && !isSaving

    BackHandler(onBack = onBack)

    fun addTag() {
        val cleaned = newTagInput.trim().removePrefix("#").take(32)
        if (cleaned.isNotEmpty() && tags.size < 10 && tags.none { it.equals(cleaned, ignoreCase = true) }) {
            tags.add(cleaned)
        }
        newTagInput = ""
    }

    if (showDeleteConfirm && existingNote != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this note?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This note will be permanently deleted from your Daybook.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingNote.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_note_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        // Top bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("note_editor_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = { pinned = !pinned },
                modifier = Modifier.testTag("note_editor_pin")
            ) {
                Icon(
                    imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (pinned) "Unpin note" else "Pin note",
                    tint = if (pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    archived = !archived
                    if (archived) pinned = false
                },
                modifier = Modifier.testTag("note_editor_archive")
            ) {
                Icon(
                    imageVector = if (archived) Icons.Rounded.Unarchive else Icons.Outlined.Archive,
                    contentDescription = if (archived) "Restore note" else "Archive note",
                    tint = if (archived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (existingNote != null) {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("note_editor_delete")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Button(
                onClick = {
                    onSave(
                        existingNote?.id,
                        title,
                        body,
                        noteType,
                        checklistItems.toList(),
                        colorTint,
                        folder.ifBlank { customFolder.trim() },
                        tags.toList(),
                        pinned,
                        archived
                    )
                },
                enabled = canSave,
                shape = CircleShape,
                modifier = Modifier
                    .height(48.dp)
                    .padding(end = 6.dp)
                    .testTag("note_editor_save")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Mode switch: Text note vs Checklist
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NoteType.entries.forEach { type ->
                        val selected = noteType == type
                        FilterChip(
                            selected = selected,
                            onClick = {
                                noteType = type
                                if (type == NoteType.CHECKLIST && checklistItems.isEmpty()) {
                                    checklistItems.add(ChecklistItem(text = "", checked = false))
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (type == NoteType.CHECKLIST) Icons.Rounded.CheckBox else Icons.Rounded.Notes,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("note_type_${type.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title input
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (title.isEmpty()) {
                        Text(
                            text = if (noteType == NoteType.CHECKLIST) "List title…" else "Note title…",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { if (it.length <= 160) title = it },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (noteType == NoteType.TEXT) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        if (body.isEmpty()) {
                            Text(
                                text = "Start writing your note…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        BasicTextField(
                            value = body,
                            onValueChange = { if (it.length <= 20000) body = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("note_body_input")
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        checklistItems.forEachIndexed { idx, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = {
                                        checklistItems[idx] = item.copy(checked = !item.checked)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (item.checked) {
                                            Icons.Rounded.CheckBox
                                        } else {
                                            Icons.Rounded.CheckBoxOutlineBlank
                                        },
                                        contentDescription = if (item.checked) "Uncheck item" else "Check item",
                                        tint = if (item.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { updatedText ->
                                        if (updatedText.length <= 300) {
                                            checklistItems[idx] = item.copy(text = updatedText)
                                        }
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        else MaterialTheme.colorScheme.onBackground,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            if (idx == checklistItems.lastIndex && checklistItems.size < 50) {
                                                checklistItems.add(ChecklistItem(text = "", checked = false))
                                            }
                                        }
                                    ),
                                    decorationBox = { inner ->
                                        Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                            if (item.text.isEmpty()) {
                                                Text(
                                                    text = "List item…",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("checklist_item_input_$idx")
                                )
                                IconButton(
                                    onClick = { checklistItems.removeAt(idx) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove item",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (checklistItems.size < 50) {
                            TextButton(
                                onClick = { checklistItems.add(ChecklistItem(text = "", checked = false)) },
                                modifier = Modifier.testTag("add_checklist_item_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add item")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(16.dp))

                // Paper tint selector
                Text(
                    text = "PAPER TINT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NoteColorTint.entries.forEach { tint ->
                        val selected = colorTint == tint
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(tint.color(isDarkTheme))
                                .clickable { colorTint = tint }
                                .testTag("tint_${tint.name.lowercase()}")
                        ) {
                            Surface(
                                color = tint.color(isDarkTheme),
                                shape = CircleShape,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (selected) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "${tint.label} selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Folder selector
                Text(
                    text = "FOLDER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = folder.isEmpty() && customFolder.isEmpty(),
                        onClick = {
                            folder = ""
                            customFolder = ""
                        },
                        label = { Text("None") }
                    )
                    JournalPrompts.defaultFolders.forEach { option ->
                        FilterChip(
                            selected = folder.equals(option, ignoreCase = true),
                            onClick = {
                                folder = option
                                customFolder = ""
                            },
                            label = { Text(option) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tags
                Text(
                    text = "TAGS (${tags.size}/10)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        tags.forEach { tag ->
                            TagPill(tag = tag, onRemove = { tags.remove(tag) })
                        }
                    }
                }
                if (tags.size < 10) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp)
                        ) {
                            BasicTextField(
                                value = newTagInput,
                                onValueChange = { if (it.length <= 32) newTagInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addTag() }),
                                decorationBox = { inner ->
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        if (newTagInput.isEmpty()) {
                                            Text(
                                                text = "Add a tag…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("note_tag_input")
                            )
                            IconButton(
                                onClick = { addTag() },
                                enabled = newTagInput.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add tag",
                                    tint = if (newTagInput.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
