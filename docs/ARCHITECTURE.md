# Architecture

## The one rule

**Every movement of money is its own entry.**

There are exactly two directions:

| Status | Meaning | v1 name | CSV label |
|---|---|---|---|
| `GAVE` — "I gave" | I handed them money. They owe me. | `LENT` | `Lent (they owe me)` |
| `TOOK` — "I took" | I received money from them. I owe them. | `BORROWED` | `Borrowed (I owe them)` |

The balance is always `SUM(GAVE) − SUM(TOOK)`. Nothing is ever marked "paid".

The user's own example: give someone 300, they owe 300. When they pay it back,
add 300 with status **"I took"**. The balance returns to zero. The original 300
entry is not edited; a second entry exists alongside it.

Because of this, "how much of this entry is still open" is a *derived* question,
not stored state. `Ledger.allocate` answers it by paying the oldest entries
first on each side, capped so that no entry ever shows more paid than its own
amount. The invariant `open(GAVE) − open(TOOK) == balance` always holds, and it is
asserted in tests.

## Layers

```
ui/          Compose screens + KhataViewModel (one state holder)
domain/      Pure Kotlin: Money, Direction, Ledger, Split, Recurring, Filters
data/        Room entities, DAOs, Repository, Settings
backup/      v1/v2 JSON codec, CSV codec, import/export
security/    PIN hashing, lock policy
```

`domain/` has no Android dependencies at all, so every rule is unit-tested
directly on the JVM. `data/Repository` is the only place the book is written.

## Money

Amounts are `Long` minor units (paisa). `16000` is Rs 160.00. Floating point is
never used for money, so balances cannot drift. The v1 backup uses the same unit,
so importing needs no scaling.

## Dates

`date` is an epoch day, exactly as the v1 backup stores it (`20708` is
2026-09-12). `createdAt` is epoch millis and only orders entries that share a
date. No time zone conversion happens unless a wall-clock instant is needed.

## Reading a v1 backup

`backup/BackupCodec` reads the file as-is — same field names, same types — and
performs one conversion:

> A v1 `payments[]` entry becomes a real entry in the **opposite** direction,
> kind `SETTLEMENT`, linked to the entry it settles.

A `LENT` 300 with a 300 payment becomes a `LENT` 300 plus a `BORROWED` 300. The
balance is unchanged; the repayment simply becomes visible as its own row.

Export can write either format. `toV1Json` produces a file the old app can read
(`version: 1`, `LENT`/`BORROWED`, `payments: []`). `toV2Json` keeps everything
this app knows about, including settlement links and a checksum.

## CSV

The reference layout is
`Date,Person,Type,Category,Tags,Note,Amount,Paid,Remaining,Due Date,Settled`.
Amounts are written in **major** units (`160.00`) — the opposite of the JSON —
so every value goes through `Money.parse`. `Paid` is read and converted into an
opposite-direction entry; `Remaining` and `Settled` are derived and recomputed
on export.

## Verification

- 99 JVM unit tests, including tests that read a v1 JSON fixture and a CSV fixture
  shaped exactly like the files the older app writes. The fixtures are synthetic, so
  nothing real is shipped with the repository.
- On-device run on WSA (Android 13): importing a real v1 backup produced 9 people,
  155 entries, 9 converted payments, and balances matching an independent
  calculation of the same file. The totals and per-person figures are not recorded
  here.
- The settle flow was exercised through the real UI: tapping settle added one
  `TOOK` entry for the full balance, moved the balance to 0, and left the original
  entries unchanged.

## Privacy

No `INTERNET` permission. No analytics, no ads, no account. The database and
attachments never leave the device except through an export the user starts.
