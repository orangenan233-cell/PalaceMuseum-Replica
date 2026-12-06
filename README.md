# The Palace Museum — High-fidelity Replica

IEMS5731 Software Design & Development · Group Project (2026-27)
Target website: **The Palace Museum (international site)** — <https://intl.dpm.org.cn>

> Course project for teaching purposes only. Not affiliated with the Palace Museum. Run it locally; do not deploy it publicly.

---

## 1. Run it (2 steps)

**Step 1 — install Java once.** Any JDK **17 or newer** works (Temurin is free: <https://adoptium.net/temurin/releases/>).
Check in a terminal: `java -version`.

**Step 2 — start the site.**

| Windows | macOS | Linux / any terminal |
|---|---|---|
| double-click `START-Windows.bat` | double-click `START-Mac.command` | `sh start.sh` |

The browser opens automatically at <http://127.0.0.1:8000>. If port 8000 is busy, the server moves to 8001, 8002, … and prints the address it used.
To stop: close the window (or press `Ctrl + C`).

On a fresh clone, the start script builds `dpm-replica.jar` from source automatically. The generated JAR is not stored in Git. After it has been built, the equivalent manual command is `java -jar dpm-replica.jar` (options: `--port 9000`, `--open`).

- Nothing else to install: no Maven, SQLite installation or database server. SQLite JDBC is included under `lib/`. Most content works offline; the Home hero and Explore videos stream from the original site and therefore need an Internet connection.
- Bookings, ticket quota usage, feedback and the collection catalogue are stored in `data/runtime/palace-museum.sqlite3` and survive restarts. This runtime database and its WAL/SHM files are ignored by Git.
- Admin view: <http://127.0.0.1:8000/admin.html>, token `iems5731`.
- macOS may block the `.command` file the first time: right-click it → **Open** → **Open**.

## 2. What is in this folder

```
PalaceMuseum-Replica/
├── START-Windows.bat · START-Mac.command · start.sh     start the site
├── dpm-replica.jar          generated server build (created locally; ignored by Git)
├── build.bat · build.sh     rebuild the jar; add "test" to run 16 API tests and SQLite tests
├── src/com/iems5731/palace/ Java source (JDK HttpServer plus bundled SQLite JDBC and SLF4J)
│   ├── App.java             entry point: wiring, HTTP server, error handling, port fallback
│   ├── controller/          URL → service: PageController, CollectionController, ArticleController, FormController
│   ├── service/             business rules: collection search, articles, tickets, feedback, captcha, paging
│   ├── repo/                data access: static JSON seed + SQLite persistence
│   ├── http/                Request, Response, Router, HttpError (on top of the JDK's com.sun.net.httpserver)
│   ├── web/                 TemplateEngine (server-side includes), StaticFiles (ETag, MIME types, traversal guard)
│   └── json/                Json — our own JSON parser / serialiser
├── test/…/ApiTest.java      16 API tests (plain Java, no JUnit)
├── templates/               one HTML template per page type + partials/ (head, header, footer)
├── static/                  css/main.css, js/ (vanilla JavaScript), fonts/, and the images from the original site
├── lib/                     bundled SQLite JDBC runtime dependencies
├── data/
│   ├── site-data.json       seed/static content (collections are imported into SQLite)
│   ├── runtime/             generated palace-museum.sqlite3 (never committed)
│   └── raw/ …               scraped source data used to build site-data.json
├── tools/                   optional Python data pipeline (scraper + builder), not needed to run the site
└── docs/
    ├── REPORT.md            short report (architecture, technical presentation)
    ├── FEATURES.md          all 57 features and how to demonstrate each one
    ├── DEMO.md              demo script, in the order the course asks for
    ├── AI_USAGE.md          generative-AI usage report
    └── CHANGES-v2.md        second-round corrections applied to this copy
```

## 3. Pages replicated (original URL shape kept)

| # | Page | URL |
|---|---|---|
| 1 | Home | `/` |
| 2 | Visit | `/visit.html` |
| 3 | Explore | `/explore.html` |
| 4 | Collection list (filters, search, masonry / list view) | `/collection_list.html` |
| 5 | Collection object detail | `/<Category>/<id>.html`, e.g. `/Jade/97903.html` |
| 6 | What's On | `/exhibition/whats_on.html` |
| 7 | Exhibitions (current / previous) | `/exhibition/list.html` |
| 8 | Exhibition detail | `/exhibition/details/<id>.html` |
| 9 | News list | `/news.html` |
| 10 | News detail | `/news/detail/<id>.html` |
| 11 | Gallery / period hall detail | `/galleries/details/<id>.html`, `/hallsinfo/<id>.html` |
| 12 | Period halls list | `/article/halls/list.html` |
| 13 | About | `/about_us.html` |
| 13a | About departments / academic organizations / ICOM-ITC | `/about_us/departments.html`, `/about_us/academic.html`, `/about_us/icom.html` |
| 14 | Site map | `/sitemap.html` |
| 15 | Privacy / Contact / Image services | `/detail/326.html`, `/detail/304.html`, `/detail/327.html` |
| 16 | Search results | `/search.html?q=` |
| 17 | Ticket booking (demo of the external ticketing site) | `/tickets.html` |
| 18 | Admin view | `/admin.html` |
| 19 | 404 | any unknown URL |

## 4. REST API (used by the page scripts)

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/filters` | categories / periods / colours with counts |
| GET | `/api/collections?category=&period=&color=&q=&page=&pagesize=` | filtered, searched, paginated collection |
| GET | `/api/collections/highlights` · `/api/collections/<id>` | highlight strip · object detail with recommendations and previous / next |
| GET | `/api/news` · `/api/news/<id>` | news list / detail |
| GET | `/api/exhibitions?status=current\|previous\|all` · `/api/exhibitions/<id>` | exhibitions |
| GET | `/api/galleries/<id>` · `/api/halls/<id>` · `/api/site` | gallery and hall pages, shared site blocks |
| GET | `/api/search?q=&type=` | site-wide search |
| GET | `/api/captcha` | SVG verification code (the answer stays on the server) |
| POST | `/api/feedback` | feedback form (validated, captcha) |
| GET | `/api/tickets/availability` | next 7 days: open / closed, remaining quota, prices |
| POST | `/api/bookings` · GET `/api/bookings/<code>?email=` · POST `/api/bookings/<code>/cancel` | book, look up, cancel |
| GET | `/api/admin?token=` | feedback and bookings for the admin page |

## 5. Re-collecting the data (optional)

The site already contains all data and images. To fetch them again from the original site (Python 3 and network access to intl.dpm.org.cn needed):

```bash
pip install requests beautifulsoup4 pillow
python tools/fetch_site.py              # assets, 25 collection categories, news, exhibitions (≈1 request/s)
python tools/build_db.py                # normalise, compute colours, write data/site-data.json
python tools/fetch_article_images.py    # images used inside news / exhibition articles
```

## 6. SQLite data layer

The first start automatically creates the runtime database and tables, imports every collection object from `data/site-data.json`, and—once only—imports existing `data/runtime/bookings.json` and `feedback.json` files when present. Repeated starts add missing seed IDs without replacing user data. Booking quota checks and inserts run in one immediate SQLite transaction.

The schema, indexes and compact ERD are documented in [`docs/DATABASE.md`](docs/DATABASE.md). To reset local demo data, stop the server and remove the ignored SQLite runtime files from `data/runtime/`; the next start recreates them from the retained JSON seed.

## 7. Credits

- Content and images: The Palace Museum, <https://intl.dpm.org.cn>, used for classroom demonstration; each object page links to its source. Portraits of real people were not copied.
- Fonts: Poppins and Crimson Text, SIL Open Font License 1.1. The front end uses no third-party JavaScript or CSS frameworks. Java runtime dependencies are the bundled Xerial SQLite JDBC driver and SLF4J API/NOP provider listed in `lib/README.md`.

---

## 中文说明

**运行：** 先安装 JDK 17 或更高版本（<https://adoptium.net/temurin/releases/>，选自己的系统下载安装包）。然后：Windows 双击 `START-Windows.bat`，Mac 双击 `START-Mac.command`（第一次如被拦截：右键 → 打开 → 打开），浏览器会自动打开网站。首次运行如果本地没有 `dpm-replica.jar`，脚本会自动从源码构建；该生成文件不会提交到 Git。8000 端口被占用时会自动换成 8001、8002…，以窗口里打印的地址为准。关闭窗口即停止。

**文件夹说明：**
- `src/`：Java 后端源码，按 controller（网址映射）/ service（业务规则）/ repo（数据读写）分层，只用 JDK 自带的 HttpServer，没有第三方库。
- `templates/`、`static/`：页面模板、样式、前端脚本和从原站下载的图片。
- `data/site-data.json`：保留的种子及静态内容；首次启动会自动把藏品导入 `data/runtime/palace-museum.sqlite3`。SQLite 同时保存反馈、预约与票务余量，运行时数据库不会提交到 Git。
- `docs/`：报告 `REPORT.md`、功能清单 `FEATURES.md`、演示脚本 `DEMO.md`、AI 使用报告 `AI_USAGE.md`。演示幻灯片另外分享。
- `tools/`：可选的 Python 爬虫和数据整理脚本，运行网站不需要。

**改了 Java 代码之后：** Windows 运行 `build.bat test`，Mac / Linux 运行 `sh build.sh test`，会重新生成 `dpm-replica.jar`，运行原有 16 项接口测试及 SQLite 初始化、迁移、持久化、数据完整性和库存事务测试。

**后台：** <http://127.0.0.1:8000/admin.html>，口令 `iems5731`，可以看到提交的反馈和预约。
