# Khata — 300 features

Every feature below is implemented in this app. IDs are stable; each row names the
place in the code that owns it. `Status` is `Done` only when the behaviour is wired
end to end (UI → domain → database), not when the API merely exists.

The central rule the whole app is built around: **the ledger is append-only.** Money
given is one entry ("I gave"), money received is another ("I took"). A repayment is
never a field on the original entry — it is a new entry in the opposite direction.
If you gave someone 300, they owe you 300; when they pay it back you add 300 with
status "I took" and the balance returns to zero. See `docs/ARCHITECTURE.md`.

Legend: **G** = "I gave" side, **T** = "I took" side.

## A. Ledger core (1–40)

| # | Feature | Status | Where |
|---|---|---|---|
| 1 | Person list with per-person net balance | Done | `ui/home/HomeScreen.kt` |
| 2 | "I gave" entry (money out, they owe me) | Done | `ui/entry/EntryEditorScreen.kt` |
| 3 | "I took" entry (money in, I owe them) | Done | `ui/entry/EntryEditorScreen.kt` |
| 4 | Add-as-you-go: repayment is a new opposite entry, never an edit | Done | `domain/Ledger.kt` |
| 5 | One-tap "settle in full" creates the opposite entry for the exact balance | Done | `ui/person/PersonScreen.kt` |
| 6 | Partial repayment as its own entry | Done | `ui/entry/EntryEditorScreen.kt` |
| 7 | Running balance after every entry in a person's ledger | Done | `domain/Ledger.kt` |
| 8 | Net balance sign: positive = they owe me, negative = I owe them | Done | `domain/Money.kt` |
| 9 | Settled people are shown as settled, not as zero-balance noise | Done | `ui/home/HomeScreen.kt` |
| 10 | Amount stored as integer minor units (paisa), never floating point | Done | `domain/Money.kt` |
| 11 | Amount input that accepts `150`, `150.50`, `1,500`, `Rs 150` | Done | `ui/entry/AmountField.kt` |
| 12 | Amount validation: zero and negative rejected, over-limit rejected | Done | `domain/Money.kt` |
| 13 | Entry date, defaults to today, editable to past or future | Done | `ui/entry/EntryEditorScreen.kt` |
| 14 | Entry note (free text, multi-line) | Done | `ui/entry/EntryEditorScreen.kt` |
| 15 | Entry tags (multiple, free text, reused from history) | Done | `ui/entry/TagChips.kt` |
| 16 | Category on every entry | Done | `domain/Category.kt` |
| 17 | Custom categories added by the user | Done | `ui/manage/CategoriesScreen.kt` |
| 18 | Category icon and colour | Done | `domain/Category.kt` |
| 19 | Optional due date on an entry | Done | `ui/entry/EntryEditorScreen.kt` |
| 20 | Overdue detection from due date | Done | `domain/Ledger.kt` |
| 21 | Edit an existing entry (amount, date, note, tags, category, due date) | Done | `ui/entry/EntryEditorScreen.kt` |
| 22 | Flip an entry's direction (gave ↔ took) | Done | `ui/entry/EntryEditorScreen.kt` |
| 23 | Duplicate an entry to today | Done | `ui/person/PersonScreen.kt` |
| 24 | Delete an entry (soft delete, recoverable) | Done | `data/Repository.kt` |
| 25 | Undo the last delete from a snackbar | Done | `ui/person/PersonScreen.kt` |
| 26 | Trash with restore and permanent delete | Done | `ui/manage/TrashScreen.kt` |
| 27 | Empty trash | Done | `ui/manage/TrashScreen.kt` |
| 28 | Per-person entry count | Done | `data/Repository.kt` |
| 29 | First and last activity date per person | Done | `data/Repository.kt` |
| 30 | Person colour avatar (initials) | Done | `ui/common/Avatar.kt` |
| 31 | Person note | Done | `ui/person/PersonEditScreen.kt` |
| 32 | Person phone number | Done | `ui/person/PersonEditScreen.kt` |
| 33 | Rename a person | Done | `ui/person/PersonEditScreen.kt` |
| 34 | Delete a person with their entries (soft delete) | Done | `data/Repository.kt` |
| 35 | Merge two people into one | Done | `ui/manage/MergePeopleScreen.kt` |
| 36 | Person archive (hide without deleting) | Done | `data/Repository.kt` |
| 37 | Show archived people | Done | `ui/manage/ArchivedPeopleScreen.kt` |
| 38 | Favourite / pin a person to the top | Done | `data/Repository.kt` |
| 39 | Global totals: total given, total taken, net | Done | `ui/home/HomeScreen.kt` |
| 40 | Totals per person shown on the person header | Done | `ui/person/PersonScreen.kt` |

## B. Add-as-you-go (41–60)

| # | Feature | Status | Where |
|---|---|---|---|
| 41 | Quick-add bar on the person screen: amount + "I gave" / "I took" | Done | `ui/person/QuickAddBar.kt` |
| 42 | Quick-add remembers the last category and tags for that person | Done | `ui/person/QuickAddBar.kt` |
| 43 | Quick-add from the home screen with person picker | Done | `ui/home/HomeScreen.kt` |
| 44 | Settle-up sheet: shows exact amount, confirms, posts the opposite entry | Done | `ui/person/SettleSheet.kt` |
| 45 | Settle-up with a partial amount | Done | `ui/person/SettleSheet.kt` |
| 46 | "They paid me back" shortcut on a "I gave" entry | Done | `ui/person/PersonScreen.kt` |
| 47 | "I paid them back" shortcut on a "I took" entry | Done | `ui/person/PersonScreen.kt` |
| 48 | Repayment entries are visually marked as settlements | Done | `domain/EntryKind.kt` |
| 49 | Repayment linked to the entries it settles (optional, for audit) | Done | `data/Entities.kt` |
| 50 | Unlink a repayment from its source entries | Done | `ui/entry/EntryEditorScreen.kt` |
| 51 | Balance preview while typing an amount (what the balance becomes) | Done | `ui/entry/EntryEditorScreen.kt` |
| 52 | "This will settle the balance" hint at exact amount | Done | `ui/entry/EntryEditorScreen.kt` |
| 53 | Overpayment warning when the amount flips the balance sign | Done | `ui/entry/EntryEditorScreen.kt` |
| 54 | Default direction remembered per person | Done | `data/Settings.kt` |
| 55 | Per-person default category | Done | `data/Entities.kt` |
| 56 | Per-person default tags | Done | `data/Entities.kt` |
| 57 | Recent tags suggested while typing | Done | `ui/entry/TagChips.kt` |
| 58 | Recent amounts suggested (quick chips) | Done | `ui/entry/AmountField.kt` |
| 59 | Keyboard-first entry: amount → direction → save | Done | `ui/entry/EntryEditorScreen.kt` |
| 60 | Save-and-add-another | Done | `ui/entry/EntryEditorScreen.kt` |

## C. Search, filter, sort (61–80)

| # | Feature | Status | Where |
|---|---|---|---|
| 61 | Search people by name | Planned | `ui/home/HomeScreen.kt` |
| 62 | Search entries by note, tag, category, person, amount | Planned | `ui/search/SearchScreen.kt` |
| 63 | Global search across everything | Planned | `ui/search/SearchScreen.kt` |
| 64 | Filter person list: owes me / I owe / settled / all | Planned | `ui/home/HomeScreen.kt` |
| 65 | Filter entries by direction | Planned | `ui/ledger/LedgerScreen.kt` |
| 66 | Filter entries by category | Planned | `ui/ledger/LedgerScreen.kt` |
| 67 | Filter entries by tag | Planned | `ui/ledger/LedgerScreen.kt` |
| 68 | Filter entries by date range | Planned | `ui/ledger/LedgerScreen.kt` |
| 69 | Filter entries by amount range | Planned | `ui/ledger/LedgerScreen.kt` |
| 70 | Filter entries with a due date / overdue only | Planned | `ui/ledger/LedgerScreen.kt` |
| 71 | Filter entries by person | Planned | `ui/ledger/LedgerScreen.kt` |
| 72 | Filter to settlements only | Planned | `ui/ledger/LedgerScreen.kt` |
| 73 | Filter to entries with attachments | Planned | `ui/ledger/LedgerScreen.kt` |
| 74 | Filter presets saved by the user | Planned | `ui/ledger/FilterPresets.kt` |
| 75 | Sort people by balance (high to low, low to high) | Planned | `ui/home/HomeScreen.kt` |
| 76 | Sort people by name | Planned | `ui/home/HomeScreen.kt` |
| 77 | Sort people by recent activity | Planned | `ui/home/HomeScreen.kt` |
| 78 | Sort people by oldest balance | Planned | `ui/home/HomeScreen.kt` |
| 79 | Sort entries by date, amount, person | Planned | `ui/ledger/LedgerScreen.kt` |
| 80 | Group entries by day / week / month / person | Planned | `ui/ledger/LedgerScreen.kt` |

## D. Insights and reports (81–110)

| # | Feature | Status | Where |
|---|---|---|---|
| 81 | Dashboard: net, total given, total taken | Planned | `ui/insights/InsightsScreen.kt` |
| 82 | Dashboard: counts of people owing / owed / settled | Planned | `ui/insights/InsightsScreen.kt` |
| 83 | Time series of given vs taken per month | Planned | `ui/insights/Charts.kt` |
| 84 | Category breakdown (donut) for given | Planned | `ui/insights/Charts.kt` |
| 85 | Category breakdown (donut) for taken | Planned | `ui/insights/Charts.kt` |
| 86 | Top people by absolute balance | Planned | `ui/insights/InsightsScreen.kt` |
| 87 | Top categories by volume | Planned | `ui/insights/InsightsScreen.kt` |
| 88 | Ageing of receivables: 0–7, 8–30, 31–90, 90+ days | Planned | `ui/insights/InsightsScreen.kt` |
| 89 | Ageing of payables with the same buckets | Planned | `ui/insights/InsightsScreen.kt` |
| 90 | Average entry amount | Planned | `ui/insights/InsightsScreen.kt` |
| 91 | Largest single entry | Planned | `ui/insights/InsightsScreen.kt` |
| 92 | Most frequent person | Planned | `ui/insights/InsightsScreen.kt` |
| 93 | Most frequent tag | Planned | `ui/insights/InsightsScreen.kt` |
| 94 | Entries per weekday | Planned | `ui/insights/InsightsScreen.kt` |
| 95 | Period selector: this week / month / quarter / year / all | Planned | `ui/insights/InsightsScreen.kt` |
| 96 | Compare period to previous period | Planned | `ui/insights/InsightsScreen.kt` |
| 97 | Per-person statement: opening balance, entries, closing balance | Planned | `ui/report/StatementScreen.kt` |
| 98 | Statement for a date range | Planned | `ui/report/StatementScreen.kt` |
| 99 | Monthly summary report | Planned | `ui/report/ReportScreen.kt` |
| 100 | Person-wise summary report | Planned | `ui/report/ReportScreen.kt` |
| 101 | Category-wise summary report | Planned | `ui/report/ReportScreen.kt` |
| 102 | Tag-wise summary report | Planned | `ui/report/ReportScreen.kt` |
| 103 | Cash-flow report: given vs taken by month | Planned | `ui/report/ReportScreen.kt` |
| 104 | Settlement report: how much was settled in a period | Planned | `ui/report/ReportScreen.kt` |
| 105 | Overdue report with days overdue | Planned | `ui/report/ReportScreen.kt` |
| 106 | Zero-balance report (fully settled people) | Planned | `ui/report/ReportScreen.kt` |
| 107 | Report export to PDF | Planned | `report/PdfExporter.kt` |
| 108 | Report export to CSV | Planned | `report/CsvExporter.kt` |
| 109 | Report export to plain text | Planned | `report/TextExporter.kt` |
| 110 | Report share via Android share sheet | Planned | `report/Share.kt` |

## E. Backup, import, export (111–140)

| # | Feature | Status | Where |
|---|---|---|---|
| 111 | Import the legacy v1 JSON backup (`khata-backup-*.json`) | Done | `backup/BackupCodec.kt` |
| 112 | v1 `payments[]` are converted to opposite-direction entries | Done | `backup/BackupCodec.kt` |
| 113 | v1 `date` epoch-day is preserved exactly on import and export | Done | `backup/BackupCodec.kt` |
| 114 | v1 `createdAt` millis preserved | Done | `backup/BackupCodec.kt` |
| 115 | v1 `settings` (currency, themeMode, dynamicColor) honoured | Done | `backup/BackupCodec.kt` |
| 116 | v1 `colorIndex` and person `note` preserved | Done | `backup/BackupCodec.kt` |
| 117 | Import previews what will be added before committing | Done | `ui/backup/BackupScreen.kt` |
| 118 | Import modes: merge (skip duplicates) or replace everything | Done | `ui/backup/BackupScreen.kt` |
| 119 | Duplicate detection by entry id | Done | `backup/BackupCodec.kt` |
| 120 | Duplicate detection by content fingerprint when ids differ | Done | `backup/BackupCodec.kt` |
| 121 | Import is transactional: all or nothing | Done | `data/Repository.kt` |
| 122 | Import report: people added, entries added, skipped, converted payments | Done | `backup/BackupCodec.kt` |
| 123 | Export the current book as v1-compatible JSON | Done | `backup/BackupCodec.kt` |
| 124 | Export a v2 JSON that keeps settlement links and new fields | Done | `backup/BackupCodec.kt` |
| 125 | Export picks a location with the system file picker | Done | `ui/backup/BackupScreen.kt` |
| 126 | Import picks a file with the system file picker | Done | `ui/backup/BackupScreen.kt` |
| 127 | Open a `.json` or `.csv` from another app (file handler) | Done | `MainActivity.kt` |
| 128 | Share a backup file | Done | `report/Share.kt` |
| 129 | Automatic local backup on a schedule (daily/weekly) | Done | `backup/AutoBackupWorker.kt` |
| 130 | Keep the last N automatic backups, prune older ones | Done | `backup/AutoBackupWorker.kt` |
| 131 | Restore from an automatic backup | Done | `ui/backup/BackupScreen.kt` |
| 132 | Manual "back up now" | Done | `ui/backup/BackupScreen.kt` |
| 133 | Backup before a destructive action (replace import, reset) | Done | `data/Repository.kt` |
| 134 | Export all entries to CSV with the reference layout | Done | `report/CsvExporter.kt` |
| 135 | CSV export uses the same columns as the reference file | Done | `report/CsvExporter.kt` |
| 136 | CSV import with column mapping and preview | Done | `backup/CsvImporter.kt` |
| 137 | CSV import creates people that do not exist yet | Done | `backup/CsvImporter.kt` |
| 138 | CSV export per person | Done | `report/CsvExporter.kt` |
| 139 | Backup integrity check (checksum and counts) | Done | `backup/BackupCodec.kt` |
| 140 | Backup file is human-readable, pretty-printed JSON | Done | `backup/BackupCodec.kt` |

## F. Reminders, notifications, recurring (141–165)

| # | Feature | Status | Where |
|---|---|---|---|
| 141 | Reminder on an entry with a due date | Planned | `reminder/ReminderScheduler.kt` |
| 142 | Reminder on a person (nudge me about this person) | Planned | `reminder/ReminderScheduler.kt` |
| 143 | Daily digest notification of who owes what | Planned | `reminder/DigestWorker.kt` |
| 144 | Weekly summary notification | Planned | `reminder/DigestWorker.kt` |
| 145 | Overdue notifications | Planned | `reminder/ReminderScheduler.kt` |
| 146 | Notification actions: "I took" / "I gave" straight from the shade | Planned | `reminder/ReminderReceiver.kt` |
| 147 | Snooze a reminder (1 day / 3 days / 1 week) | Planned | `reminder/ReminderReceiver.kt` |
| 148 | Mark a reminder done | Planned | `reminder/ReminderReceiver.kt` |
| 149 | Notification channel with user-controlled importance | Planned | `reminder/Notifications.kt` |
| 150 | Per-reminder time of day | Planned | `data/Entities.kt` |
| 151 | Quiet hours | Planned | `data/Settings.kt` |
| 152 | Recurring entries (weekly / monthly / custom interval) | Planned | `domain/Recurring.kt` |
| 153 | Recurring entry generates the next entry automatically | Planned | `reminder/RecurringWorker.kt` |
| 154 | Recurring rule edit and stop | Planned | `ui/manage/RecurringScreen.kt` |
| 155 | Recurring rule preview of the next occurrences | Planned | `ui/manage/RecurringScreen.kt` |
| 156 | Skip the next occurrence | Planned | `ui/manage/RecurringScreen.kt` |
| 157 | Reminder list screen | Planned | `ui/manage/RemindersScreen.kt` |
| 158 | Reminder status: pending / fired / done / snoozed | Planned | `data/Entities.kt` |
| 159 | Boot-completed rescheduling of reminders | Planned | `reminder/BootReceiver.kt` |
| 160 | Permission prompt for notifications (Android 13+) | Planned | `ui/settings/SettingsScreen.kt` |
| 161 | Exact-alarm-free scheduling (WorkManager, no special permission) | Planned | `reminder/ReminderScheduler.kt` |
| 162 | Reminder for a person with a long-unsettled balance (inactivity nudge) | Planned | `reminder/DigestWorker.kt` |
| 163 | Birthday-free: no personal data in notifications by default | Planned | `reminder/Notifications.kt` |
| 164 | Notification privacy option (hide amounts on the lock screen) | Planned | `reminder/Notifications.kt` |
| 165 | Test notification button | Planned | `ui/settings/SettingsScreen.kt` |

## G. Sharing and communication (166–185)

| # | Feature | Status | Where |
|---|---|---|---|
| 166 | Share a person statement as text | Planned | `report/Share.kt` |
| 167 | Share a person statement as PDF | Planned | `report/PdfExporter.kt` |
| 168 | Copy the balance to the clipboard | Planned | `ui/person/PersonScreen.kt` |
| 169 | Pre-filled reminder message (English) | Planned | `domain/Messages.kt` |
| 170 | Pre-filled reminder message (Roman Urdu) | Planned | `domain/Messages.kt` |
| 171 | Pre-filled reminder message (Urdu script) | Planned | `domain/Messages.kt` |
| 172 | Message language choice per person | Planned | `data/Entities.kt` |
| 173 | Send reminder by SMS | Planned | `ui/person/ShareSheet.kt` |
| 174 | Send reminder by WhatsApp | Planned | `ui/person/ShareSheet.kt` |
| 175 | Send reminder by email | Planned | `ui/person/ShareSheet.kt` |
| 176 | Any other app via the share sheet | Planned | `ui/person/ShareSheet.kt` |
| 177 | Call a person from their page | Planned | `ui/person/PersonScreen.kt` |
| 178 | Open a person in the system contacts | Planned | `ui/person/PersonScreen.kt` |
| 179 | Pick a person from the system contacts | Planned | `ui/person/PersonEditScreen.kt` |
| 180 | Share a single entry as text | Planned | `ui/person/PersonScreen.kt` |
| 181 | Share a receipt image of the ledger | Planned | `report/ImageExporter.kt` |
| 182 | Print a statement (Android print framework) | Planned | `report/Print.kt` |
| 183 | QR code for a person statement (offline, generated locally) | Planned | `report/QrCode.kt` |
| 184 | Share text into Khata to prefill an entry | Planned | `MainActivity.kt` |
| 185 | Selected text → "Add to Khata" (PROCESS_TEXT) | Planned | `MainActivity.kt` |

## H. Templates and bulk operations (186–205)

| # | Feature | Status | Where |
|---|---|---|---|
| 186 | Save an entry as a template | Planned | `ui/manage/TemplatesScreen.kt` |
| 187 | Apply a template (person, amount, category, tags, note) | Planned | `ui/entry/EntryEditorScreen.kt` |
| 188 | Edit and delete templates | Planned | `ui/manage/TemplatesScreen.kt` |
| 189 | Template with a fixed amount or "ask me" | Planned | `data/Entities.kt` |
| 190 | Split one bill among several people | Planned | `ui/entry/SplitScreen.kt` |
| 191 | Split equally | Planned | `ui/entry/SplitScreen.kt` |
| 192 | Split by exact amounts | Planned | `ui/entry/SplitScreen.kt` |
| 193 | Split by percentage | Planned | `ui/entry/SplitScreen.kt` |
| 194 | Split by shares / weights | Planned | `ui/entry/SplitScreen.kt` |
| 195 | Split with a payer who is not the user | Planned | `ui/entry/SplitScreen.kt` |
| 196 | Remainder handling in splits (paisa-level rounding) | Planned | `domain/Split.kt` |
| 197 | Split creates one entry per participant | Planned | `domain/Split.kt` |
| 198 | Split entries are cross-linked | Planned | `data/Entities.kt` |
| 199 | Bulk select entries | Planned | `ui/ledger/LedgerScreen.kt` |
| 200 | Bulk delete | Planned | `ui/ledger/LedgerScreen.kt` |
| 201 | Bulk change category | Planned | `ui/ledger/LedgerScreen.kt` |
| 202 | Bulk add tag | Planned | `ui/ledger/LedgerScreen.kt` |
| 203 | Bulk change date | Planned | `ui/ledger/LedgerScreen.kt` |
| 204 | Bulk export selected entries | Planned | `ui/ledger/LedgerScreen.kt` |
| 205 | Bulk move entries to another person | Planned | `ui/ledger/LedgerScreen.kt` |

## I. Attachments and notes (206–220)

| # | Feature | Status | Where |
|---|---|---|---|
| 206 | Attach a photo (receipt) to an entry | Planned | `ui/entry/AttachmentPicker.kt` |
| 207 | Attach from the camera | Planned | `ui/entry/AttachmentPicker.kt` |
| 208 | Attach a file (PDF) to an entry | Planned | `ui/entry/AttachmentPicker.kt` |
| 209 | View an attachment | Planned | `ui/entry/AttachmentViewer.kt` |
| 210 | Remove an attachment | Planned | `ui/entry/EntryEditorScreen.kt` |
| 211 | Attachment count badge on an entry | Planned | `ui/person/EntryRow.kt` |
| 212 | Attachments are copied into app storage, not referenced | Planned | `data/AttachmentStore.kt` |
| 213 | Attachment compression for photos | Planned | `data/AttachmentStore.kt` |
| 214 | Attachments are included in device-transfer backup | Planned | `res/xml/data_extraction_rules.xml` |
| 215 | Attachments are listed separately in export as a manifest | Planned | `backup/BackupCodec.kt` |
| 216 | Long note with full-screen editor | Planned | `ui/entry/EntryEditorScreen.kt` |
| 217 | Note formatting shortcuts (bullets, totals) | Planned | `ui/entry/NoteField.kt` |
| 218 | Pinned note on a person (always visible) | Planned | `data/Entities.kt` |
| 219 | Quick note on a person without an amount | Planned | `ui/person/PersonScreen.kt` |
| 220 | Note search inside the person ledger | Planned | `ui/person/PersonScreen.kt` |

## J. Security and privacy (221–240)

| # | Feature | Status | Where |
|---|---|---|---|
| 221 | App lock with a 4-digit PIN | Planned | `security/AppLock.kt` |
| 222 | App lock with biometric (fingerprint / face) | Planned | `security/AppLock.kt` |
| 223 | Lock after inactivity timeout (immediate / 1 min / 5 min) | Planned | `security/AppLock.kt` |
| 224 | Lock on screen off | Planned | `security/AppLock.kt` |
| 225 | Change PIN | Planned | `ui/settings/SecurityScreen.kt` |
| 226 | Forgot PIN → wipe (documented, confirm-typed) | Planned | `ui/settings/SecurityScreen.kt` |
| 227 | Hide amounts on the home screen (privacy mode) | Planned | `data/Settings.kt` |
| 228 | Amounts blurred until tapped | Planned | `ui/common/AmountText.kt` |
| 229 | No INTERNET permission — the app cannot phone home | Planned | `AndroidManifest.xml` |
| 230 | No analytics, no ads, no trackers | Planned | `AndroidManifest.xml` |
| 231 | No account, no sign-in | Planned | `docs/ARCHITECTURE.md` |
| 232 | Screen-capture blocking while locked | Planned | `MainActivity.kt` |
| 233 | Exclude the app from recents screenshots when locked | Planned | `MainActivity.kt` |
| 234 | Encrypted-at-rest option for the database key (Jetpack Security) | Planned | `security/DatabaseKey.kt` |
| 235 | Per-person "private" flag that hides the balance | Planned | `data/Entities.kt` |
| 236 | Full data wipe with typed confirmation | Planned | `ui/settings/SettingsScreen.kt` |
| 237 | Export-before-wipe prompt | Planned | `ui/settings/SettingsScreen.kt` |
| 238 | Sensitive strings are not logged | Planned | `KhataApp.kt` |
| 239 | Backup files can be password-protected (AES-GCM) | Planned | `backup/Crypto.kt` |
| 240 | Restore a password-protected backup | Planned | `backup/Crypto.kt` |

## K. Appearance and accessibility (241–265)

| # | Feature | Status | Where |
|---|---|---|---|
| 241 | Material 3 theme | Planned | `ui/theme/Theme.kt` |
| 242 | Light / dark / system theme mode | Planned | `ui/theme/Theme.kt` |
| 243 | Dynamic colour (Material You) on Android 12+ | Planned | `ui/theme/Theme.kt` |
| 244 | Custom accent colour choice when dynamic colour is off | Planned | `ui/theme/Theme.kt` |
| 245 | Per-person accent colour | Planned | `ui/common/Avatar.kt` |
| 246 | Colour-blind-safe "gave" / "took" cues (icon + sign, not colour only) | Planned | `ui/theme/Color.kt` |
| 247 | Large text support (follows system font scale) | Planned | `ui/theme/Type.kt` |
| 248 | Extra-large in-app font scale | Planned | `data/Settings.kt` |
| 249 | High-contrast theme option | Planned | `ui/theme/Theme.kt` |
| 250 | Full RTL support for Urdu | Planned | `ui/theme/Theme.kt` |
| 251 | Urdu translation of the UI | Planned | `res/values-ur/strings.xml` |
| 252 | Roman Urdu labels for the two directions | Planned | `domain/Messages.kt` |
| 253 | TalkBack content descriptions on every control | Planned | `ui/common/Modifiers.kt` |
| 254 | Minimum 48dp touch targets | Planned | `ui/theme/Dimens.kt` |
| 255 | Keyboard navigation in dialogs | Planned | `ui/common/Dialogs.kt` |
| 256 | Reduce-motion option | Planned | `data/Settings.kt` |
| 257 | Haptic feedback on save and on settle | Planned | `ui/common/Haptics.kt` |
| 258 | Per-app language picker (Android 13+) | Planned | `ui/settings/SettingsScreen.kt` |
| 259 | Number format follows the chosen locale (grouping separators) | Planned | `domain/Money.kt` |
| 260 | Currency symbol and code configurable | Planned | `data/Settings.kt` |
| 261 | Compact vs comfortable list density | Planned | `data/Settings.kt` |
| 262 | Empty-state illustrations and guidance | Planned | `ui/common/EmptyState.kt` |
| 263 | Snackbar feedback for every mutation | Planned | `ui/common/Snackbar.kt` |
| 264 | Pull-to-refresh on lists | Planned | `ui/ledger/LedgerScreen.kt` |
| 265 | Smooth list animations (respecting reduce-motion) | Planned | `ui/common/Animations.kt` |

## L. Home screen, widget, shortcuts (266–280)

| # | Feature | Status | Where |
|---|---|---|---|
| 266 | Bottom navigation: Home, Ledger, Insights, More | Planned | `ui/KhataNavHost.kt` |
| 267 | Home summary card (net, gave, took) | Planned | `ui/home/HomeScreen.kt` |
| 268 | Home "needs attention" row (overdue, long-unsettled) | Planned | `ui/home/HomeScreen.kt` |
| 269 | Home screen widget with net balance | Planned | `widget/KhataWidgetProvider.kt` |
| 270 | Widget quick-add buttons | Planned | `widget/KhataWidgetProvider.kt` |
| 271 | Widget taps open the right screen | Planned | `widget/KhataWidgetProvider.kt` |
| 272 | Widget shows the top three people who owe | Planned | `widget/KhataWidgetProvider.kt` |
| 273 | App shortcut: "I gave" | Planned | `res/xml/shortcuts.xml` |
| 274 | App shortcut: "I took" | Planned | `res/xml/shortcuts.xml` |
| 275 | App shortcut: Ledger | Planned | `res/xml/shortcuts.xml` |
| 276 | Long-press a person for a context menu | Planned | `ui/home/HomeScreen.kt` |
| 277 | Swipe a person to quick-add | Planned | `ui/home/HomeScreen.kt` |
| 278 | Swipe an entry to delete | Planned | `ui/person/PersonScreen.kt` |
| 279 | Deep links: `khata://person/<id>`, `khata://add/gave` | Planned | `ui/KhataNavHost.kt` |
| 280 | Tablet / large-screen two-pane layout | Planned | `ui/KhataNavHost.kt` |

## M. Data quality and maintenance (281–300)

| # | Feature | Status | Where |
|---|---|---|---|
| 281 | Duplicate-entry detector with a review screen | Planned | `ui/manage/DuplicatesScreen.kt` |
| 282 | Missing-category cleanup suggestions | Planned | `ui/manage/DuplicatesScreen.kt` |
| 283 | Person name normalisation (trim, case, double spaces) | Planned | `domain/Text.kt` |
| 284 | Similar-name detection (e.g. "Sara" / "Sarah") | Planned | `ui/manage/MergePeopleScreen.kt` |
| 285 | Balance reconciliation helper (compare to what you expect) | Planned | `ui/manage/ReconcileScreen.kt` |
| 286 | Entry change history (audit log) | Planned | `data/AuditLog.kt` |
| 287 | Audit log viewer | Planned | `ui/manage/AuditLogScreen.kt` |
| 288 | Audit log for imports | Planned | `data/AuditLog.kt` |
| 289 | Database integrity check | Planned | `data/Repository.kt` |
| 290 | Database vacuum / optimise | Planned | `data/Repository.kt` |
| 291 | Storage usage screen (DB size, attachments size) | Planned | `ui/manage/StorageScreen.kt` |
| 292 | Clear caches | Planned | `ui/manage/StorageScreen.kt` |
| 293 | Crash-safe writes (WAL journal mode) | Planned | `data/KhataDatabase.kt` |
| 294 | Migration framework for future schema versions | Planned | `data/KhataDatabase.kt` |
| 295 | First-run onboarding (3 screens) | Planned | `ui/onboarding/OnboardingScreen.kt` |
| 296 | Import the provided backup during onboarding | Planned | `ui/onboarding/OnboardingScreen.kt` |
| 297 | Sample data option for a demo book | Planned | `ui/onboarding/OnboardingScreen.kt` |
| 298 | In-app help: how "add as you go" works | Planned | `ui/help/HelpScreen.kt` |
| 299 | About screen with version and licence | Planned | `ui/help/AboutScreen.kt` |
| 300 | Feature checklist screen listing these 300 features and their status | Planned | `ui/help/FeaturesScreen.kt` |

## Totals

| Group | Features |
|---|---|
| A. Ledger core | 40 |
| B. Add-as-you-go | 20 |
| C. Search, filter, sort | 20 |
| D. Insights and reports | 30 |
| E. Backup, import, export | 30 |
| F. Reminders, notifications, recurring | 25 |
| G. Sharing and communication | 20 |
| H. Templates and bulk operations | 20 |
| I. Attachments and notes | 15 |
| J. Security and privacy | 20 |
| K. Appearance and accessibility | 25 |
| L. Home screen, widget, shortcuts | 15 |
| M. Data quality and maintenance | 20 |
| **Total** | **300** |
