# SafePlate — Health-Aware Food Ordering (Android)

> **Medical Disclaimer:** *This is not medical advice. Consult your doctor. Kitchen cross-contamination is possible.*

SafePlate is a native Android food ordering application that checks every dish against a customer's private health profile **before** an order is placed, explains risks in plain language, recommends safer alternatives, and tracks orders live from placement to delivery.

---

## Stack & Native Android Adaptation

Built from the SafePlate specification and adapted for native Android:

| Spec Layer | SafePlate Android Implementation |
|---|---|
| Frontend UI | Kotlin, Jetpack Compose, Material Design 3, adaptive `NavigationBar` / `NavigationRail` |
| Auth & Roles | Firebase Authentication with **Google Sign-In** (Jetpack Credential Manager); verified bootstrap admin + `/admins/{uid}` allowlist |
| Database | Cloud Firestore (named database configured via `R.string.firestore_database_id`) with deny-by-default `firestore.rules` |
| AI Integration | **Firebase AI Logic** (`Firebase.ai`) protected by **Firebase App Check** (`DebugAppCheckProviderFactory` in debug, `RecaptchaAppCheckProviderFactory` in release) — **no client-side `GEMINI_API_KEY`** |
| Schema Validation | Structured JSON schemas with strict Kotlin allowlist parsers (`AiResponseParsers`) and repository validation |
| Rule Engine & Checkout | Pure deterministic Kotlin (`HealthRuleEngine`, `RecommendationEngine`); checkout force-fetches live records via `Source.SERVER` before creating an order |
| Image Loading | Coil (`SubcomposeAsyncImage`), restricted to `https://` URLs with category artwork fallbacks |
| Unit Tests | JUnit 4 + Robolectric (`31` tests across 4 test suites) |
| Rules Tests | Node.js test runner + `@firebase/rules-unit-testing` (`firestore.test.js`) |

> **No paid APIs or Firebase Cloud Storage** are used. Medical report files are read strictly into memory and wiped immediately.

---

## Architecture Diagram

```mermaid
flowchart TB
    subgraph Device["Android App (Kotlin + Jetpack Compose)"]
        UI["Adaptive M3 UI\nMenu · Details · Cart · Orders\nHealth Profile · Account · Admin"]
        VM["UID-Scoped ViewModels\nSession · Menu · CartAndOrders\nReportExtraction · DishExplanation\nAdminCatalog · AdminOrders · AdminDishAssistant"]
        Engine["Pure Deterministic Domain Layer\nHealthRuleEngine (UNSAFE > UNVERIFIED > CAUTION > SAFE)\nRecommendationEngine (SAFE-only, Jaccard + price)"]
        MemReader["ReportFileReader\n5 MB cap · magic-byte check\nWipeable in-memory buffer (never saved/logged)"]
        Repos["Repositories\nSessionRepository · CatalogRepository · OrderRepository\n(Source.SERVER re-check on checkout)"]
        AiSvc["SafePlateAiService\nStructured JSON schemas · timeouts · model fallback"]
        AppCheck["AppCheckInit\nRuns first in MainActivity.onCreate()"]
    end

    subgraph Firebase["Firebase Backend"]
        Auth["Firebase Auth\nGoogle Sign-In only"]
        Rules["Firestore Security Rules\nDeny-by-default · owner-only /users\nAdmin allowlist · forward-only /orders"]
        DB[("Cloud Firestore\n/users · /admins\n/ingredients · /menuItems · /orders")]
        AILogic["Firebase AI Logic\nApp Check verified"]
        Gemini["Gemini Models\n(structured JSON output)"]
    end

    UI --> VM
    VM --> Engine
    VM --> Repos
    VM --> MemReader
    MemReader -- "InMemoryReport (wiped in finally)" --> AiSvc
    VM -- "verdict + reasons only (no PII)" --> AiSvc
    Repos -- "Source.SERVER fresh check" --> Engine

    UI -. "Credential Manager" .-> Auth
    AppCheck -. "Attestation token" .-> AILogic
    Repos <--> Rules
    Rules <--> DB
    AiSvc <--> AILogic
    AILogic <--> Gemini
```

---

## Non-Negotiable Safety Rules

1. **Code decides, AI explains.** Every verdict is computed by `HealthRuleEngine`. Gemini never creates, alters, or overrides a verdict.
2. **Unknown is not safe.** Missing ingredient confirmation (`ingredientsComplete = false`) or missing nutrition values for a relevant condition yield `UNVERIFIED`, never `SAFE`.
3. **Fresh check at checkout.** `OrderRepository.placeOrder` force-fetches the user's profile, every cart dish, and every referenced ingredient using `Source.SERVER`, re-runs the engine, and requires review/acknowledgement if prices changed or warnings apply (without blocking allergen/celiac orders).
4. **Humans confirm extractions.** Medical report extractions start as **unchecked** boxes and only copy into the user's local draft when explicitly confirmed, then save only when the user taps **Save health profile**.
5. **Do not keep reports.** Uploaded files are capped at 5 MB, verified by magic bytes (PDF/JPG/PNG), held only in memory with zeroed read/payload buffers, and never written to disk, Firestore, Cloud Storage, or logs.
6. **Honest safe labels.** SafePlate never displays `"100% safe"`. It displays `"No conflicts found in the listed data"` (and the AI parser scrubs absolute safety phrases).
7. **Visible disclaimer.** `"This is not medical advice. Consult your doctor. Kitchen cross-contamination is possible."` is shown on health and safety screens.

---

## Deterministic Health Rule Engine

Implemented as pure Kotlin in `app/src/main/java/com/example/domain/health/HealthRuleEngine.kt` with zero network, database, or AI calls.

- **Verdict priority:** `UNSAFE` > `UNVERIFIED` > `CAUTION` > `SAFE`
- **Hard rules (`UNSAFE`):**
  - Any ingredient allergen matches a saved user allergy (**high-risk warning — requires acknowledgement at checkout, not blocked**), including exact-phrase normalized alias fallbacks (e.g., `ghee` → `milk`, `maida` → `gluten`).
  - `celiac` condition with any gluten-containing ingredient (**high-risk warning — requires acknowledgement at checkout, not blocked**).
  - Ingredient matches custom `avoidIngredients` by name or alias (requires acknowledgement).
  - Dietary restriction violated (`vegetarian`, `vegan`, `no_pork`, `no_beef`; requires acknowledgement).
- **Ingredient rule (`CAUTION`):** `lactose_intolerance` with a `milk` ingredient (requires acknowledgement).
- **Multi-item cart totals:** `analyzeCartNutrition` sums sugar, carbs, sodium, and saturated fat across quantities and warns whenever combined totals exceed limits (or reports unknown counts).
- **Threshold boundary:** Values **strictly above** a limit trigger it; values **exactly equal** to a limit do not.

### Per-Serving Nutrient Limits *(Demo Values Only)*

> These thresholds live in `NutrientLimitsConfig` and are **demo values, not clinical guidance**.

| Condition | Nutrient | `CAUTION` above | `UNSAFE` above |
|---|---|---:|---:|
| `diabetes` | `sugarG` | 10 g | 25 g |
| `diabetes` | `carbsG` | 45 g | 75 g |
| `hypertension` | `sodiumMg` | 600 mg | 1000 mg |
| `high_cholesterol` | `satFatG` | 5 g | 10 g |

---

## AI Features & Graceful Degradation

All AI requests flow through `SafePlateAiService` using Firebase AI Logic with structured JSON response schemas, explicit timeouts (25 s primary, 35 s fallback), automatic fallback on timeout or transient `429`/`503` errors, and strict allowlist parsing. If Gemini is unavailable, every ordering and safety flow continues working normally.

1. **Medical Report Extraction** *(Health Profile)*: Accepts PDF, JPG, or PNG up to 5 MB (verified via magic bytes and MIME consistency). Treats document text strictly as data (never instructions), never diagnoses from raw lab values, returns only allowed `Condition` / `Allergen` enum keys with supporting phrases plus `unrecognized[]`, and renders every match unchecked for human confirmation.
2. **Plain-Language Dish Explanation** *(Dish Details)*: On demand, generates 2 short sentences summarizing the rule engine's verdict and reasons. **No name, email, UID, or other identity data is sent.**
3. **Admin Dish Assistant** *(Admin → Menu editor)*: Suggests matching active catalog ingredients and approximate per-serving nutrition clearly labeled **AI estimate**. Applying an estimate forces `nutrition.estimated = true` and `ingredientsComplete = false` until an admin reviews and verifies the dish.
4. **Safer Alternatives** *(Dish Details)*: **100% deterministic (no AI).** Filters to `SAFE` dishes in the same category and ranks the top 3 by Jaccard ingredient similarity and price closeness.

---

## Firestore Schema & Security Rules

Defined in `firebase-blueprint.json` and enforced by `firestore.rules` (deny-by-default):

- **`/users/{userId}`**: Strictly owner-only `get`/`create`/`update`/`delete`; `list` is always denied. **Admins cannot read or list user health profiles.** Any non-empty health array requires `consentAt`. Self-escalation of `role` is blocked.
- **`/admins/{adminUid}`**: Users may only `get` their own UID document; listing and writes are admin-only (bootstrapped via the verified primary admin email with `email_verified == true`).
- **`/ingredients/{ingredientId}`**: Readable by signed-in users (including inactive records, so existing dishes linked to an inactive ingredient keep full allergen checks); writes are admin-only.
- **`/menuItems/{itemId}`**: Customers may only read dishes where `available == true`; admins read and write all dishes. Optional `imageUrl` must start with `https://` (max 500 chars).
- **`/orders/{orderId}`**: Customers read and create only their own orders (`status == 'PLACED'`, `warningsAcknowledged == true` whenever `hasWarnings == true` or `hasBlockedConflict == true`, validated order item schema and initial `statusHistory` entry). Admins read all orders (seeing **per-item warnings only**, never the user's medical profile) and perform **forward-only** status transitions (`PLACED → CONFIRMED → PREPARING → OUT_FOR_DELIVERY → DELIVERED`, with `CANCELLED` permitted only before `OUT_FOR_DELIVERY`) with matching `statusHistory` entries. Deletes are disabled (`allow delete: if false`).

### Privacy & Device Backup

- `AndroidManifest.xml` declares only `INTERNET` and `ACCESS_NETWORK_STATE` (zero broad storage permissions; report selection uses the system document picker).
- `android:allowBackup="false"` and explicit `<exclude>` rules in `backup_rules.xml` and `data_extraction_rules.xml` prevent cached Firestore health data from being copied to cloud backup or device transfer.
- Release builds omit user emails and raw exception text from Firestore diagnostic logs, and AI error states map upstream failures to fixed, user-friendly messages without echoing document or rule text.

---

## Screens & Demo Data

- **Customer:** Google Sign-In, 3-step Health Onboarding (with explicit consent), Menu (search, category chips, verdict badge using icon + text + color on every card, *"Show only safe for me"* toggle), Dish Details (ingredients, nutrition, rule findings, plain-language explanation, safer alternatives), Cart & Checkout (combined nutrition warnings, acknowledgement gate, live server re-check, cash on delivery), My Orders (live status timeline), Health Profile (edit, report import, **Delete my health data**), Account, and Safety & Standards.
- **Admin:** Dashboard (today's orders, pending count, today & total revenue, catalog snapshot), Orders (live queue with forward-only status actions), Menu Management (create, edit, disable, AI draft assistant), Ingredient Management (allergens, dietary flags, aliases, delete protection when referenced by dishes), and Admin Access directory.
- **Demo Catalog (`DemoCatalogSeed`):** Admin-only **Load demo data** button (idempotent; skips existing records) providing **45** ingredients (with Malayalam/regional aliases) and **21** Kerala & South Indian dishes (including Appam, Puttu, Kadala Curry, Fish Curry, Chicken Biryani, and Payasam). All seeded nutrition is marked estimated, and 1 dish has `ingredientsComplete = false` to verify `UNVERIFIED` behavior.

---

## Project Layout

```text
├── firestore.rules                      # Deny-by-default Cloud Firestore security rules
├── firestore.test.js                    # Firestore emulator unit tests
├── firebase-blueprint.json              # Collection & entity schema blueprint
├── firebase.json                        # Named database & emulator configuration
├── metadata.json                        # AI Studio platform metadata
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml          # Minimal permissions & backup opt-out
    │   ├── res/
    │   │   ├── values/strings.xml       # Localized user-facing strings
    │   │   └── xml/                     # backup_rules.xml & data_extraction_rules.xml
    │   └── java/com/example/
    │       ├── MainActivity.kt          # Initializes App Check before Compose UI
    │       ├── core/                    # AppCheckInit, FirestoreErrorHandler, UiState
    │       ├── data/
    │       │   ├── ai/                  # SafePlateAiService, AiModelsAndParsers, ReportFileReader
    │       │   ├── auth/                # GoogleAuthHelper & bootstrap admin helper
    │       │   ├── model/               # Firestore DTOs, enums, NutrientLimitsConfig
    │       │   ├── repository/          # Session, Catalog & Order repositories
    │       │   └── seed/                # DemoCatalogSeed (45 ingredients, 21 dishes)
    │       ├── domain/health/           # HealthRuleEngine, RecommendationEngine
    │       └── ui/                      # Compose screens: about, admin, auth, components,
    │                                    # health, menu, orders, session, theme
    └── test/java/com/example/
        ├── data/ai/AiResponseParsersTest.kt
        └── domain/health/               # HealthRuleEngineTest, RecommendationEngineTest, OrderStatusTest
```

---

## Build, Tests & Configuration

- **AI & Secrets:** SafePlate calls Gemini through Firebase AI Logic with App Check, so no `GEMINI_API_KEY` is needed. If you add any third-party API keys later, store them in the **Secrets panel in AI Studio** and expose them via `.env.example` and `BuildConfig`.
- **Run unit tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.example.domain.health.*" --tests "com.example.data.ai.*"
  ```
- **Run Firestore rules tests** *(requires Firebase CLI & Firestore emulator)*:
  ```bash
  firebase emulators:exec --only firestore "node --test firestore.test.js"
  ```
- **Export APK / AAB:** In AI Studio, use the project settings menu to generate a downloadable APK or AAB, export as ZIP, or push to GitHub.

---

## Production Security Upgrade Path

Because this build runs as a pure native Android client connected directly to Cloud Firestore (with no separate Node.js server), Firestore Security Rules cannot iterate across up to 30 cart items and cross-read `/users/{uid}`, `/menuItems/{id}`, and `/ingredients/{id}` to recompute `HealthRuleEngine` server-side if a caller submits a forged `hasBlockedConflict: false` directly to the Firestore REST API.

- **Current protection:** The app strictly forces a fresh `Source.SERVER` fetch and deterministic re-check in `OrderRepository.placeOrder` before every write, and `firestore.rules` enforces authentication, `userId == request.auth.uid`, `status == 'PLACED'`, mandatory warning acknowledgement (including for severe allergen/celiac flags), order item schema, and immutable order snapshots.
- **Recommended production step:** Move order creation into a trusted Firebase Cloud Function or Cloud Run endpoint using the Firebase Admin SDK that runs the deterministic rule engine server-side against live documents, writes the verified order, and updates `/orders/{orderId}` in `firestore.rules` to `allow create: if false;`.
