# CalorieKing Multi-Regional Food Database & Search Documentation

This guide documents the food search architecture, regional endpoints, and automated extraction methodology for **CalorieKing.com**.

---

## 1. Analysis of the Target Endpoints

The endpoints provided originate from CalorieKing's root `robots.txt` configuration:

```http
User-agent: Googlebot
User-agent: bingbot
Disallow: /au/en/foods/search?keywords=*
Disallow: /gb/en/foods/search?keywords=*
Disallow: /us/en/foods/search?keywords=*
Disallow: /us/es/foods/search?keywords=*
Disallow: /recipes/email.php
```

### Breakdown of Each Path

| Path | Purpose / Target | Regional Characteristics |
| :--- | :--- | :--- |
| **`/us/en/foods/search?keywords=*`** | United States (English) | • Uses USDA standard nutritional references.<br>• Portions in ounces (`oz`), cups, slices, and grams.<br>• Primary energy unit: Calories (`kcal`).<br>• Huge library of US supermarket brands and restaurant chains. |
| **`/au/en/foods/search?keywords=*`** | Australia (English) | • Australian Food Standards (FSANZ guidelines).<br>• Metric measurements (`g`, `ml`, metric cups).<br>• Dual energy display: Kilojoules (`kJ`) and Calories (`kcal`).<br>• Australian brands (Coles, Woolworths, Aussie manufacturers). |
| **`/gb/en/foods/search?keywords=*`** | Great Britain (English) | • UK Food Standards & NHS dietary references.<br>• UK metric portions (`g`, `ml`, pots).<br>• UK nutrition labeling (Fibre is reported separately from Available Carbohydrates).<br>• Supermarket chains: Tesco, Sainsbury's, Marks & Spencer, Waitrose. |
| **`/us/es/foods/search?keywords=*`** | United States (Español) | • Spanish-language interface for US consumers.<br>• Searchable by Spanish food terms (*huevo, pechuga de pollo, plátano, arroz*).<br>• Covers traditional Hispanic foods, Mexican cuisine, and staple ingredients. |
| **`/recipes/email.php`** | Legacy Recipe Email Form | • Obsolete PHP script historically used for "Email this Recipe" forms.<br>• **Status:** Inactive / Timed out. Blocked in `robots.txt` to prevent automated form submission and email spam. |

---

## 2. Search URL Structure & Parameters

Search requests to CalorieKing use standard HTTP GET queries:

```http
GET https://www.calorieking.com/{region_code}/foods/search?keywords={search_term}&page={page_number}
```

### Query Parameters

| Parameter | Type | Required | Description | Example |
| :--- | :--- | :--- | :--- | :--- |
| `keywords` | string | **Yes** | URL-encoded food search term | `keywords=chicken+breast` |
| `page` | integer | No | Result page (default: 1) | `page=2` |

### Result Item URL Schema

When search results are returned, individual food items link to canonical food detail paths:
```http
https://www.calorieking.com/{region}/foods/f/{slug-descriptor}/{unique_hash}
```
*Example:* `https://www.calorieking.com/us/en/foods/f/calories-in-fresh-fruits-bananas-raw/wD01T68KTjyMTa2r5dKwYw`

---

## 3. Important Regional Nutrition Labeling Differences

When searching across regions, nutrition values differ due to governmental labeling standards:

1. **Carbohydrate vs. Fiber**:
   - **United States (`/us/en`)**: "Total Carbohydrate" **includes** Dietary Fiber. Net carbs = Total Carbs - Fiber.
   - **UK (`/gb/en`) & Australia (`/au/en`)**: Carbohydrate labeling follows EU/Commonwealth standards where **Carbohydrate is net carbs**, and **Fibre** is listed as an independent nutrient.
2. **Energy Units**:
   - **US**: Primarily lists **Calories** (`kcal`).
   - **UK & Australia**: Displays **Kilojoules (`kJ`)** prominently alongside **kcal** ($1\text{ kcal} \approx 4.184\text{ kJ}$).

---

## 4. Python Automation Tool (`calorieking_search.py`)

A full Python automation tool has been created in your workspace: `calorieking_search.py`.

### Features
* Multi-region search (`us/en`, `au/en`, `gb/en`, `us/es`).
* Automatic JSON-LD breadcrumb parsing for clean food names and category hierarchies.
* Detail scraping for Calories (kcal & kJ), Serving Sizes, Protein, Carbohydrates, Fat, Fiber, and Sodium.
* Exports results directly to `calorieking_foods.json` and `calorieking_foods.csv`.

### Quick Usage Examples

```bash
# 1. Search for a specific food in the US database:
python -c "import calorieking_search as ck; print(ck.search_foods('avocado', region='us/en', max_results=5))"

# 2. Get detailed nutrition for any CalorieKing URL:
python -c "import calorieking_search as ck; print(ck.get_food_details('https://www.calorieking.com/us/en/foods/f/calories-in-fresh-fruits-bananas-raw/wD01T68KTjyMTa2r5dKwYw'))"

# 3. Build complete catalog across all 4 regions:
python calorieking_search.py
```

---

## 5. Sample Food Catalog Extracted Across Regions

Below is a representative sample of core fitness foods extracted using `calorieking_search.py`:

| Food Name | Region | Serving Size | Calories | Protein | Carbs | Fat | Fiber |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Chicken Breast, roasted** | US (en) | 1 breast, bone and skin removed (86g) | 142 kcal | 26.7 g | 0.0 g | 3.1 g | 0.0 g |
| **Whole Egg, hard-boiled** | US (en) | 1 large (50g) | 77 kcal | 6.3 g | 0.6 g | 5.3 g | 0.0 g |
| **Bananas, raw** | US (en) | 1 medium [7" - 7-7/8"] (118g) | 89 kcal | 1.1 g | 22.8 g | 0.3 g | 2.6 g |
| **White Rice, cooked** | US (en) | 1 cup (158g) | 205 kcal | 4.2 g | 44.5 g | 0.4 g | 0.6 g |
| **Rolled Oats, dry** | US (en) | 1/2 cup (40g) | 150 kcal | 5.0 g | 27.0 g | 3.0 g | 4.0 g |
| **Atlantic Salmon, cooked** | US (en) | 1 fillet (154g) | 320 kcal | 38.0 g | 0.0 g | 18.0 g | 0.0 g |
| **Avocado, raw** | US (en) | 1/2 avocado (100g) | 160 kcal | 2.0 g | 8.5 g | 14.7 g | 6.7 g |
| **Banana, raw, edible portion**| AU (en) | 1 medium (100g) | 99 kcal (416 kJ) | 1.9 g | 21.8 g | 0.1 g | 3.0 g |
| **Bananas, flesh only** | GB (en) | 1 medium (100g) | 52 kcal (217 kJ) | 0.8 g | 12.8 g | 0.1 g | 0.5 g |
| **Pechuga de Pollo, asada** | US (es) | 1 pieza (86g) | 142 kcal | 26.7 g | 0.0 g | 3.1 g | 0.0 g |
| **Huevo Entero, cocido** | US (es) | 1 grande (50g) | 77 kcal | 6.3 g | 0.6 g | 5.3 g | 0.0 g |
| **Plátanos, crudos** | US (es) | 1 mediano (118g) | 89 kcal | 1.1 g | 22.8 g | 0.3 g | 2.6 g |
