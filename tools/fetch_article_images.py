"""fetch_article_images.py — downloads the images used inside news / exhibition articles (/Uploads/image/...).

fetch_site.py downloads cover images only; this script fills in the images embedded in article HTML.
It scans data/site-data.json and saves each missing image under static/ with the original path,
using the decoded (Chinese) file name so the Java server finds it after URL-decoding.
Existing files are skipped, so it can be re-run safely.
"""
import json
import os
import re
import sys
from urllib.parse import unquote, urljoin

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fetch_site import BASE, ROOT, STATIC, log, save_image  # noqa: E402

HOSTS = [BASE, "https://www.dpm.org.cn", "https://en.dpm.org.cn", "https://img.dpm.org.cn"]
LOG = os.path.join(ROOT, "data", "raw", "article_images_log.txt")
_log = log


def log(*a):  # noqa: F811  print and keep a copy in data/raw/article_images_log.txt
    _log(*a)
    with open(LOG, "a", encoding="utf-8") as f:
        f.write(" ".join(str(x) for x in a) + "\n")


PAT = re.compile(r'/Uploads/image/[^"\'\s)<>\\?#]+')


def main():
    open(LOG, "w").close()
    text = open(os.path.join(ROOT, "data", "site-data.json"), encoding="utf-8").read()
    paths = sorted(set(PAT.findall(text)))
    todo = [p for p in paths if not os.path.exists(os.path.join(STATIC, unquote(p).lstrip("/")))]
    log(f"[article images] {len(paths)} referenced, {len(todo)} missing")
    failed = 0
    for i, p in enumerate(todo, 1):
        dest = os.path.join(STATIC, unquote(p).lstrip("/"))
        errs = []
        for host in HOSTS:   # article images were often uploaded through the Chinese site
            try:
                save_image(urljoin(host, p), dest)
                log(f"  {i}/{len(todo)} ok  {host}{unquote(p)}")
                break
            except Exception as e:  # noqa
                errs.append(f"{host}: {e}")
        else:
            failed += 1
            log(f"  {i}/{len(todo)} failed {unquote(p)}: " + " | ".join(errs))
    log(f"[article images] done, {failed} failed")
    # point the article HTML in site-data.json at the local copies
    from build_db import localise_images
    path = os.path.join(ROOT, "data", "site-data.json")
    text = open(path, encoding="utf-8").read()
    with open(path, "w", encoding="utf-8") as f:
        f.write(localise_images(text))
    log("[article images] site-data.json now uses the local copies")


if __name__ == "__main__":
    main()
