package com.sarim.khata.ui.insights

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Ledger
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Period
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.TwoColumnHead
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette
import com.sarim.khata.ui.toLedger
import kotlin.math.abs

/** Everything the insights screen computes from the rows it is given. */
data class InsightsState(
    val rows: List<LedgerRow> = emptyList(),
    val period: Period = Period.ALL,
    val isLoading: Boolean = true,
) {
    private val inPeriod: List<LedgerRow>
        get() {
            val range = period.range() ?: return rows
            return rows.filter { it.entry.date in range }
        }

    private val entries get() = inPeriod.map { it.entry.toLedger() }

    val gave: Long get() = entries.filter { it.direction == Direction.GAVE }.sumOf { it.amount }
    val took: Long get() = entries.filter { it.direction == Direction.TOOK }.sumOf { it.amount }
    val net: Long get() = gave - took
    val count: Int get() = entries.size
    val average: Long get() = if (count == 0) 0L else (gave + took) / count
    val largest: LedgerRow? get() = inPeriod.maxByOrNull { it.entry.amount }

    /** Category totals for one direction, biggest first. */
    fun byCategory(direction: Direction): List<Triple<String, Long, Int>> =
        entries.filter { it.direction == direction }
            .groupBy { it.category }
            .map { (key, list) -> Triple(key, list.sumOf { it.amount }, list.size) }
            .sortedByDescending { it.second }

    /** People ranked by absolute balance, biggest first. */
    val topPeople: List<Triple<String, Long, Int>>
        get() = rows.groupBy { it.entry.personId }
            .map { (_, list) ->
                Triple(
                    list.first().personName,
                    list.sumOf { Direction.fromStorage(it.entry.direction).sign * it.entry.amount },
                    list.size,
                )
            }
            .sortedByDescending { abs(it.second) }
            .take(8)

    /** Tags by volume. */
    val topTags: List<Triple<String, Long, Int>>
        get() = entries.flatMap { entry -> entry.tags.map { it to entry.amount } }
            .groupBy { it.first }
            .map { (tag, list) -> Triple(tag, list.sumOf { it.second }, list.size) }
            .sortedByDescending { it.second }
            .take(8)

    /** Entries per day of week, Monday first. */
    val byWeekday: List<Pair<String, Int>>
        get() {
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val counts = IntArray(7)
            entries.forEach { counts[DateUtil.fromEpochDay(it.date).dayOfWeek.value - 1]++ }
            return names.mapIndexed { i, name -> name to counts[i] }
        }

    /** How old the open receivables are, inside the chosen period like every other figure. */
    val receivableAgeing get() = Ledger.ageing(inPeriod.map { it.entry.toLedger() }, Direction.GAVE)
    val payableAgeing get() = Ledger.ageing(inPeriod.map { it.entry.toLedger() }, Direction.TOOK)

    /** The same period one step earlier, for the comparison line. */
    val previousNet: Long?
        get() {
            val range = period.previousRange() ?: return null
            val previous = rows.filter { it.entry.date in range }
            if (previous.isEmpty()) return null
            return previous.sumOf { Direction.fromStorage(it.entry.direction).sign * it.entry.amount }
        }

    val settlementTotal: Long
        get() = entries.filter { it.kind == EntryKind.SETTLEMENT }.sumOf { it.amount }
}

/**
 * The numbers view.
 *
 * Everything is derived from the same rows the ledger shows, so a figure here can
 * always be traced back to individual entries.
 */
@Composable
fun InsightsScreen(
    state: InsightsState,
    settings: AppSettings,
    onPeriodChange: (Period) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Insights",
                meta = "${state.count} ENTRIES · ${state.period.label.uppercase()}",
            )

            if (state.rows.isEmpty()) {
                EmptyNote(
                    title = "Nothing to show yet",
                    body = "Add a few entries and the numbers will appear here.",
                )
                return@Column
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Period.entries.filter { it != Period.CUSTOM }) { period ->
                    Chip(period.label, state.period == period) { onPeriodChange(period) }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                item {
                    TwoColumnHead(
                        gave = state.gave,
                        took = state.took,
                        net = state.net,
                        symbol = settings.currencySymbol,
                        hide = settings.hideAmounts,
                        meta = state.period.label.uppercase(),
                    )
                }

                state.previousNet?.let { previous ->
                    item {
                        val delta = state.net - previous
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .leafBlock(Palette.Accents[2], Palette.Faint, radius = 20.dp, tight = 6.dp)
                                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MonoLabel("PREVIOUS PERIOD", color = Palette.Muted, size = 8)
                            Text(
                                text = "${Money.toCompact(abs(previous))} · ${if (delta >= 0) "+" else "−"}${Money.toCompact(abs(delta))}",
                                fontSize = 14.sp,
                                color = Palette.Ink,
                            )
                        }
                    }
                }

                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatTile("AVERAGE", Money.toCompact(state.average), Palette.Ink, Modifier.weight(1f))
                        StatTile("SETTLED", Money.toCompact(state.settlementTotal), Palette.Violet, Modifier.weight(1f))
                        StatTile("ENTRIES", state.count.toString(), Palette.Ink, Modifier.weight(1f))
                    }
                }

                val gaveCategories = state.byCategory(Direction.GAVE)
                if (gaveCategories.isNotEmpty()) {
                    item { SectionTitle("BY CATEGORY — I GAVE") }
                    items(gaveCategories) { (key, total, count) ->
                        CategoryBar(
                            label = Categories.displayNameFor(key),
                            amount = total,
                            count = count,
                            max = gaveCategories.first().second,
                            color = Palette.Gave,
                            settings = settings,
                        )
                    }
                }

                val tookCategories = state.byCategory(Direction.TOOK)
                if (tookCategories.isNotEmpty()) {
                    item { SectionTitle("BY CATEGORY — I TOOK") }
                    items(tookCategories) { (key, total, count) ->
                        CategoryBar(
                            label = Categories.displayNameFor(key),
                            amount = total,
                            count = count,
                            max = tookCategories.first().second,
                            color = Palette.Owed,
                            settings = settings,
                        )
                    }
                }

                item { SectionTitle("PEOPLE BY BALANCE") }
                items(state.topPeople) { (name, net, count) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .leafBlock(
                                tint = when {
                                    net > 0L -> Palette.GaveWash
                                    net < 0L -> Palette.OwedWash
                                    else -> Palette.Accents[2]
                                },
                                spine = when {
                                    net > 0L -> Palette.Gave
                                    net < 0L -> Palette.Owed
                                    else -> Palette.Faint
                                },
                                radius = 18.dp,
                                tight = 6.dp,
                            )
                            .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontSize = 15.sp, color = Palette.Ink)
                            MonoLabel("$count ENTRIES", color = Palette.Muted, size = 7)
                        }
                        Text(
                            text = if (net == 0L) "settled" else "${if (net > 0L) "+" else "−"}${Money.toCompact(abs(net))}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = when {
                                net > 0L -> Palette.Gave
                                net < 0L -> Palette.Owed
                                else -> Palette.Settled
                            },
                        )
                    }
                }

                if (state.topTags.isNotEmpty()) {
                    item { SectionTitle("MOST USED TAGS") }
                    items(state.topTags) { (tag, total, count) ->
                        KeyValueLine(tag, "${Money.toCompact(total)} · $count")
                    }
                }

                item { SectionTitle("HOW OLD THE OPEN AMOUNTS ARE") }
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 22.dp, tight = 6.dp)
                            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                    ) {
                        MonoLabel("THEY OWE YOU", color = Palette.Gave, size = 8)
                        Spacer(Modifier.height(6.dp))
                        KeyValueLine("0–7 days", Money.toCompact(state.receivableAgeing.current))
                        KeyValueLine("8–30 days", Money.toCompact(state.receivableAgeing.days8to30))
                        KeyValueLine("31–90 days", Money.toCompact(state.receivableAgeing.days31to90))
                        KeyValueLine("90+ days", Money.toCompact(state.receivableAgeing.daysOver90))
                        Spacer(Modifier.height(12.dp))
                        MonoLabel("YOU OWE THEM", color = Palette.Owed, size = 8)
                        Spacer(Modifier.height(6.dp))
                        KeyValueLine("0–7 days", Money.toCompact(state.payableAgeing.current))
                        KeyValueLine("8–30 days", Money.toCompact(state.payableAgeing.days8to30))
                        KeyValueLine("31–90 days", Money.toCompact(state.payableAgeing.days31to90))
                        KeyValueLine("90+ days", Money.toCompact(state.payableAgeing.daysOver90))
                    }
                }

                item { SectionTitle("ENTRIES BY WEEKDAY") }
                item {
                    val max = state.byWeekday.maxOfOrNull { it.second } ?: 1
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 22.dp, tight = 6.dp)
                            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                    ) {
                        state.byWeekday.forEach { (day, count) ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(day, fontSize = 12.sp, color = Palette.Muted, modifier = Modifier.width(44.dp))
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Palette.Faint.copy(alpha = 0.25f))
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(if (max == 0) 0f else count.toFloat() / max)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Palette.Ink)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(count.toString(), fontSize = 12.sp, color = Palette.Ink)
                            }
                        }
                    }
                }

                state.largest?.let { row ->
                    item { SectionTitle("LARGEST SINGLE ENTRY") }
                    item {
                        KeyValueLine(
                            "${row.personName} · ${DateUtil.formatShort(row.entry.date)}",
                            "${Money.toCompact(row.entry.amount)} ${if (row.entry.direction == Direction.GAVE.storage) "gave" else "took"}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHighest
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .leafBlock(Palette.Accents[2], color, radius = 18.dp, tight = 6.dp)
            .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        MonoLabel(label, color = Palette.Muted, size = 7)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
private fun SectionTitle(text: String) {
    MonoLabel(
        text = text,
        color = Palette.Muted,
        size = 8,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun CategoryBar(
    label: String,
    amount: Long,
    count: Int,
    max: Long,
    color: Color,
    settings: AppSettings,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, fontSize = 14.sp, color = Palette.Ink)
            Text(
                text = "${settings.currencySymbol} ${Money.toCompact(amount)} · $count",
                fontSize = 12.sp,
                color = Palette.Muted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Faint.copy(alpha = 0.25f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(if (max <= 0L) 0f else (amount.toFloat() / max).coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun KeyValueLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 13.sp, color = Palette.Muted)
        Text(value, fontSize = 13.sp, color = Palette.Ink)
    }
}
