# Short Report — High-fidelity Replica of The Palace Museum Website

IEMS5731 Software Design & Development, 2026-27 · Group project
Group members: _(names and student IDs)_

## 1. Target website and why we chose it

**Target:** The Palace Museum, international site — <https://intl.dpm.org.cn> (Beijing).

The site tests replication on two fronts. Visually, it has full-bleed banners, a serif / sans-serif type pairing, carousels, a 3-D coverflow and a masonry grid. Functionally, it has a collection database (1.8 million objects) with multi-select category, period and colour filters, an interactive service map, a feedback form with a verification code, and an external ticketing system. It has no public API, so the data side also had to be engineered.

## 2. Scope

We replicated 19 page types (README §3) and kept the original URL scheme (e.g. `/Jade/97903.html`, `/exhibition/details/148648.html`), so every page can be opened side by side with the original. `docs/FEATURES.md` lists 57 features and how to demonstrate each one.

Deliberately left out: portraits of real people (a neutral placeholder is shown), the museum's analytics scripts, and the five other language versions (the language menu marks them as not replicated). Videos stream from the original site and are not redistributed.

## 3. Architecture

```
Browser ──HTML/CSS/JS──▶ App (JDK HttpServer, 16-thread pool)
   │                       ├─ Router ─▶ PageController ─▶ TemplateEngine (templates/*.html + includes)
   │                       ├─ StaticFiles (static/: css, js, fonts, images; ETag/304, gzip)
   └──fetch JSON─────────▶ └─ Router ─▶ Collection / Article / Form controllers
                                           └─▶ services (rules) ─▶ repositories
                                                 ContentRepository ◀── data/site-data.json
                                                 JsonFileStore     ◀─▶ data/runtime/*.json
  tools/fetch_site.py (scraper) ──▶ tools/build_db.py (normalise, colour extraction) ──▶ site-data.json
```

- **Front end:** hand-written HTML5 templates, one stylesheet (about 880 lines, values measured on the original at 1440 px using the browser's computed styles) and vanilla JavaScript (about 1,000 lines, no frameworks). `common.js` holds shared behaviour (header, menus, i18n, cookie bar, accessibility bar, dialogs, image viewer, slider, pagination); each page has a small script of its own.
- **Back end:** Java 17, about 1,800 lines, no third-party libraries, organised in four layers:
  - *controllers* map URLs to service calls;
  - *services* hold the business rules (filtering and ranking, ticket quota and closed days, captcha, validation);
  - *repositories* hide where data is stored;
  - *http / web / json* is a thin layer over `com.sun.net.httpserver`: request parsing, a regex router, JSON responses, gzip, ETag caching, a template engine with server-side includes and our own JSON parser.

  Errors are modelled as an `HttpError` exception; the front controller in `App` turns it into a JSON response with per-field messages. The server runs on Windows, macOS and Linux and falls back to the next free port when 8000 is in use.
- **Data:** with no public API available, `tools/fetch_site.py` collects a sample at about one request per second: 287 objects across 25 categories, 18 news items, 13 exhibitions, and gallery and hall pages. It sanitises HTML fragments against a tag whitelist and downloads images at reduced size. `tools/build_db.py` normalises the data (using SQLite as a working store, which makes it easy to inspect) and exports one `site-data.json`, which the server loads at start-up. Feedback and bookings are written to JSON files atomically (temporary file + rename).

Technologies: Java 17 (records, switch expressions, streams, `java.net.http` in tests, `synchronized`, NIO), HTML5, CSS3 (Grid, Flexbox, custom properties, 3-D transforms, media queries), JavaScript (Fetch, History API, IntersectionObserver, Pointer Events, Web Speech API, localStorage), SVG; Python, SQLite and Pillow for the build-time data pipeline.

## 4. Technical presentation: the collection query engine

We chose the **collection browser** as the feature to explain in depth. It offers multi-select filters by category, period and *colour*, keyword search, masonry and list views, and pagination, with all state kept in the URL.

**4.1 The colour data has to be computed.** The original site filters by 41 colour swatches, but the scraped data has no colour field. `build_db.py` therefore analyses every thumbnail:
1. it estimates the photographic background from the four corners and ignores pixels close to it;
2. it maps each remaining sampled pixel to the nearest of the 41 palette colours, using the *redmean* distance (a cheap approximation of perceived colour difference);
3. it keeps up to three colours that each cover at least 12 % of the object.

**4.2 One endpoint, composable filters.** A request such as `GET /api/collections?category=jade,enamels&period=qing-dynasty&color=cc9933&q=龙&page=2` (龙 = "dragon"; object titles are in Chinese) arrives at `CollectionController`, which turns the query string into a `CollectionService.Query` record. `CollectionService.search` then applies these rules:
- each filter becomes a `Set`; values within one filter are OR-ed and different filters are AND-ed;
- a colour matches when any of the object's computed colours is in the set;
- every search word must appear in the title, object number, category, period or description, and search text is matched literally, so characters such as `%` and `_` have no special meaning;
- a `Comparator` chain ranks results whose title contains the whole query first, then keeps the original order.

The generic `Page` record slices the list and clamps the page number (asking for page 999 returns the last page). The response carries `total`, `pages` and `page`.

**4.3 Front-end state.** All filter state lives in the query string (`history.pushState`), so reloading, sharing a link and the Back button all reproduce the same result set. Typing in the search box is debounced (350 ms). Each request carries a sequence number, and a response is ignored if a newer request has already been sent, so a slow earlier response cannot overwrite newer results. The masonry grid places each card in the currently shortest column using the stored thumbnail aspect ratio, so the layout stays stable before images load. Images are lazy-loaded with IntersectionObserver.

**4.4 Verification.** `ApiTest.java` checks filter combinations, page clamping, literal matching of wildcard characters, that colour counts match colour-filter results, and that the category counts add up to the total.

## 5. Other notable implementation points

- **Service map:** the 16 legend icons and the pin coordinates were captured from the original page. Pins are positioned in percentages of the 1027 × 1602 map with the original's offset, so they stay correct at any width and zoom level.
- **Ticket booking:** `TicketService` runs the quota check and the insert inside one `synchronized` block, so simultaneous bookings on different server threads cannot exceed 40,000 per day. Closed days come from a calendar plus the "closed on Mondays except holidays" rule. The same passport cannot be booked twice for one day, and passport numbers are masked when shown. No payment information is collected.
- **Verification codes:** SVG images generated on the server. The answer stays in server memory, linked to an HttpOnly cookie; it is single-use and valid for 10 minutes.
- **Security basics:**
  - HTML from the source site is sanitised twice, on import and in the browser;
  - dynamic text is escaped before insertion;
  - POST endpoints accept only JSON and cap the body at 64 KB;
  - static paths are normalised to block directory traversal;
  - admin data requires a token, compared in constant time.

## 6. Testing

Sixteen automated API tests (`build.bat test` / `sh build.sh test`) start the server in-process on a free port with a temporary data folder. They call every endpoint with `java.net.http.HttpClient`, covering the captcha cookie flow, validation errors, sold-out days and the admin token. We also checked every page in a headless browser at 1440 × 900 and 375 × 812 for console errors and missing images, and compared screenshots with the original site.

## 7. Use of generative AI

See `docs/AI_USAGE.md`.

## 8. Sources and licences

Content and images © The Palace Museum, used for classroom demonstration only and credited on each page. Fonts: Poppins and Crimson Text under the SIL Open Font License. No other third-party code.
