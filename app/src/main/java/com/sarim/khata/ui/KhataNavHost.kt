package com.sarim.khata.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.sarim.khata.data.AppSettings
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.backup.BackupScreen
import com.sarim.khata.ui.components.KhataSnackbarHost
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.entry.EntryEditorScreen
import com.sarim.khata.ui.home.HomeScreen
import com.sarim.khata.ui.insights.InsightsScreen
import com.sarim.khata.ui.insights.InsightsState
import com.sarim.khata.ui.items.ItemsScreen
import com.sarim.khata.ui.help.AboutScreen
import com.sarim.khata.ui.more.MoreScreen
import com.sarim.khata.ui.report.ReportsScreen
import com.sarim.khata.ui.search.SearchScreen
import com.sarim.khata.ui.help.HelpScreen
import com.sarim.khata.ui.ledger.LedgerScreen
import com.sarim.khata.ui.manage.AuditLogScreen
import com.sarim.khata.ui.manage.CategoriesScreen
import com.sarim.khata.ui.manage.DuplicatesScreen
import com.sarim.khata.ui.manage.MergePeopleScreen
import com.sarim.khata.ui.manage.ReconcileScreen
import com.sarim.khata.ui.manage.RecurringScreen
import com.sarim.khata.ui.manage.RemindersScreen
import com.sarim.khata.ui.manage.SettingsScreen
import com.sarim.khata.ui.manage.SplitScreen
import com.sarim.khata.ui.manage.StorageScreen
import com.sarim.khata.ui.manage.TemplatesScreen
import com.sarim.khata.ui.manage.TrashScreen
import com.sarim.khata.ui.person.PersonEditorScreen
import com.sarim.khata.ui.update.UpdateScreen
import com.sarim.khata.ui.onboarding.OnboardingScreen
import com.sarim.khata.ui.person.PersonScreen
import com.sarim.khata.ui.theme.Palette

/** Every route in the app. */
object Routes {
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val INSIGHTS = "insights"
    const val MORE = "more"
    const val PERSON = "person/{personId}"
    const val ENTRY = "entry?personId={personId}&entryId={entryId}&direction={direction}"
    const val PERSON_EDIT = "personEdit/{personId}"
    const val BACKUP = "backup"
    const val ITEMS = "items"
    const val TRASH = "trash"
    const val AUDIT = "audit"
    const val DUPLICATES = "duplicates"
    const val MERGE = "merge"
    const val RECONCILE = "reconcile"
    const val STORAGE = "storage"
    const val CATEGORIES = "categories"
    const val TEMPLATES = "templates"
    const val RECURRING = "recurring"
    const val REMINDERS = "reminders"
    const val SPLIT = "split"
    const val SETTINGS = "settings"
    const val UPDATE = "update"
    const val SECURITY = "security"
    const val HELP = "help"
    const val ABOUT = "about"
    const val ONBOARDING = "onboarding"
    const val SEARCH = "search"
    const val REPORT = "report"

    fun person(id: String) = "person/$id"
    fun personEdit(id: String) = "personEdit/$id"
    fun entry(personId: String? = null, entryId: String? = null, direction: Direction? = null) =
        "entry?personId=${personId.orEmpty()}&entryId=${entryId.orEmpty()}&direction=${direction?.storage.orEmpty()}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab(Routes.HOME, "Home", Icons.Outlined.Group),
    Tab(Routes.LEDGER, "Ledger", Icons.Outlined.Book),
    Tab(Routes.INSIGHTS, "Insights", Icons.Outlined.Analytics),
    Tab(Routes.MORE, "More", Icons.Outlined.MoreHoriz),
)

/**
 * The whole navigation graph.
 *
 * On a wide window the tabs become a rail and the list and detail sit side by side,
 * which is the tablet layout. On a phone the same graph is used with a bottom bar.
 */
@Composable
fun KhataNavHost(
    viewModel: KhataViewModel,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    isWide: Boolean,
    onWriteToUri: (android.net.Uri, String) -> Unit,
    startDestination: String = Routes.HOME,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showTabs = currentRoute in TABS.map { it.route }

    val home by viewModel.home.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val importState by viewModel.import.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()

    // Runs the things nothing else triggers: an automatic backup when due, and any
    // recurring rule whose date has arrived. Without this both were decorative.
    LaunchedEffect(Unit) { viewModel.onAppOpened() }

    LaunchedEffect(Unit) {
        viewModel.message.collect { message ->
            if (message == null) return@collect
            // An action label makes showSnackbar default to Indefinite, which is why the
            // "Deleted / Undo" messages used to sit on screen forever. Every message now
            // gets an explicit duration: long enough to reach the undo, short enough that
            // it clears itself.
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = message.actionLabel,
                withDismissAction = true,
                duration = if (message.actionLabel != null) {
                    androidx.compose.material3.SnackbarDuration.Long
                } else {
                    androidx.compose.material3.SnackbarDuration.Short
                },
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                message.action?.invoke()
            }
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { KhataSnackbarHost(snackbarHostState) },
        containerColor = Palette.Bone,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = navController, startDestination = startDestination) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            state = home,
                            settings = settings,
                            snackbarHostState = snackbarHostState,
                            onQueryChange = viewModel::setHomeQuery,
                            onFilterChange = viewModel::setHomeFilter,
                            onSortChange = viewModel::setHomeSort,
                            onOpenPerson = { navController.navigate(Routes.person(it)) },
                            onAddPerson = { navController.navigate(Routes.personEdit("new")) },
                            onAddEntry = { personId, direction ->
                                viewModel.startNewEntry(personId.orEmpty(), direction)
                                navController.navigate(Routes.entry(personId, null, direction))
                            },
                            onToggleFavourite = viewModel::setFavorite,
                            onArchive = { viewModel.setArchived(it, true) },
                            onDeletePerson = viewModel::deletePerson,
                            onToggleHideAmounts = {
                                viewModel.updateSettings { it.copy(hideAmounts = !it.hideAmounts) }
                            },
                        )
                    }

                    composable(Routes.INSIGHTS) {
                        var period by remember { mutableStateOf(com.sarim.khata.domain.Period.ALL) }
                        InsightsScreen(
                            state = InsightsState(rows = ledger.rows, period = period, isLoading = ledger.isLoading),
                            settings = settings,
                            onPeriodChange = { period = it },
                        )
                    }

                    composable(Routes.LEDGER) {
                        val names = remember(home.people) { home.people.associate { it.person.id to it.person.name } }
                        LedgerScreen(
                            state = ledger,
                            settings = settings,
                            snackbarHostState = snackbarHostState,
                            peopleNames = names,
                            onUpdateFilter = viewModel::updateLedgerFilter,
                            onClearFilter = { viewModel.setLedgerFilter(com.sarim.khata.domain.EntryFilter()) },
                            onToggleSelect = viewModel::toggleSelection,
                            onClearSelection = viewModel::clearSelection,
                            onBulkDelete = viewModel::bulkDelete,
                            onBulkCategory = viewModel::bulkSetCategory,
                            onBulkTag = viewModel::bulkAddTag,
                            onBulkDate = viewModel::bulkSetDate,
                            onBulkMove = viewModel::bulkMove,
                            onOpenEntry = { viewModel.startEditEntry(it); navController.navigate(Routes.entry(entryId = it)) },
                            onSavePreset = viewModel::savePreset,
                            onApplyPreset = viewModel::applyPreset,
                            onDeletePreset = viewModel::deletePreset,
                        )
                    }

                    composable(
                        route = Routes.PERSON,
                        arguments = listOf(navArgument("personId") { type = NavType.StringType }),
                        deepLinks = listOf(navDeepLink { uriPattern = "khata://person/{personId}" }),
                    ) { entry ->
                        val personId = entry.arguments?.getString("personId").orEmpty()
                        val state by viewModel.personState(personId).collectAsStateWithLifecycle()
                        var showPinnedNotePrompt by remember { mutableStateOf(false) }
                        PersonScreen(
                            state = state,
                            settings = settings,
                            snackbarHostState = snackbarHostState,
                            onBack = { navController.popBackStack() },
                            onQueryChange = { viewModel.setPersonQuery(personId, it) },
                            onAddEntry = {
                                viewModel.startNewEntry(personId = personId)
                                navController.navigate(Routes.entry(personId = personId))
                            },
                            onSettleInFull = { viewModel.settleInFull(personId) },
                            onSettleAmount = { viewModel.settleAmount(personId, it) },
                            onEditEntry = { viewModel.startEditEntry(it); navController.navigate(Routes.entry(entryId = it)) },
                            onDeleteEntry = viewModel::deleteEntry,
                            onDuplicateEntry = viewModel::duplicateEntry,
                            onFlipEntry = viewModel::flipDirection,
                            onRepayEntry = { viewModel.repayEntry(it) },
                            onEditPerson = { navController.navigate(Routes.personEdit(personId)) },
                            onDeletePerson = {
                                viewModel.deletePerson(personId)
                                navController.popBackStack()
                            },
                            onShare = { format ->
                                if (format == "card") viewModel.shareCard(personId)
                                else viewModel.shareStatement(personId, format)
                            },
                            onCall = {
                                state.person?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                                    runCatching {
                                        context.startActivity(com.sarim.khata.report.Share.dial(phone))
                                    }.onFailure { viewModel.say("No dialer available") }
                                }
                            },
                            onCopyBalance = { viewModel.copyBalance(personId) },
                            onSetPinnedNote = { showPinnedNotePrompt = true },
                        )
                        if (showPinnedNotePrompt) {
                            com.sarim.khata.ui.common.TextPromptDialog(
                                title = "Pinned note",
                                label = "Shown at the top of this person's page",
                                initial = state.person?.pinnedNote.orEmpty(),
                                confirmLabel = "Save",
                                allowBlank = true,
                                onConfirm = { text ->
                                    viewModel.setPinnedNote(personId, text)
                                    showPinnedNotePrompt = false
                                },
                                onDismiss = { showPinnedNotePrompt = false },
                            )
                        }
                    }

                    composable(
                        route = Routes.ENTRY,
                        arguments = listOf(
                            navArgument("personId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("entryId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("direction") { type = NavType.StringType; defaultValue = "" },
                        ),
                        deepLinks = listOf(
                            navDeepLink { uriPattern = "khata://add/gave" },
                            navDeepLink { uriPattern = "khata://add/took" },
                        ),
                    ) { backStackEntry ->
                        val personId = backStackEntry.arguments?.getString("personId").orEmpty()
                        val entryId = backStackEntry.arguments?.getString("entryId").orEmpty()
                        val directionArg = backStackEntry.arguments?.getString("direction").orEmpty()
                        LaunchedEffect(personId, entryId, directionArg) {
                            when {
                                entryId.isNotBlank() -> if (editor.id != entryId) viewModel.startEditEntry(entryId)
                                personId.isNotBlank() -> if (editor.personId != personId || editor.id != null) {
                                    viewModel.startNewEntry(
                                        personId,
                                        Direction.fromStorageOrNull(directionArg),
                                    )
                                }
                            }
                        }
                        EntryEditorScreen(
                            state = editor,
                            settings = settings,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onUpdate = viewModel::editorUpdate,
                            onPickPerson = viewModel::editorPickPerson,
                            onSaveAsTemplate = { name -> viewModel.saveCurrentAsTemplate(name) },
                            onSave = { addAnother ->
                                viewModel.saveEditor(addAnother)
                                if (!addAnother) navController.popBackStack()
                            },
                        )
                    }

                    composable(Routes.ITEMS) {
                        val rows by viewModel.items.collectAsStateWithLifecycle()
                        ItemsScreen(
                            items = rows,
                            people = people,
                            settings = settings,
                            snackbarHostState = snackbarHostState,
                            onBack = { navController.popBackStack() },
                            onAdd = viewModel::addItem,
                            onMarkReturned = viewModel::markItemReturned,
                            onMarkNotReturned = viewModel::markItemNotReturned,
                            onDelete = viewModel::deleteItem,
                            onOpenPerson = { navController.navigate(Routes.person(it)) },
                        )
                    }

                    composable(Routes.SECURITY) {
                        var pinError by remember { mutableStateOf<String?>(null) }
                        var settingPin by remember { mutableStateOf(false) }
                        if (settingPin) {
                            com.sarim.khata.ui.security.PinSetupScreen(
                                isChanging = settings.lockEnabled,
                                error = pinError,
                                onBack = {
                                    settingPin = false
                                    pinError = null
                                },
                                onSubmit = { pin ->
                                    if (com.sarim.khata.security.AppLock.isWeakPin(pin)) {
                                        pinError = "That PIN is too easy to guess. Try another."
                                    } else {
                                        viewModel.setPin(pin)
                                        settingPin = false
                                        pinError = null
                                    }
                                },
                            )
                        } else {
                            com.sarim.khata.ui.security.AppLockScreen(
                                lockEnabled = settings.lockEnabled,
                                timeoutSeconds = settings.lockTimeoutSeconds,
                                lockOnScreenOff = settings.lockOnScreenOff,
                                error = pinError,
                                onBack = { navController.popBackStack() },
                                onSetPin = { settingPin = true },
                                onDisable = viewModel::disableLock,
                                onTimeoutChange = { seconds ->
                                    viewModel.updateSettings { it.copy(lockTimeoutSeconds = seconds) }
                                },
                                onScreenOffChange = { on ->
                                    viewModel.updateSettings { it.copy(lockOnScreenOff = on) }
                                },
                            )
                        }
                    }

                    composable(Routes.MORE) {
                        val trashedEntries by viewModel.trashedEntries.collectAsStateWithLifecycle()
                        val trashedPeople by viewModel.trashedPeople.collectAsStateWithLifecycle()
                        val templates by viewModel.templates.collectAsStateWithLifecycle()
                        val rules by viewModel.recurring.collectAsStateWithLifecycle()
                        val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                        val itemRows by viewModel.items.collectAsStateWithLifecycle()
                        MoreScreen(
                            personCount = people.size,
                            entryCount = ledger.rows.size,
                            itemCount = itemRows.size,
                            templateCount = templates.size,
                            recurringCount = rules.size,
                            reminderCount = reminders.size,
                            trashCount = trashedEntries.size + trashedPeople.size,
                            onOpen = { route -> navController.navigate(route) },
                        )
                    }

                    composable(Routes.SEARCH) {
                        val allEntries by viewModel.searchableEntries.collectAsStateWithLifecycle()
                        SearchScreen(
                            entries = allEntries,
                            people = people,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onOpenPerson = { navController.navigate(Routes.person(it)) },
                        )
                    }

                    composable(Routes.REPORT) {
                        val allEntries by viewModel.searchableEntries.collectAsStateWithLifecycle()
                        ReportsScreen(
                            entries = allEntries,
                            people = people,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onExport = { label ->
                                // Export the whole book as text; the label says which
                                // report the user was looking at.
                                viewModel.shareWholeBook(label)
                            },
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onUpdate = viewModel::updateSettings,
                            onOpen = { route -> navController.navigate(route) },
                            onWipe = viewModel::wipeEverything,
                            onExportFirst = { navController.navigate(Routes.BACKUP) },
                            onBackupNow = viewModel::backupNow,
                        )
                    }

                    composable(Routes.TRASH) {
                        val entries by viewModel.trashedEntries.collectAsStateWithLifecycle()
                        val deletedPeople by viewModel.trashedPeople.collectAsStateWithLifecycle()
                        TrashScreen(
                            entries = entries,
                            people = deletedPeople,
                            onBack = { navController.popBackStack() },
                            onRestoreEntry = viewModel::restoreTrashedEntry,
                            onRestorePerson = viewModel::restoreTrashedPerson,
                            onPurgeEntry = viewModel::purgeEntry,
                            onPurgePerson = viewModel::purgePerson,
                            onEmptyTrash = viewModel::emptyTrash,
                        )
                    }

                    composable(Routes.CATEGORIES) {
                        CategoriesScreen(
                            custom = editor.customCategories,
                            onBack = { navController.popBackStack() },
                            onAdd = viewModel::addCategory,
                            onRename = viewModel::renameCategory,
                            onDelete = viewModel::deleteCategory,
                        )
                    }

                    composable(Routes.TEMPLATES) {
                        val templates by viewModel.templates.collectAsStateWithLifecycle()
                        TemplatesScreen(
                            templates = templates,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onApply = { template ->
                                viewModel.applyTemplate(template)
                                navController.navigate(Routes.entry())
                            },
                            onDelete = viewModel::deleteTemplate,
                        )
                    }

                    composable(Routes.RECURRING) {
                        val rules by viewModel.recurring.collectAsStateWithLifecycle()
                        RecurringScreen(
                            rules = rules,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onToggle = viewModel::toggleRecurring,
                            onSkipNext = viewModel::skipRecurring,
                            onDelete = viewModel::deleteRecurring,
                            onRunNow = viewModel::runDueRecurring,
                            onCreate = { personId, amount, direction, unit, interval, nextDate, note ->
                                viewModel.createRecurring(
                                    personId = personId,
                                    amount = amount,
                                    direction = direction,
                                    unit = unit,
                                    interval = interval,
                                    nextDate = nextDate,
                                    note = note,
                                )
                            },
                        )
                    }

                    composable(Routes.REMINDERS) {
                        val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                        RemindersScreen(
                            reminders = reminders,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onComplete = viewModel::completeReminder,
                            onSnooze = viewModel::snoozeReminder,
                            onDelete = viewModel::deleteReminder,
                            onCreate = { title, fireAtMillis, personId ->
                                viewModel.createReminder(title, fireAtMillis, personId)
                            },
                        )
                    }

                    composable(Routes.SPLIT) {
                        SplitScreen(
                            people = people,
                            onBack = { navController.popBackStack() },
                            onPost = { total, method, participants, payerId ->
                                viewModel.postSplit(total, method, participants, payerId)
                                navController.popBackStack()
                            },
                        )
                    }

                    composable(Routes.MERGE) {
                        val similar by viewModel.similarPeople.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) { viewModel.findSimilarPeople() }
                        MergePeopleScreen(
                            people = people,
                            similarPairs = similar,
                            onBack = { navController.popBackStack() },
                            onMerge = viewModel::mergePeople,
                        )
                    }

                    composable(Routes.DUPLICATES) {
                        val duplicates by viewModel.duplicates.collectAsStateWithLifecycle()
                        DuplicatesScreen(
                            pairs = duplicates,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onFind = viewModel::findDuplicates,
                            onDelete = viewModel::deleteDuplicate,
                        )
                    }

                    composable(Routes.RECONCILE) {
                        ReconcileScreen(
                            people = people,
                            balances = home.people.associate { it.person.id to it.net },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.AUDIT) {
                        val log by viewModel.auditLog.collectAsStateWithLifecycle()
                        AuditLogScreen(
                            log = log,
                            onBack = { navController.popBackStack() },
                            onClear = viewModel::clearAuditLog,
                        )
                    }

                    composable(Routes.STORAGE) {
                        val usage by viewModel.storage.collectAsStateWithLifecycle()
                        val integrity by viewModel.integrity.collectAsStateWithLifecycle()
                        StorageScreen(
                            usage = usage,
                            integrity = integrity,
                            onBack = { navController.popBackStack() },
                            onRefresh = { viewModel.refreshStorage(null) },
                            onCheck = viewModel::checkIntegrity,
                            onVacuum = viewModel::vacuum,
                        )
                    }

                    composable(Routes.HELP) {
                        HelpScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.ABOUT) {
                        AboutScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.UPDATE) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        UpdateScreen(
                            onBack = { navController.popBackStack() },
                            onOpenReleases = { com.sarim.khata.update.Updater.openReleases(context) },
                            canInstall = com.sarim.khata.update.Updater.canInstall(context),
                            onOpenInstallSettings = {
                                com.sarim.khata.update.Updater.openInstallSettings(context)
                            },
                        )
                    }

                    composable(Routes.BACKUP) {
                        BackupScreen(
                            state = importState,
                            snackbarHostState = snackbarHostState,
                            onBack = { navController.popBackStack() },
                            onReadUri = viewModel::readUriForImport,
                            onSetMode = viewModel::setImportMode,
                            onCommit = viewModel::commitImport,
                            onClear = viewModel::clearImport,
                            onExportV1 = viewModel::exportV1,
                            onExportV2 = viewModel::exportV2,
                            onExportCsv = { callback -> viewModel.exportCsv(null, callback) },
                            onWriteToUri = onWriteToUri,
                        )
                    }

                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(
                            importState = importState,
                            onReadUri = viewModel::readUriForImport,
                            onCommitImport = viewModel::commitImport,
                            onClearImport = viewModel::clearImport,
                            onFinish = {
                                viewModel.updateSettings { it.copy(onboardingDone = true) }
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            },
                            onCreateSample = {
                                viewModel.createSampleBook()
                                viewModel.updateSettings { it.copy(onboardingDone = true) }
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            },
                        )
                    }

                    placeholderScreens(navController, viewModel, people)
                }

            // The tab switcher floats over the page as a glass strip, so the list
            // keeps showing through it instead of vanishing behind a solid bar.
            if (showTabs) {
                TabStrip(
                    currentRoute = currentRoute,
                    onSelect = { navController.navigateTab(it) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/** The floating tab strip. */
@Composable
private fun TabStrip(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .leafBlock(MaterialTheme.colorScheme.surfaceContainerLow, Palette.Faint, radius = 26.dp, tight = 8.dp, strength = 2.2f)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TABS.forEach { tab ->
            val selected = currentRoute == tab.route
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                    )
                    .clickable { onSelect(tab.route) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else Palette.Muted,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    fontSize = 11.sp,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else Palette.Muted,
                )
            }
        }
    }
}

/** Routes that are not part of the core flow yet render a titled placeholder. */
private fun NavGraphBuilder.placeholderScreens(
    navController: NavHostController,
    viewModel: KhataViewModel,
    people: List<com.sarim.khata.data.PersonEntity>,
) {
    // No placeholder routes remain. Everything in More has a real screen; the old
    // "300 features" entry was removed because the feature list lives in docs, not
    // in the app.
    composable(
        route = Routes.PERSON_EDIT,
        arguments = listOf(navArgument("personId") { type = NavType.StringType }),
    ) { entry ->
        val personId = entry.arguments?.getString("personId").orEmpty()
        val isNew = personId == "new"
        // Loaded once for the editor: it needs the stored row, not a live stream, because
        // the fields are edited as a draft and only written on Save.
        var editing by remember(personId) { mutableStateOf<com.sarim.khata.data.PersonEntity?>(null) }
        LaunchedEffect(personId) {
            if (!isNew) editing = viewModel.loadPersonForEdit(personId)
        }
        PersonEditorScreen(
            person = editing,
            existingNames = people.map { it.name },
            colorCount = com.sarim.khata.ui.theme.PersonColors.count,
            onBack = { navController.popBackStack() },
            onSave = { draft ->
                if (isNew) {
                    viewModel.addPerson(draft) { navController.popBackStack() }
                } else {
                    viewModel.updatePerson(personId, draft) { navController.popBackStack() }
                }
            },
            onDelete = if (isNew) null else {
                {
                    viewModel.deletePerson(personId)
                    navController.popBackStack()
                }
            },
        )
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
