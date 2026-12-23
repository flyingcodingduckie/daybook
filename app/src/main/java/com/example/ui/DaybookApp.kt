package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.DaybookRepository
import com.example.data.JournalEntry
import com.example.data.Note
import com.example.data.NoteType
import com.example.data.ThemeMode
import com.example.ui.components.AccountSettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.EntryEditorScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesScreen
import com.example.util.DateUtil
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private sealed interface EditorOverlay {
    data object None : EditorOverlay
    data class Entry(
        val existing: JournalEntry? = null,
        val initialDate: String = DateUtil.todayIso(),
        val initialPrompt: String? = null
    ) : EditorOverlay

    data class NoteEdit(
        val existing: Note? = null,
        val initialType: NoteType = NoteType.TEXT
    ) : EditorOverlay
}

@Composable
fun DaybookApp(
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectTheme: (ThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedDaybook(
                currentUserId = user.uid,
                userName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = user.photoUrl?.toString(),
                themeMode = themeMode,
                isDarkTheme = isDarkTheme,
                onSelectTheme = onSelectTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedDaybook(
    currentUserId: String,
    userName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectTheme: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DaybookViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DaybookViewModel(DaybookRepository(db), currentUserId)
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredEntries.collectAsStateWithLifecycle()
    val stats by viewModel.journalStats.collectAsStateWithLifecycle()
    val journalSearch by viewModel.journalSearch.collectAsStateWithLifecycle()
    val selectedMoodFilter by viewModel.selectedMoodFilter.collectAsStateWithLifecycle()
    val starredOnly by viewModel.starredOnly.collectAsStateWithLifecycle()

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val filteredNotes by viewModel.filteredNotes.collectAsStateWithLifecycle()
    val notesSearch by viewModel.notesSearch.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val showArchivedNotes by viewModel.showArchivedNotes.collectAsStateWithLifecycle()

    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var activeEditor by remember { mutableStateOf<EditorOverlay>(EditorOverlay.None) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showAccountSheet) {
        AccountSettingsSheet(
            displayName = userName,
            email = userEmail,
            photoUrl = userPhotoUrl,
            stats = stats,
            themeMode = themeMode,
            onSelectTheme = onSelectTheme,
            onSignOut = {
                showAccountSheet = false
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    AnimatedContent(
        targetState = activeEditor,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "editor_transition"
    ) { editor ->
        when (editor) {
            is EditorOverlay.Entry -> {
                EntryEditorScreen(
                    existingEntry = editor.existing,
                    initialDate = editor.initialDate,
                    initialPrompt = editor.initialPrompt,
                    isSaving = isSaving,
                    onSave = { entryId, title, body, entryDate, mood, weather, tags, starred ->
                        viewModel.saveEntry(
                            entryId = entryId,
                            title = title,
                            body = body,
                            entryDate = entryDate,
                            mood = mood,
                            weather = weather,
                            tags = tags,
                            starred = starred,
                            onSaved = { activeEditor = EditorOverlay.None }
                        )
                    },
                    onDelete = { entryId ->
                        viewModel.deleteEntry(entryId) {
                            activeEditor = EditorOverlay.None
                        }
                    },
                    onBack = { activeEditor = EditorOverlay.None }
                )
            }

            is EditorOverlay.NoteEdit -> {
                NoteEditorScreen(
                    existingNote = editor.existing,
                    initialNoteType = editor.initialType,
                    isDarkTheme = isDarkTheme,
                    isSaving = isSaving,
                    onSave = { noteId, title, body, noteType, items, tint, folder, tags, pinned, archived ->
                        viewModel.saveNote(
                            noteId = noteId,
                            title = title,
                            body = body,
                            noteType = noteType,
                            checklistItems = items,
                            colorTint = tint,
                            folder = folder,
                            tags = tags,
                            pinned = pinned,
                            archived = archived,
                            onSaved = { activeEditor = EditorOverlay.None }
                        )
                    },
                    onDelete = { noteId ->
                        viewModel.deleteNote(noteId) {
                            activeEditor = EditorOverlay.None
                        }
                    },
                    onBack = { activeEditor = EditorOverlay.None }
                )
            }

            EditorOverlay.None -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp
                                ) {
                                    NavTabItem.entries.forEach { tab ->
                                        val selected = selectedTab == tab.destination
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                showCreateMenu = false
                                                viewModel.selectTab(tab.destination)
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.labelRes),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.destination.route}")
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = showCreateMenu,
                                    enter = fadeIn() + slideInVertically { it / 2 },
                                    exit = fadeOut() + slideOutVertically { it / 2 }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        QuickCreatePill(
                                            icon = Icons.Rounded.EditNote,
                                            label = "Journal entry",
                                            onClick = {
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.Entry(
                                                    initialDate = if (selectedTab == AppDestination.CALENDAR) selectedDate else DateUtil.todayIso()
                                                )
                                            },
                                            testTag = "quick_create_entry"
                                        )
                                        QuickCreatePill(
                                            icon = Icons.Rounded.StickyNote2,
                                            label = "Text note",
                                            onClick = {
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.NoteEdit(initialType = NoteType.TEXT)
                                            },
                                            testTag = "quick_create_note"
                                        )
                                        QuickCreatePill(
                                            icon = Icons.Rounded.CheckBox,
                                            label = "Checklist",
                                            onClick = {
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.NoteEdit(initialType = NoteType.CHECKLIST)
                                            },
                                            testTag = "quick_create_checklist"
                                        )
                                    }
                                }

                                ExtendedFloatingActionButton(
                                    onClick = {
                                        when (selectedTab) {
                                            AppDestination.NOTES -> showCreateMenu = !showCreateMenu
                                            AppDestination.JOURNAL, AppDestination.CALENDAR -> {
                                                showCreateMenu = !showCreateMenu
                                            }
                                        }
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shape = RoundedCornerShape(18.dp),
                                    icon = {
                                        Icon(
                                            imageVector = if (showCreateMenu) Icons.Rounded.Close else Icons.Rounded.Add,
                                            contentDescription = if (showCreateMenu) "Close menu" else "Create"
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = when {
                                                showCreateMenu -> "Close"
                                                selectedTab == AppDestination.NOTES -> "New note"
                                                else -> "Write"
                                            },
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    modifier = Modifier.testTag("main_fab")
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                                ) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    NavTabItem.entries.forEach { tab ->
                                        val selected = selectedTab == tab.destination
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                showCreateMenu = false
                                                viewModel.selectTab(tab.destination)
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            modifier = Modifier.testTag("rail_${tab.destination.route}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (selectedTab) {
                                    AppDestination.JOURNAL -> {
                                        JournalScreen(
                                            entriesState = entriesState,
                                            filteredEntries = filteredEntries,
                                            stats = stats,
                                            searchQuery = journalSearch,
                                            selectedMood = selectedMoodFilter,
                                            starredOnly = starredOnly,
                                            userName = userName,
                                            userPhotoUrl = userPhotoUrl,
                                            onSearchChange = viewModel::updateJournalSearch,
                                            onMoodSelect = viewModel::selectMoodFilter,
                                            onToggleStarredOnly = viewModel::toggleStarredOnly,
                                            onOpenAccount = { showAccountSheet = true },
                                            onNewEntry = { prompt ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.Entry(
                                                    initialDate = DateUtil.todayIso(),
                                                    initialPrompt = prompt
                                                )
                                            },
                                            onEditEntry = { entry ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.Entry(existing = entry)
                                            },
                                            onToggleStar = viewModel::toggleEntryStarred
                                        )
                                    }

                                    AppDestination.NOTES -> {
                                        NotesScreen(
                                            notesState = notesState,
                                            filteredNotes = filteredNotes,
                                            searchQuery = notesSearch,
                                            selectedFolder = selectedFolder,
                                            showArchived = showArchivedNotes,
                                            userName = userName,
                                            userPhotoUrl = userPhotoUrl,
                                            isDarkTheme = isDarkTheme,
                                            onSearchChange = viewModel::updateNotesSearch,
                                            onSelectFolder = viewModel::selectFolder,
                                            onToggleShowArchived = viewModel::setShowArchivedNotes,
                                            onOpenAccount = { showAccountSheet = true },
                                            onNewNote = { type ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.NoteEdit(initialType = type)
                                            },
                                            onEditNote = { note ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.NoteEdit(existing = note)
                                            },
                                            onTogglePin = viewModel::toggleNotePinned,
                                            onToggleArchive = viewModel::toggleNoteArchived,
                                            onToggleChecklistItem = viewModel::toggleChecklistItem
                                        )
                                    }

                                    AppDestination.CALENDAR -> {
                                        CalendarScreen(
                                            entriesState = entriesState,
                                            selectedMonth = selectedMonth,
                                            selectedDate = selectedDate,
                                            userName = userName,
                                            userPhotoUrl = userPhotoUrl,
                                            onPreviousMonth = viewModel::previousMonth,
                                            onNextMonth = viewModel::nextMonth,
                                            onSelectDate = viewModel::selectDate,
                                            onJumpToToday = viewModel::jumpToToday,
                                            onOpenAccount = { showAccountSheet = true },
                                            onWriteForDate = { date ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.Entry(initialDate = date)
                                            },
                                            onEditEntry = { entry ->
                                                showCreateMenu = false
                                                activeEditor = EditorOverlay.Entry(existing = entry)
                                            },
                                            onToggleStar = viewModel::toggleEntryStarred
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
}

private enum class NavTabItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    JOURNAL(
        AppDestination.JOURNAL,
        R.string.nav_journal,
        Icons.Rounded.AutoStories,
        Icons.Outlined.AutoStories
    ),
    NOTES(
        AppDestination.NOTES,
        R.string.nav_notes,
        Icons.Rounded.StickyNote2,
        Icons.Outlined.StickyNote2
    ),
    CALENDAR(
        AppDestination.CALENDAR,
        R.string.nav_calendar,
        Icons.Rounded.CalendarMonth,
        Icons.Outlined.CalendarMonth
    )
}

@Composable
private fun QuickCreatePill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
