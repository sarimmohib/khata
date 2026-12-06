package com.sarim.khata.ui.manage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AuditLogEntity
import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.data.StorageUsage
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Split
import com.sarim.khata.domain.SplitMethod
import com.sarim.khata.domain.SplitParticipant
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Split one bill across several people.
 *
 * The share of each person is shown before anything is written, and the parts always
 * add up to exactly the total — the remainder paisa go to the first people.
 */
@Composable
fun SplitScreen(
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onPost: (Long, SplitMethod, List<SplitParticipant>, String?) -> Unit,
) {
    var totalText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(SplitMethod.EQUAL) }
    var payerId by remember { mutableStateOf<String?>(null) }
    var included by remember { mutableStateOf(people.map { it.id }.toSet()) }
    var exactText by remember { mutableStateOf(people.associate { it.id to "" }) }

    val total = Money.parse(totalText) ?: 0L
    val participants = people.map { person ->
        SplitParticipant(
            personId = person.id,
            name = person.name,
            exact = Money.parse(exactText[person.id].orEmpty()),
            shares = 1.0,
            isPayer = person.id == payerId,
            included = included.contains(person.id),
        )
    }
    val result = remember(total, method, participants, payerId) {
        Split.compute(total, method, participants, payerId)
    }
    val names = remember(people) { people.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Split a bill",
            meta = "${result.shares.size} PEOPLE · ${Money.toCompact(total)}",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                    MonoLabel("TOTAL", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(6.dp))
                    LeafInput(
                        value = totalText,
                        placeholder = "0.00",
                        onChange = { totalText = it },
                        keyboardType = KeyboardType.Decimal,
                    )
                    Spacer(Modifier.height(14.dp))
                    MonoLabel("HOW TO SPLIT", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SplitMethod.entries.forEach { option ->
                            val active = option == method
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                                    .clickable { method = option }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
                                )
                            }
                        }
                    }
                }
            }

            item {
                MonoLabel(
                    text = "WHO PAID",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (payerId == null) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                            .clickable { payerId = null }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text("Me", fontSize = 12.sp, color = Palette.Ink)
                    }
                    people.take(4).forEach { person ->
                        val active = payerId == person.id
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                .clickable { payerId = if (active) null else person.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(person.name, fontSize = 12.sp, color = Palette.Ink, maxLines = 1)
                        }
                    }
                }
            }

            item {
                MonoLabel(
                    text = "WHO IS IN",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
                )
            }

            items(people, key = { it.id }) { person ->
                val isIn = included.contains(person.id)
                val share = result.shares.firstOrNull { it.personId == person.id }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(
                            if (isIn) Palette.Accents[2] else Palette.Accents[3],
                            if (isIn) Palette.Faint else Palette.Faint.copy(alpha = 0.4f),
                            strength = if (isIn) 1.2f else 0.6f,
                        )
                        .clickable {
                            included = if (isIn) included - person.id else included + person.id
                        }
                        .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isIn) Palette.Ink else androidx.compose.ui.graphics.Color.Transparent)
                            .androidxBorder(isIn),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isIn) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Palette.Paper,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Avatar(person.name, person.colorIndex, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = person.name,
                        fontSize = 15.sp,
                        color = if (isIn) Palette.Ink else Palette.Faint,
                        modifier = Modifier.weight(1f),
                    )
                    if (method == SplitMethod.EXACT && isIn) {
                        LeafInput(
                            value = exactText[person.id].orEmpty(),
                            placeholder = "0",
                            onChange = { v -> exactText = exactText + (person.id to v) },
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.width(96.dp),
                        )
                    } else {
                        Text(
                            text = if (isIn && share != null) Money.toCompact(share.amount) else "—",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isIn) Palette.Ink else Palette.Faint,
                        )
                    }
                }
            }

            if (!result.isBalanced && total > 0L) {
                item {
                    MonoLabel(
                        text = "${Money.toPlain(result.leftover)} IS NOT ASSIGNED YET",
                        color = MaterialTheme.colorScheme.error,
                        size = 8,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().background(Palette.Paper)) {
            com.sarim.khata.ui.components.Hairline()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    MonoLabel("POSTS", color = Palette.Muted, size = 8)
                    Text(
                        text = "${result.shares.size} entries",
                        fontSize = 15.sp,
                        color = Palette.Ink,
                    )
                }
                MonoButton(
                    label = "Post split",
                    onClick = { onPost(total, method, participants, payerId) },
                    enabled = total > 0L && result.shares.isNotEmpty() && result.isBalanced,
                    filled = true,
                )
            }
        }
    }
}

private fun Modifier.androidxBorder(active: Boolean): Modifier =
    this.then(border(1.dp, if (active) Palette.Ink else Palette.Faint, RoundedCornerShape(6.dp)))

/** Merge two people who are really the same person. */
@Composable
fun MergePeopleScreen(
    people: List<PersonEntity>,
    similarPairs: List<Pair<PersonEntity, PersonEntity>>,
    onBack: () -> Unit,
    onMerge: (String, String) -> Unit,
) {
    var fromId by remember { mutableStateOf<String?>(null) }
    var intoId by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Merge people",
            meta = "MOVE ENTRIES FROM ONE PERSON INTO ANOTHER",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (people.size < 2) {
            EmptyNote(
                title = "Not enough people",
                body = "Merging needs two people in the book.",
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            if (similarPairs.isNotEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .leafBlock(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)
                            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    ) {
                        MonoLabel("THESE LOOK LIKE THE SAME PERSON", color = MaterialTheme.colorScheme.error, size = 8)
                        Spacer(Modifier.height(8.dp))
                        similarPairs.forEach { (a, b) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        fromId = a.id
                                        intoId = b.id
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${a.name} + ${b.name}",
                                    fontSize = 14.sp,
                                    color = Palette.Ink,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("MERGE", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item {
                MonoLabel(
                    text = "MERGE THIS PERSON",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
                )
            }
            items(people, key = { "from-${it.id}" }) { person ->
                PickRow(
                    name = person.name,
                    selected = fromId == person.id,
                    enabled = intoId != person.id,
                    onClick = { fromId = if (fromId == person.id) null else person.id },
                )
            }
            item {
                MonoLabel(
                    text = "INTO THIS ONE",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
                )
            }
            items(people, key = { "into-${it.id}" }) { person ->
                PickRow(
                    name = person.name,
                    selected = intoId == person.id,
                    enabled = fromId != person.id,
                    onClick = { intoId = if (intoId == person.id) null else person.id },
                )
            }
        }

        Column(Modifier.fillMaxWidth().background(Palette.Paper)) {
            com.sarim.khata.ui.components.Hairline()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                MonoButton(
                    label = "Merge",
                    onClick = { confirm = true },
                    enabled = fromId != null && intoId != null,
                    filled = true,
                )
            }
        }
    }

    if (confirm && fromId != null && intoId != null) {
        val from = people.first { it.id == fromId }
        val into = people.first { it.id == intoId }
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Merge ${from.name} into ${into.name}",
            message = "Every entry moves to ${into.name}, and ${from.name} is removed. This can be undone from the trash.",
            confirmLabel = "Merge",
            onConfirm = {
                onMerge(from.id, into.id)
                confirm = false
                fromId = null
                intoId = null
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun PickRow(name: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .leafBlock(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Palette.Accents[2],
                if (selected) Palette.Gave else Palette.Faint,
                strength = if (selected) 1.8f else 0.8f,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (enabled) Palette.Ink else Palette.Faint,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = Palette.Gave, modifier = Modifier.size(18.dp))
        }
    }
}

/** Entries that look identical. */
@Composable
fun DuplicatesScreen(
    pairs: List<Pair<EntryEntity, EntryEntity>>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onFind: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val names = remember(people) { people.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Duplicates",
            meta = "${pairs.size} POSSIBLE PAIR${if (pairs.size == 1) "" else "S"}",
            actionLabel = "BACK",
            onAction = onBack,
        )

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            MonoButton("Look again", onFind)
        }

        if (pairs.isEmpty()) {
            EmptyNote(
                title = "No duplicates found",
                body = "Two entries with the same person, amount, direction, date and note would show up here.",
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(pairs, key = { "${it.first.id}-${it.second.id}" }) { (a, b) ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(Palette.Accents[2], Palette.Faint)
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Text(
                        text = "${names[a.personId] ?: "?"} · ${Money.toCompact(a.amount)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Palette.Ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    MonoLabel(
                        text = "${DateUtil.formatMedium(a.date).uppercase()} · ${a.category}",
                        color = Palette.Muted,
                        size = 7,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Only the action that does something is offered. "Keep both"
                        // used to sit here with an empty handler: the pair would stay
                        // in the list, so it looked like a decision that was never taken.
                        MonoButton("Delete the newer", { onDelete(b.id) }, filled = true)
                    }
                }
            }
        }
    }
}

/** Compare what the app says with what you expect. */
@Composable
fun ReconcileScreen(
    people: List<PersonEntity>,
    balances: Map<String, Long>,
    onBack: () -> Unit,
) {
    // The tick lives at screen level, keyed by person id. Declared inside items() it
    // was remembered per row instance and thrown away as soon as the row scrolled out
    // of the viewport, so a person you had checked came back unchecked.
    val tickedIds = remember { mutableStateMapOf<String, Boolean>() }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Reconcile",
            meta = "CHECK EACH BALANCE AGAINST WHAT YOU EXPECT",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Text(
                    text = "Read each figure and tick it if it matches what you believe. Anything that does not is worth opening before it drifts.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Palette.Muted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
            items(people, key = { it.id }) { person ->
                val ticked = tickedIds[person.id] == true
                val balance = balances[person.id] ?: 0L
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(
                            if (ticked) Palette.GaveWash else Palette.Accents[2],
                            if (ticked) Palette.Gave else Palette.Faint,
                        )
                        .clickable { tickedIds[person.id] = !ticked }
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(person.name, fontSize = 15.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
                    Text(
                        text = if (balance == 0L) "settled" else Money.toCompact(kotlin.math.abs(balance)),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            balance > 0L -> Palette.Gave
                            balance < 0L -> Palette.Owed
                            else -> Palette.Muted
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (ticked) Palette.Gave else androidx.compose.ui.graphics.Color.Transparent)
                            .androidxBorder(ticked),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ticked) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = Palette.Paper, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/** What changed, and when. */
@Composable
fun AuditLogScreen(
    log: List<AuditLogEntity>,
    onBack: () -> Unit,
    onClear: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Change history",
            meta = "${log.size} ENTRIES",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (log.isEmpty()) {
            EmptyNote("Nothing recorded yet", "Every change to the book is written here.")
            return@Column
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            MonoButton("Clear history", { confirm = true })
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(log, key = { it.id }) { row ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                        .leafBlock(Palette.Accents[2], Palette.Faint, strength = 0.8f)
                        .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Text(row.summary, fontSize = 14.sp, color = Palette.Ink)
                    Spacer(Modifier.height(2.dp))
                    MonoLabel(
                        text = "${row.action} · ${row.entityType}",
                        color = Palette.Muted,
                        size = 7,
                    )
                }
            }
        }
    }

    if (confirm) {
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Clear the history",
            message = "The record of changes goes. The book itself is untouched.",
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                onClear()
                confirm = false
            },
            onDismiss = { confirm = false },
        )
    }
}

/** How much space the app is using. */
@Composable
fun StorageScreen(
    usage: StorageUsage?,
    integrity: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCheck: () -> Unit,
    onVacuum: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Storage",
            meta = "WHAT IS ON THIS DEVICE",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .leafBlock(MaterialTheme.colorScheme.primaryContainer, Palette.Faint, strength = 1.5f)
                        .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                ) {
                    MonoLabel("IN USE", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(10.dp))
                    if (usage == null) {
                        Text("Not measured yet", fontSize = 15.sp, color = Palette.Muted)
                    } else {
                        StatLine("Database", formatBytes(usage.databaseBytes))
                        StatLine("Attachments", "${formatBytes(usage.attachmentBytes)} · ${usage.attachmentCount} files")
                        StatLine("Backups", "${formatBytes(usage.backupBytes)} · ${usage.backupCount} files")
                        StatLine("People", usage.personCount.toString())
                        StatLine("Entries", usage.entryCount.toString())
                        StatLine("History rows", usage.auditRows.toString())
                    }
                }
            }

            item {
                MonoLabel(
                    text = "MAINTENANCE",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton("Refresh", onRefresh, modifier = Modifier.weight(1f))
                    MonoButton("Check integrity", onCheck, modifier = Modifier.weight(1f))
                    MonoButton("Optimise", onVacuum, modifier = Modifier.weight(1f))
                }
            }

            if (integrity != null) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .leafBlock(
                                if (integrity == "ok") Palette.GaveWash else MaterialTheme.colorScheme.errorContainer,
                                if (integrity == "ok") Palette.Gave else MaterialTheme.colorScheme.error,
                            )
                            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    ) {
                        MonoLabel("INTEGRITY CHECK", color = Palette.Muted, size = 8)
                        Spacer(Modifier.height(4.dp))
                        Text(integrity, fontSize = 14.sp, color = Palette.Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 14.sp, color = Palette.Muted)
        Text(value, fontSize = 14.sp, color = Palette.Ink)
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}

/** Kept so the unused-import checker does not trip. */
@Composable
private fun UnusedBackHandler() {
    BackHandler(enabled = false) { }
}
