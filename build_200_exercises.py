import urllib.request
import json
import os

def build_200():
    print("[*] Fetching free-exercise-db catalog...")
    url = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json"
    req = urllib.request.Request(url, headers={"User-Agent": "ExerciseApp/1.0"})
    with urllib.request.urlopen(req, timeout=12) as resp:
        all_exercises = json.loads(resp.read().decode("utf-8"))

    print(f"[*] Total available: {len(all_exercises)}")

    base_img_url = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises"

    # Filter only exercises with at least 2 images (start and finish)
    candidates = [ex for ex in all_exercises if len(ex.get("images", [])) >= 2]
    print(f"[*] Candidates with >= 2 images: {len(candidates)}")

    # Category buckets to ensure broad distribution across muscle groups
    categories = {
        "chest": [],
        "back": [],
        "legs": [],
        "shoulders": [],
        "arms": [],
        "core": []
    }

    for ex in candidates:
        pm = [m.lower() for m in ex.get("primaryMuscles", [])]
        name = ex.get("name", "").lower()
        
        assigned = False
        if any(m in pm for m in ["chest", "pectorals"]):
            categories["chest"].append(ex)
            assigned = True
        elif any(m in pm for m in ["lats", "middle back", "lower back", "traps"]):
            categories["back"].append(ex)
            assigned = True
        elif any(m in pm for m in ["quadriceps", "hamstrings", "calves", "glutes", "adductors", "abductors"]):
            categories["legs"].append(ex)
            assigned = True
        elif any(m in pm for m in ["shoulders", "deltoids"]):
            categories["shoulders"].append(ex)
            assigned = True
        elif any(m in pm for m in ["biceps", "triceps", "forearms", "brachialis"]):
            categories["arms"].append(ex)
            assigned = True
        elif any(m in pm for m in ["abdominals"]) or "core" in name or "crunch" in name or "plank" in name:
            categories["core"].append(ex)
            assigned = True

    print("Bucket sizes:")
    for k, v in categories.items():
        print(f"  {k}: {len(v)}")

    # Take target distribution for 200 exercises
    target_counts = {
        "chest": 40,
        "back": 40,
        "legs": 40,
        "shoulders": 30,
        "arms": 30,
        "core": 20
    }

    selected = []
    for cat, count in target_counts.items():
        items = categories[cat][:count]
        selected.extend(items)

    # If any remaining to reach 200
    if len(selected) < 200:
        seen_names = {x["name"] for x in selected}
        for ex in candidates:
            if ex["name"] not in seen_names:
                selected.append(ex)
                seen_names.add(ex["name"])
                if len(selected) == 200:
                    break

    selected = selected[:200]
    print(f"[*] Final selected count: {len(selected)}")

    # Transform into clean schema
    final_200 = []
    for i, ex in enumerate(selected):
        name = ex.get("name") or "Exercise"
        level = (ex.get("level") or "intermediate").capitalize()
        category = (ex.get("category") or "strength").capitalize()
        raw_eq = ex.get("equipment") or "body only"
        equipment = raw_eq.replace("_", " ").capitalize()
        primary_muscles = [(m or "").replace("_", " ").capitalize() for m in (ex.get("primaryMuscles") or [])]
        secondary_muscles = [(m or "").replace("_", " ").capitalize() for m in (ex.get("secondaryMuscles") or [])]
        
        # Build numbered instructions
        raw_instructions = ex.get("instructions", [])
        instructions = "\n\n".join(f"{idx + 1}. {step}" for idx, step in enumerate(raw_instructions)) if raw_instructions else "Perform exercise with controlled cadence and proper form."

        images = [f"{base_img_url}/{img_path}" for img_path in ex.get("images", [])]

        final_200.append({
            "id": i + 1,
            "name": name,
            "category": category,
            "level": level,
            "equipment": [equipment] if equipment else [],
            "primary_muscles": primary_muscles,
            "secondary_muscles": secondary_muscles,
            "instructions": instructions,
            "main_image_url": images[0] if images else None,
            "images": images,
            "extra_info": f"Level: {level} • {equipment} • Auto-Loop Movement"
        })

    os.makedirs("app/src/main/assets", exist_ok=True)
    out_path = "app/src/main/assets/prebuilt_200_exercises.json"
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(final_200, f, indent=2, ensure_ascii=False)

    print(f"[✓] Saved 200 exercises to {out_path} (File size: {os.path.getsize(out_path) / 1024:.1f} KB)")

if __name__ == "__main__":
    build_200()
