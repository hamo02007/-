#!/usr/bin/env python3
"""وقت البناء على GitHub Actions بينزّل:
 - نص المصحف بالرسم العثماني + رقم الصفحة (مصحف المدينة ٦٠٤ صفحة) من alquran.cloud
 - تفسير ابن كثير (spa5k/tafsir_api ← وبديل quran.com) + التفسير الميسر (alquran.cloud ← وبديل spa5k)
 - خط Amiri Quran
ويحطهم في assets عشان التطبيق يشتغل أوفلاين بالكامل."""
import json, os, re, sys, time, urllib.request, zipfile, io, html

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets")
UA = {"User-Agent": "Mozilla/5.0 (HifziBuild)", "Accept-Encoding": "identity"}
BISM = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
SPA = ["https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@v1.2.3/tafsir", "https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@main/tafsir"]

def get(url, tries=4, binary=False):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120) as r:
                d = r.read(); return d if binary else d.decode("utf-8")
        except Exception as e:
            print(f"  retry {i+1} {url}: {e}"); time.sleep(2 + 3 * i)
    return None

def clean(t):
    t = html.unescape(re.sub(r"<[^>]+>", "\n", t or ""))
    t = re.sub(r"[ \t]+", " ", t.replace("\r", ""))
    return re.sub(r"\n\s*\n+", "\n\n", t).strip()

def one_line(t): return re.sub(r"\s+", " ", (t or "").replace("\ufeff", "")).strip()

def quran():
    raw = get("https://api.alquran.cloud/v1/quran/quran-uthmani")
    if not raw: sys.exit("فشل تحميل نص القرآن")
    lines, pages = [], []
    for s in json.loads(raw)["data"]["surahs"]:
        for a in s["ayahs"]:
            t = one_line(a["text"])
            if s["number"] not in (1, 9) and a["numberInSurah"] == 1 and t.startswith(BISM):
                t = t[len(BISM):].strip()
            lines.append(t); pages.append((int(a["page"]), int(a["juz"])))
    if len(lines) != 6236: sys.exit(f"عدد الآيات غلط: {len(lines)}")
    start, juz = [], []
    for i, (p, j) in enumerate(pages):
        if not start or p != pages[i - 1][0]:
            if p != len(start) + 1: sys.exit(f"ترتيب الصفحات غلط عند {i}")
            start.append(i); juz.append(j)
    if len(start) != 604: sys.exit(f"عدد الصفحات غلط: {len(start)}")
    os.makedirs(os.path.join(ROOT, "quran"), exist_ok=True)
    with open(os.path.join(ROOT, "quran", "quran.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    json.dump({"start": start, "juz": juz}, open(os.path.join(ROOT, "quran", "pages.json"), "w"))
    print("quran ok: 6236 ayahs, 604 pages")

def spa(edition, n, count):
    arr = [""] * count
    for base in SPA:
        raw = get(f"{base}/{edition}/{n}.json", tries=2)
        if not raw: continue
        try:
            for a in json.loads(raw).get("ayahs", []):
                i = int(a.get("ayah", 0)) - 1
                if 0 <= i < count: arr[i] = clean(a.get("text", ""))
        except Exception as e: print("parse", edition, n, e)
        if any(arr): break
    return arr

def save(folder, n, arr):
    d = os.path.join(ROOT, "tafsir", folder); os.makedirs(d, exist_ok=True)
    json.dump(arr, open(os.path.join(d, f"{n}.json"), "w", encoding="utf-8"), ensure_ascii=False)

def muyassar(counts):
    raw = get("https://api.alquran.cloud/v1/quran/ar.muyassar")
    ok = 0
    data = json.loads(raw)["data"]["surahs"] if raw else None
    for n in range(1, 115):
        arr = [clean(a["text"]) for a in data[n - 1]["ayahs"]] if data else spa("ar-tafsir-muyassar", n, counts[n - 1])
        ok += any(arr); save("muyassar", n, arr)
    print("muyassar surahs:", ok); return ok

def ibn_kathir(counts):
    ok = 0
    for n in range(1, 115):
        arr = spa("ar-tafsir-ibn-kathir", n, counts[n - 1])
        if not any(arr):
            raw = get(f"https://api.quran.com/api/v4/tafsirs/14/by_chapter/{n}?per_page=300", tries=2)
            if raw:
                try:
                    for a in json.loads(raw).get("tafsirs", []):
                        i = int(a.get("verse_key", "0:0").split(":")[1]) - 1
                        if 0 <= i < len(arr): arr[i] = clean(a.get("text", ""))
                except Exception as e: print("parse2", n, e)
        ok += any(arr); save("ibnkathir", n, arr)
    print("ibn kathir surahs:", ok); return ok

def font():
    d = os.path.join(ROOT, "fonts"); os.makedirs(d, exist_ok=True); out = os.path.join(d, "quran.ttf")
    for u in ["https://github.com/google/fonts/raw/main/ofl/amiriquran/AmiriQuran-Regular.ttf",
              "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/amiriquran/AmiriQuran-Regular.ttf"]:
        b = get(u, binary=True)
        if b and len(b) > 50000: open(out, "wb").write(b); print("font ok"); return
    b = get("https://github.com/aliftype/amiri/releases/download/1.000/Amiri-1.000.zip", binary=True)
    if b:
        z = zipfile.ZipFile(io.BytesIO(b))
        for name in z.namelist():
            if name.endswith("AmiriQuran.ttf"): open(out, "wb").write(z.read(name)); print("font ok zip"); return
    sys.exit("فشل تحميل الخط العثماني")

if __name__ == "__main__":
    meta = json.load(open(os.path.join(ROOT, "meta", "surahs.json"), encoding="utf-8"))
    counts = [s["ayahs"] for s in meta["surahs"]]
    quran(); font()
    m = muyassar(counts); k = ibn_kathir(counts)
    json.dump({"muyassar": m, "ibnkathir": k}, open(os.path.join(ROOT, "meta", "tafsir_coverage.json"), "w"))
    if m < 100 and k < 100: sys.exit("التفسير ما اتحمّلش — جرّب تشغّل البناء تاني")
