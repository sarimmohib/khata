package com.sarim.khata.ui.manage

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.sarim.khata.ui.components.BottomAction
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.categoryHue
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/** A day is this many millis; a reminder fires at 9am on the chosen one. */
private const val DAY_MILLIS = 86_400_000L
private const val DEFAULT_FIRE_HOUR_MILLIS = 9L * 3_600_000L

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
 * you will forget about. A rule starts here too, so the list is never a dead end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    rules: List<RecurringRuleEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onSkipNext: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRunNow: () -> Unit,
    onCreate: (personId: String, amount: Long, direction: String, unit: String, interval: Int, nextDate: Long, note: String) -> Unit,
) {
    var deleting by remember { mutableStateOf<RecurringRuleEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val names = remember(people) { people.associate { it.id to it.name } }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Recurring",
                meta = "${rules.count { it.active }} ACTIVE · ${rules.size} TOTAL",
                actionLabel = "BACK",
                onAction = onBack,
            )

            if (rules.isEmpty()) {
                Column(Modifier.weight(1f)) {
                    EmptyNote(
                        title = "No recurring entries",
                        body = "Use one for rent, a monthly loan, or anything that repeats on a schedule.",
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MonoButton("Post what is due", onRunNow)
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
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
        }

        BottomAction(
            label = "Add a rule",
            icon = Icons.Outlined.Add,
            onClick = { showEditor = true },
            modifier = Modifier.align(Alignment.BottomEnd),
            bottomInset = 24.dp,
        )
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

    if (showEditor) {
        RecurringEditorSheet(
            people = people,
            onSave = { personId, amount, direction, unit, interval, nextDate, note ->
                onCreate(personId, amount, direction, unit, interval, nextDate, note)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }
}

/** Reminders set on a person or an entry. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    reminders: List<ReminderEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onComplete: (String) -> Unit,
    onSnooze: (String, Long) -> Unit,
    onDelete: (String) -> Unit,
    onCreate: (title: String, fireAtMillis: Long, personId: String?) -> Unit,
) {
    var showEditor by remember { mutableStateOf(false) }
    val names = remember(people) { people.associate { it.id to it.name } }
    val today = DateUtil.todayEpochDay()

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Reminders",
                meta = "${reminders.count { it.status == "PENDING" }} PENDING · ${reminders.size} TOTAL",
                actionLabel = "BACK",
                onAction = onBack,
            )

            if (reminders.isEmpty()) {
                Column(Modifier.weight(1f)) {
                    EmptyNote(
                        title = "No reminders",
                        body = "Set one here, or from a person's page, to be nudged about an unpaid balance.",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(reminders, key = { it.id }) { reminder ->
                        val fireDay = reminder.fireAt / DAY_MILLIS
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
                                MonoButton("Tomorrow", { onSnooze(reminder.id, (today + 1) * DAY_MILLIS) })
                                MonoButton("Delete", { onDelete(reminder.id) })
                            }
                        }
                    }
                }
            }
        }

        BottomAction(
            label = "Add a reminder",
            icon = Icons.Outlined.Add,
            onClick = { showEditor = true },
            modifier = Modifier.align(Alignment.BottomEnd),
            bottomInset = 24.dp,
        )
    }

    if (showEditor) {
        ReminderEditorSheet(
            people = people,
            onSave = { title, fireAtMillis, personId ->
                onCreate(title, fireAtMillis, personId)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }
}

/** The sheet for a new rule: who, how much, which way, and how often. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecurringEditorSheet(
    people: List<PersonEntity>,
    onSave: (personId: String, amount: Long, direction: String, unit: String, interval: Int, nextDate: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var personId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(Direction.GAVE) }
    var unit by remember { mutableStateOf(RecurrenceUnit.MONTHLY) }
    var interval by remember { mutableStateOf("1") }
    var firstDate by remember { mutableStateOf(DateUtil.todayEpochDay()) }
    var note by remember { mutableStateOf("") }
    var showPersonPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val person = people.firstOrNull { it.id == personId }
    val minor = Money.parse(amount) ?: 0L
    val canSave = personId.isNotBlank() && minor > 0L

    BackHandler(enabled = true) { onDismiss() }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(enabled = false) {}
                .padding(bottom = 16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Text(
                text = "Add a rule",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
            )

            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Which way the money went.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Direction.entries.forEach { option ->
                        val active = direction == option
                        val tint = if (option == Direction.GAVE) Palette.Gave else Palette.Owed
                        Column(
                            Modifier
                                .weight(1f)
                                .height(58.dp)
                                .leafBlock(
                                    tint = if (active) tint else Palette.Accents[2],
                                    spine = if (active) tint else Palette.Faint,
                                    radius = 20.dp,
                                    tight = 6.dp,
                                    strength = if (active) 2.2f else 0.8f,
                                )
                                .clickable { direction = option }
                                .padding(start = 18.dp, end = 12.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = option.englishLabel,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) tint else Palette.Muted,
                            )
                            MonoLabel(
                                text = if (option == Direction.GAVE) "THEY OWE ME" else "I OWE THEM",
                                color = if (active) tint else Palette.Faint,
                                size = 7,
                            )
                        }
                    }
                }

                EditorField("WHO", person?.name ?: "choose a person", person == null) { showPersonPicker = true }
                EditorField(
                    label = "AMOUNT",
                    placeholder = "0",
                    isError = false,
                    value = amount,
                    keyboardType = KeyboardType.Decimal,
                ) { amount = it }

                // How often it comes back.
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MonoLabel("REPEATS", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RecurrenceUnit.entries.forEach { option ->
                            PickChip(option.label, unit == option) { unit = option }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorField(
                        label = "EVERY N",
                        placeholder = "1",
                        isError = false,
                        value = interval,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    ) { interval = it.filter { c -> c.isDigit() }.take(3) }
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton(
                        label = "First ${DateUtil.formatShort(firstDate)}",
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                    )
                }

                EditorField("NOTE", "optional", false, note) { note = it }

                MonoLabel(
                    text = Recurring.describe(unit, interval.toIntOrNull() ?: 1).uppercase(),
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                    MonoButton(
                        label = "Save",
                        onClick = {
                            onSave(
                                personId,
                                minor,
                                direction.storage,
                                unit.name,
                                interval.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                firstDate,
                                note,
                            )
                        },
                        enabled = canSave,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showPersonPicker) {
        InkSheet(
            title = "Who is this for?",
            actions = people.map { p ->
                SheetAction(p.name) { personId = p.id }
            },
            onDismiss = { showPersonPicker = false },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = firstDate * DAY_MILLIS
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { firstDate = it / DAY_MILLIS }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}

/** The sheet for a new reminder: a title, a day, and who it is about. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditorSheet(
    people: List<PersonEntity>,
    onSave: (title: String, fireAtMillis: Long, personId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(DateUtil.todayEpochDay()) }
    var personId by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val canSave = title.isNotBlank()

    BackHandler(enabled = true) { onDismiss() }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(enabled = false) {}
                .padding(bottom = 16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Text(
                text = "Add a reminder",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
            )

            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                EditorField("WHAT ABOUT", "e.g. ask about the loan", false, title) { title = it }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton(
                        label = "On ${DateUtil.formatShort(day)}",
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    MonoLabel("PERSON (OPTIONAL)", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PickChip("No one", personId == null) { personId = null }
                        people.forEach { p ->
                            PickChip(p.name, personId == p.id) { personId = p.id }
                        }
                    }
                }

                MonoLabel(
                    text = "NUDGE AT 9 AM · ${DateUtil.formatMedium(day).uppercase()}",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                    MonoButton(
                        label = "Save",
                        onClick = { onSave(title.trim(), day * DAY_MILLIS + DEFAULT_FIRE_HOUR_MILLIS, personId) },
                        enabled = canSave,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = day * DAY_MILLIS
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { day = it / DAY_MILLIS }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}

/** One labelled input inside a sheet. */
@Composable
private fun EditorField(
    label: String,
    placeholder: String,
    isError: Boolean,
    value: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit = {},
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        MonoLabel(label, color = if (isError) MaterialTheme.colorScheme.error else Palette.Muted, size = 8)
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .leafBlock(
                    Palette.Accents[2],
                    if (isError) MaterialTheme.colorScheme.error else Palette.Faint,
                    radius = 20.dp,
                    tight = 6.dp,
                )
                .padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
                cursorBrush = SolidColor(Palette.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            fontSize = 14.sp,
                            color = if (isError) MaterialTheme.colorScheme.error else Palette.Faint,
                        )
                    }
                    inner()
                },
            )
        }
    }
}

/** A tappable pill for picking one of a few options. */
@Composable
private fun PickChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Palette.Accents[2].copy(alpha = 0.5f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
        )
    }
}
