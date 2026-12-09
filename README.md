# Expense Tracker

An Android app for tracking daily expenses and income, and seeing where your money goes and what's left, with interactive charts.
Built with Kotlin, Jetpack Compose and Material 3. Everything is stored on the device and there's no account. The internet is used only to download exchange rates, and that can be turned off.
Available in **English** and **ខ្មែរ (Khmer)**.

<p>
  <img src="docs/screenshots/1_home.png" width="230" alt="Home screen">
  <img src="docs/screenshots/2_analytics.png" width="230" alt="Analytics: category breakdown">
  <img src="docs/screenshots/2c_analytics_insights.png" width="230" alt="Analytics: trend and insights">
</p>
<p>
  <img src="docs/screenshots/3_history.png" width="230" alt="Transaction history">
  <img src="docs/screenshots/4_add_expense.png" width="230" alt="Add expense">
  <img src="docs/screenshots/1_home_dark.png" width="230" alt="Home screen, dark theme">
</p>
<p>
  <img src="docs/screenshots/9_cash_flow.png" width="230" alt="Cash flow summary and smart insights">
  <img src="docs/screenshots/9b_cash_flow_charts.png" width="230" alt="Cash in vs cash out and running net charts">
  <img src="docs/screenshots/9c_cash_flow_recurring_dark.png" width="230" alt="Regular income and bills, dark theme">
</p>
<p>
  <img src="docs/screenshots/2d_share.png" width="230" alt="Share cards: swipe between styles">
  <img src="docs/share/night.png" width="230" alt="Share card, Night style">
  <img src="docs/share/sticker-on-photo.png" width="230" alt="See-through sticker on a photo">
</p>
<p>
  <img src="docs/screenshots/7_import_review.png" width="230" alt="Statement check and review">
  <img src="docs/screenshots/8_import_done.png" width="230" alt="Cash flow vs statement after import">
  <img src="docs/screenshots/10_cash_flow_statement.png" width="230" alt="Bank statement and balance in cash flow">
</p>
<p>
  <img src="docs/screenshots/0_welcome_km.png" width="230" alt="Welcome screen in Khmer, with the English / Khmer switch">
  <img src="docs/screenshots/1_home_km.png" width="230" alt="Home screen in Khmer">
  <img src="docs/screenshots/9_cash_flow_km.png" width="230" alt="Cash flow in Khmer">
</p>

## Features

- **English and ខ្មែរ (Khmer)**: pick the language on the welcome screen or in Settings → Language, or follow the phone's language. Every screen, message, plural, date, month and weekday name and chart label is translated, and Khmer text gets taller line spacing so its vowels and subscripts are never clipped. The choice is kept across restarts and shows in Android's per-app language settings (Android 13+).
- **Smooth start**: a short welcome on first launch picks your currency from the phone's region and sets an optional budget. A splash screen avoids any theme flash, there are fade-through transitions and predictive back, totals glide to new values, and key actions give haptic feedback.
- **Several currencies**: tap the currency on the amount to enter an expense or income in another currency (say riel while your main currency is dollars). Type the exchange rate the usual way round ("1 USD = 4,100 ៛"); the entry shows what it counts as in your main currency, and the rate is remembered for next time. Each entry keeps its own rate, lists show both amounts, and **Settings → Exchange rates** lets you add, change or remove rates. Changing the main currency re-expresses saved rates in it.
- **Automatic exchange rates**: with **Update rates automatically** on (the default), today's rates are downloaded when the app opens (at most twice a day), when you add a currency, or with **Update now**, from [ExchangeRate-API](https://www.exchangerate-api.com)'s open endpoint with the open-source [currency-api](https://github.com/fawazahmed0/exchange-api) as a fallback. Picking a currency you haven't used fills in today's rate. Only the main currency code is sent. Offline, the saved rates keep working.
- **Fast entry**: **Quick fill** chips for things you enter often (one tap fills note, category and amount), the **category is picked from your note** as you type ("Grab" → Transport), "Saved · **Undo**" after every save, edit or delete, **Duplicate** an entry, switch between Expense and Income, big amount field, color-coded categories (12 for spending, 7 for income: Salary, Business, Interest & investments, Refunds, Gifts received, Transfers in, Other), quick "Today / Yesterday" dates, optional note.
- **Home dashboard**: this month's total vs. last month, a monthly budget progress bar, today and this week, last 7 days chart, top categories and recent transactions.
- **Analytics** by week, month or year (step back through past periods):
  - Donut chart by category (top 5 plus the rest grouped), with a legend that shows each share and amount
  - Column chart of daily (or monthly) totals; tap a column to see its value
  - 6-month trend line; tap a point to see its value
  - Insights: biggest category, largest expense, the weekday you spend most, daily average, change vs. the previous period
- **Smart cash flow** (Analytics → Cash flow, and a card on Home):
  - Cash in, cash out, what's left over, and how much of your income you kept compared with last period
  - **Safe to spend per day** for the rest of the month. It counts salary that hasn't arrived yet and regular bills that are still due.
  - **Month-end forecast**: expected money in and out at your current pace (monthly bills are left out of the daily pace, so rent doesn't skew it)
  - **Regular income & bills**, found automatically: anything that comes back about once a month, in consecutive months, on a similar day and for a similar amount. Each shows its next expected date; tap one to log it.
  - How much of your income goes on regular bills, your main income sources, and how many recent months you spent more than came in
  - Charts: cash in vs cash out (bars going up and down from zero), running net through the period, and the last 6 months
- **Share cards** (the share button on Analytics → Spending), Strava-style: swipe between five designs for the week, month or year you're looking at, each with its own animation:
  - **Classic**, **Ocean** (donut of categories), **Night**, **Receipt**, and a see-through **Sticker** to put on top of a photo or story
  - Share as an **image (PNG)** or an **animated GIF** (the card's animation, looping), or **Save to gallery** (Android 10+)
  - **Show amounts** off hides every amount and keeps the percentages and chart, for sharing in public
  - In English or Khmer, like the app. The preview, the PNG and every GIF frame are drawn by the same code, so what you see is what you share.

  <p>
    <img src="docs/share/classic.gif" width="200" alt="Classic card, animated GIF">
    <img src="docs/share/ocean.png" width="200" alt="Ocean card">
    <img src="docs/share/receipt.png" width="200" alt="Receipt card">
  </p>
- **History**: browse by month, filter by All / Spending / Income and by category, search notes across **all months**, swipe left to delete (with Undo), tap to edit.
- **Import bank statements** (CSV, Excel .xlsx or PDF) from History, Settings or the empty Home screen:
  - Columns are detected automatically (Date, Description, Amount or Money in/out, DR/CR). The date format is detected too, including telling 03/11 = 3 Nov apart from 11 Mar.
  - PDFs are read using where each word sits on the page, so Money in / Money out / Balance columns are told apart. If there's no column header, the running balance decides whether money went in or out. Password-protected PDFs are supported.
  - On the review screen, spending and money coming in (imported as income) are pre-selected, each with a suggested category. Duplicates are unticked: rows already imported, or ones that match something you typed in.
  - **Statement check** before you import: money in and out are compared with the statement's printed totals, and opening balance + in − out with the closing balance. When the file has a running balance, it decides whether each row was money in or out. If a row is still the wrong way round, tap ⇅ on it and the check updates.
  - Handles dates printed with a time (`15/11/2026 10:32`), amounts with dot thousands (`40.000`), and the many ways banks mark money in: `+1,000.00`, `CR 1,000.00`, Credit / Cash In / Received / Money In columns, and Type columns ("Money In", "Income", "DR/CR").
  - The statement is saved. The Cash flow tab shows your **bank balance** and checks that your cash flow for the statement's dates still matches it. If it doesn't, it says why: other entries in those dates (sample data or typed in by hand), or statement rows that weren't imported.
  - Change a category once and it's remembered for that merchant in future imports. Re-importing the same file won't create duplicates.
  - The file is read on the phone; nothing is uploaded.
- **Settings**: main currency (USD, EUR, KHR, THB, VND and 7 more), exchange rates, monthly budget, language (English / ខ្មែរ / phone language), light/dark/system theme, Material You dynamic color (Android 12+), CSV export through the share sheet (with the original amount and currency), remove imported transactions (to re-import), delete all.

## Install on your phone

**Easiest:** open the repository's **Actions** tab on GitHub, open the latest *Android build* run, and download the `expense-tracker-apks` artifact. Copy `app-release.apk` to your phone and open it. You'll need to allow installing from unknown sources.

**From source:** open the project in Android Studio (latest stable) and press Run, or use the command line with JDK 17+ and the Android SDK:

```bash
./gradlew assembleRelease     # → app/build/outputs/apk/release/app-release.apk (~8.5 MB, mostly PDF fonts)
./gradlew installDebug        # install a debug build on a connected device
```

> Without an upload key, the release build is signed with the debug key so it installs directly on your phone.

## Publish on Google Play

Everything is set up: release signing from `keystore.properties` (or GitHub secrets), `./gradlew bundleRelease`
for the App Bundle, store graphics in [`docs/play-store/`](docs/play-store/), and a
[privacy policy](docs/privacy-policy.md). Follow the step-by-step guide in **[docs/PUBLISHING.md](docs/PUBLISHING.md)**.

## Tech stack

| Area | Choice |
|---|---|
| UI | Jetpack Compose, Material 3, edge-to-edge, light/dark and dynamic color |
| Languages | English (`values/`) and Khmer (`values-km/`) string resources with plurals; per-app language through AppCompat (`locales_config.xml`) |
| Charts | Hand-written with Compose `Canvas` (no chart library): donut, column, smoothed line |
| Storage | Room (expenses, learned merchant categories), DataStore Preferences (settings); exported schemas in `app/schemas` |
| Exchange rates | `HttpURLConnection` + `org.json` (no SDK, no key): open.er-api.com, falling back to cdn.jsdelivr.net/npm/@fawazahmed0/currency-api |
| Share cards | `android.graphics` drawing (one renderer for preview, PNG and GIF frames); own animated-GIF encoder (median-cut palette, LZW); `FileProvider` + the share sheet, MediaStore for the gallery |
| Statement import | Own CSV and .xlsx readers; [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) for PDF text |
| Architecture | MVVM: `ViewModel` + `StateFlow`, a single-activity Navigation Compose app, a small manual DI container |
| Min / target SDK | 26 (Android 8.0) / 36 |

```
app/src/main/java/com/expensetracker/
├── data/        Room entity + DAO, repositories, settings (main currency, exchange rates)
├── domain/      Analytics.kt (spending), CashFlow.kt (in/out, recurring items, forecast), Exchange.kt (rates) — pure Kotlin, unit-tested
├── importer/    statement import: CSV/XLSX readers, column detection, PDF parser, category guesser
├── ui/
│   ├── charts/      DonutChart, BarChart, LineChart, CashFlowChart (diverging in/out)
│   ├── components/  cards, rows, category colors and icons
│   ├── home/ history/ analytics/ edit/ settings/ importer/   one screen + ViewModel each
│   ├── share/       share cards: styles (ShareCard.kt), the share screen, PNG/GIF export
│   └── theme/       colors, typography, shapes
└── util/        money/date formatting, amount input sanitizing, GIF encoder
```

## Tests

```bash
./gradlew testDebugUnitTest        # all tests
./gradlew recordRoborazziDebug     # also re-record docs/screenshots/*.png
```

- `AnalyticsTest`, `FormatTest`, `ChartScaleTest`: the calculations and formatting
- `CashFlowTest`: in/out totals, savings rate, recurring detection, safe-to-spend and forecast, overspent months
- `AddExpenseFlowTest`: adds an expense through the real UI and checks it's saved and listed
- `ParsersTest`: amounts, dates, CSV, column detection and PDF layouts (column headers, running balance, DR/CR, newest-first)
- `StatementAccuracyTest`: regressions for wrong imports (time after date, dot thousands, all-positive amounts with a balance column), printed totals and balances
- `StatementStatusTest`: statement vs cash flow comparison and its explanations
- `MoneyInFormatsTest`: 11 ways statements show money in vs money out
- `RateSourceTest`, `RatesUpdaterTest`: real responses from both rate services, saving downloaded rates, twice-a-day timing, offline, and a main-currency change mid-download
- `ExchangeTest`: rate direction, conversion, re-basing rates on a new main currency, storage
- `MultiCurrencyFlowTest`: an expense in riel converted and its rate remembered, a missing rate, editing keeps currency and rate, adding a rate in Settings, today's rate filled in, Update now
- `SmoothFlowsTest`: first-run setup, existing users skipping it, quick fill, Save → Undo, category from the note, duplicate, logging a recurring item, search across months
- `ImporterIntegrationTest`: real generated PDF (plain and password-protected) and .xlsx files, plus database upgrades from v1, v2, v3 and v4
- `ImportFlowTest`: picks a CSV statement, checks it adds up (and that ⇅ breaks and restores the check), imports it, confirms the cash flow matches the statement, then re-imports to check for duplicates
- `GifEncoderTest`: GIFs read back by the JDK's own decoder: exact flat colours, frame delays, endless loop, transparency, and a big noisy image that refills the LZW table
- `ShareCardsTest`: every card style at full size (opaque cards, see-through sticker), the animation from start to finish, hidden amounts, Khmer cards, the PNG and the animated GIF files (writes the samples in `docs/share/`)
- `ShareFlowTest`: Analytics → Share → GIF hands an animated GIF to the share sheet; a sticker is shared as a transparent PNG (GIF is off for it); an empty period has nothing to share
- `Light/Dark/KhmerScreenshotTest`: drives the real app with sample data and captures every screen, in English and in Khmer (Robolectric + Roborazzi, no emulator needed)
- `TranslationCatalogTest`: every English string has a Khmer translation with the same placeholders, and Khmer plurals use the one form Android asks for
- `KhmerLocaleTest`: Khmer resources, plurals and month names are used when the phone (or app) is set to Khmer
