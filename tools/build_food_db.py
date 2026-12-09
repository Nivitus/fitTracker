"""Build app/src/main/assets/foods.json from the INDB spreadsheet plus a small list of staples.

Usage (from the repo root):
    python tools/build_food_db.py tools/Anuvaad_INDB_2024.11.xlsx app/src/main/assets/foods.json

Output schema (all nutrient values are PER 100 g):
{
  "version": "...",
  "foods": [
    {"id": "indb:ASC001", "name": "...", "src": "INDB",
     "n": {"kcal":..,"carb":..,"prot":..,"fat":..,"fib":..,"sug":..,"sfa":..,
           "chol":..,"na":..,"k":..,"ca":..,"fe":..,"vc":..},
     "sv": [{"l": "tea cup", "g": 210.5}],   # optional typical servings (label, grams)
     "warn": "fried"}                        # optional data-quality flag
  ]
}
Any future data source (Open Food Facts, USDA, ...) only needs to produce this shape,
or implement FoodDataSource in Kotlin directly.
"""

from __future__ import annotations

import json
import logging
import sys
from pathlib import Path

import openpyxl

log = logging.getLogger("build_food_db")

# Servings whose "unit" is really the whole recipe batch, not one portion.
BATCH_UNITS = {"jar", "dish", "souffle dish", "chicken"}
MIN_SERVING_G, MAX_SERVING_G, MAX_SERVING_KCAL = 5.0, 700.0, 1500.0
# INDB counts all frying oil as eaten, so deep-fried recipes come out implausibly high.
FRIED_KCAL_PER_100G = 600.0

# INDB column -> output key, and divisor to convert units (sfa is mg in INDB, we store g).
NUTRIENTS = {
    "energy_kcal": ("kcal", 1),
    "carb_g": ("carb", 1),
    "protein_g": ("prot", 1),
    "fat_g": ("fat", 1),
    "fibre_g": ("fib", 1),
    "freesugar_g": ("sug", 1),
    "sfa_mg": ("sfa", 1000),
    "cholesterol_mg": ("chol", 1),
    "sodium_mg": ("na", 1),
    "potassium_mg": ("k", 1),
    "calcium_mg": ("ca", 1),
    "iron_mg": ("fe", 1),
    "vitc_mg": ("vc", 1),
}

# Common staples that INDB (a recipe database) does not include.
# Per 100 g; approximate values based on USDA FoodData Central / IFCT. (name, kcal, carb, prot, fat, fib, sug, servings)
BASICS = [
    ("Milk, toned (3% fat)", 58, 4.7, 3.2, 3.0, 0, 4.7, [("glass (200 ml)", 206)]),
    ("Milk, whole", 61, 4.8, 3.2, 3.3, 0, 4.8, [("glass (200 ml)", 206)]),
    ("Curd / Dahi, plain", 61, 4.7, 3.5, 3.3, 0, 4.7, [("small bowl", 100)]),
    ("Greek yogurt, plain non-fat", 59, 3.6, 10.2, 0.4, 0, 3.2, [("cup", 170)]),
    ("Paneer", 265, 1.2, 18.3, 20.8, 0, 1.2, [("piece (cube)", 15)]),
    ("Egg white", 52, 0.7, 10.9, 0.2, 0, 0.7, [("egg white", 33)]),
    ("Chicken breast, cooked (skinless)", 165, 0, 31.0, 3.6, 0, 0, [("piece", 120)]),
    ("Chicken breast, raw (skinless)", 120, 0, 22.5, 2.6, 0, 0, []),
    ("Tuna, canned in water", 116, 0, 25.5, 0.8, 0, 0, [("can (drained)", 120)]),
    ("Whey protein powder (generic, check your label)", 400, 8, 78, 6.5, 0, 5, [("scoop", 30)]),
    ("Brown rice, cooked", 123, 25.6, 2.7, 1.0, 1.6, 0.2, [("cup", 160)]),
    ("Oats, rolled (dry)", 379, 67.7, 13.2, 6.5, 10.1, 1.0, [("1/2 cup", 40)]),
    ("Bread, white", 265, 49, 9.0, 3.2, 2.7, 5.0, [("slice", 25)]),
    ("Bread, whole wheat / brown", 252, 43, 12.5, 3.5, 6.0, 4.4, [("slice", 28)]),
    ("Banana", 89, 22.8, 1.1, 0.3, 2.6, 12.2, [("medium", 118)]),
    ("Apple", 52, 13.8, 0.3, 0.2, 2.4, 10.4, [("medium", 182)]),
    ("Orange", 47, 11.8, 0.9, 0.1, 2.4, 9.4, [("medium", 130)]),
    ("Mango", 60, 15.0, 0.8, 0.4, 1.6, 13.7, [("cup (sliced)", 165)]),
    ("Papaya", 43, 10.8, 0.5, 0.3, 1.7, 7.8, [("cup (cubed)", 145)]),
    ("Watermelon", 30, 7.6, 0.6, 0.2, 0.4, 6.2, [("cup (cubed)", 152)]),
    ("Grapes", 69, 18.1, 0.7, 0.2, 0.9, 15.5, [("cup", 150)]),
    ("Almonds", 579, 21.6, 21.2, 49.9, 12.5, 4.4, [("10 almonds", 12)]),
    ("Peanuts, roasted", 585, 21.5, 23.7, 49.7, 8.0, 4.2, [("handful", 28)]),
    ("Peanut butter", 588, 20.0, 25.0, 50.0, 6.0, 9.0, [("tablespoon", 16)]),
    ("Cashews", 553, 30.2, 18.2, 43.9, 3.3, 5.9, [("10 cashews", 15)]),
    ("Walnuts", 654, 13.7, 15.2, 65.2, 6.7, 2.6, [("5 halves", 10)]),
    ("Ghee", 900, 0, 0, 100, 0, 0, [("teaspoon", 5)]),
    ("Cooking oil", 884, 0, 0, 100, 0, 0, [("teaspoon", 5), ("tablespoon", 14)]),
    ("Butter", 717, 0.1, 0.9, 81.0, 0, 0.1, [("teaspoon", 5)]),
    ("Sugar", 387, 100, 0, 0, 0, 100, [("teaspoon", 4)]),
    ("Honey", 304, 82.4, 0.3, 0, 0.2, 82.1, [("tablespoon", 21)]),
    ("Potato, boiled", 87, 20.1, 1.9, 0.1, 1.8, 0.9, [("medium", 150)]),
    ("Sweet potato, boiled", 76, 17.7, 1.4, 0.1, 2.5, 5.7, [("medium", 150)]),
    ("Moong sprouts, raw", 30, 5.9, 3.0, 0.2, 1.8, 4.1, [("cup", 104)]),
    ("Chickpeas (chana), boiled", 164, 27.4, 8.9, 2.6, 7.6, 4.8, [("cup", 164)]),
    ("Kidney beans (rajma), boiled", 127, 22.8, 8.7, 0.5, 6.4, 0.3, [("cup", 177)]),
    ("Soya chunks (dry)", 345, 33.0, 52.0, 0.5, 13.0, 0, [("1/2 cup", 25)]),
    ("Tofu, firm", 144, 2.8, 17.3, 8.7, 2.3, 0.6, [("piece", 85)]),
    ("Cucumber", 15, 3.6, 0.7, 0.1, 0.5, 1.7, [("medium", 200)]),
    ("Tomato", 18, 3.9, 0.9, 0.2, 1.2, 2.6, [("medium", 123)]),
    ("Carrot", 41, 9.6, 0.9, 0.2, 2.8, 4.7, [("medium", 61)]),
    ("Coconut water", 19, 3.7, 0.7, 0.2, 1.1, 2.6, [("glass (240 ml)", 240)]),
    ("Black coffee", 2, 0, 0.3, 0, 0, 0, [("cup", 240)]),
    ("Dark chocolate (70%)", 598, 45.9, 7.8, 42.6, 10.9, 24.0, [("2 squares", 20)]),
]


def r(x: float) -> float:
    """Round compactly: 2 decimals for small values, 1 for large."""
    return round(x, 2) if abs(x) < 10 else round(x, 1)


def num(v) -> float:
    try:
        return float(v) if v is not None and v != "" else 0.0
    except (TypeError, ValueError):
        return 0.0


def indb_foods(xlsx: Path) -> list[dict]:
    wb = openpyxl.load_workbook(xlsx, read_only=True)
    rows = list(wb.worksheets[0].iter_rows(values_only=True))
    header = rows[0]
    foods, dropped_servings, fried = [], 0, 0
    for raw in rows[1:]:
        row = dict(zip(header, raw))
        name = (row.get("food_name") or "").strip()
        kcal = num(row.get("energy_kcal"))
        if not name or kcal <= 0:
            log.warning("Skipping %s: missing name or energy", row.get("food_code"))
            continue
        n = {key: r(num(row.get(col)) / div) for col, (key, div) in NUTRIENTS.items()}
        food = {"id": f"indb:{row['food_code']}", "name": name, "src": "INDB", "n": n}

        unit = (row.get("servings_unit") or "").strip()
        serving_kcal = num(row.get("unit_serving_energy_kcal"))
        if unit and serving_kcal > 0:
            grams = serving_kcal / kcal * 100
            if (unit.lower() not in BATCH_UNITS and MIN_SERVING_G <= grams <= MAX_SERVING_G
                    and serving_kcal <= MAX_SERVING_KCAL):
                food["sv"] = [{"l": unit, "g": round(grams, 1)}]
            else:
                dropped_servings += 1

        if kcal > FRIED_KCAL_PER_100G:
            food["warn"] = "fried"
            fried += 1
        foods.append(food)
    log.info("INDB: %d foods, %d implausible servings dropped, %d flagged as overestimated",
             len(foods), dropped_servings, fried)
    return foods


def basic_foods() -> list[dict]:
    out = []
    for i, (name, kcal, carb, prot, fat, fib, sug, servings) in enumerate(BASICS):
        food = {
            "id": f"basic:{i:03d}",
            "name": name,
            "src": "Common foods",
            "n": {"kcal": kcal, "carb": carb, "prot": prot, "fat": fat, "fib": fib, "sug": sug},
        }
        if servings:
            food["sv"] = [{"l": label, "g": g} for label, g in servings]
        out.append(food)
    return out


def main() -> int:
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    xlsx, out = Path(sys.argv[1]), Path(sys.argv[2])
    foods = basic_foods() + indb_foods(xlsx)
    payload = {"version": "indb-2024.11+basics-1", "foods": foods}
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    log.info("Wrote %d foods to %s (%.0f KB)", len(foods), out, out.stat().st_size / 1024)
    return 0


if __name__ == "__main__":
    sys.exit(main())
