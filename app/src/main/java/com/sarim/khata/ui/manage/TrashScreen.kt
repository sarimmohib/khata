package com.sarim.khata.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.Json
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Deleted entries and people.
 *
 * Nothing here is gone yet. A restore puts everything back exactly as it was,
 * including the person an entry belonged to.
 */
@Composable
fun TrashScreen(
    entries: List<EntryEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onRestoreEntry: (String) -> Unit,
    onRestorePerson: (String) -> Unit,
    onPurgeEntry: (String) -> Unit,
    onPurgePerson: (String) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    var confirmEmpty by remember { mutableStateOf(false) }
    val names = remember(people) { people.associate { it.id to it.name } }
    val total = entries.size + people.size

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Trash",
            meta = "$total ITEM${if (total == 1) "" else "S"} · RESTORE OR DELETE FOREVER",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (total == 0) {
            EmptyNote(
                title = "Nothing in the trash",
                body = "Anything you delete lands here first, so a mistake can be undone.",
            )
            return@Column
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            MonoButton("Empty trash", { confirmEmpty = true })
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            if (people.isNotEmpty()) {
                item { SectionLabel("PEOPLE") }
                items(people, key = { "p-${it.id}" }) { person ->
                    TrashRow(
                        title = person.name,
                        detail = "deleted ${DateUtil.formatShort((person.deletedAt ?: 0L) / 86_400_000L)}",
                        onRestore = { onRestorePerson(person.id) },
                        onPurge = { onPurgePerson(person.id) },
                    )
                }
            }
            if (entries.isNotEmpty()) {
                item { SectionLabel("ENTRIES") }
                items(entries, key = { "e-${it.id}" }) { entry ->
                    val direction = Direction.fromStorage(entry.direction)
                    TrashRow(
                        title = "${if (direction == Direction.GAVE) "I gave" else "I took"} " +
                            Money.toCompact(entry.amount),
                        detail = buildString {
                            append(names[entry.personId] ?: "unknown")
                            append(" · ")
                            append(DateUtil.formatShort(entry.date))
                            val note = entry.note.ifBlank { Json.decodeList(entry.tags).joinToString(", ") }
                            if (note.isNotBlank()) {
                                append(" · ")
                                append(note)
                            }
                        },
                        onRestore = { onRestoreEntry(entry.id) },
                        onPurge = { onPurgeEntry(entry.id) },
                    )
                }
            }
        }
    }

    if (confirmEmpty) {
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Empty the trash",
            message = "Everything here will be gone for good. This cannot be undone.",
            confirmLabel = "Empty trash",
            destructive = true,
            onConfirm = {
                confirmEmpty = false
                onEmptyTrash()
            },
            onDismiss = { confirmEmpty = false },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    MonoLabel(
        text = text,
        color = Palette.Muted,
        size = 8,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun TrashRow(
    title: String,
    detail: String,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 20.dp, tight = 6.dp, strength = 0.8f)
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Palette.Faint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onRestore),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Restore,
                contentDescription = "Restore $title",
                tint = Palette.Gave,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onPurge),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Delete $title forever",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
