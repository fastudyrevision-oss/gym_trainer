#!/usr/bin/env python3
"""
CalorieKing Multi-Regional Search & Food Extraction Tool
========================================================
Supports querying and parsing CalorieKing's localized food databases:
  - US / English: /us/en/foods/search?keywords=*
  - US / Spanish: /us/es/foods/search?keywords=*
  - Australia:    /au/en/foods/search?keywords=*
  - Great Britain:/gb/en/foods/search?keywords=*

Also documents the status of legacy endpoints like /recipes/email.php.
"""

import urllib.request
import urllib.parse
from bs4 import BeautifulSoup
import re
import json
import csv
import sys
import time

BASE_URL = "https://www.calorieking.com"

REGIONS = {
    "us/en": {
        "name": "United States (English)",
        "search_path": "/us/en/foods/search",
        "food_prefix": "/us/en/foods/f/",
        "units": "oz / cups / grams (kcal)"
    },
    "us/es": {
        "name": "United States (Español)",
        "search_path": "/us/es/foods/search",
        "food_prefix": "/us/es/foods/f/",
        "units": "oz / gramos (kcal)"
    },
    "au/en": {
        "name": "Australia (English)",
        "search_path": "/au/en/foods/search",
        "food_prefix": "/au/en/foods/f/",
        "units": "grams / ml (kJ & kcal)"
    },
    "gb/en": {
        "name": "Great Britain (English)",
        "search_path": "/gb/en/foods/search",
        "food_prefix": "/gb/en/foods/f/",
        "units": "grams / portion (kJ & kcal)"
    }
}

DEFAULT_HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9"
}

def search_foods(keyword: str, region: str = "us/en", max_results: int = 10):
    """
    Searches CalorieKing for a specific keyword in the requested region.
    Returns a list of dicts with basic food info and detail URL.
    """
    if region not in REGIONS:
        raise ValueError(f"Unknown region '{region}'. Supported: {list(REGIONS.keys())}")

    search_path = REGIONS[region]["search_path"]
    query_string = urllib.parse.urlencode({"keywords": keyword})
    url = f"{BASE_URL}{search_path}?{query_string}"

    req = urllib.request.Request(url, headers=DEFAULT_HEADERS)
    try:
        with urllib.request.urlopen(req, timeout=12) as resp:
            html = resp.read().decode("utf-8", errors="ignore")
    except Exception as e:
        print(f"Error fetching search results from {url}: {e}")
        return []

    soup = BeautifulSoup(html, "html.parser")
    food_prefix = REGIONS[region]["food_prefix"]
    links = soup.find_all("a", href=re.compile(re.escape(food_prefix)))

    results = []
    seen_hrefs = set()

    for a in links:
        href = a.get("href", "")
        if not href or href in seen_hrefs:
            continue
        seen_hrefs.add(href)

        raw_text = a.get_text(separator=" | ", strip=True)
        # Parse food title and brand/category from link text
        parts = [p.strip() for p in raw_text.split("|") if p.strip()]
        food_name = parts[0] if parts else "Unknown Food"
        category = parts[1] if len(parts) > 1 else "General"

        full_url = BASE_URL + href if href.startswith("/") else href

        results.append({
            "region": region,
            "keyword": keyword,
            "name": food_name,
            "category": category,
            "url": full_url
        })

        if len(results) >= max_results:
            break

    return results

def get_food_details(food_url: str):
    """
    Scrapes nutrition facts, serving size, and macros for a specific CalorieKing food item.
    """
    req = urllib.request.Request(food_url, headers=DEFAULT_HEADERS)
    try:
        with urllib.request.urlopen(req, timeout=12) as resp:
            html = resp.read().decode("utf-8", errors="ignore")
    except Exception as e:
        print(f"Error fetching food details from {food_url}: {e}")
        return None

    soup = BeautifulSoup(html, "html.parser")

    # 1. Exact Name & Category from JSON-LD
    food_name = None
    category = "General"
    for s in soup.find_all("script", type="application/ld+json"):
        try:
            data = json.loads(s.string)
            if data.get("@type") == "BreadcrumbList":
                items = data.get("itemListElement", [])
                if items:
                    food_name = items[-1].get("name")
                if len(items) > 1:
                    category = items[-2].get("name")
        except Exception:
            pass

    if not food_name:
        h1 = soup.find("h1")
        food_name = h1.get_text(strip=True) if h1 else "Unknown"

    # 2. Calories
    cal_elem = soup.find(string=re.compile(r"\b\d+\s+Calories\b", re.I))
    calories_str = cal_elem.strip() if cal_elem else "N/A"
    cal_number = re.search(r"(\d+)", calories_str)
    calories = int(cal_number.group(1)) if cal_number else None

    # 3. Serving Size (default serving label)
    serving_size = "Standard Serving"
    for elem in soup.find_all(["div", "button", "select"]):
        if elem.get("aria-haspopup") == "listbox" or elem.get("role") == "button":
            txt = elem.get_text(strip=True)
            if txt and len(txt) < 100 and not any(skip in txt.lower() for skip in ["search", "menu", "calories"]):
                serving_size = txt
                break

    # 4. Nutrition Breakdown
    macros = {}
    tables = soup.find_all("table")
    for table in tables:
        for tr in table.find_all("tr"):
            cells = tr.find_all(["td", "th"])
            if len(cells) >= 2:
                key = cells[0].get_text(strip=True)
                val = cells[1].get_text(strip=True)
                if key and val:
                    macros[key] = val

    fat = macros.get("Fat", macros.get("Total Fat", "0 g"))
    carbs = macros.get("Carbs", macros.get("Total Carbohydrate", "0 g"))
    protein = macros.get("Protein", "0 g")
    fiber = macros.get("Fiber", macros.get("Fibre", macros.get("Dietary Fiber", "0 g")))
    sodium = macros.get("Sodium", "N/A")

    return {
        "name": food_name,
        "category": category,
        "serving_size": serving_size,
        "calories": calories,
        "calories_label": calories_str,
        "fat": fat,
        "carbs": carbs,
        "protein": protein,
        "fiber": fiber,
        "sodium": sodium,
        "url": food_url
    }

def build_food_catalog(keywords=None, regions=None, max_per_keyword=2):
    """
    Searches multiple keywords across multiple CalorieKing regions,
    fetches detailed nutrition data, and returns an aggregated list.
    """
    if keywords is None:
        keywords = ["chicken breast", "whole egg", "banana", "white rice", "oats", "salmon", "avocado", "peanut butter"]
    if regions is None:
        regions = ["us/en", "au/en", "gb/en", "us/es"]

    catalog = []
    print(f"[*] Starting CalorieKing Food Catalog Builder...")
    print(f"[*] Regions: {regions}")
    print(f"[*] Keywords: {keywords}")

    for region in regions:
        print(f"\n--- Processing Region: {REGIONS[region]['name']} ({region}) ---")
        for kw in keywords:
            # Localize keyword for Spanish if needed
            search_kw = kw
            if region == "us/es":
                es_map = {
                    "chicken breast": "pechuga de pollo",
                    "whole egg": "huevo",
                    "banana": "platano",
                    "white rice": "arroz blanco",
                    "oats": "avena",
                    "salmon": "salmon",
                    "avocado": "aguacate",
                    "peanut butter": "mantequilla de mani"
                }
                search_kw = es_map.get(kw, kw)

            print(f"  Searching '{search_kw}' in {region}...")
            items = search_foods(search_kw, region=region, max_results=max_per_keyword)
            for item in items:
                time.sleep(0.5)  # Respectful delay
                detail = get_food_details(item["url"])
                if detail:
                    detail["region"] = region
                    detail["region_name"] = REGIONS[region]["name"]
                    detail["search_keyword"] = kw
                    catalog.append(detail)
                    print(f"    [+] {detail['name']} | {detail['calories_label']} | P: {detail['protein']} | C: {detail['carbs']} | F: {detail['fat']}")

    return catalog

def export_to_json_and_csv(catalog, json_path="calorieking_foods.json", csv_path="calorieking_foods.csv"):
    """
    Exports the food catalog to JSON and CSV formats.
    """
    with open(json_path, "w", encoding="utf-8") as f:
        json.dump(catalog, f, indent=2, ensure_ascii=False)
    print(f"\n[✓] Exported {len(catalog)} food entries to {json_path}")

    if catalog:
        fields = ["region", "region_name", "search_keyword", "name", "category", "serving_size", "calories", "protein", "carbs", "fat", "fiber", "sodium", "url"]
        with open(csv_path, "w", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=fields, extrasaction="ignore")
            writer.writeheader()
            writer.writerows(catalog)
        print(f"[✓] Exported {len(catalog)} food entries to {csv_path}")

if __name__ == "__main__":
    catalog = build_food_catalog(max_per_keyword=2)
    export_to_json_and_csv(catalog)
