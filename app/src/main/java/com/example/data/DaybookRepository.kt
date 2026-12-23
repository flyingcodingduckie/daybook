package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val ISO_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

class DaybookRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to save your Daybook.")
        check(uid == expectedUserId) { "Active account changed; please try again." }
        return uid
    }

    private fun sanitizeTags(tags: List<String>): List<String> =
        tags.map { it.trim().take(32) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(10)

    private fun sanitizeChecklist(items: List<ChecklistItem>): List<Map<String, Any>> =
        items.take(50).map { item ->
            mapOf(
                "text" to item.text.trim().take(300),
                "checked" to item.checked
            )
        }

    fun observeEntries(userId: String): Flow<List<JournalEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/entries"
        emitAll(
            db.collection("users").document(uid).collection("entries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JournalEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<JournalEntry> { it.entryDate }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotes(userId: String): Flow<List<Note>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Note::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Note> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveEntry(
        userId: String,
        entryId: String?,
        title: String,
        body: String,
        entryDate: String,
        mood: Mood,
        weather: Weather,
        tags: List<String>,
        starred: Boolean
    ): Result<String> {
        val cleanTitle = title.trim().take(160)
        val cleanBody = body.trim().take(20000)
        val cleanTags = sanitizeTags(tags)
        val wordCount = JournalPrompts.countWords(cleanTitle, cleanBody).coerceIn(0L, 50000L)
        var docPath = "users/$userId/entries"
        val isCreate = entryId.isNullOrBlank()
        return try {
            require(ISO_DATE_REGEX.matches(entryDate)) { "Entry date must be formatted as YYYY-MM-DD." }
            require(cleanTitle.isNotEmpty() || cleanBody.isNotEmpty()) {
                "Write a title or a few words before saving."
            }
            val uid = requireUserId(userId)
            val collection = db.collection("users").document(uid).collection("entries")
            val docRef = if (isCreate) collection.document() else collection.document(entryId)
            docPath = docRef.path

            if (isCreate) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "entryDate" to entryDate,
                    "mood" to mood.name,
                    "weather" to weather.name,
                    "tags" to cleanTags,
                    "starred" to starred,
                    "wordCount" to wordCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "entryDate" to entryDate,
                    "mood" to mood.name,
                    "weather" to weather.name,
                    "tags" to cleanTags,
                    "starred" to starred,
                    "wordCount" to wordCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isCreate) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun toggleEntryStarred(
        userId: String,
        entryId: String,
        starred: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/entries/$entryId"
        return try {
            val uid = requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("entries").document(entryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "starred" to starred,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(userId: String, entryId: String): Result<Unit> {
        var docPath = "users/$userId/entries/$entryId"
        return try {
            val uid = requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("entries").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveNote(
        userId: String,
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
    ): Result<String> {
        val cleanTitle = title.trim().take(160)
        val cleanBody = body.trim().take(20000)
        val cleanFolder = folder.trim().take(40)
        val cleanTags = sanitizeTags(tags)
        val cleanChecklist = if (noteType == NoteType.CHECKLIST) {
            sanitizeChecklist(checklistItems.filter { it.text.isNotBlank() })
        } else {
            emptyList()
        }
        var docPath = "users/$userId/notes"
        val isCreate = noteId.isNullOrBlank()
        return try {
            require(
                cleanTitle.isNotEmpty() || cleanBody.isNotEmpty() || cleanChecklist.isNotEmpty()
            ) {
                "Add a title, note text, or checklist item before saving."
            }
            val uid = requireUserId(userId)
            val collection = db.collection("users").document(uid).collection("notes")
            val docRef = if (isCreate) collection.document() else collection.document(noteId)
            docPath = docRef.path

            if (isCreate) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "noteType" to noteType.name,
                    "checklistItems" to cleanChecklist,
                    "colorTint" to colorTint.name,
                    "folder" to cleanFolder,
                    "tags" to cleanTags,
                    "pinned" to pinned,
                    "archived" to archived,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "noteType" to noteType.name,
                    "checklistItems" to cleanChecklist,
                    "colorTint" to colorTint.name,
                    "folder" to cleanFolder,
                    "tags" to cleanTags,
                    "pinned" to pinned,
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isCreate) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun toggleNotePinned(
        userId: String,
        noteId: String,
        pinned: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleNoteArchived(
        userId: String,
        noteId: String,
        archived: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            val payload = if (archived) {
                mapOf(
                    "archived" to true,
                    "pinned" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "archived" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNoteChecklist(
        userId: String,
        noteId: String,
        items: List<ChecklistItem>
    ): Result<Unit> {
        var docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "checklistItems" to sanitizeChecklist(items),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        var docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
