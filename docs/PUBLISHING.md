# Publishing Expense Tracker on Google Play

This is the full path from this repository to a live Play Store listing. The project is already set up for
it: release signing, App Bundle builds, store graphics and a privacy policy. The steps below need your
own Google account, so only you can do them.

Google changes Play Console's rules from time to time. The numbers here (fees, tester counts, API levels)
were correct when written; Play Console always shows the current requirements.

---

## Ready for the first upload (version 1.7.1)

Everything the app itself needs is done. What's left happens in Play Console with your Google account.

| | |
|---|---|
| App bundle | `app-release.aab`, version 1.7.1 (code 10), signed with the upload key (SHA-256 `49:6D:E2:…:29:19`) |
| Package name | `io.github.sophanitkeo.expensetracker` |
| Target SDK | 36 (Android 16); native libraries are 16 KB page aligned |
| Privacy policy | <https://sophanit-keo.github.io/expand-tracker/privacy-policy.html> |
| Contact email | sophanitkeo1803@gmail.com |
| Graphics | `docs/play-store/icon-512.png`, `feature-graphic.png`, `phone/*.png` (8 screenshots); Khmer screenshots in `docs/screenshots/*_km.png`; share card samples in `docs/share/` |
| Texts | Sections 6 (English) and the Khmer listing below |

**Release notes for the first release** (Play asks for them per language):

```
<en-US>
First release: track spending and income, import bank statements (CSV, Excel, PDF), see your cash flow, and record money in dollars, riel and other currencies with automatic exchange rates. English and Khmer.
</en-US>
<km-KH>
កំណែដំបូង៖ កត់ត្រាការចំណាយ និងចំណូល នាំចូលរបាយការណ៍ធនាគារ (CSV, Excel, PDF) មើលលំហូរសាច់ប្រាក់ និងកត់ត្រាប្រាក់ជាដុល្លារ រៀល និងរូបិយប័ណ្ណផ្សេងទៀត ជាមួយអត្រាប្ដូរប្រាក់ស្វ័យប្រវត្តិ។ ភាសាអង់គ្លេស និងខ្មែរ។
</km-KH>
```

Then follow steps 1 and 4–7 below (steps 2 and 3 are done: the upload key exists and the bundle is built).

## Next update: version 1.8.0 (code 11), share cards

1. Build `app-release.aab` (step 3) or take the one attached to the release; its version code is 11, above the 10 already uploaded.
2. **Testing → Closed testing → Alpha → Create new release.** Upload the bundle, paste the release notes below,
   then **Next → Save → Publishing overview → Send changes for review**.
3. After review, testers get the update from the Play Store like any app update.
4. Optional: the phone screenshots in `docs/play-store/phone/` now include `2d_share.png` (the share screen) in place of
   `9b_cash_flow_charts.png`; swap it in **Main store listing → Phone screenshots** (Play allows 8).

Release notes (keep `<en-GB>`, the listing's default language; add the Khmer block only if your listing has Khmer):

```
<en-GB>
New: share your spending as a card. Swipe between five styles (Classic, Ocean, Night, Receipt and a see-through Sticker for photos and stories), then share it as an image or an animated GIF, or save it to your gallery. You can hide the amounts.
</en-GB>
<km-KH>
ថ្មី៖ ចែករំលែកការចំណាយរបស់អ្នកជាកាត។ អូសដើម្បីជ្រើសរើសរចនាប័ទ្មមួយក្នុងចំណោមប្រាំ (បុរាណ មហាសមុទ្រ ពេលយប់ បង្កាន់ដៃ និងស្ទីកឃ័រគ្មានផ្ទៃខាងក្រោយ សម្រាប់រូបថត និង story) រួចចែករំលែកជារូបភាព ឬ GIF មានចលនា ឬរក្សាទុកក្នុងឃ្លាំងរូបភាព។ អ្នកអាចលាក់ចំនួនទឹកប្រាក់បាន។
</km-KH>
```

---

## 0. Decide two things first (they can't be changed later)

| | Current value | Where to change it |
|---|---|---|
| **Package name** (unique ID on Play) | `io.github.sophanitkeo.expensetracker` (permanent once uploaded; based on the GitHub name so it can't clash) | `applicationId` in `app/build.gradle.kts` |
| **Free or paid** | Free | Play Console, when creating the app. A free app can never become paid. |

The app name shown on the store ("Expense Tracker") **can** be changed any time. A more distinctive name
is easier to find and less likely to clash with other apps, for example "Expense Tracker – Cash Flow".

---

## 1. Create a Google Play developer account

1. Go to <https://play.google.com/console/signup> and sign in with the Google account that will own the app.
2. Choose **Personal** (just you) or **Organization** (needs a D-U-N-S number).
3. Pay the one-time **US$25** registration fee and complete **identity verification** (ID document).
   This can take a few days.

> **Testing requirement for new personal accounts:** before you can publish to everyone, you must run a
> **closed test with at least 12 testers who stay opted in for 14 days in a row**. Plan for this: ask
> friends and family with Android phones early (step 6).

---

## 2. Create your upload key (once, keep it safe)

Google Play signs the app for users (**Play App Signing**). You sign each upload with your own
**upload key**. If you lose the upload key, Google can reset it, but that takes time, so back it up.

On your computer (JDK installed, or use Android Studio → *Build → Generate Signed Bundle* which does the same):

```bash
keytool -genkeypair -v -keystore upload-keystore.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

It asks for a password and your name. Then, in the **project root**, create `keystore.properties`.
It's in `.gitignore`, so it's never committed:

```properties
storeFile=upload-keystore.jks
storePassword=YOUR_PASSWORD
keyAlias=upload
keyPassword=YOUR_PASSWORD
```

**Never commit the `.jks` file or the passwords.** Keep a copy of both somewhere safe, such as a password manager.

---

## 3. Build the App Bundle (.aab)

Google Play needs an **App Bundle**, not an APK.

**Option A, on your computer:**

```bash
./gradlew bundleRelease
# → app/build/outputs/bundle/release/app-release.aab
```

If the build prints *"Release build is signed with the DEBUG key"*, `keystore.properties` wasn't found.
Play rejects debug-signed bundles.

**Option B, on GitHub (no Android Studio needed):**

1. Convert the key to text: `base64 -w0 upload-keystore.jks > upload.txt` (on macOS: `base64 -i upload-keystore.jks -o upload.txt`).
2. In GitHub → repository → **Settings → Secrets and variables → Actions**, add:
   `UPLOAD_KEYSTORE_BASE64` (contents of upload.txt), `UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_ALIAS` (`upload`), `UPLOAD_KEY_PASSWORD`.
3. **Actions → Android build → Run workflow**. When it finishes, download the **play-store-bundle** artifact.

**Every update** needs a higher `versionCode` (and usually a new `versionName`) in `app/build.gradle.kts`.

---

## 4. Create the app in Play Console

**Create app** → name *Expense Tracker*, language *English*, **App**, **Free**, accept the declarations.

---

## 5. Fill in "App content" (Policy → App content)

| Section | What to answer for this app |
|---|---|
| **Privacy policy** | `https://sophanit-keo.github.io/expand-tracker/privacy-policy.html` (GitHub Pages, served from `docs/`). |
| **Ads** | No, the app contains no ads. |
| **App access** | All functionality is available without special access (no login). |
| **Content rating** | Fill in the questionnaire. Category: *Utility, Productivity, Communication or Other*. Answer "No" to violence, gambling etc. Expect *Everyone / PEGI 3*. |
| **Target audience** | 18 and over (avoids the extra Families rules; it's a finance app). |
| **Data safety** | **No data collected, no data shared.** Entries stay on the device. The only internet use is downloading public exchange rates; the request contains just the main currency code (e.g. "USD"), no user data. Data can be deleted in the app (Settings → Delete all). |
| **Financial features** | Declare what applies. This is a personal budgeting tool: it doesn't move money, offer loans, or connect to bank accounts. Statements are imported from files on the phone. |
| **Government app / News / Health** | No. |

---

## 6. Store listing (Grow → Store presence → Main store listing)

All graphics are ready in [`docs/play-store/`](play-store/):

| Asset | File | Play's requirement |
|---|---|---|
| App icon | `play-store/icon-512.png` | 512 × 512 PNG |
| Feature graphic | `play-store/feature-graphic.png` | 1024 × 500 PNG/JPEG |
| Phone screenshots | `play-store/phone/*.png` (8) | 2–8, max 2:1 ratio |

Re-render them after UI changes with `./gradlew recordRoborazziDebug`.

**Category:** Finance. **Contact email:** required (shown publicly).

Suggested texts (edit freely):

**App name** (max 30): `Expense Tracker – Cash Flow`

**Short description** (max 80):
`Track spending & income, import bank statements, and see your cash flow.`

**Full description** (max 4000):

```
Know where your money goes, and what's left.

Expense Tracker is a simple, private budget app. Add an expense in seconds, or import your bank statement and let the app do the rest.

SMART CASH FLOW
• Money in, money out, and what's left over each month
• Safe-to-spend per day, counting the salary and bills still to come
• Month-end forecast at your current pace
• Regular income and bills spotted automatically, with their next dates
• Running balance and 6-month charts

IMPORT BANK STATEMENTS
• CSV, Excel (.xlsx) and PDF statements, including password-protected PDFs
• Columns, dates and money in/out detected automatically
• Statement check: totals and balances must add up before you import
• Categories suggested for you, and your choices are remembered
• Already-imported transactions are skipped, so importing twice is safe

CLEAR ANALYTICS
• Spending by category, by day and by month
• Monthly budget with progress on the home screen
• Week, month and year views with insights

SHARE YOUR MONTH
• Turn a week, month or year into a card: Classic, Ocean, Night, Receipt or a see-through Sticker
• Share it as an image or an animated GIF, or save it to your gallery
• Hide the amounts and share just the percentages

PRIVATE BY DESIGN
• No account, no ads, no tracking
• Your entries never leave your phone (the internet is only used for exchange rates)
• Export to CSV whenever you like

Also: English and Khmer, expenses in several currencies with exchange rates updated automatically (USD, EUR, KHR, THB, VND and more), plus dark mode and Material You colours.
```

### Khmer listing (ភាសាខ្មែរ)

The app is fully translated into Khmer, so add a Khmer store listing too: **Main store listing → Manage
translations → Add your own translation text → Khmer – km-KH**. Only the texts are needed: without Khmer
screenshots, Play shows the English ones (`docs/screenshots/*_km.png` are 2.2:1, taller than Play's 2:1 limit). Suggested texts:

**App name** (max 30): `តាមដានចំណាយ – លំហូរសាច់ប្រាក់`

**Short description** (max 80):
`កត់ត្រាចំណាយ និងចំណូល នាំចូលរបាយការណ៍ធនាគារ និងមើលលំហូរសាច់ប្រាក់។`

**Full description:**

```
ដឹងថាលុយរបស់អ្នកចាយទៅណា និងនៅសល់ប៉ុន្មាន។

តាមដានចំណាយ គឺជាកម្មវិធីគ្រប់គ្រងថវិកាដ៏សាមញ្ញ និងឯកជន។ បន្ថែមការចំណាយបានក្នុងពីរបីវិនាទី ឬនាំចូលរបាយការណ៍ធនាគាររបស់អ្នក ហើយទុកឲ្យកម្មវិធីធ្វើការងារដែលនៅសល់។

លំហូរសាច់ប្រាក់ឆ្លាតវៃ
• ប្រាក់ចូល ប្រាក់ចេញ និងចំនួនដែលនៅសល់ប្រចាំខែ
• ចំនួនដែលអាចចាយបានក្នុងមួយថ្ងៃ ដោយគិតទាំងប្រាក់ខែ និងវិក្កយបត្រដែលនឹងមកដល់
• ការព្យាករណ៍ចុងខែតាមល្បឿនចាយបច្ចុប្បន្ន
• ចំណូល និងវិក្កយបត្រប្រចាំ ត្រូវបានរកឃើញដោយស្វ័យប្រវត្តិ

នាំចូលរបាយការណ៍ធនាគារ
• ឯកសារ CSV, Excel (.xlsx) និង PDF រួមទាំង PDF ដែលមានពាក្យសម្ងាត់
• ស្គាល់ជួរឈរ កាលបរិច្ឆេទ និងប្រាក់ចូល/ចេញ ដោយស្វ័យប្រវត្តិ
• ពិនិត្យសរុប និងសមតុល្យ មុនពេលនាំចូល
• ប្រតិបត្តិការដែលបាននាំចូលរួច នឹងត្រូវរំលង

ការវិភាគច្បាស់លាស់
• ការចំណាយតាមប្រភេទ តាមថ្ងៃ និងតាមខែ
• ថវិកាប្រចាំខែ ជាមួយរបារវឌ្ឍនភាពនៅទំព័រដើម

ចែករំលែកខែរបស់អ្នក
• បំប្លែងសប្ដាហ៍ ខែ ឬឆ្នាំ ទៅជាកាត៖ បុរាណ មហាសមុទ្រ ពេលយប់ បង្កាន់ដៃ ឬស្ទីកឃ័រគ្មានផ្ទៃខាងក្រោយ
• ចែករំលែកជារូបភាព ឬ GIF មានចលនា ឬរក្សាទុកក្នុងឃ្លាំងរូបភាព
• លាក់ចំនួនទឹកប្រាក់ ហើយចែករំលែកតែភាគរយ

ឯកជនទាំងស្រុង
• គ្មានគណនី គ្មានការផ្សាយពាណិជ្ជកម្ម គ្មានការតាមដាន
• ទិន្នន័យរបស់អ្នកនៅតែលើទូរសព្ទរបស់អ្នក (អ៊ីនធឺណិតប្រើតែសម្រាប់អត្រាប្ដូរប្រាក់ប៉ុណ្ណោះ)

មានភាសាខ្មែរ និងអង់គ្លេស កត់ត្រាចំណាយជារូបិយប័ណ្ណច្រើន (រៀល ដុល្លារ បាត…) ជាមួយអត្រាប្ដូរប្រាក់ស្វ័យប្រវត្តិ និងរចនាប័ទ្មងងឹត។
```

---

## 7. Test, then release

1. **Testing → Closed testing → Create track.** Upload `app-release.aab`, write release notes ("First release").
2. **Testers:** add an email list (or a Google Group) with **at least 12 people**, then share the opt-in link.
   Testers install from the Play Store link and should keep it installed.
3. Send the release for review (usually a few hours to a few days).
4. After **14 days** with 12+ opted-in testers, go to **Dashboard → Apply for production** and answer the
   questions about your test.
5. Once approved: **Production → Create new release**, upload a bundle (higher `versionCode`), and roll out.
   A **staged rollout** (e.g. 20% first) is a safe way to start.

---

## Checklist

- [ ] Developer account created and verified
- [ ] Package name and app name decided
- [ ] Upload key created and backed up; `keystore.properties` in place (or GitHub secrets added)
- [ ] `./gradlew bundleRelease` → signed `.aab` (no "DEBUG key" warning)
- [ ] Privacy policy email filled in and hosted at a public URL
- [ ] App content: privacy policy, ads, app access, content rating, target audience, data safety, financial features
- [ ] Store listing: name, descriptions, icon, feature graphic, screenshots, category, contact email
- [ ] Closed test with 12+ testers for 14 days
- [ ] Production access approved → production release
