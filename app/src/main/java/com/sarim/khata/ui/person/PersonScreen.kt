package com.sarim.khata.ui.person

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.Json
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.PersonState
import com.sarim.khata.ui.components.AmountColumn
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.KhataSnackbarHost
import com.sarim.khata.ui.components.BottomAction
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.IconAction
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SettledStamp
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.TwoColumnHead
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.components.spineFor
import com.sarim.khata.ui.theme.Palette

/**
 * One person's ledger.
 *
 * The quick-add bar at the bottom is the add-as-you-go path: type an amount, tap
 * "I gave" or "I took". A repayment is exactly that — an "I took" for money given
 * earlier — so nothing here ever edits an old entry to mark it paid.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonScreen(
    state: PersonState,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onAddEntry: () -> Unit,
    onSettleInFull: () -> Unit,
    onSettleAmount: (Long) -> Unit,
    onEditEntry: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDuplicateEntry: (String) -> Unit,
    onFlipEntry: (String) -> Unit,
    onRepayEntry: (String) -> Unit,
    onEditPerson: () -> Unit,
    onDeletePerson: () -> Unit,
    onShare: (String) -> Unit,
    onCall: () -> Unit,
    onCopyBalance: (() -> Unit)? = null,
    onSetPinnedNote: (() -> Unit)? = null,
) {
    val person = state.person
    var showMenu by remember { mutableStateOf(false) }
    var showSettleSheet by remember { mutableStateOf(false) }
    var contextEntry by remember { mutableStateOf<LedgerRow?>(null) }
    var showSearch by remember { mutableStateOf(false) }

    val sheetOpen = showMenu || showSettleSheet || contextEntry != null
    BackHandler(enabled = sheetOpen) {
        showMenu = false
        showSettleSheet = false
        contextEntry = null
    }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = person?.name ?: "Person",
                meta = "${state.rows.size} ENTRIES · ${if (state.gave >= state.took) "I GAVE MORE" else "I TOOK MORE"}",
                actionLabel = "BACK",
                onAction = onBack,
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconAction(Icons.Outlined.Search, "Search this ledger", onClick = { showSearch = !showSearch })
                    if (person?.phone?.isNotBlank() == true) {
                        IconAction(Icons.Outlined.Call, "Call", onClick = onCall)
                    }
                    IconAction(Icons.Outlined.Share, "Share card", onClick = { onShare("card") })
                }
                IconAction(Icons.Outlined.MoreVert, "More", onClick = { showMenu = true })
            }

            if (person != null && person.pinnedNote.isNotBlank()) {
                Column {
                    Text(
                        text = person.pinnedNote,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = Palette.Muted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                    Hairline()
                }
            }

            TwoColumnHead(
                gave = state.gave,
                took = state.took,
                net = state.balance,
                symbol = settings.currencySymbol,
                hide = settings.hideAmounts,
                meta = "${state.rows.size} ENTRIES",
                trailing = {
                    if (state.balance != 0L) {
                        MonoButton(
                            label = if (state.balance > 0L) "Settle" else "Settle",
                            onClick = { showSettleSheet = true },
                        )
                    }
                },
            )

            if (showSearch) {
                SearchBar(state.query, onQueryChange)
            }

            val rows = state.visibleRows
            Box(Modifier.weight(1f)) {
                if (rows.isEmpty()) {
                    EmptyNote(
                        title = if (state.query.isBlank()) "No entries yet" else "Nothing matches",
                        body = if (state.query.isBlank()) {
                            "Use the bar below: type an amount, then tap \"I gave\" or \"I took\"."
                        } else {
                            "Try a different word or amount."
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(rows, key = { it.entry.id }) { row ->
                            EntryRowItem(
                                row = row,
                                settings = settings,
                                onClick = { onEditEntry(row.entry.id) },
                                onLongClick = { contextEntry = row },
                            )
                        }
                    }
                }
            }
        }

        // One action, where a thumb already is. It opens the editor with this person
        // already chosen, so there is no second bar competing with the list.
        BottomAction(
            label = "Add entry",
            icon = Icons.Outlined.Add,
            onClick = { onAddEntry() },
            modifier = Modifier.align(Alignment.BottomEnd),
            // No tab strip on a person's page, so only the system bar needs clearing.
            bottomInset = 24.dp,
        )

        KhataSnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showMenu) {
        InkSheet(
            title = person?.name ?: "Person",
            actions = buildList {
                add(SheetAction("Edit person") { onEditPerson() })
                if (onCopyBalance != null) {
                    add(SheetAction("Copy balance") { onCopyBalance() })
                }
                if (onSetPinnedNote != null) {
                    val hasNote = person?.pinnedNote?.isNotBlank() == true
                    add(SheetAction(if (hasNote) "Edit pinned note" else "Pin a note") {
                        onSetPinnedNote()
                    })
                }
                add(SheetAction("Share card") { onShare("card") })
                add(SheetAction("Share statement") { onShare("text") })
                add(SheetAction("Export statement (PDF)") { onShare("pdf") })
                add(SheetAction("Export CSV") { onShare("csv") })
                add(SheetAction("Delete person") { onDeletePerson() })
            },
            onDismiss = { showMenu = false },
        )
    }

    if (showSettleSheet) {
        SettleSheet(
            balance = state.balance,
            settings = settings,
            onDismiss = { showSettleSheet = false },
            onSettleInFull = onSettleInFull,
            onSettleAmount = onSettleAmount,
        )
    }

    contextEntry?.let { target ->
        val direction = Direction.fromStorage(target.entry.direction)
        InkSheet(
            title = "${if (direction == Direction.GAVE) "I gave" else "I took"} ${Money.toCompact(target.entry.amount)}",
            actions = buildList {
                add(
                    SheetAction(
                        label = if (direction == Direction.GAVE) {
                            "They paid this back — add \"I took\""
                        } else {
                            "I paid this back — add \"I gave\""
                        },
                    ) { onRepayEntry(target.entry.id) }
                )
                add(SheetAction("Edit") { onEditEntry(target.entry.id) })
                add(SheetAction("Duplicate to today") { onDuplicateEntry(target.entry.id) })
                add(SheetAction("Flip direction") { onFlipEntry(target.entry.id) })
                add(SheetAction("Delete") { onDeleteEntry(target.entry.id) })
            },
            onDismiss = { contextEntry = null },
        )
    }
}

@Composable
private fun BalanceBlockUnused() = Unit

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
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) MonoLabel("notes, tags, amounts", size = 9, color = Palette.Faint)
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Clear",
                tint = Palette.Ink,
                modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRowItem(
    row: LedgerRow,
    settings: AppSettings,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val entry = row.entry
    val direction = Direction.fromStorage(entry.direction)
    val kind = EntryKind.fromStorage(entry.kind)
    val tags = Json.decodeList(entry.tags)
    val tint = if (direction == Direction.GAVE) Palette.GaveWash else Palette.OwedWash

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(tint, spineFor(direction))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                MonoLabel(DateUtil.formatMedium(entry.date).uppercase(), color = Palette.Muted, size = 8)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (direction == Direction.GAVE) "I gave" else "I took",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Palette.Ink,
                )
            }
            AmountColumn(
                minor = entry.amount,
                symbol = settings.currencySymbol,
                direction = direction,
                hide = settings.hideAmounts,
            )
        }
        if (entry.note.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.note,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Palette.Muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(Categories.displayNameFor(entry.category).uppercase(), color = Palette.Faint, size = 7)
            if (tags.isNotEmpty()) {
                MonoLabel(tags.joinToString(", ").uppercase(), color = Palette.Faint, size = 7)
            }
            if (kind == EntryKind.SETTLEMENT) {
                MonoLabel("SETTLEMENT", color = Palette.Violet, size = 7)
            }
            if (kind == EntryKind.SPLIT) {
                MonoLabel("SPLIT", color = Palette.Teal, size = 7)
            }
            if (row.attachmentCount > 0) {
                Icon(
                    Icons.Outlined.AttachFile,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = Palette.Faint,
                )
            }
            Spacer(Modifier.weight(1f))
            MonoLabel("BAL ${Money.toCompact(kotlin.math.abs(row.runningBalance))}", color = Palette.Muted, size = 8)
        }
        if (row.remaining < entry.amount && entry.amount > 0L) {
            Spacer(Modifier.height(2.dp))
            MonoLabel(
                text = if (row.remaining <= 0L) {
                    "COVERED BY A LATER ENTRY"
                } else {
                    "${Money.toCompact(row.remaining)} STILL OPEN"
                },
                color = Palette.Faint,
                size = 7,
            )
        }
        entry.dueDate?.let { due ->
            if (DateUtil.isOverdue(due)) {
                MonoLabel(
                    "OVERDUE SINCE ${DateUtil.formatShort(due).uppercase()}",
                    color = MaterialTheme.colorScheme.error,
                    size = 7,
                )
            }
        }
    }
}


@Composable
private fun SettleSheet(
    balance: Long,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSettleInFull: () -> Unit,
    onSettleAmount: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(Money.toPlain(kotlin.math.abs(balance)).removeSuffix(".00")) }
    val amount = Money.parse(text)
    val valid = amount != null && amount in 1L..kotlin.math.abs(balance)
    val direction = if (balance > 0L) Direction.TOOK else Direction.GAVE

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
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f))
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
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 12.dp)) {
                Text(
                    "Settle up",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (balance > 0L) {
                        "This adds one \"I took\" entry. It does not change the original entry."
                    } else {
                        "This adds one \"I gave\" entry. It does not change the original entry."
                    },
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .leafBlock(Palette.Accents[2], Palette.Faint, radius = 24.dp, tight = 6.dp)
                        .padding(start = 20.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoLabel(settings.currencySymbol.uppercase(), color = Palette.Faint, size = 8)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp, color = Palette.Ink),
                        cursorBrush = SolidColor(Palette.Ink),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (text.isEmpty()) MonoLabel("amount", size = 9, color = Palette.Faint)
                            inner()
                        },
                    )
                }
                if (!valid && text.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    MonoLabel(
                        "ENTER AN AMOUNT UP TO ${Money.toPlain(kotlin.math.abs(balance))}",
                        color = MaterialTheme.colorScheme.error,
                        size = 7,
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clickable(enabled = valid) { amount?.let(onSettleAmount) }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Add \"${if (direction == Direction.TOOK) "I took" else "I gave"}\" ${Money.toCompact(amount ?: 0L)}",
                    fontSize = 15.sp,
                    color = if (valid) Palette.Ink else Palette.Faint,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clickable { onSettleInFull() }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Settle the whole ${Money.toCompact(kotlin.math.abs(balance))}",
                    fontSize = 15.sp,
                    color = Palette.Ink,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
