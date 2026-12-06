# -*- coding: utf-8 -*-
"""
build_db.py — normalise the JSON data (in data/raw/dpm.sqlite3) and export data/site-data.json for the Java server.

    python tools/build_db.py

Sources (first one found wins):
  collections : data/raw/collections.json  (tools/fetch_site.py)  ->  ../dataset/collections.json (earlier scrape)
  articles    : data/raw/articles.json     (tools/fetch_site.py)  ->  data/content_seed.json
Also computes each object's main colours from its thumbnail (needs Pillow) for the colour filter.
"""
import json
import os
import re
import shutil
import sqlite3
import sys
from datetime import date

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "data")
STATIC = os.path.join(ROOT, "static")
OLD_DATASET = os.path.join(os.path.dirname(ROOT), "dataset")

CATEGORIES = [  # source id, English, Chinese, url prefix used by the original site
    (132, "Paintings", "绘画", "Ceramics"), (133, "Calligraphy", "法书", "Calligraphy_collection"),
    (167, "Rubbings", "碑帖", "Rubbings_btie"), (168, "Bronze, Brass, and Copper", "铜器", "BronzeBrassandCopper"),
    (169, "Gold and Silver", "金银器", "GoldandSilver"), (170, "Lacquer", "漆器", "Lacquer"),
    (171, "Enamels", "珐琅器", "Enamels"), (172, "Jade", "玉石器", "Jade"), (173, "Sculpture", "雕塑", "Sculpture"),
    (174, "Ceramics", "陶瓷", "Ceramicsis"), (175, "Textiles", "织绣", "Textiles"), (176, "Carvings", "雕刻工艺", "Carvings"),
    (177, "Other Crafts", "其他工艺", "OtherCrafts"), (178, "Scholar's Tools", "文具", "ScholarsTools"),
    (179, "Articles for Daily Life", "生活用具", "ArticlesforDailyLife"),
    (180, "Timepieces and Instruments", "钟表仪器", "TimepiecesandInstruments"),
    (181, "Jewelry and Decoration", "首饰", "JewelryandDecoration"), (182, "Religious Artefacts", "宗教文物", "ReligiousArtefacts"),
    (183, "Arms, Armor and Ceremonial Articles", "武备仪仗", "ArmsArmor"),
    (184, "Imperial Seals and Albums", "帝后玺册", "ImperialSeals"),
    (185, "Epigraphs and Inscriptions", "铭刻", "EpigraphsandInscriptions_detail"),
    (186, "International Items", "外国文物", "InternationalItems"), (187, "Other Artefacts", "其他文物", "OtherArtefacts"),
    (188, "Historical Documents and Rare Books", "古籍文献", "HistoricalDocuments"),
    (189, "Architectural Fragments, Models and Interiors", "古建藏品", "Architectural"),
]
PERIODS = [
    ("Neolithic Age", "新石器时代"), ("Xia dynasty", "夏"), ("Shang dynasty", "商"), ("Zhou dynasty", "周"),
    ("Spring and Autumn Period", "春秋"), ("Warring States Period", "战国"), ("Qin dynasty", "秦"),
    ("Han dynasty", "汉"), ("Three Kingdoms", "三国"), ("Jin dynasty (265-420)", "晋"),
    ("Northern and Southern Dynasties", "南北朝"), ("Sui dynasty", "隋"), ("Tang dynasty", "唐"),
    ("Five Dynasties and Ten States", "五代十国"), ("Liao Dynasty", "辽"), ("Song dynasty", "宋"),
    ("Jin dynasty (1115-1234)", "金"), ("Yuan dynasty", "元"), ("Ming dynasty", "明"), ("Qing dynasty", "清"),
    ("Modern", "近现代"),
]
PERIOD_ALIASES = {"魏晋": "Jin dynasty (265-420)", "wei and jin dynasties": "Jin dynasty (265-420)",
                  "jin dynasty（265-420）": "Jin dynasty (265-420)", "jin dynasty（1115-1234）": "Jin dynasty (1115-1234)",
                  "northern song dynasty": "Song dynasty", "southern song dynasty": "Song dynasty",
                  "western zhou dynasty": "Zhou dynasty", "eastern zhou dynasty": "Zhou dynasty",
                  "western han dynasty": "Han dynasty", "eastern han dynasty": "Han dynasty"}
COLORS = ["ffffff", "666666", "000000", "cc9933", "cc6633", "ff3333", "cc0033", "cc99cc", "cc66cc", "cc00cc",
          "cc33cc", "339933", "336633", "996633", "999933", "003333", "6699cc", "666699", "6633cc", "9900cc",
          "660033", "663300", "33cccc", "66ffff", "66ccff", "3399cc", "006699", "3333cc", "3300cc", "333366",
          "ffff66", "ccff66", "ffcc66", "cccc66", "00ffcc", "00ff99", "99ff33", "33ff66", "99cc33", "33cc66", "33cc99"]

SCHEMA = """
CREATE TABLE categories (slug TEXT PRIMARY KEY, name_en TEXT NOT NULL, name_zh TEXT NOT NULL,
                         source_id INTEGER, url_prefix TEXT, sort INTEGER);
CREATE TABLE periods (slug TEXT PRIMARY KEY, name_en TEXT NOT NULL, name_zh TEXT NOT NULL, sort INTEGER);
CREATE TABLE colors (hex TEXT PRIMARY KEY, sort INTEGER);
CREATE TABLE items (
    id INTEGER PRIMARY KEY, title TEXT NOT NULL, number TEXT, category TEXT NOT NULL REFERENCES categories(slug),
    period TEXT REFERENCES periods(slug), fields TEXT, description_html TEXT, description_text TEXT,
    related TEXT, image TEXT, image_w INTEGER, image_h INTEGER, thumb TEXT, thumb_w INTEGER, thumb_h INTEGER,
    url_prefix TEXT, source_url TEXT, sort INTEGER);
CREATE INDEX items_cat ON items(category);
CREATE INDEX items_period ON items(period);
CREATE TABLE item_colors (item_id INTEGER REFERENCES items(id), hex TEXT REFERENCES colors(hex), share REAL,
                          PRIMARY KEY (item_id, hex));
CREATE TABLE highlights (sort INTEGER, title_html TEXT, image TEXT, item_id INTEGER);
CREATE TABLE news (id INTEGER PRIMARY KEY, date TEXT, title TEXT, summary TEXT, image TEXT, body TEXT);
CREATE TABLE exhibitions (id INTEGER PRIMARY KEY, status TEXT, featured INTEGER DEFAULT 0, title TEXT, dates TEXT,
                          start_date TEXT, end_date TEXT, venue TEXT, venue_html TEXT, image TEXT, body TEXT, sort INTEGER);
CREATE TABLE galleries (id INTEGER PRIMARY KEY, title TEXT, image TEXT, body TEXT, link TEXT, sort INTEGER);
CREATE TABLE halls (id INTEGER PRIMARY KEY, title TEXT, image TEXT, body TEXT, sort INTEGER);
CREATE TABLE admin (name TEXT, title TEXT, bio TEXT, sort INTEGER);
CREATE TABLE videos (title TEXT, src TEXT, poster TEXT, sort INTEGER);
CREATE TABLE kv (key TEXT PRIMARY KEY, value TEXT);
CREATE TABLE calendar (day TEXT, kind TEXT CHECK (kind IN ('open','closed')), note TEXT);
CREATE TABLE feedback (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT, part TEXT, type TEXT, text TEXT NOT NULL,
                       name TEXT, email TEXT, page TEXT, item_id INTEGER, created_at TEXT, ip TEXT);
CREATE TABLE bookings (code TEXT PRIMARY KEY, visit_date TEXT NOT NULL, quantity INTEGER NOT NULL CHECK (quantity > 0),
                       email TEXT NOT NULL, total INTEGER, status TEXT NOT NULL CHECK (status IN ('paid','cancelled')),
                       created_at TEXT);
CREATE INDEX bookings_day ON bookings(visit_date, status);
CREATE TABLE booking_visitors (code TEXT REFERENCES bookings(code), name TEXT, passport TEXT, type TEXT, price INTEGER);
"""


def slugify(s):
    return re.sub(r"[^a-z0-9]+", "-", s.lower().replace("'", "")).strip("-")


def norm_period(p):
    if not p:
        return None
    p = p.strip()
    key = p.lower().replace("（", "(").replace("）", ")")
    p = PERIOD_ALIASES.get(p, PERIOD_ALIASES.get(key, p))
    for en, zh in PERIODS:
        if en.lower() == p.lower().replace("（", "(").replace("）", ")") or zh == p:
            return slugify(en)
    if "liao" in key:
        return slugify("Liao Dynasty")
    for en, _ in PERIODS:
        if en.split(" (")[0].lower() in key:
            return slugify(en)
    return None


def load_json(*paths):
    for p in paths:
        if os.path.exists(p):
            with open(p, encoding="utf-8") as f:
                return json.load(f), p
    return None, None


# --------------------------------------------------------------- colours
def dominant_colors(path):
    try:
        from PIL import Image
    except ImportError:
        return []
    try:
        im = Image.open(path).convert("RGB")
    except Exception:
        return []
    im.thumbnail((120, 120))
    w, h = im.size
    # ignore the photographic background: pixels similar to the corner colour
    corners = [im.getpixel((1, 1)), im.getpixel((w - 2, 1)), im.getpixel((1, h - 2)), im.getpixel((w - 2, h - 2))]
    bg = tuple(sum(c[i] for c in corners) // 4 for i in range(3))
    data = list(im.get_flattened_data() if hasattr(im, "get_flattened_data") else im.getdata())
    px = [p for p in data if sum((p[i] - bg[i]) ** 2 for i in range(3)) > 40 ** 2]
    if len(px) < 50:
        px = data
    pal = [tuple(int(hx[i:i + 2], 16) for i in (0, 2, 4)) for hx in COLORS]

    def nearest(p):
        r, g, b = p
        best, bd = 0, 1e9
        for k, (R, G, B) in enumerate(pal):
            rm = (r + R) / 2   # "redmean" perceptual distance
            d = (2 + rm / 256) * (r - R) ** 2 + 4 * (g - G) ** 2 + (2 + (255 - rm) / 256) * (b - B) ** 2
            if d < bd:
                best, bd = k, d
        return COLORS[best]

    counts = {}
    step = max(1, len(px) // 2500)
    for p in px[::step]:
        c = nearest(p)
        counts[c] = counts.get(c, 0) + 1
    total = sum(counts.values())
    out = sorted(((c, n / total) for c, n in counts.items()), key=lambda x: -x[1])
    return [(c, round(s, 3)) for c, s in out[:3] if s >= 0.12]


# --------------------------------------------------------------- items
def load_items():
    raw, src = load_json(os.path.join(DATA, "raw", "collections.json"), os.path.join(OLD_DATASET, "collections.json"))
    if not raw:
        print("! no collection data found")
        return [], None
    items = []
    if src.endswith(os.path.join("raw", "collections.json")):
        for it in raw["items"]:
            fields = {k: v for k, v in (it.get("fields") or {}).items()
                      if k not in ("Address", "Information", "E-mail", "Category", "Period", "Title")}  # footer blocks
            items.append({
                "id": it["id"], "title": it["title"], "number": it.get("number", ""), "category_en": it["category"],
                "period": it.get("period"), "fields": fields,
                "description_html": it.get("description_html") or "", "description_text": it.get("description_text") or "",
                "related": it.get("related") or [], "image": f"/relic/{it['id']}.jpg", "image_w": it.get("width"),
                "image_h": it.get("height"), "thumb": f"/relic/thumb/{it['id']}.jpg", "thumb_w": it.get("thumb_width"),
                "thumb_h": it.get("thumb_height"), "source_url": it.get("source_url", "")})
    else:  # earlier dataset/ format: slugs + images/full|thumb
        cats = {c["slug"]: c["name_en"] for c in raw["categories"]}
        pers = {p["slug"]: p["name_en"] for p in raw["periods"]}
        for it in raw["items"]:
            img = it.get("image") or {}
            for kind, sub in (("full", ""), ("thumb", "thumb")):
                s = os.path.join(OLD_DATASET, img.get(kind, ""))
                d = os.path.join(STATIC, "relic", sub, f"{it['id']}.jpg")
                if img.get(kind) and os.path.exists(s) and not os.path.exists(d):
                    os.makedirs(os.path.dirname(d), exist_ok=True)
                    shutil.copyfile(s, d)
            desc = it.get("description") or ""
            dhtml = "".join(f"<p>{line}</p>" for line in re.split(r"\n+", desc) if line.strip())
            items.append({
                "id": it["id"], "title": it.get("title_zh") or it.get("title") or "", "number": it.get("number", ""),
                "category_en": cats.get(it["category"], it["category"]), "period": pers.get(it.get("period"), it.get("period")),
                "fields": {}, "description_html": dhtml, "description_text": desc, "related": [],
                "image": f"/relic/{it['id']}.jpg", "image_w": img.get("width"), "image_h": img.get("height"),
                "thumb": f"/relic/thumb/{it['id']}.jpg", "thumb_w": img.get("thumb_width"),
                "thumb_h": img.get("thumb_height"), "source_url": it.get("source_url", "")})
    print(f"  collections: {len(items)} items from {os.path.relpath(src, os.path.dirname(ROOT))}")
    return items, src


def parse_dates(s):
    found = re.findall(r"(\d{4}-\d{2}-\d{2})", s or "")
    return (found[0] if found else None), (found[1] if len(found) > 1 else None)


def build(db_path=None):
    db_path = db_path or os.path.join(DATA, "raw", "dpm.sqlite3")  # build-time intermediate
    keep = {}
    if os.path.exists(db_path):   # keep user-generated rows (feedback, bookings) across rebuilds
        old = sqlite3.connect(db_path)
        old.row_factory = sqlite3.Row
        for t in ("feedback", "bookings", "booking_visitors"):
            try:
                keep[t] = [dict(r) for r in old.execute(f"SELECT * FROM {t}")]
            except sqlite3.Error:
                keep[t] = []
        old.close()
    tmp = db_path + ".tmp"
    for ext in ("", "-journal", "-wal", "-shm"):
        if os.path.exists(tmp + ext):
            os.remove(tmp + ext)
    conn = sqlite3.connect(tmp)
    conn.executescript(SCHEMA)
    print("Building", os.path.relpath(db_path, ROOT))

    prefix = {}
    for i, (sid, en, zh, pre) in enumerate(CATEGORIES):
        conn.execute("INSERT INTO categories VALUES (?,?,?,?,?,?)", (slugify(en), en, zh, sid, pre, i))
        prefix[en.lower()] = (slugify(en), pre)
    for i, (en, zh) in enumerate(PERIODS):
        conn.execute("INSERT INTO periods VALUES (?,?,?,?)", (slugify(en), en, zh, i))
    for i, hx in enumerate(COLORS):
        conn.execute("INSERT INTO colors VALUES (?,?)", (hx, i))

    items, _ = load_items()
    have_pil = True
    try:
        import PIL  # noqa
    except ImportError:
        have_pil = False
        print("  (Pillow not installed: colour filter data skipped)")
    ids = set()
    for n, it in enumerate(items):
        cat = prefix.get(it["category_en"].lower())
        if not cat:
            print("  ? unknown category", it["category_en"])
            continue
        m = re.search(r"intl\.dpm\.org\.cn/([^/]+)/\d+\.html", it["source_url"] or "")
        url_prefix = m.group(1) if m and re.fullmatch(r"[A-Za-z_]+", m.group(1)) else cat[1]
        conn.execute("INSERT INTO items VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", (
            it["id"], it["title"], it["number"], cat[0], norm_period(it["period"]),
            json.dumps(it["fields"], ensure_ascii=False), it["description_html"], it["description_text"],
            json.dumps(it["related"]), it["image"], it["image_w"], it["image_h"], it["thumb"], it["thumb_w"],
            it["thumb_h"], url_prefix, it["source_url"], n))
        ids.add(it["id"])
        if have_pil:
            fp = os.path.join(STATIC, it["thumb"].lstrip("/"))
            for hx, share in dominant_colors(fp):
                conn.execute("INSERT INTO item_colors VALUES (?,?,?)", (it["id"], hx, share))

    # collection page "Highlight" strip (content from the original page)
    hl = [("Gold <i>Ruyi Scepter</i> Engraved with Floral Designs", "/Uploads/Picture/2022/12/29/s63ac870fbf73a.png"),
          ("He Shan's Green Jade Seal in the Shape of a Dancer", "/Uploads/Picture/2025/01/22/s6790a5ea3eb7a_1008_1068_0_0.jpg"),
          ("Twin Vase with Floral Designs in Enamel", "/Uploads/Picture/2025/01/22/s6790a7690ac0a_826_875_196_0.jpeg"),
          ("Jade Sculpture of Paulownia Trees Shading Young Ladies", "/Uploads/Picture/2022/12/06/s638eb12a9eeb4_281_299_0_46.png"),
          ("<i>Zitan</i> Wood Screen with Boxwood Dragon-among-clouds Inlay", "/Uploads/Picture/2024/02/04/s65bf06daa9b5b.jpg")]
    # FIX: map every highlight card to its real object ID so the detail links work.
    # The five records were added to data/raw/collections.json.
    hl_item = {
        0: 29836,  # Gold Ruyi Scepter
        1: 51515,  # He Shan's Green Jade Seal
        2: 1335,   # Twin Vase with Floral Designs
        3: 64014,  # Jade Sculpture of Paulownia Trees
        4: 97897,  # Zitan Wood Screen
    }
    for i, (t, img) in enumerate(hl):
        iid = hl_item.get(i)
        conn.execute("INSERT INTO highlights VALUES (?,?,?,?)", (i, t, img, iid if iid in ids else None))

    # articles
    art, asrc = load_json(os.path.join(DATA, "raw", "articles.json"), os.path.join(DATA, "content_seed.json"))
    seed, _ = load_json(os.path.join(DATA, "content_seed.json"))
    print(f"  articles: {os.path.relpath(asrc, ROOT)}")
    for n in art.get("news") or seed["news"]:
        conn.execute("INSERT OR REPLACE INTO news VALUES (?,?,?,?,?,?)",
                     (n["id"], n["date"], n["title"], n.get("summary", ""), n.get("image", ""), n.get("body", "")))
    today = date.today().isoformat()
    featured = {f["id"] for f in (art.get("featured") or seed.get("featured") or [])}
    exs = art.get("exhibitions") or seed["exhibitions"]
    for i, e in enumerate(exs):
        s, en = parse_dates(e.get("dates", ""))
        status = e.get("status", "current")
        if en and en < today:
            status = "previous"
        elif en and en >= today:
            status = "current"
        conn.execute("INSERT OR REPLACE INTO exhibitions VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                     (e["id"], status, 1 if e["id"] in featured else 0, e["title"], e.get("dates", ""), s, en,
                      e.get("venue", ""), e.get("venue_html") or e.get("venue", ""), e.get("image", ""),
                      e.get("body", ""), i))
    for i, g in enumerate(art.get("galleries") or seed["galleries"]):
        conn.execute("INSERT INTO galleries VALUES (?,?,?,?,?,?)",
                     (g["id"], g["title"], g["image"], g.get("body", ""), g.get("link", ""), i))
    if not any(g["id"] == 0 for g in (art.get("galleries") or [])) and art is not seed:
        for g in seed["galleries"]:      # the woodblock gallery has no detail page on the original site
            if g["id"] == 0:
                conn.execute("INSERT OR IGNORE INTO galleries VALUES (?,?,?,?,?,?)",
                             (g["id"], g["title"], g["image"], "", "", 4))
    for i, h in enumerate(art.get("halls") or seed["halls"]):
        conn.execute("INSERT INTO halls VALUES (?,?,?,?,?)", (h["id"], h["title"], h["image"], h.get("body", ""), i))
    admins = art.get("admin") or []
    by_name = {a["name"]: a for a in admins}
    for i, a in enumerate(seed["admin"]):
        a2 = by_name.get(a["name"], {})
        conn.execute("INSERT INTO admin VALUES (?,?,?,?)", (a["name"], a["title"], a2.get("bio") or a.get("bio", ""), i))
    vids = {v["poster"]: v for v in (art.get("videos") or [])}
    for i, v in enumerate(seed["videos"]):
        src = vids.get(v["poster"], {}).get("src") or v.get("src", "")
        conn.execute("INSERT INTO videos VALUES (?,?,?,?)", (v["title"], src, v["poster"], i))

    with open(os.path.join(DATA, "servicemap.json"), encoding="utf-8") as f:
        conn.execute("INSERT INTO kv VALUES ('servicemap', ?)", (f.read(),))
    for day, kind, note in seed.get("calendar", []):
        conn.execute("INSERT INTO calendar VALUES (?,?,?)", (day, kind, note))

    for t, rs in keep.items():
        for r in rs:
            cols = ",".join(r.keys())
            conn.execute(f"INSERT OR IGNORE INTO {t} ({cols}) VALUES ({','.join('?' * len(r))})", list(r.values()))
    conn.commit()
    cnt = {t: conn.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
           for t in ("items", "item_colors", "news", "exhibitions", "galleries", "halls", "feedback", "bookings")}
    conn.close()
    os.replace(tmp, db_path)
    print("  " + ", ".join(f"{k}={v}" for k, v in cnt.items()))
    export_json(db_path, os.path.join(DATA, "site-data.json"))
    return cnt


def export_json(db_path, out_path):
    """Write all read-only content to one JSON file for the Java server (dpm-replica.jar)."""
    c = sqlite3.connect(db_path)
    c.row_factory = sqlite3.Row
    q = lambda sql: [dict(r) for r in c.execute(sql)]
    colors = {}
    for r in c.execute("SELECT item_id, hex FROM item_colors ORDER BY share DESC"):
        colors.setdefault(r["item_id"], []).append(r["hex"])
    items = q("SELECT * FROM items ORDER BY sort")
    for it in items:
        it["fields"] = json.loads(it["fields"] or "{}")
        it["related"] = json.loads(it["related"] or "[]")
        it["colors"] = colors.get(it["id"], [])
    data = {
        "categories": q("SELECT * FROM categories ORDER BY sort"),
        "periods": q("SELECT * FROM periods ORDER BY sort"),
        "colors": [r["hex"] for r in c.execute("SELECT hex FROM colors ORDER BY sort")],
        "items": items,
        "highlights": q("SELECT * FROM highlights ORDER BY sort"),
        "news": q("SELECT * FROM news ORDER BY date DESC, id DESC"),
        "exhibitions": q("SELECT * FROM exhibitions ORDER BY sort"),
        "galleries": q("SELECT * FROM galleries ORDER BY sort"),
        "halls": q("SELECT * FROM halls ORDER BY sort"),
        "admin": q("SELECT name, title, bio FROM admin ORDER BY sort"),
        "videos": q("SELECT title, src, poster FROM videos ORDER BY sort"),
        "servicemap": json.loads(c.execute("SELECT value FROM kv WHERE key='servicemap'").fetchone()[0]),
        "calendar": q("SELECT day, kind, note FROM calendar"),
    }
    c.close()
    text = localise_images(json.dumps(data, ensure_ascii=False, separators=(",", ":")))
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(text)
    print("  exported", os.path.relpath(out_path, ROOT))


def localise_images(text):
    """Point absolute image URLs of the museum's sites (e.g. https://img.dpm.org.cn/Uploads/...)
    to the local copy under static/ when it has been downloaded (tools/fetch_article_images.py),
    so the replica also works offline."""
    from urllib.parse import unquote
    static = os.path.join(ROOT, "static")

    def repl(m):
        path = m.group(1)
        return path if os.path.exists(os.path.join(static, unquote(path).lstrip("/"))) else m.group(0)
    return re.sub(r'https?://(?:img|www|intl|en)\.dpm\.org\.cn(/Uploads/[^"\'\s<>\\]+)', repl, text)


if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else None)

