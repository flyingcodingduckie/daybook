package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChecklistItem
import com.example.data.DaybookRepository
import com.example.data.JournalEntry
import com.example.data.Mood
import com.example.data.Note
import com.example.data.NoteColorTint
import com.example.data.NoteType
import com.example.data.Weather
import com.example.util.DateUtil
import com.example.util.YearMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class JournalStats(
    val totalEntries: Int = 0,
    val totalWords: Long = 0L,
    val currentStreakDays: Int = 0
)

enum class AppDestination(val route: String) {
    JOURNAL("journal"),
    NOTES("notes"),
    CALENDAR("calendar")
}

class DaybookViewModel(
    private val repository: DaybookRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppDestination.JOURNAL)
    val selectedTab: StateFlow<AppDestination> = _selectedTab.asStateFlow()

    private val _journalSearch = MutableStateFlow("")
    val journalSearch: StateFlow<String> = _journalSearch.asStateFlow()

    private val _selectedMoodFilter = MutableStateFlow<Mood?>(null)
    val selectedMoodFilter: StateFlow<Mood?> = _selectedMoodFilter.asStateFlow()

    private val _starredOnly = MutableStateFlow(false)
    val starredOnly: StateFlow<Boolean> = _starredOnly.asStateFlow()

    private val _notesSearch = MutableStateFlow("")
    val notesSearch: StateFlow<String> = _notesSearch.asStateFlow()

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder: StateFlow<String?> = _selectedFolder.asStateFlow()

    private val _showArchivedNotes = MutableStateFlow(false)
    val showArchivedNotes: StateFlow<Boolean> = _showArchivedNotes.asStateFlow()

    private val _selectedMonth = MutableStateFlow(YearMonthKey.now())
    val selectedMonth: StateFlow<YearMonthKey> = _selectedMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow(DateUtil.todayIso())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val entriesState: StateFlow<UiState<List<JournalEntry>>> =
        repository.observeEntries(currentUserId)
            .map<List<JournalEntry>, UiState<List<JournalEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.localizedMessage ?: "Unable to load journal entries."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val notesState: StateFlow<UiState<List<Note>>> =
        repository.observeNotes(currentUserId)
            .map<List<Note>, UiState<List<Note>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.localizedMessage ?: "Unable to load notes."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val journalStats: StateFlow<JournalStats> = entriesState
        .map { state ->
            val entries = (state as? UiState.Success)?.data ?: return@map JournalStats()
            val uniqueDates = entries.map { it.entryDate }.filter { it.length == 10 }.toSet()
            JournalStats(
                totalEntries = entries.size,
                totalWords = entries.sumOf { it.wordCount },
                currentStreakDays = DateUtil.computeStreak(uniqueDates)
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = JournalStats()
        )

    val filteredEntries: StateFlow<List<JournalEntry>> = combine(
        entriesState,
        _journalSearch,
        _selectedMoodFilter,
        _starredOnly
    ) { state, query, moodFilter, starredOnly ->
        val entries = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val q = query.trim().lowercase(Locale.getDefault())
        entries.filter { entry ->
            val matchesMood = moodFilter == null || entry.moodEnum == moodFilter
            val matchesStarred = !starredOnly || entry.starred
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase(Locale.getDefault()).contains(q) ||
                entry.body.lowercase(Locale.getDefault()).contains(q) ||
                entry.tags.any { it.lowercase(Locale.getDefault()).contains(q) } ||
                entry.entryDate.contains(q)
            matchesMood && matchesStarred && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    val filteredNotes: StateFlow<List<Note>> = combine(
        notesState,
        _notesSearch,
        _selectedFolder,
        _showArchivedNotes
    ) { state, query, folder, showArchived ->
        val notes = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val q = query.trim().lowercase(Locale.getDefault())
        notes.filter { note ->
            val matchesArchive = note.archived == showArchived
            val matchesFolder = folder == null || note.folder.equals(folder, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase(Locale.getDefault()).contains(q) ||
                note.body.lowercase(Locale.getDefault()).contains(q) ||
                note.folder.lowercase(Locale.getDefault()).contains(q) ||
                note.tags.any { it.lowercase(Locale.getDefault()).contains(q) } ||
                note.checklistItems.any { it.text.lowercase(Locale.getDefault()).contains(q) }
            matchesArchive && matchesFolder && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    fun selectTab(tab: AppDestination) {
        _selectedTab.value = tab
    }

    fun updateJournalSearch(value: String) {
        _journalSearch.value = value
    }

    fun selectMoodFilter(mood: Mood?) {
        _selectedMoodFilter.value = if (_selectedMoodFilter.value == mood) null else mood
    }

    fun toggleStarredOnly() {
        _starredOnly.value = !_starredOnly.value
    }

    fun updateNotesSearch(value: String) {
        _notesSearch.value = value
    }

    fun selectFolder(folder: String?) {
        _selectedFolder.value = if (_selectedFolder.value == folder) null else folder
    }

    fun setShowArchivedNotes(showArchived: Boolean) {
        _showArchivedNotes.value = showArchived
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(-1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun selectDate(isoDate: String) {
        _selectedDate.value = isoDate
        _selectedMonth.value = YearMonthKey.fromIso(isoDate)
    }

    fun jumpToToday() {
        val today = DateUtil.todayIso()
        _selectedDate.value = today
        _selectedMonth.value = YearMonthKey.fromIso(today)
    }

    fun saveEntry(
        entryId: String?,
        title: String,
        body: String,
        entryDate: String,
        mood: Mood,
        weather: Weather,
        tags: List<String>,
        starred: Boolean,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveEntry(
                userId = currentUserId,
                entryId = entryId,
                title = title,
                body = body,
                entryDate = entryDate,
                mood = mood,
                weather = weather,
                tags = tags,
                starred = starred
            )
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (entryId == null) "Entry saved to your journal" else "Entry updated")
                onSaved()
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not save entry.")
            }
        }
    }

    fun toggleEntryStarred(entry: JournalEntry) {
        viewModelScope.launch {
            val result = repository.toggleEntryStarred(currentUserId, entry.id, !entry.starred)
            result.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not update bookmark.")
            }
        }
    }

    fun deleteEntry(entryId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteEntry(currentUserId, entryId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Entry deleted")
                onDeleted()
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not delete entry.")
            }
        }
    }

    fun saveNote(
        noteId: String?,
        title: String,
        body: String,
        noteType: NoteType,
        checklistItems: List<ChecklistItem>,
        colorTint: NoteColorTint,
        folder: String,
        tags: List<String>,
        pinned: Boolean,
        archived: Boolean,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveNote(
                userId = currentUserId,
                noteId = noteId,
                title = title,
                body = body,
                noteType = noteType,
                checklistItems = checklistItems,
                colorTint = colorTint,
                folder = folder,
                tags = tags,
                pinned = pinned,
                archived = archived
            )
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (noteId == null) "Note saved" else "Note updated")
                onSaved()
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not save note.")
            }
        }
    }

    fun toggleNotePinned(note: Note) {
        viewModelScope.launch {
            val result = repository.toggleNotePinned(currentUserId, note.id, !note.pinned)
            result.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not update pin state.")
            }
        }
    }

    fun toggleNoteArchived(note: Note) {
        viewModelScope.launch {
            val newArchived = !note.archived
            val result = repository.toggleNoteArchived(currentUserId, note.id, newArchived)
            result.onSuccess {
                _messages.tryEmit(if (newArchived) "Note archived" else "Note restored")
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not update note.")
            }
        }
    }

    fun toggleChecklistItem(note: Note, itemIndex: Int) {
        if (itemIndex !in note.checklistItems.indices) return
        val updated = note.checklistItems.mapIndexed { idx, item ->
            if (idx == itemIndex) item.copy(checked = !item.checked) else item
        }
        viewModelScope.launch {
            val result = repository.updateNoteChecklist(currentUserId, note.id, updated)
            result.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not update checklist.")
            }
        }
    }

    fun deleteNote(noteId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteNote(currentUserId, noteId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Note deleted")
                onDeleted()
            }.onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not delete note.")
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
