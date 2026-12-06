package com.sarim.khata.ui.report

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Period
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette
import kotlin.math.abs

/** Which report is showing. */
enum class ReportKind(val label: String, val blurb: String) {
    MONTHLY("By month", "What moved each month"),
    PERSON("By person", "Who owes what, biggest first"),
    CATEGORY("By category", "Where the money went"),
    TAG("By tag", "What it was for"),
    CASHFLOW("Cash flow", "Given against taken"),
    SETTLEMENTS("Settlements", "How much was actually settled"),
    OVERDUE("Overdue", "What is past its date"),
    SETTLED("Settled", "Who is square"),
}

/**
 * Summaries over a period, with an export.
 *
 * Every figure is computed from the same rows the ledger shows, so a number here can be
 * traced back to entries rather than trusted.
 */
@Composable
fun ReportsScreen(
    entries: List<EntryEntity>,
    people: List<PersonEntity>,
    settings: AppSettings,
    onBack: () -> Unit,
    onExport: (String) -> Unit,
) {
    var kind by remember { mutableStateOf(ReportKind.MONTHLY) }
    var period by remember { mutableStateOf(Period.ALL) }

    val names = remember(people) { people.associate { it.id to it.name } }
    val range = remember(period) { period.range() }
    val rows = remember(entries, range) {
        if (range == null) entries else entries.filter { it.date in range }
    }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Reports",
            meta = "${rows.size} ENTRIES · ${period.label.uppercase()}",
            actionLabel = "BACK",
            onAction = onBack,
        )

        // Period chips.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(Period.THIS_MONTH, Period.THIS_YEAR, Period.ALL).forEach { option ->
                val active = period == option
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable { period = option }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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

        // Which report.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(ReportKind.MONTHLY, ReportKind.PERSON, ReportKind.CATEGORY).forEach { option ->
                val active = kind == option
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable { kind = option }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(ReportKind.TAG, ReportKind.CASHFLOW, ReportKind.OVERDUE).forEach { option ->
                val active = kind == option
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable { kind = option }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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

        Text(
            text = kind.blurb,
            fontSize = 13.sp,
            color = Palette.Muted,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        // Computed outside the lazy scope: `remember` is a composable call and cannot be
        // made from inside the LazyColumn content lambda.
        val lines = remember(rows, kind, names, people, settings) {
            buildLines(kind, rows, names, people, settings)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            if (lines.isEmpty()) {
                item {
                    com.sarim.khata.ui.components.EmptyNote(
                        title = "Nothing in this period",
                        body = "Try a wider period, or add an entry first.",
                    )
                }
            } else {
                items(lines.size) { index ->
                    val line = lines[index]
                    ReportLine(line)
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.Paper)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            MonoButton(
                label = "Export this report",
                onClick = { onExport(kind.label) },
                filled = true,
            )
        }
    }
}

private data class Line(
    val label: String,
    val value: String,
    val tone: Int, // 1 = owed to you, -1 = you owe, 0 = neutral
    val detail: String = "",
)

private fun buildLines(
    kind: ReportKind,
    rows: List<EntryEntity>,
    names: Map<String, String>,
    people: List<PersonEntity>,
    settings: AppSettings,
): List<Line> {
    val symbol = settings.currencySymbol
    fun money(v: Long) = "$symbol ${Money.toGrouped(abs(v))}"
    return when (kind) {
        ReportKind.MONTHLY -> rows
            .filter { EntryKind.fromStorage(it.kind) != EntryKind.NOTE }
            .groupBy { DateUtil.formatYearMonth(DateUtil.fromEpochDay(it.date).year, DateUtil.fromEpochDay(it.date).monthValue) }
            .toSortedMap()
            .map { (month, list) ->
                val gave = list.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount }
                val took = list.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount }
                val net = gave - took
                Line(
                    label = month,
                    value = (if (net >= 0) "+" else "−") + Money.toGrouped(abs(net)),
                    tone = if (net > 0) 1 else if (net < 0) -1 else 0,
                    detail = "gave ${Money.toCompact(gave)} · took ${Money.toCompact(took)}",
                )
            }

        ReportKind.PERSON -> rows
            .groupBy { it.personId }
            .map { (id, list) ->
                val net = list.sumOf {
                    Direction.fromStorage(it.direction).sign * it.amount
                }
                Triple(names[id].orEmpty(), net, list.size)
            }
            .sortedByDescending { abs(it.second) }
            .map { (name, net, count) ->
                Line(
                    label = name.ifBlank { "unknown" },
                    value = if (net == 0L) "settled" else (if (net > 0) "+" else "−") + Money.toGrouped(abs(net)),
                    tone = if (net > 0) 1 else if (net < 0) -1 else 0,
                    detail = "$count entries",
                )
            }

        ReportKind.CATEGORY -> rows
            .groupBy { it.category }
            .map { (key, list) ->
                Triple(Categories.displayNameFor(key), list.sumOf { it.amount }, list.size)
            }
            .sortedByDescending { it.second }
            .map { (name, total, count) ->
                Line(name, money(total), 0, "$count entries")
            }

        ReportKind.TAG -> rows
            .flatMap { entry ->
                com.sarim.khata.data.Json.decodeList(entry.tags).map { it to entry.amount }
            }
            .groupBy { it.first }
            .map { (tag, list) -> Triple(tag, list.sumOf { it.second }, list.size) }
            .sortedByDescending { it.second }
            .map { (tag, total, count) -> Line(tag, money(total), 0, "$count entries") }

        ReportKind.CASHFLOW -> {
            val gave = rows.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount }
            val took = rows.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount }
            listOf(
                Line("I gave", money(gave), 1),
                Line("I took", money(took), -1),
                Line("Net", (if (gave - took >= 0) "+" else "−") + Money.toGrouped(abs(gave - took)),
                    if (gave - took > 0) 1 else if (gave - took < 0) -1 else 0),
            )
        }

        ReportKind.SETTLEMENTS -> {
            val settlements = rows.filter { EntryKind.fromStorage(it.kind) == EntryKind.SETTLEMENT }
            val total = settlements.sumOf { it.amount }
            listOf(
                Line("Settled in this period", money(total), 0, "${settlements.size} settlements"),
            ) + settlements.sortedByDescending { it.date }.take(30).map {
                Line(
                    label = names[it.personId].orEmpty().ifBlank { "unknown" },
                    value = Money.toGrouped(it.amount),
                    tone = 0,
                    detail = DateUtil.formatShort(it.date),
                )
            }
        }

        ReportKind.OVERDUE -> rows
            .filter { it.dueDate != null && DateUtil.isOverdue(it.dueDate) }
            .sortedBy { it.dueDate }
            .map {
                val days = DateUtil.todayEpochDay() - (it.dueDate ?: 0L)
                Line(
                    label = names[it.personId].orEmpty().ifBlank { "unknown" },
                    value = Money.toGrouped(it.amount),
                    tone = -1,
                    detail = "$days days overdue",
                )
            }

        ReportKind.SETTLED -> {
            val byPerson = rows.groupBy { it.personId }
            val settled = people.filter { person ->
                val net = byPerson[person.id]?.sumOf {
                    Direction.fromStorage(it.direction).sign * it.amount
                } ?: 0L
                net == 0L
            }
            settled.map { Line(it.name, "settled", 0, it.note.ifBlank { "" }) }
        }
    }
}

@Composable
private fun ReportLine(line: Line) {
    val spine = when (line.tone) {
        1 -> Palette.Gave
        -1 -> Palette.Owed
        else -> Palette.Faint
    }
    val tint = when (line.tone) {
        1 -> Palette.GaveWash
        -1 -> Palette.OwedWash
        else -> Palette.Accents[2]
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .leafBlock(tint, spine, radius = 18.dp, tight = 6.dp, strength = 0.9f)
            .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(line.label, fontSize = 14.sp, color = Palette.Ink)
            if (line.detail.isNotBlank()) {
                MonoLabel(line.detail.uppercase(), color = Palette.Muted, size = 7)
            }
        }
        Text(
            text = line.value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = when (line.tone) {
                1 -> Palette.Gave
                -1 -> Palette.Owed
                else -> Palette.Ink
            },
        )
    }
}

