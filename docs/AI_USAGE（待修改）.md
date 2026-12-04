# Generative AI Usage Report

IEMS5731 Group Project — The Palace Museum replica
_To be reviewed and completed by the group before submission. Edit anything that does not match what you actually did._

## 1. Tool used

| Tool | Provider | Period | How it was accessed |
|---|---|---|---|
| Claude (Opus model) | Anthropic | 2–4 December 2026 | Claude app, working in a project folder on a group member's computer and in a cloud workspace |

## 2. What the AI produced

The AI assistant wrote the first version of almost all project files, following the course requirements and the group's instructions. No AI-written lines were removed or disguised; this table is the single place where AI involvement is recorded.

| Area | Files | AI role |
|---|---|---|
| Java back end | `src/com/iems5731/palace/**` (19 classes, ≈1,800 lines) | Designed the layered architecture and wrote the code |
| Tests | `test/com/iems5731/palace/ApiTest.java` | Wrote the 16 API tests |
| Page templates | `templates/*.html`, `templates/partials/*.html` | Wrote the HTML after analysing the original pages' structure |
| Stylesheet | `static/css/main.css` | Wrote the CSS, with values measured from the original site's computed styles |
| Front-end scripts | `static/js/common.js`, `static/js/i18n.js`, `static/js/pages/*.js` | Wrote all JavaScript |
| Data pipeline | `tools/fetch_site.py`, `tools/build_db.py`, `tools/fetch_article_images.py` | Wrote the scraper, the data builder (incl. colour extraction) and the image downloader |
| Data | `data/content_seed.json`, `data/servicemap.json` | Transcribed text and service-map coordinates from the original pages |
| Build / run scripts | `START-*.bat/.command`, `start.sh`, `build.*` | Wrote them |
| Documents | `README.md`, `docs/REPORT.md`, `docs/FEATURES.md`, `docs/DEMO.md`, the presentation slides, this report (draft) | Drafted them |

Not AI-generated: the website content and images (© The Palace Museum, downloaded from the original site for classroom use) and the fonts (Poppins, Crimson Text — SIL Open Font License).

## 3. How the AI was used (process)

1. **Requirements:** the group gave the AI the assignment brief (replicate a live web app; demo order; grading weights) and chose the target site.
2. **Analysis:** the AI inspected the original site in a browser (page structure, computed styles, the service-map data) and planned the pages and features.
3. **Implementation:** the AI first built a Python prototype of the back end. At the group's request it then rewrote the back end in Java to fit the course, keeping the same API so the front end did not change.
4. **Data collection:** the scraper ran on a group member's computer, at a low request rate.
5. **Verification:** the AI ran the API tests, compared the JSON from the Python and Java versions endpoint by endpoint, and checked every page in a headless browser for errors and missing images. A group member compiled the project and ran the tests on their own computer (16/16 passed) and ran the site locally.

## 4. What the group did

_(Fill in for each member: e.g. chose the target site, reviewed code, tested pages against the original, ran the scraper, prepared and rehearsed the demo, edited the report.)_

| Member | Contribution |
|---|---|
| | |
| | |
| | |
| | |

## 5. Understanding and responsibility

_(Suggested wording — keep only if true.)_ All members have read the code and documents and can explain how each part works, in particular the architecture (§3 of the report) and the collection query engine (§4). The group takes responsibility for the submitted work.
