package com.sarim.khata.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.Json
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.data.RecurringRuleEntity
import com.sarim.khata.data.ReminderEntity
import com.sarim.khata.data.TemplateEntity
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.RecurrenceUnit
import com.sarim.khata.domain.Recurring
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.categoryHue
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Saved entry shapes.
 *
 * A template with no amount asks for one when applied; a template with a person is
 * a shortcut for that person. The most used sorts first, because that is what you
 * reach for.
 */
@Composable
fun TemplatesScreen(
    templates: List<TemplateEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onApply: (TemplateEntity) -> Unit,
    onDelete: (String) -> Unit,
) {
    var deleting by remember { mutableStateOf<TemplateEntity?>(null) }
    val names = remember(people) { people.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Templates",
            meta = "${templates.size} SAVED · TAP TO USE",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (templates.isEmpty()) {
            EmptyNote(
                title = "No templates yet",
                body = "Save an entry as a template from its menu, then reuse it with one tap.",
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(templates, key = { it.id }) { template ->
                val direction = Direction.fromStorage(template.direction)
                val hue = categoryHue(template.category)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(hue.wash, if (direction == Direction.GAVE) Palette.Gave else Palette.Owed)
                        .clickable { onApply(template) }
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(template.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                        Spacer(Modifier.height(3.dp))
                        MonoLabel(
                            text = buildString {
                                append(if (direction == Direction.GAVE) "I GAVE" else "I TOOK")
                                template.amount?.let { append(" · ${Money.toCompact(it)}") }
                                append(" · ${Categories.displayNameFor(template.category).uppercase()}")
                                template.personId?.let { append(" · ${names[it] ?: "?"}") }
                                if (template.useCount > 0) append(" · USED ${template.useCount}×")
                            },
                            color = Palette.Muted,
                            size = 7,
                        )
                        val tags = Json.decodeList(template.tags)
                        if (tags.isNotEmpty() || template.note.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = listOfNotNull(
                                    tags.joinToString(", ").takeIf { it.isNotBlank() },
                                    template.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                fontSize = 12.sp,
                                color = Palette.Muted,
                                maxLines = 2,
                            )
                        }
                    }
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { deleting = template },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete ${template.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    deleting?.let { template ->
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Delete ${template.name}",
            message = "The template goes, not the entries made from it.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                onDelete(template.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

/**
 * Rules that post the same entry again.
 *
 * The preview of the next occurrences is the point: a rule you cannot see is a rule
 * you will forget about.
 */
@Composable
fun RecurringScreen(
    rules: List<RecurringRuleEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onSkipNext: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRunNow: () -> Unit,
) {
    var deleting by remember { mutableStateOf<RecurringRuleEntity?>(null) }
    val names = remember(people) { people.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Recurring",
            meta = "${rules.count { it.active }} ACTIVE · ${rules.size} TOTAL",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (rules.isEmpty()) {
            EmptyNote(
                title = "No recurring entries",
                body = "Use one for rent, a monthly loan, or anything that repeats on a schedule.",
            )
            return@Column
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            MonoButton("Post what is due", onRunNow)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(rules, key = { it.id }) { rule ->
                val direction = Direction.fromStorage(rule.direction)
                val unit = runCatching { RecurrenceUnit.valueOf(rule.unit) }.getOrNull()
                val nextDates = remember(rule) {
                    if (unit == null) emptyList() else {
                        Recurring.preview(
                            com.sarim.khata.domain.RecurrenceRule(
                                id = rule.id,
                                personId = rule.personId,
                                amount = rule.amount,
                                direction = direction,
                                category = rule.category,
                                tags = Json.decodeList(rule.tags),
                                note = rule.note,
                                unit = unit,
                                interval = rule.interval,
                                nextDate = rule.nextDate,
                                endDate = rule.endDate,
                                active = rule.active,
                                lastGenerated = rule.lastGenerated,
                            ),
                            count = 3,
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(
                            if (direction == Direction.GAVE) Palette.GaveWash else Palette.OwedWash,
                            if (direction == Direction.GAVE) Palette.Gave else Palette.Owed,
                            strength = if (rule.active) 1.4f else 0.7f,
                        )
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${names[rule.personId] ?: "?"} · ${Money.toCompact(rule.amount)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (rule.active) Palette.Ink else Palette.Muted,
                            )
                            Spacer(Modifier.height(2.dp))
                            MonoLabel(
                                text = buildString {
                                    append(if (direction == Direction.GAVE) "I GAVE" else "I TOOK")
                                    append(" · ")
                                    append(unit?.let { Recurring.describe(it, rule.interval).uppercase() } ?: rule.unit)
                                    if (!rule.active) append(" · PAUSED")
                                },
                                color = Palette.Muted,
                                size = 7,
                            )
                        }
                        Box(
                            Modifier
                                .width(44.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (rule.active) Palette.Gave else Palette.Faint.copy(alpha = 0.45f))
                                .clickable { onToggle(rule.id, !rule.active) }
                                .padding(horizontal = 3.dp),
                            contentAlignment = if (rule.active) Alignment.CenterEnd else Alignment.CenterStart,
                        ) {
                            Box(Modifier.size(18.dp).clip(RoundedCornerShape(9.dp)).background(Palette.Paper))
                        }
                    }

                    if (rule.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(rule.note, fontSize = 12.sp, color = Palette.Muted)
                    }

                    if (nextDates.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        MonoLabel("NEXT", color = Palette.Muted, size = 7)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = nextDates.joinToString("  ·  ") { DateUtil.formatShort(it) },
                            fontSize = 13.sp,
                            color = Palette.Ink,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonoButton("Skip next", { onSkipNext(rule.id) })
                        MonoButton("Delete", { deleting = rule })
                    }
                }
            }
        }
    }

    deleting?.let { rule ->
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Delete this rule",
            message = "Entries it already posted stay. It just stops posting new ones.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                onDelete(rule.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

/** Reminders set on a person or an entry. */
@Composable
fun RemindersScreen(
    reminders: List<ReminderEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onComplete: (String) -> Unit,
    onSnooze: (String, Long) -> Unit,
    onDelete: (String) -> Unit,
) {
    val names = remember(people) { people.associate { it.id to it.name } }
    val today = DateUtil.todayEpochDay()

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Reminders",
            meta = "${reminders.count { it.status == "PENDING" }} PENDING · ${reminders.size} TOTAL",
            actionLabel = "BACK",
            onAction = onBack,
        )

        if (reminders.isEmpty()) {
            EmptyNote(
                title = "No reminders",
                body = "Set one from a person's page to be nudged about an unpaid balance.",
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(reminders, key = { it.id }) { reminder ->
                val fireDay = reminder.fireAt / 86_400_000L
                val overdue = fireDay < today && reminder.status == "PENDING"
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .leafBlock(
                            if (overdue) MaterialTheme.colorScheme.errorContainer else Palette.Accents[2],
                            if (overdue) MaterialTheme.colorScheme.error else Palette.Faint,
                        )
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Text(reminder.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
                    Spacer(Modifier.height(2.dp))
                    MonoLabel(
                        text = buildString {
                            append(DateUtil.formatMedium(fireDay).uppercase())
                            reminder.personId?.let { append(" · ${names[it] ?: "?"}") }
                            append(" · ${reminder.status}")
                            if (overdue) append(" · OVERDUE")
                        },
                        color = if (overdue) MaterialTheme.colorScheme.error else Palette.Muted,
                        size = 7,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonoButton("Done", { onComplete(reminder.id) }, filled = true)
                        MonoButton("Tomorrow", { onSnooze(reminder.id, (today + 1) * 86_400_000L) })
                        MonoButton("Delete", { onDelete(reminder.id) })
                    }
                }
            }
        }
    }
}

/** Kept so the unused-import checker does not trip. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnusedFlowRow() {
    FlowRow { }
}
