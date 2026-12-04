# -*- coding: utf-8 -*-
"""
fetch_site.py — collects the assets and data needed for the replica from the Palace Museum
international site (intl.dpm.org.cn) at a low request rate (for classroom demonstration only).

Run on a computer that can reach the original site:
    pip install requests beautifulsoup4 pillow
    python tools/fetch_site.py            # everything
    python tools/fetch_site.py assets     # page assets only (banners, icons, maps)
    python tools/fetch_site.py collection # collection objects only (25 categories)
    python tools/fetch_site.py articles   # news, exhibitions, galleries, administration

Output:
    static/Uploads/... static/Public/...  images, stored under the same paths as on the original site
    static/relic/{id}.jpg, static/relic/thumb/{id}.jpg   object images (full size / thumbnail)
    data/raw/collections.json  data/raw/articles.json

Files already downloaded are skipped, so the script can be interrupted and re-run.
Requests are spaced 0.6-1.2 seconds apart.
"""
import io
import json
import os
import random
import re
import sys
import time
from urllib.parse import urljoin, urlparse

import requests
from bs4 import BeautifulSoup
from PIL import Image, PngImagePlugin

PngImagePlugin.MAX_TEXT_CHUNK = 100 * 2 ** 20
Image.MAX_IMAGE_PIXELS = None

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STATIC = os.path.join(ROOT, "static")
RAW = os.path.join(ROOT, "data", "raw")
OLD_IMAGES = os.path.join(os.path.dirname(ROOT), "images")  # images from our earlier scraper, reused if present
BASE = "https://intl.dpm.org.cn"
RELIC = "https://shuziwenwu-1259446244.cos.ap-beijing.myqcloud.com/relic/"

S = requests.Session()
S.headers["User-Agent"] = ("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
                           "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36 course-project")


def log(*a):
    print(*a, flush=True)


def get(url, **kw):
    time.sleep(random.uniform(0.6, 1.2))
    for attempt in range(3):
        try:
            r = S.get(url, timeout=30, **kw)
            r.raise_for_status()
            return r
        except Exception as e:  # noqa
            if attempt == 2:
                raise
            log("  retry", url, e)
            time.sleep(2)


def soup_of(url, **kw):
    r = get(url, **kw)
    r.encoding = "utf-8"
    return BeautifulSoup(r.text, "html.parser")


def clean(s):
    return re.sub(r"\s+", " ", (s or "").replace("\xa0", " ")).strip()


# ---------------------------------------------------------------- images
def save_image(url, dest, max_w=1920, fmt=None, quality=86):
    """Download an image and shrink it if needed; skip if dest exists. Returns (w, h)."""
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        try:
            with Image.open(dest) as im:
                return im.size
        except Exception:
            pass
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    data = get(url).content
    try:
        im = Image.open(io.BytesIO(data))
        im.load()
    except Exception:
        with open(dest, "wb") as f:  # ico / svg etc. are saved as they are
            f.write(data)
        return (0, 0)
    ext = (fmt or os.path.splitext(dest)[1].lstrip(".")).lower()
    if im.width > max_w:
        im = im.resize((max_w, round(im.height * max_w / im.width)), Image.LANCZOS)
    if ext in ("jpg", "jpeg"):
        if im.mode in ("RGBA", "LA", "P"):
            bg = Image.new("RGB", im.size, (255, 255, 255))
            im = im.convert("RGBA")
            bg.paste(im, mask=im.split()[-1])
            im = bg
        im.convert("RGB").save(dest, "JPEG", quality=quality, optimize=True, progressive=True)
    elif ext == "png":
        im.save(dest, "PNG", optimize=True)
    else:
        with open(dest, "wb") as f:
            f.write(data)
    return im.size


def asset(path):
    """Download an original-site path (/Uploads/... or /Public/...) to the same place under static/."""
    path = urlparse(path).path
    dest = os.path.join(STATIC, path.lstrip("/"))
    try:
        save_image(urljoin(BASE, path), dest)
        return True
    except Exception as e:
        log("  asset failed", path, e)
        return False


ASSETS = """
/favicon.ico
/Public/static/themes/image/logo1.png
/Public/static/themes_list/image/logo.png
/Public/static/themes/image/wza.png
/Public/static/themes/image/head_bg.jpg
/Public/static/themes/image/close.png
/Public/static/themes/image/png2.png
/Public/static/themes/image/png3.png
/Public/static/themes/image/png4.png
/Public/static/themes/image/png6.png
/Public/static/themes/image/play.png
/Public/static/themes/image/down1.png
/Public/static/themes/image/icon_sx.png
/Public/static/themes/image/sxy/g1.png
/Public/static/themes/image/360/0.png
/Public/static/themes/image/wmy/tu.png
/Uploads/Picture/2023/08/24/s64e6ee7a4bfb7.png
/Uploads/Picture/2023/08/24/s64e6ee7a525e1.png
/Uploads/Picture/2026/05/18/s6a0aad7369732.jpg
/Uploads/Picture/2026/05/18/s6a0aad736984a.jpg
/Uploads/Picture/2023/07/21/s64ba52dee2d17.png
/Uploads/Picture/2023/07/21/s64ba52debef04.png
/Uploads/Picture/2026/11/24/s6b04ebe7eb944.jpg
/Uploads/Picture/2025/10/17/s68f1f1f13e033.jpg
/Uploads/Picture/2025/10/24/s68fb2981e3f2b.jpg
/Uploads/Picture/2023/12/04/s656d4231dce68.jpg
/Uploads/Picture/2023/12/22/s6585728d0ded7.jpg
/Uploads/Picture/2026/05/27/s6a16ab1bad268_1546_1421_0_442.png
/Uploads/Picture/2026/05/28/s6a17f92643aba.png
/Uploads/Picture/2026/05/28/s6a17f3cf856b0.png
/Uploads/Picture/2025/01/22/s679092899c73a_976_894_158_0.jpeg
/Uploads/Picture/2026/05/27/s6a16b0832475c_2525_2320_134_213.png
/Uploads/Picture/2022/12/03/s638b02658314e.jpg
/Uploads/Picture/2025/04/30/s6811c6ec01e07.jpeg
/Uploads/Picture/2022/12/29/s63ac870fbf73a.png
/Uploads/Picture/2025/01/22/s6790a5ea3eb7a_1008_1068_0_0.jpg
/Uploads/Picture/2025/01/22/s6790a7690ac0a_826_875_196_0.jpeg
/Uploads/Picture/2022/12/06/s638eb12a9eeb4_281_299_0_46.png
/Uploads/Picture/2024/02/04/s65bf06daa9b5b.jpg
/Uploads/Picture/2026/10/24/u6adcd31ed245e.png
/Uploads/Picture/2026/11/17/s6afbfed5ea270_1637_922_149_0.jpg
/Uploads/Picture/2022/12/10/s63940a957606d.jpg
/Uploads/Picture/2022/12/20/s63a1689b81bd3.png
/Uploads/Picture/2022/12/20/s63a1689af29a8.png
/Uploads/Picture/2022/12/20/s63a1689ac4b66.png
/Uploads/Picture/2022/12/15/s639ad9ec0c522.png
/Uploads/Picture/2023/05/04/s64530e61c4a63.jpg
/Uploads/Picture/2024/06/14/s666bf66c65309.jpg
/Uploads/Picture/2024/06/14/s666be4aeabcb3.jpg
/Uploads/Picture/2023/05/04/s6453135f08944.jpg
/Uploads/Picture/2024/06/14/s666be50d35dff.jpg
/Uploads/Picture/2022/12/21/s63a2f39d4995f.jpg
/Uploads/Picture/2023/03/01/s63fefc991d46e.jpg
/Uploads/Picture/2023/03/01/s63fee39de9dce.jpg
/Uploads/Picture/2023/03/01/s63fee39b4fc72.jpg
/Uploads/Picture/2023/03/01/s63fee39b31830.jpg
/Uploads/Picture/2023/03/01/s63fee59074a11.jpg
/Uploads/Picture/2023/03/01/s63fef92980944.jpg
/Uploads/Picture/2023/03/01/s63fee36cf1ad3.jpg
/Uploads/Picture/2023/03/01/s63fee36ab28bf.jpg
/Uploads/Picture/2024/02/19/s65d2b3635eb49.jpg
/Uploads/Picture/2024/01/25/s65b1e30a708e9.jpg
/Uploads/Picture/2025/07/23/s68807ae7d2aad.jpg
/Uploads/Picture/2023/10/26/s6539d676a1c35.jpg
/Uploads/Picture/2022/12/29/s63ad5e10402c2.png
/Uploads/Picture/2022/12/11/s63959f5fe659e.jpg
/Uploads/Picture/2022/12/22/s63a44bcc0af43.png
/Uploads/Picture/2022/12/05/s638dfc9b040a2.jpeg
/Uploads/Picture/2022/12/29/s63ad64afb7279.png
/Uploads/Picture/2022/12/29/s63ad67e03addb.png
/Uploads/Picture/2022/12/29/s63ad6d7881d5b.png
/Uploads/Picture/2023/11/21/s655c17fd9585b_989_557_28_3.jpg
/Uploads/Picture/2023/12/08/s657284d51472e_1602_901_125_0.jpg
/Uploads/Picture/2022/12/15/s639ad93c975f4.png
/Uploads/Picture/2022/12/27/s63aac86034f16.jpg
/Uploads/Picture/2022/12/02/s6389cf00ec35b_1584_545_48_0.jpg
/Uploads/Picture/2022/12/29/s63ad55087d1a9.png
/Uploads/Picture/2022/12/29/s63ad55a2b928d.png
/Uploads/Picture/2022/12/06/s638ea9b7e9aac.jpg
"""


def fetch_assets():
    paths = [p.strip() for p in ASSETS.split() if p.strip()]
    sm = json.load(open(os.path.join(ROOT, "data", "servicemap.json"), encoding="utf-8"))
    for row in sm["legend"]:
        paths += [row[1], row[2]]
    paths += [t[2] for t in sm["trails"]]
    log(f"[assets] {len(paths)} files")
    ok = 0
    for i, p in enumerate(paths, 1):
        ok += asset(p)
        if i % 10 == 0:
            log(f"  {i}/{len(paths)}")
    log(f"[assets] done {ok}/{len(paths)}")


# ---------------------------------------------------------------- collection
CATEGORIES = [
    (132, "Paintings"), (133, "Calligraphy"), (167, "Rubbings"), (168, "Bronze, Brass, and Copper"),
    (169, "Gold and Silver"), (170, "Lacquer"), (171, "Enamels"), (172, "Jade"), (173, "Sculpture"),
    (174, "Ceramics"), (175, "Textiles"), (176, "Carvings"), (177, "Other Crafts"),
    (178, "Scholar's Tools"), (179, "Articles for Daily Life"), (180, "Timepieces and Instruments"),
    (181, "Jewelry and Decoration"), (182, "Religious Artefacts"),
    (183, "Arms, Armor and Ceremonial Articles"), (184, "Imperial Seals and Albums"),
    (185, "Epigraphs and Inscriptions"), (186, "International Items"), (187, "Other Artefacts"),
    (188, "Historical Documents and Rare Books"), (189, "Architectural Fragments, Models and Interiors"),
]
PER_CATEGORY = 12


def list_page(cat_id, page):
    params = {"tpl_file": "collection_list", "pagesize": 12, "category_id": 129, "p": page,
              "category[]": cat_id, "l": "en"}
    r = get(BASE + "/searchs/collection", params=params, headers={"X-Requested-With": "XMLHttpRequest"})
    soup = BeautifulSoup(r.text, "html.parser")
    one = soup.select(".k_box_list_one .list-item")
    two = soup.select(".k_box_list_two .list-item")
    out = []
    for i, it in enumerate(one):
        a = it.select_one("a[href]")
        img = it.select_one("img")
        if not a or not img or "relic" not in (img.get("src") or ""):
            continue
        n2 = clean(two[i].select_one(".n2").get_text()) if i < len(two) and two[i].select_one(".n2") else ""
        out.append({"path": urlparse(a["href"]).path, "img": img["src"],
                    "title": clean(it.select_one(".t").get_text()) if it.select_one(".t") else "",
                    "period": clean(it.select_one(".p").get_text()) if it.select_one(".p") else "",
                    "number": n2.split("/")[0].strip() if n2 else ""})
    return out


def parse_detail(html):
    soup = BeautifulSoup(html, "html.parser")
    fields, desc_html, desc_text = {}, "", ""
    for dl in soup.select(".collection_detail2 div.dl"):
        dt, dd = dl.select_one(".dt"), dl.select_one(".dd")
        if not dd:
            continue
        c = dd.select_one(".c")
        if c:
            desc_text = c.get_text("\n", strip=True)
            desc_html = sanitize(c)
        elif dt:
            fields[clean(dt.get_text()).rstrip(":：")] = clean(dd.get_text(" "))
    rel = []
    for a in soup.select(".collection_detail3 a[href]"):
        m = re.search(r"/(\d+)\.html", a["href"])
        if m:
            rel.append(int(m.group(1)))
    return fields, desc_html, desc_text, rel


ALLOWED = {"p", "br", "em", "i", "strong", "b", "ul", "ol", "li", "a", "img", "h3", "h4", "span", "sup", "sub"}


def sanitize(node):
    """Keep only safe tags and point image paths to local copies."""
    node = BeautifulSoup(str(node), "html.parser")
    for t in node.find_all(True):
        if getattr(t, "decomposed", False) or t.parent is None:
            continue
        if t.name in ("script", "style", "iframe"):
            t.decompose()
            continue
        if t.name not in ALLOWED:
            t.unwrap()
            continue
        attrs = {}
        if t.name == "a" and t.get("href", "").startswith("http"):
            attrs = {"href": t["href"], "target": "_blank", "rel": "noopener"}
        if t.name == "img" and t.get("src"):
            src = t["src"]
            if src.startswith("/Uploads/"):
                asset(src)
            attrs = {"src": src, "alt": t.get("alt", "")}
        t.attrs = attrs
    html = str(node)
    html = re.sub(r"(<p>\s*(&nbsp;|\xa0)?\s*</p>\s*)+", "", html)
    return html.strip()


def fetch_collection():
    os.makedirs(RAW, exist_ok=True)
    out_path = os.path.join(RAW, "collections.json")
    done = {}
    if os.path.exists(out_path):
        for it in json.load(open(out_path, encoding="utf-8"))["items"]:
            done[it["id"]] = it
    items = list(done.values())
    for cid, cname in CATEGORIES:
        have = sum(1 for it in items if it["category"] == cname)
        if have >= PER_CATEGORY:
            continue
        log(f"[collection] {cname}")
        rows = []
        for p in (1, 2, 3):
            try:
                rows += list_page(cid, p)
            except Exception as e:
                log("  list failed", e)
            if len(rows) >= PER_CATEGORY:
                break
        for row in rows[:PER_CATEGORY]:
            m = re.search(r"/(\d+)\.html", row["path"])
            if not m:
                continue
            iid = int(m.group(1))
            if iid in done:
                continue
            try:
                r = get(BASE + row["path"], params={"l": "en"})
                r.encoding = "utf-8"
                fields, desc_html, desc_text, rel = parse_detail(r.text)
            except Exception as e:
                log("  detail failed", row["path"], e)
                fields, desc_html, desc_text, rel = {}, "", "", []
            dest = os.path.join(STATIC, "relic", f"{iid}.jpg")
            thumb = os.path.join(STATIC, "relic", "thumb", f"{iid}.jpg")
            try:
                old = os.path.join(OLD_IMAGES, f"{iid}.png")
                if os.path.exists(old) and not os.path.exists(dest):
                    with Image.open(old) as im:
                        im.load()
                        os.makedirs(os.path.dirname(dest), exist_ok=True)
                        im2 = im.convert("RGBA")
                        bg = Image.new("RGB", im2.size, (255, 255, 255))
                        bg.paste(im2, mask=im2.split()[-1])
                        if bg.width > 1600:
                            bg = bg.resize((1600, round(bg.height * 1600 / bg.width)), Image.LANCZOS)
                        bg.save(dest, "JPEG", quality=86, optimize=True, progressive=True)
                w, h = save_image(row["img"], dest, max_w=1600, fmt="jpg")
                with Image.open(dest) as im:
                    t = im.copy()
                    t.thumbnail((480, 480 * 4))
                    os.makedirs(os.path.dirname(thumb), exist_ok=True)
                    t.save(thumb, "JPEG", quality=82, optimize=True)
                    tw, th = t.size
            except Exception as e:
                log("  image failed", iid, e)
                w = h = tw = th = 0
            it = {"id": iid, "category": cname, "category_id": cid,
                  "title": fields.get("Title") or row["title"], "period": fields.get("Period") or row["period"],
                  "number": row["number"], "fields": fields, "description_html": desc_html,
                  "description_text": desc_text, "related": rel, "image_url": row["img"],
                  "width": w, "height": h, "thumb_width": tw, "thumb_height": th,
                  "source_url": BASE + row["path"]}
            done[iid] = it
            items.append(it)
            log(f"  {len(items):>3} {it['title']} | {it['period']}")
            json.dump({"items": items}, open(out_path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    json.dump({"items": items}, open(out_path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    log(f"[collection] done, {len(items)} objects")


# ---------------------------------------------------------------- articles
def parse_article(url):
    soup = soup_of(url)
    main = soup.select_one("main") or soup
    tit = main.select_one(".tit") or main.select_one("h1")
    title = clean(tit.get_text(" ")) if tit else ""
    date = main.select_one(".date, .time")
    # article body: the block with the most <p> elements
    best, best_n = None, 0
    for div in main.find_all(["div", "section"]):
        n = len(div.find_all("p", recursive=False))
        if n > best_n:
            best, best_n = div, n
    body = ""
    if best is not None:
        for t in best.select(".tit, .date, .right, .gall"):
            t.decompose()
        body = sanitize(best)
    imgs = [i.get("src") for i in main.select("img") if (i.get("src") or "").startswith("/Uploads/")]
    return {"title": title, "date": clean(date.get_text()) if date else "", "body": body, "images": imgs}


def fetch_articles():
    os.makedirs(RAW, exist_ok=True)
    out = {"news": [], "exhibitions": [], "galleries": [], "halls": [], "admin": [], "videos": []}

    # news: 3 list pages (6 items each)
    log("[news]")
    for p in (1, 2, 3):
        soup = soup_of(f"{BASE}/news/p/{p}.html" if p > 1 else f"{BASE}/news.html")
        for a in soup.select(".news2 a.a[href*='/news/detail/'], a.a[href*='/news/detail/']"):
            m = re.search(r"/news/detail/(\d+)\.html", a["href"])
            if not m or any(n["id"] == int(m.group(1)) for n in out["news"]):
                continue
            img = a.select_one("img")
            item = {"id": int(m.group(1)), "date": clean(a.select_one(".y").get_text()) if a.select_one(".y") else "",
                    "title": clean(a.select_one(".t").get_text()) if a.select_one(".t") else "",
                    "summary": clean(a.select_one(".p").get_text()) if a.select_one(".p") else "",
                    "image": img["src"] if img else ""}
            if item["image"]:
                asset(item["image"])
            try:
                d = parse_article(BASE + a["href"])
                item["body"] = d["body"]
            except Exception as e:
                log("  detail failed", a["href"], e)
                item["body"] = ""
            out["news"].append(item)
            log("  ", item["date"], item["title"][:60])

    json.dump(out, open(os.path.join(RAW, "articles.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    # exhibitions: current (list.html) + previous (Fan/list)
    log("[exhibitions]")
    def rows_from(soup, status):
        for li in soup.select(".li"):
            a = li.select_one("a[href*='/exhibition/details/']")
            if not a:
                continue
            m = re.search(r"/details/(\d+)\.html", a["href"])
            if not m or any(e["id"] == int(m.group(1)) for e in out["exhibitions"]):
                continue
            img = li.select_one("img")
            d = li.select_one(".d")
            s = li.select_one(".s")
            t = li.select_one(".t")
            e = {"id": int(m.group(1)), "status": status, "title": clean(t.get_text()) if t else "",
                 "dates": clean(d.get_text(" ")) if d else "", "venue": clean(s.get_text(" ")) if s else "",
                 "venue_html": sanitize(s.select_one("a") or s) if s else "",
                 "image": img["src"] if img else ""}
            if e["image"]:
                asset(e["image"])
            try:
                e["body"] = parse_article(BASE + a["href"])["body"]
            except Exception as ex:
                log("  detail failed", a["href"], ex)
                e["body"] = ""
            out["exhibitions"].append(e)
            log("  ", status, e["title"][:60])
    soup = soup_of(BASE + "/exhibition/list.html")
    for it in soup.select(".exhibitions_list1 .slick-item"):
        a = it.select_one("a[href*='/exhibition/details/']")
        if a:
            m = re.search(r"/details/(\d+)\.html", a["href"])
            img = it.select_one("img")
            out.setdefault("featured", []).append({
                "id": int(m.group(1)), "status": clean(it.select_one(".g").get_text()) if it.select_one(".g") else "",
                "title": clean(it.select_one(".t").get_text()) if it.select_one(".t") else "",
                "venue": clean(it.select_one(".s").get_text(" ")) if it.select_one(".s") else "",
                "image": img["src"] if img else ""})
    rows_from(soup.select_one(".exhibitions_list2") or soup, "current")
    for p in (1, 2):
        try:
            s2 = soup_of(f"{BASE}/Site/Fan/list/dataval/2/category_id/136/lang_key/en/pagesize/6/p/{p}.html",
                         headers={"X-Requested-With": "XMLHttpRequest", "Referer": BASE + "/exhibition/list.html?type=2"})
        except Exception as e:
            log("  previous-exhibitions endpoint failed, using the page instead:", e)
            try:
                s2 = soup_of(f"{BASE}/exhibition/list.html", params={"type": 2, "p": p})
            except Exception as e2:
                log("  previous-exhibitions page failed too:", e2)
                continue
        rows_from(s2, "previous")
    for f in out.get("featured", []):
        if not any(e["id"] == f["id"] for e in out["exhibitions"]):
            try:
                body = parse_article(f"{BASE}/exhibition/details/{f['id']}.html")["body"]
            except Exception:
                body = ""
            out["exhibitions"].append({"id": f["id"], "status": "current", "title": f["title"], "dates": "",
                                       "venue": f["venue"], "venue_html": f["venue"], "image": f["image"], "body": body})

    json.dump(out, open(os.path.join(RAW, "articles.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    # galleries and original-state halls
    log("[galleries]")
    for gid, name, img in [(322, "The Ceramics Gallery", "/Uploads/Picture/2022/12/05/s638dfc9b040a2.jpeg"),
                           (319, "The Treasure Gallery", "/Uploads/Picture/2022/12/29/s63ad64afb7279.png"),
                           (317, "The Sculpture Gallery", "/Uploads/Picture/2022/12/29/s63ad67e03addb.png"),
                           (311, "The Gallery of Clocks", "/Uploads/Picture/2022/12/29/s63ad6d7881d5b.png"),
                           (309, "The Furniture Gallery", "/Uploads/Picture/2023/12/08/s657284d51472e_1602_901_125_0.jpg")]:
        try:
            d = parse_article(f"{BASE}/galleries/details/{gid}.html")
        except Exception as e:
            log("  failed", gid, e)
            d = {"body": ""}
        out["galleries"].append({"id": gid, "title": name, "image": img, "body": d["body"]})
    for hid, name, img in [(378, "Palace of Longevity and Health (Shoukang gong)", "/Uploads/Picture/2022/12/29/s63ad5e10402c2.png"),
                           (373, "Palace of Gathered Elegance (Chuxiu gong)", "/Uploads/Picture/2022/12/11/s63959f5fe659e.jpg"),
                           (371, "Palace of Earthly Tranquility (Kunning gong)", "/Uploads/Picture/2022/12/22/s63a44bcc0af43.png")]:
        try:
            d = parse_article(f"{BASE}/hallsinfo/{hid}.html")
        except Exception as e:
            log("  failed", hid, e)
            d = {"body": ""}
        out["halls"].append({"id": hid, "title": name, "image": img, "body": d["body"]})

    # administration (text only; portraits are not downloaded)
    log("[about]")
    try:
        soup = soup_of(BASE + "/about_us.html")
    except Exception as e:
        log("  about page failed", e)
        soup = BeautifulSoup("", "html.parser")
    tabs = soup.select(".about_us3 .tab-bar .tab-item, .about_us3 .tab-bar > div > div")
    cont = soup.select_one(".about_us3 .tab-cont")
    if cont:
        for panel in cont.find_all(recursive=False):
            txt = [clean(x) for x in panel.stripped_strings]
            if len(txt) >= 3:
                out["admin"].append({"name": txt[0], "title": txt[1], "bio": " ".join(txt[2:])})
    log("  administration", len(out["admin"]))

    # craftsmanship videos (URLs only, not downloaded)
    try:
        soup = soup_of(BASE + "/explore.html")
    except Exception as e:
        log("  explore page failed", e)
        soup = BeautifulSoup("", "html.parser")
    for bf in soup.select(".architecture4 .bf[local-src]"):
        item = bf.find_parent(class_="slick-item")
        h = item.select_one(".h") if item else None
        out["videos"].append({"src": bf["local-src"], "poster": bf.get("local-litpic", ""),
                              "title": clean(h.get_text()) if h else ""})

    json.dump(out, open(os.path.join(RAW, "articles.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    log(f"[articles] news {len(out['news'])}, exhibitions {len(out['exhibitions'])}, galleries {len(out['galleries'])}")


if __name__ == "__main__":
    import traceback
    what = sys.argv[1:] or ["assets", "collection", "articles"]
    t0 = time.time()
    os.makedirs(RAW, exist_ok=True)
    LOG = open(os.path.join(RAW, "fetch_log.txt"), "a", encoding="utf-8")
    _print = log
    def log(*a):  # noqa: F811  also write progress to data/raw/fetch_log.txt
        _print(*a)
        LOG.write(" ".join(str(x) for x in a) + "\n")
        LOG.flush()
    globals()["log"] = log
    log(f"=== {time.strftime('%Y-%m-%d %H:%M:%S')} start: {what}")
    failed = []
    for stage, fn in (("assets", fetch_assets), ("collection", fetch_collection), ("articles", fetch_articles)):
        if stage not in what:
            continue
        try:
            fn()
        except Exception:
            failed.append(stage)
            log(f"!!! stage {stage} failed:\n" + traceback.format_exc())
    log(f"All done in {int(time.time() - t0)} s. Failed stages: {failed or 'none'}")
    sys.exit(0)
