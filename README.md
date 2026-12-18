<div align="center">

<h1>Bhangar Khata</h1>

<p><i>The yard app for an iron scrap business: purchase slips by voice, party khata, stock, trucks to the mill and the daily cash book.</i></p>

</div>

---

## Overview

Bhangar Khata runs the books of a scrap yard from one phone. Speak a purchase and the slip fills itself in, the receipt goes out on WhatsApp, and every party's balance, the yard's stock, each truck's profit and the day's cash stay up to date. It works offline, keeps its data on the phone, and speaks Hindi and English.

Sign in with a mobile number or Google and the whole family shares one khata across their phones, still working offline.

---

## ✨ Key Features

### Slips & Voice
- **Speak a Purchase:** Say one sentence, like "Ramesh jada 120 kilo 28 rupaye", and the slip fills in: seller, grade lines (weight, less, rate), amount paid now and udhaar.
- **Munim, the Assistant:** Tap the orb on any tab and say everything that happened: purchases, counter sales, payments, expenses, trucks, mill weights and rates. Check the cards, then save. If an amount or truck is missing, Munim asks one short question.
- **Receipts on WhatsApp:** The slip as a picture, with the shop's photo, name and address, ruled lines and a PAID or UDHAAR stamp, sent straight into the party's chat.
- **Slips:** Every purchase and counter sale, by day.

### Khata & Cash
- **Party Khata:** Every party with their balance: who we owe and who owes us. Record money given or received and send a statement on WhatsApp.
- **Cash Book:** Opening cash, cash in and out, expenses (labour, diesel and more), then count and close the day.
- **Today:** Today's buying and selling, cash in the galla, how full the next truck is, and mills that still owe money.

### Stock & Trucks
- **Yard Stock:** Kg in the yard per grade, average cost, what it would sell for, and progress toward a full Eicher load.
- **Trucks:** Load a truck for a mill, enter the mill's kata weight, deduction and rate, and see weight loss, deduction %, GST, TDS, profit and net ₹/kg. Record payments from the mill.
- **Mill Scorecard:** Ranks mills by what one kg from the yard actually earned.

### Rates & Insights
- **Today's Rates:** Buy and sell rate per grade. Yesterday's rates carry over until changed.
- **Rate Cards:** Share a mill's or broker's rate message or photo from WhatsApp. Munim reads each grade and rate, turns per-ton rates into per-kg, and can set today's selling rate.
- **Insights:** Margins, week-on-week change, 30-day trends, the best mill quote per grade, and analysis over 7, 30 or 90 days, all worked out on the phone. Plain-language warnings flag thin margins, buying near the mill rate, late mill payments and weight loss at a mill.

### Market Today
- **Morning Market Page:** Gathered by the server at 6 AM: scrap rates in Jalna, Mumbai, Alang and Mandi Gobindgarh, nearby scrap auctions (MSTC, GeM, railway, MSEDCL, MSRTC, municipal) with closing dates, business leads, and the news that matters, in Hindi, Urdu or English.
- **Follow-ups:** The family's shared to-do list of auctions and leads, with a date to act by, marked won, lost or dropped.

### Accounts & Family
- **Sign In:** Mobile number with an SMS code, or Google. The first person starts the business khata; family members join when the owner adds their number or email.
- **Shared Khata:** Every phone sees the same slips, khata, trucks, rates and cash book, and keeps working offline.
- **Settings:** Shop photo, business name, phone and address for receipts, truck size, voice language, GST/TDS % and AI on or off.

Grades come pre-loaded: jada, katran, patra, commercial, casting, engine, motor, pump, bearing, copper, brass and aluminium. More can be added from the rates screen.

---

## Technical Architecture

```text
Language:             Kotlin (Multiplatform, Android target)
UI Framework:         Compose Multiplatform (Material 3)
Architecture:         MVVM
Dependency Injection: Koin
Local Database:       Room
Preferences:          DataStore
Networking:           Ktor
Backend Services:     Firebase (Auth, Firestore, Cloud Functions)
AI (optional):        Soniox (speech to text), Gemini (reading slips and rate cards)
Concurrency:          Kotlin Coroutines & Flow
Min / Target SDK:     30 (Android 11) / 37
```

### Project Layout

```text
androidApp/   Application, MainActivity, launcher icon, BuildConfig for the AI server
shared/       Compose UI, ViewModels, repositories, voice parsing (commonMain), Android voice/WhatsApp (androidMain)
database/     Room entities, DAOs, BhangarDatabase
backend/      Firebase Cloud Functions: voice entry, the assistant, rate cards and the market page
```

Money is stored in paise (`Long`) and weights in kg (`Double`).

### Tech Stack
* **Kotlin Multiplatform** - Shared code, with Android as the only target for now.
* **Compose Multiplatform** - Declarative UI toolkit.
* **Material 3** - Latest Material Design system for beautiful, accessible UIs.
* **MVVM Architecture** - Separation of concerns for maintainable code.
* **Room Database** - The khata, stored on the phone.
* **DataStore** - Settings and preferences, stored on the device.
* **Ktor** - Calls to the AI server.
* **Firebase** - Phone and Google sign-in, plus Firestore sync for the family's shared khata. Without it the app runs on one phone.
* **Cloud Functions** - Soniox hears the audio and Gemini reads it into slips; also rate cards and the daily market page. No Soniox or Gemini key ever goes into the app.
* **Coroutines & Flow** - Asynchronous programming made simple.

### How Sync Works

Every khata table syncs with no per-screen code (`sync/SyncEngine.kt`):

- `businesses/{id}` holds who is in the business and which numbers and emails may join. `businesses/{id}/rows/{table~id}` holds every row of every khata table. Rules are in `backend/firestore.rules`.
- When a table changes, each row's hash is compared with the one it last synced with, and changed or deleted rows go up. One listener brings other phones' changes down.
- A new phone pulls the family's khata before it pushes anything. If two phones change the same row at once, the later write wins.
- Signing out empties the khata on that phone; it comes back from the cloud on signing in.

---

## Setup & Installation

### Prerequisites

* Android Studio (latest version recommended)
* JDK 11 or higher
* An Android 11 (API 30) or newer device

### Steps

1. **Clone the Repository**
```bash
git clone https://github.com/MohammadAliUstad/BhangarKhata.git
cd BhangarKhata
```

2. **Firebase Configuration (optional)**
* Without Firebase the app runs on one phone, with no sign-in or sync.
* To turn on accounts and the shared khata, create a project in the [Firebase Console](https://console.firebase.google.com/), download its `google-services.json` and place it in the `androidApp/` directory.
* In **Authentication**, enable the **Phone** and **Google** sign-in providers, and create a **Cloud Firestore** database with the rules in `backend/firestore.rules`.

3. **AI Server (optional)**

Without the server, the phone's own voice typing gives text and the on-device parser reads it. With it, the app records the audio itself and the server reads it.

* On the Firebase **Blaze** plan (needed for outbound calls):
```bash
cd backend
firebase use --add
cd functions && npm install
firebase functions:secrets:set SONIOX_API_KEY
firebase functions:secrets:set GEMINI_API_KEY
firebase functions:secrets:set APP_KEY
firebase deploy --only functions
```
* Put the function's base URL and the same APP_KEY in `local.properties` (it is git-ignored):
```properties
ai.baseUrl=https://asia-south1-<your-project>.cloudfunctions.net
ai.appKey=<the APP_KEY value>
```
* Rebuild the app. Settings will say "AI server connected".

4. **Build & Run**
* Open the project in Android Studio
* Sync Gradle files
* Select the `androidApp` configuration and your target device
* Click Run ▶️

---

## Roadmap

- **Slip photo:** Photograph a handwritten slip or a mill weighbridge slip and fill the entry from it.
- **Paid market data:** BigMint or SteelMint price feeds, a metals price API, GSTIN lookup, the WhatsApp Business API, Google Maps for mill distances and freight, and auction alerts.
- **GST helpers:** RCM on purchases from unregistered sellers, a TDS credit tracker, and e-way bill details for each truck.

---

## 🤝 Contributing

Pull requests are welcome: fork the repo, make your change on a branch, and open a pull request against `main`.

---

## 📄 License

Bhangar Khata is free and open source software, licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`). See [`LICENSE`](LICENSE) for the full text and [`NOTICE.md`](NOTICE.md) for the copyright notice and additional terms.

In short, you may use, study, modify and share the code. If you distribute a modified version, you must release its full source code under the same license and keep the copyright notices.

- **Google libraries:** an additional permission allows the app to be built with Firebase and Google Play services.

### Name and branding

The license covers the code, not the brand. The **Bhangar Khata** name, the **Yugen Tech** name, the logo and the app icon are **not** licensed under the GPL and remain all rights reserved.

If you publish a fork, give it a different name, icon and application ID, and don't present it as an official Bhangar Khata release. You're welcome to describe it as "based on Bhangar Khata" and link back here. See [`NOTICE.md`](NOTICE.md) for details.

### Contributing and licensing

By submitting a pull request, you agree that your contribution is licensed under GPL-3.0-or-later.

---

## Contact

Found a bug or have an idea? [Open an issue](https://github.com/MohammadAliUstad/BhangarKhata/issues) or [send an email](mailto:mohammadaliustad@gmail.com).

Bhangar Khata is made by [Mohammad Ali Ustad](https://github.com/MohammadAliUstad) under [Yugen Tech](https://play.google.com/store/apps/developer?id=Yugen+Tech).
