# LetoBank GO

Small capture-only Android companion for [LetoBank](https://github.com/letoloke/letobank).
It records a transaction in a few taps, keeps it in a local outbox, and sends it to
the desktop app over the local network. The desktop remains the source of truth:
the phone never edits or deletes anything.

- **Kotlin + Jetpack Compose**, AGP 9.5 with built-in Kotlin, minSdk 26.
- **No annotation processors**: plain `SQLiteOpenHelper` for the outbox.
- **Work syncs in the background** every 15 minutes while on a network, plus
  immediately after Save and when the app opens.
- **Retries are safe**: every row carries a `uuid`; LetoBank answers
  `duplicate` for one it already has, so a dropped connection cannot double-post.
- **Share into it**: send a bank SMS or notification from any app through the
  Android share sheet; the amount, payee and expense/income hint are filled in
  and the full text is kept as the memo.
- **Terminal-inspired UI**: monospace type, boxed panels, cyan/green accents and
  a bottom status line, in the spirit of btop++ and superfile.
- **Tells you when sync fails**: the status line shows `! SYNC FAIL`, the form
  shows the exact error, and Settings reports how much reference data arrived
  (accounts, categories, payees, tags).
- **Desktop tags as chips**: the tags fetched from LetoBank appear under the
  Tags field and toggle on tap.
- **Offline help**: Settings → **CONNECTION HELP** explains the firewall rule,
  the browser reachability test and the USB fallback, without needing a network.

## Pairing

1. Start LetoBank on the desktop (`./run.sh`). It prints:

   ```
   LAN sync: http://<your-lan-ip>:8787  token: <generated-token>
   ```

2. On the desktop open **Tools → Connect LetoBank GO (QR)…**.
3. On the phone open **Settings → Scan QR code** and scan the desktop QR. The address and token are filled in automatically; tap **Save & test**.

You can still paste the printed address and token manually.

Both devices must be on the same network. The endpoint speaks plain HTTP and is
protected only by the token, so treat it as a home-LAN tool.

## Can't connect?

Settings has a **CONNECTION HELP** button with this same information, so it is
available on the phone without a network. The status line shows `! SYNC FAIL`
and the form shows the exact error when something breaks.

1. **Desktop firewall.** On Arch/Omarchy with `ufw` enabled (the default input
   policy is `DROP`), connections from the phone time out. Allow the port:

   ```bash
   # allow from any network
   sudo ufw allow 8787/tcp

   # or only your home subnet (adjust to yours)
   sudo ufw allow from 192.168.1.0/24 to any port 8787 proto tcp

   sudo ufw status numbered
   ```

2. **Same network.** The phone and the laptop must be on the same Wi-Fi. Guest
   networks often isolate clients from each other.

3. **Reachability test.** Open `http://<laptop-ip>:8787/api/ping` in the phone
   browser. A JSON reply about a missing sync token means the phone can reach
   LetoBank; a timeout means firewall, wrong address or client isolation.

4. **USB fallback.** With USB debugging enabled:

   ```bash
   adb reverse tcp:8787 tcp:8787
   ```

   then set the server to `http://127.0.0.1:8787`. This bypasses Wi-Fi isolation
   but needs the cable.

| Message | Meaning |
|---|---|
| `failed to connect … after 8000ms` | firewall, wrong address, or desktop closed |
| `invalid or missing sync token` | re-scan the QR or paste the token again |
| `unknown account: …` | the account was renamed or deleted on the desktop |
| `date must be YYYY-MM-DD` | a queued row is malformed |

## Building

```bash
export JAVA_HOME=/opt/android-studio/jbr      # Studio's bundled JDK
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the folder in Android Studio and press Run. `local.properties` points at
the SDK (`~/Android/Sdk`); Studio rewrites it if needed.

## Sharing text into it

Select the text of a bank SMS or notification, tap **Share**, pick **LetoBank**
(appears for `text/plain` shares). The form opens with a best-effort draft:

- **Amount** — the first `$`/`MXN`/`USD` amount, else a number after
  `por`/`importe`/`cargo`/`monto`/`total`, else a bare `123.45`-style number.
  `1,250.40` and `1.234,56` are both understood.
- **Payee** — the text after `en`/`at`, falling back to `de`; trailing clauses
  like `con tu tarjeta` are dropped.
- **Expense/income** — switched to income when the text says
  `abono`, `depósito`, `recibiste`, `ingreso`, `nómina`, `reembolso` or
  `salario`.
- **Memo** — the whole shared text, so it stays searchable.

This is heuristic on purpose: nothing is saved until you press **Save**, and
the snackbar reminds you to check the fields. The parser is covered by unit
tests (`./gradlew :app:testDebugUnitTest`).

## What the form sends

| Field | Notes |
|---|---|
| Date | ISO `YYYY-MM-DD`, defaults to today |
| Account | must match a desktop account name |
| Amount + Expense/Income | sent signed; negative is an expense |
| Payee, Memo, Tags, Number | free text |
| Category | optional; type any name (`Parent : Child` builds a subcategory) or pick an existing one — unknown categories are created on the desktop |
| Payment, Status | optional; status defaults to `cleared` |

After **Save**, the form clears for the next capture: amount, payee,
category, memo, tags, number and payment are emptied and status returns to
`cleared`. The date and account stay, since consecutive entries usually
share them.

Reference data (accounts, categories, payees, payments, tags, statuses) comes
from `GET /api/meta` and is cached locally, so the form still works when the
desktop is off. Captures queue up and drain when it is back.

## Layout

```
app/src/main/java/com/letobank/companion/
  MainActivity.kt     navigation between capture and settings
  CaptureScreen.kt    the form, pending outbox and manual "Sync now"
  SettingsScreen.kt   server address, token, test connection
  QueueDb.kt          SQLite outbox (one table)
  ShareParser.kt      amount/payee extraction from shared text
  SyncClient.kt       HttpURLConnection client, no third-party HTTP stack
  Syncer.kt           post + meta refresh, WorkManager periodic job
  Meta.kt, Prefs.kt   cached reference data and settings
  Theme.kt, Ui.kt     dark Material 3 palette and small helpers
```

## Not implemented yet

- Editing or deleting transactions (intentionally: append-only sync).
- Home-screen widget.
- Split transactions and transfers.
- Multi-server profiles.

## License

MIT — see [LICENSE](LICENSE).
