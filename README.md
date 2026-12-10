# FitTrack

An offline Android app for tracking food, calories, nutrition and body composition, built for Indian meals and gym goals.

## Features (v0.3)
- **Multiple users:** add, switch, edit and delete profiles. Each profile has its own details, targets,
  food log, weight and body-fat history. Saved foods and recipes are shared on the phone.
- **Onboarding & personal calorie target:** Mifflin-St Jeor BMR × activity ± goal, with a safety floor. Editable any time.
- **Food logging:** 1,069 foods (INDB Indian dishes + common staples). Smart search with synonyms
  (anda → egg, dahi → curd), typo tolerance (chiken → chicken) and cooking words (grilled chicken).
- **Cooking methods:** raw staples (chicken, eggs, rice, dal, paneer, potato...) can be logged as boiled,
  grilled, pan-fried, curry... with "weighed raw / weighed cooked" conversion and absorbed oil.
- **Faster logging:** favourites, recent foods, remembered portions, repeat yesterday's meal.
- **My foods & recipes:** saved custom foods, recipe builder (ingredients ÷ servings), edit any food's values.
- **Body fat:** best available method: measured value > waist-based Relative Fat Mass > BMI-based (Deurenberg),
  clearly labelled *Estimated* vs *Measured*; fat mass, lean mass, BMI, trend chart.
- **Progress:** weight with 7-day average, body-fat trend, weekly summary (avg calories/protein,
  estimated energy balance ≈ kg fat using ~7,700 kcal/kg, with caveats), 7-day calorie chart.
- **Backup:** export/import all data as a JSON file.
- Offline; v0.1/v0.2 data is imported automatically into the first profile.

## Architecture
```
app/src/main/java/com/nivitus/fittrack/
├── data/
│   ├── model/Models.kt              # Nutrients, FoodItem, Preparation, LogEntry, BodyEntry, Profile ...
│   ├── food/                        # FoodDataSource, search (synonyms + typos), INDB asset source, user foods
│   ├── db/                          # Room: entities (all personal rows keyed by profileId), DAOs, database
│   ├── repo/FitRepository.kt        # rows <-> models; LegacyPrefsReader imports v0.1/v0.2 data once
│   └── backup/Backup.kt             # JSON backup format + restore
├── domain/                          # Pure Kotlin, unit-tested:
│   ├── CalorieCalculator.kt         #   BMR / TDEE / macro targets
│   ├── BodyFatCalculator.kt         #   Deurenberg, RFM, US Navy; categories
│   ├── BodyComposition.kt           #   current estimate + single-method trend series
│   ├── Cooking.kt                   #   raw/cooked conversion + absorbed oil
│   └── Trends.kt                    #   7-day average, weekly summary, 7,700 kcal/kg labelling
├── ui/AppViewModel.kt               # state for the ACTIVE profile (Flows from Room)
├── ui/FitTrackApp.kt                # navigation
└── ui/{onboarding,home,food,progress,profile,components,theme}/
```
- **Profiles are isolated in the database:** every personal table has a `profileId` column with a
  foreign key (`ON DELETE CASCADE`), and every query filters by it.
- **Swapping the nutrition source:** implement `FoodDataSource` (Open Food Facts, an LLM parser in v0.4...).
- **Log entries store a snapshot of nutrients**, so editing or replacing food data never changes history.
- **Schema changes:** bump `AppDatabase.version` and add a Room `Migration`.

## Body fat: method notes
- Formulas *estimate* body fat from body size; none measure it. Typical error is ±3–5 percentage points.
- **RFM** (Woolcott & Bergman, 2018): `64 − 20 × height/waist (+12 for women)`, validated against DXA and better than BMI.
- **US Navy** (Hodgdon & Beckett, 1984): neck + waist (+ hip for women), shown as a second opinion.
- **Deurenberg** (1991): `1.20 × BMI + 0.23 × age − 10.8 × sex − 5.4`. Weakest; reads ~3–5 points low for South Asians.
- **7,700 kcal/kg** is the energy stored in a kg of fat tissue. It is used only to *label* an energy
  deficit, never to forecast weight loss: real loss is slower (metabolic adaptation, water, lean mass).

## Food data
`app/src/main/assets/foods.json` is generated from the INDB spreadsheet:
```bash
python tools/build_food_db.py tools/Anuvaad_INDB_2024.11.xlsx app/src/main/assets/foods.json
```
Cleaning rules: serving sizes that are really whole-recipe batches (> 700 g or > 1,500 kcal) are dropped, and
deep-fried recipes (> 600 kcal/100 g) are flagged because INDB counts all frying oil as eaten.
Common staples that INDB lacks (milk, fruit, nuts, whey, chicken breast...) use approximate USDA-style values.

Credit: Indian Nutrient Databank (INDB), Anuvaad Solutions. Vijayakumar et al., *Current Developments in Nutrition* (2024).

## Build (no Android Studio needed)
Push to `main`. GitHub Actions runs the unit tests, builds the APK and publishes it under **Releases**.
Open `github.com/<you>/<repo>/releases` on your phone, download `FitTrack.apk` and install it over the old version.
Every build uses the same signing key (`app/debug.keystore`), so your data is kept.
