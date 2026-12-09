# FitTrack

An offline Android app for tracking food, calories and nutrition, built for Indian meals and gym goals.

## v0.2 features
- **Onboarding:** short intro, then name, sex, age, height, weight, activity level and goal.
- **Personal calorie target:** Mifflin-St Jeor BMR × activity factor ± goal, with a safety floor. You can edit it any time.
- **Just add what you eat:** search 1,058 foods (INDB Indian dishes plus common staples), pick a serving or grams,
  and calories, carbs, protein, fat, fibre, sugar and micronutrients are calculated automatically.
- **Home:** calorie ring, protein/carb/fat progress, fibre and sugar, and meals (breakfast, lunch, snacks, dinner).
- **Progress:** weight log and trend, 7-day calorie chart, averages.
- **Profile:** targets, how they're calculated, edit details.
- Data stays on the phone. v0.1 data is migrated automatically.

## Architecture
```
app/src/main/java/com/nivitus/fittrack/
├── data/
│   ├── model/Models.kt              # Nutrients, FoodItem, LogEntry, UserProfile, Targets ...
│   ├── food/FoodDataSource.kt       # interface + search ranking + composite source
│   ├── food/AssetFoodDataSource.kt  # loads assets/foods.json (INDB)
│   └── repo/FitRepository.kt        # user data storage (SharedPreferences JSON) + v0.1 migration
├── domain/CalorieCalculator.kt      # BMR/TDEE/macros — pure Kotlin, unit-tested
├── ui/AppViewModel.kt               # app state, single source of truth for screens
├── ui/FitTrackApp.kt                # navigation + bottom bar
└── ui/{onboarding,home,food,progress,profile,components,theme}/
```
- **Swapping the nutrition source:** implement `FoodDataSource` (e.g. Open Food Facts, or USDA via a backend)
  and combine it with the INDB source in `CompositeFoodDataSource`. Screens don't change.
- **Log entries store a snapshot of the nutrients**, so updating the food database never changes your history.
- **Swapping storage (e.g. Room):** implement `FitRepository`.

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
