package com.sarim.khata.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.data.Json
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/** One search hit, already resolved to what the row shows. */
data class SearchHit(
    val entry: EntryEntity,
    val personName: String,
    /** Where the match was found, so the row can say why it is here. */
    val matchedOn: String,
)

/**
 * One search box over the whole book.
 *
 * Every word must match somewhere, and the row says which field it matched on - a hit
 * you cannot explain looks like a bug.
 */
@Composable
fun SearchScreen(
    entries: List<EntryEntity>,
    people: List<PersonEntity>,
    settings: com.sarim.khata.data.AppSettings,
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val names = remember(people) { people.associate { it.id to it.name } }

    val hits = remember(entries, query, names) {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return@remember emptyList()
        entries.mapNotNull { entry ->
            val name = names[entry.personId].orEmpty()
            val tags = Json.decodeList(entry.tags).joinToString(" ")
            val category = Categories.displayNameFor(entry.category)
            val amount = Money.toPlain(entry.amount)
            val haystack = "$name ${entry.note} $tags $category $amount".lowercase()
            if (!words.all { haystack.contains(it) }) return@mapNotNull null
            // Say where it matched, preferring the most specific field.
            val matchedOn = when {
                name.lowercase().contains(words.first()) -> "name"
                entry.note.lowercase().contains(words.first()) -> "note"
                tags.lowercase().contains(words.first()) -> "tag"
                category.lowercase().contains(words.first()) -> "category"
                else -> "amount"
            }
            SearchHit(entry, name, matchedOn)
        }.sortedByDescending { it.entry.date }
    }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Search",
            meta = if (query.isBlank()) {
                "${entries.size} ENTRIES TO SEARCH"
            } else {
                "${hits.size} MATCH${if (hits.size == 1) "" else "ES"}"
            },
            actionLabel = "BACK",
            onAction = onBack,
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(50.dp)
                .leafBlock(Palette.Accents[2], Palette.Faint, radius = 25.dp, tight = 6.dp)
                .padding(start = 20.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = Palette.Faint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, color = Palette.Ink),
                cursorBrush = SolidColor(Palette.Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text("name, note, tag, category, amount", fontSize = 14.sp, color = Palette.Faint)
                    }
                    inner()
                },
            )
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Clear the search",
                    tint = Palette.Ink,
                    modifier = Modifier.size(18.dp).clickable { query = "" },
                )
            }
        }

        when {
            query.isBlank() -> EmptyNote(
                title = "Type to search everything",
                body = "Every entry in the book, across all people, is searched at once.",
            )
            hits.isEmpty() -> EmptyNote(
                title = "Nothing matched",
                body = "Try fewer words, or part of a name.",
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(hits, key = { it.entry.id }) { hit ->
                    val direction = Direction.fromStorage(hit.entry.direction)
                    val gave = direction == Direction.GAVE
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .leafBlock(
                                if (gave) Palette.GaveWash else Palette.OwedWash,
                                if (gave) Palette.Gave else Palette.Owed,
                                radius = 20.dp,
                                tight = 6.dp,
                            )
                            .clickable { onOpenPerson(hit.entry.personId) }
                            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(hit.personName, 0, size = 32.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = hit.personName.ifBlank { "unknown" },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            MonoLabel(
                                text = buildString {
                                    append(if (gave) "I GAVE" else "I TOOK")
                                    append(" · ")
                                    append(DateUtil.formatShort(hit.entry.date).uppercase())
                                    append(" · ")
                                    append(Categories.displayNameFor(hit.entry.category).uppercase())
                                    append(" · MATCHED ON ")
                                    append(hit.matchedOn.uppercase())
                                },
                                color = Palette.Muted,
                                size = 7,
                            )
                            val note = hit.entry.note.ifBlank {
                                Json.decodeList(hit.entry.tags).joinToString(", ")
                            }
                            if (note.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = note,
                                    fontSize = 12.sp,
                                    color = Palette.Muted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (settings.hideAmounts) "••••" else Money.toCompact(hit.entry.amount),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            color = if (gave) Palette.Gave else Palette.Owed,
                        )
                    }
                }
            }
        }
    }
}

