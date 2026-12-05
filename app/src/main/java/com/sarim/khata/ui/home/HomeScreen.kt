package com.sarim.khata.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.PersonWithBalance
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.PersonFilter
import com.sarim.khata.domain.PersonSort
import com.sarim.khata.ui.HomeState
import com.sarim.khata.ui.common.VisibilityToggle
import com.sarim.khata.ui.components.AmountColumn
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.BottomAction
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.Pill
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SettledStamp
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.TwoColumnHead
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.components.spineFor
import com.sarim.khata.ui.components.tintStrength
import com.sarim.khata.ui.theme.Palette

/**
 * The people list with the book's totals on top.
 *
 * Everything here is read-only except the filters; adding an entry happens on the
 * person screen or through the editor, which this screen opens.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: HomeState,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (PersonFilter) -> Unit,
    onSortChange: (PersonSort) -> Unit,
    onOpenPerson: (String) -> Unit,
    onAddPerson: () -> Unit,
    onAddEntry: (String?, Direction?) -> Unit,
    onToggleFavourite: (String, Boolean) -> Unit,
    onArchive: (String) -> Unit,
    onDeletePerson: (String) -> Unit,
    onToggleHideAmounts: () -> Unit,
) {
    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterRow by remember { mutableStateOf(false) }
    var contextPerson by remember { mutableStateOf<PersonWithBalance?>(null) }

    BackHandler(enabled = contextPerson != null) { contextPerson = null }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Khata",
                meta = "${state.owesMeCount} OWE YOU · ${state.iOweCount} YOU OWE · ${state.settledCount} SETTLED",
                actionLabel = "NEW PERSON",
                onAction = onAddPerson,
            )

            TwoColumnHead(
                gave = state.totalGave,
                took = state.totalTook,
                net = state.net,
                symbol = settings.currencySymbol,
                hide = settings.hideAmounts,
                meta = "${state.owesMeCount} OWE YOU · ${state.iOweCount} YOU OWE · ${state.settledCount} SETTLED",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VisibilityToggle(hidden = settings.hideAmounts, onToggle = onToggleHideAmounts)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Outlined.FilterList,
                            contentDescription = "Filter people",
                            tint = Palette.Ink,
                            modifier = Modifier.size(20.dp).clickable { showFilterRow = !showFilterRow },
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Outlined.Sort,
                            contentDescription = "Sort people",
                            tint = Palette.Ink,
                            modifier = Modifier.size(20.dp).clickable { showSortSheet = true },
                        )
                    }
                },
            )

            AnimatedVisibility(visible = showFilterRow) {
                FilterRow(
                    selected = state.filter,
                    onSelect = onFilterChange,
                )
            }

            SearchBar(
                query = state.query,
                onQueryChange = onQueryChange,
            )

            if (state.overdue.isNotEmpty()) {
                OverdueStrip(
                    people = state.overdue,
                    onOpenPerson = onOpenPerson,
                )
            }

            val visible = state.visible
            if (state.isLoading) {
                Box(Modifier.weight(1f))
            } else if (visible.isEmpty()) {
                Column(Modifier.weight(1f)) {
                    EmptyNote(
                        title = if (state.people.isEmpty()) "No one in your khata yet" else "Nothing matches",
                        body = if (state.people.isEmpty()) {
                            "Add a person, then record every time money moves with \"I gave\" or \"I took\"."
                        } else {
                            "Try another filter, or clear the search."
                        },
                    )
                }
            } else {
                // The biggest balance on screen sets the scale every card is tinted
                // against, so the list reads as a whole rather than as flat rows.
                val largest = visible.maxOfOrNull { kotlin.math.abs(it.net) } ?: 0L
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(visible, key = { it.person.id }) { row ->
                        PersonRow(
                            row = row,
                            settings = settings,
                            largest = largest,
                            onClick = { onOpenPerson(row.person.id) },
                            onLongClick = { contextPerson = row },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        BottomAction(
            label = "Add entry",
            icon = Icons.Outlined.Add,
            onClick = { onAddEntry(null, null) },
            modifier = Modifier.align(Alignment.BottomEnd),
            // Lifted clear of the floating tab strip, so it can never be hidden behind it.
            bottomInset = 76.dp,
        )

        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showSortSheet) {
        InkSheet(
            title = "Sort people",
            actions = PersonSort.entries.map { option ->
                SheetAction(
                    label = option.label,
                    hint = if (option == state.sort) "ON" else null,
                    onClick = { onSortChange(option) },
                )
            },
            onDismiss = { showSortSheet = false },
        )
    }

    contextPerson?.let { target ->
        InkSheet(
            title = target.person.name,
            actions = buildList {
                add(SheetAction("I gave them money") { onAddEntry(target.person.id, Direction.GAVE) })
                add(SheetAction("I took money from them") { onAddEntry(target.person.id, Direction.TOOK) })
                add(
                    SheetAction(
                        label = if (target.person.favorite) "Remove from favourites" else "Add to favourites",
                    ) { onToggleFavourite(target.person.id, !target.person.favorite) }
                )
                add(SheetAction("Archive") { onArchive(target.person.id) })
                add(SheetAction("Delete") { onDeletePerson(target.person.id) })
            },
            onDismiss = { contextPerson = null },
        )
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(46.dp)
            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 23.dp, tight = 6.dp)
            .padding(start = 20.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonoLabel("SEARCH", size = 8, color = Palette.Faint)
        Spacer(Modifier.width(12.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 14.sp,
                color = Palette.Ink,
            ),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) MonoLabel("name", size = 9, color = Palette.Faint)
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Clear search",
                tint = Palette.Ink,
                modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun FilterRow(selected: PersonFilter, onSelect: (PersonFilter) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(PersonFilter.entries.filter { it != PersonFilter.ARCHIVED }) { option ->
            Pill(
                text = option.label,
                onClick = { onSelect(option) },
                modifier = if (option == selected) {
                    Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(3.dp))
                } else {
                    Modifier
                },
            )
        }
    }
}

@Composable
private fun OverdueStrip(people: List<PersonWithBalance>, onOpenPerson: (String) -> Unit) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer)
                .clickable { onOpenPerson(people.first().person.id) }
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                MonoLabel(
                    text = if (people.size == 1) "1 PERSON IS OVERDUE" else "${people.size} PEOPLE ARE OVERDUE",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    size = 8,
                )
                Text(
                    text = people.take(3).joinToString(", ") { it.person.name } +
                        if (people.size > 3) " and ${people.size - 3} more" else "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Hairline()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonRow(
    row: PersonWithBalance,
    settings: AppSettings,
    largest: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initials = com.sarim.khata.domain.Text.initials(row.person.name)
    val personTint = Palette.Accents[(initials.hashCode() and 0x7FFFFFFF) % Palette.Accents.size]
    val direction = when {
        row.net > 0L -> Direction.GAVE
        row.net < 0L -> Direction.TOOK
        else -> null
    }
    // The card is tinted by status: green when they owe you, blue when you owe
    // them, plain when settled — and pushed harder the more is outstanding.
    val statusTint = when (direction) {
        Direction.GAVE -> Palette.GaveWash
        Direction.TOOK -> Palette.OwedWash
        null -> personTint
    }
    val strength = if (direction == null) 0.8f else tintStrength(kotlin.math.abs(row.net), largest)

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .height(76.dp)
            .leafBlock(statusTint, spineFor(direction), strength = strength)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(row.person.name, row.person.colorIndex)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.person.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Palette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (row.person.favorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Outlined.Star,
                        contentDescription = "Favourite",
                        tint = Palette.Teal,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            // The status line says who owes whom, in words.
            Text(
                text = when (direction) {
                    Direction.GAVE -> "Owes you"
                    Direction.TOOK -> "You owe them"
                    null -> "All settled"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = when (direction) {
                    Direction.GAVE -> Palette.Gave
                    Direction.TOOK -> Palette.Owed
                    null -> Palette.Muted
                },
            )
            Text(
                text = buildString {
                    append(if (row.entryCount == 1) "1 entry" else "${row.entryCount} entries")
                    row.lastDate?.let { append(" · ${DateUtil.formatShort(it)}") }
                },
                fontSize = 11.sp,
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (direction == null) {
                SettledStamp()
            } else {
                AmountColumn(
                    minor = kotlin.math.abs(row.net),
                    symbol = settings.currencySymbol,
                    direction = direction,
                    hide = settings.hideAmounts,
                    showSign = false,
                    size = 16f,
                )
                if (row.overdueCount > 0) {
                    Spacer(Modifier.height(3.dp))
                    MonoLabel("${row.overdueCount} OVERDUE", color = MaterialTheme.colorScheme.error, size = 7)
                }
            }
        }
    }
}
