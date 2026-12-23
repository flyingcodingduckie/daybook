package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Block
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.MoodCalm
import com.example.ui.theme.MoodEnergized
import com.example.ui.theme.MoodGrateful
import com.example.ui.theme.MoodHeavy
import com.example.ui.theme.MoodRadiant
import com.example.ui.theme.MoodReflective
import com.example.ui.theme.NoteTintClay
import com.example.ui.theme.NoteTintClayDark
import com.example.ui.theme.NoteTintCream
import com.example.ui.theme.NoteTintCreamDark
import com.example.ui.theme.NoteTintOchre
import com.example.ui.theme.NoteTintOchreDark
import com.example.ui.theme.NoteTintSage
import com.example.ui.theme.NoteTintSageDark
import com.example.ui.theme.NoteTintSlate
import com.example.ui.theme.NoteTintSlateDark
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Mood(
    val label: String,
    val color: Color,
    val icon: ImageVector
) {
    RADIANT("Radiant", MoodRadiant, Icons.Rounded.AutoAwesome),
    CALM("Calm", MoodCalm, Icons.Rounded.Spa),
    GRATEFUL("Grateful", MoodGrateful, Icons.Rounded.Favorite),
    REFLECTIVE("Reflective", MoodReflective, Icons.Rounded.Psychology),
    HEAVY("Heavy", MoodHeavy, Icons.Rounded.Bedtime),
    ENERGIZED("Energized", MoodEnergized, Icons.Rounded.Bolt);

    companion object {
        fun fromRaw(raw: String?): Mood =
            entries.firstOrNull { it.name == raw } ?: CALM
    }
}

enum class Weather(
    val label: String,
    val icon: ImageVector
) {
    NONE("None", Icons.Rounded.Block),
    SUNNY("Sunny", Icons.Rounded.WbSunny),
    CLOUDY("Cloudy", Icons.Rounded.Cloud),
    RAINY("Rainy", Icons.Rounded.Grain),
    WINDY("Windy", Icons.Rounded.Air),
    NIGHT("Clear night", Icons.Rounded.NightsStay);

    companion object {
        fun fromRaw(raw: String?): Weather =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class NoteType(val label: String) {
    TEXT("Note"),
    CHECKLIST("Checklist");

    companion object {
        fun fromRaw(raw: String?): NoteType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class NoteColorTint(
    val label: String,
    val lightColor: Color,
    val darkColor: Color
) {
    CREAM("Cream", NoteTintCream, NoteTintCreamDark),
    SAGE("Sage", NoteTintSage, NoteTintSageDark),
    CLAY("Clay", NoteTintClay, NoteTintClayDark),
    OCHRE("Ochre", NoteTintOchre, NoteTintOchreDark),
    SLATE("Slate", NoteTintSlate, NoteTintSlateDark);

    fun color(darkTheme: Boolean): Color = if (darkTheme) darkColor else lightColor

    companion object {
        fun fromRaw(raw: String?): NoteColorTint =
            entries.firstOrNull { it.name == raw } ?: CREAM
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Parchment"),
    DARK("Walnut");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    val text: String = "",
    val checked: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val entryDate: String = "",
    val mood: String = Mood.CALM.name,
    val weather: String = Weather.NONE.name,
    val tags: List<String> = emptyList(),
    val starred: Boolean = false,
    val wordCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val moodEnum: Mood get() = Mood.fromRaw(mood)
    val weatherEnum: Weather get() = Weather.fromRaw(weather)
}

@Keep
@IgnoreExtraProperties
data class Note(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val noteType: String = NoteType.TEXT.name,
    val checklistItems: List<ChecklistItem> = emptyList(),
    val colorTint: String = NoteColorTint.CREAM.name,
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: NoteType get() = NoteType.fromRaw(noteType)
    val tintEnum: NoteColorTint get() = NoteColorTint.fromRaw(colorTint)
}

object JournalPrompts {
    val dailyPrompts = listOf(
        "What small detail from today do you want to remember a year from now?",
        "What gave you energy today, and what quietly drained it?",
        "Describe one conversation or moment that shifted your perspective.",
        "If today had a title and a weather report, what would they be?",
        "What are three ordinary things you are genuinely grateful for right now?",
        "What is weighing on your mind that you can safely set down until tomorrow?",
        "What did you learn about yourself over the past week?",
        "Write a short note of encouragement to yourself six months from now.",
        "Where did you notice unexpected beauty or calm today?",
        "What boundary or habit helped you show up as your best self?"
    )

    val defaultFolders = listOf("Personal", "Ideas", "Reading", "Work")

    fun promptForDayOfYear(dayOfYear: Int): String =
        dailyPrompts[dayOfYear.mod(dailyPrompts.size)]

    fun countWords(title: String, body: String): Long {
        val combined = "$title $body".trim()
        if (combined.isEmpty()) return 0L
        return combined.split(Regex("\\s+")).count { it.isNotBlank() }.toLong()
    }
}
