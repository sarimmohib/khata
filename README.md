# Khata

**A ledger for the people you lend to, and borrow from.**

Khata keeps track of every time money moves between you and someone else. It is
offline, has no account, no ads and no analytics, and it does not ask for the
internet permission at all.

## The one idea

**Every movement of money is its own entry.** There are exactly two directions:

| Status | Meaning |
| --- | --- |
| **I gave** | You handed them money. They owe you. Shown in green. |
| **I took** | You received money from them. You owe them. Shown in red. |

The balance is always `SUM(I gave) − SUM(I took)`. Nothing is ever marked "paid".

So if you give someone 300, they owe you 300. When they pay it back, you add 300
with status **I took**, and the balance returns to zero. The original 300 entry is
never edited — a second entry sits beside it.

That is the whole model, and it is why a khata reads like a page: two columns, a
margin, and a running balance down the side.

## What is in it

- **People** with a running balance each, tinted by status — green when they owe
  you, red when you owe them, neutral with a stamp when settled.
- **The ledger**: every entry in the book, filterable by person, direction,
  category, tag, date range and amount.
- **Insights**: category and person breakdowns, how old the open amounts are, and
  entries by weekday.
- **Owe stuff**: things lent and borrowed — a drill, a charger, a book — kept
  separate from money, because a thing comes back as itself.
- **Share card**: a compact flash-card image of one person's balance.
- **Backup**: import and export, including the JSON format the older khata app
  writes.

## Installing a build

Grab the APK from [Releases](../../releases) and open it on your phone. Android 8.0
(API 26) or newer is required.

## Building from source

You need JDK 17 or newer (JDK 21 works) and the Android SDK with platform 35.
Point the SDK at your install in `local.properties`:

```properties
sdk.dir=/path/to/Android/sdk
```

Then:

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

./gradlew testDebugUnitTest
```

## Backups

Khata reads and writes the v1 JSON the older app produced, so a file from either
app opens in the other. The v1 format stored repayments in a `payments` list on the
original entry; on import each of those becomes a real entry in the opposite
direction, so the balance is unchanged and the repayment becomes visible as its own
row.

The CSV export uses the same columns as the reference spreadsheet:
`Date,Person,Type,Category,Tags,Note,Amount,Paid,Remaining,Due Date,Settled`.

## Status

This is a work in progress. `docs/FEATURES.md` lists all 300 planned features with
their real status, and `docs/ARCHITECTURE.md` explains how the app is put together.
The few screens under **More** that are not built yet say so when you open them.

## The design language

The visual system behind this app is documented separately at
**[khata-design](https://github.com/sarimmohib/khata-design)** — colour generated
from hue angles, one asymmetric surface, and the motion and performance decisions
that follow from them.

## Privacy

No `INTERNET` permission. No analytics, no ads, no account. The database and any
attachments stay on the device unless you export them yourself.

Because there is no internet access, the app cannot check for or download its own
updates. **More → Updates** explains this and opens the releases page; you download
the APK and install it yourself.

## Licence

MIT.
