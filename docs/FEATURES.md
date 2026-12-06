# Feature list — The Palace Museum replica

Legend: **[S]** server-side logic (Java) · **[C]** client-side logic (JavaScript) · **[UI]** visual replication only

## A. Site-wide (every page)

| # | Feature | How to demo | Type |
|---|---|---|---|
| 1 | Sticky header that shrinks on scroll, red top border, current section highlighted with underline | Scroll any page; open Collection — "COLLECTION" turns red | C |
| 2 | Hover drop-down sub-menus (Visit, Explore, What's On) | Hover "VISIT" | UI |
| 3 | Full-screen menu overlay (hamburger) with all sections; Esc closes | Click ☰ at top right | C |
| 4 | Header search that expands from the magnifier as an overlay; submitting it empty opens the original "Please enter keywords" dialog with Confirm; a real keyword opens the results page | Click the magnifier; click search with an empty box | C |
| 5 | Site-wide search results page (collection + news + exhibitions), keyword highlighting, tabs, pagination, URL state | Search "Qing" or "玉" (jade) | S + C |
| 6 | Language switch English / 简体中文 for all interface text, remembered in localStorage; other languages shown as not replicated | EN ▾ → 简体中文 | C |
| 7 | Accessibility toolbar (wheelchair icon): text size ±, high contrast, greyscale, large cursor, highlight links, read selected text aloud (Web Speech API), reset; settings persist | Click the accessibility icon | C |
| 8 | Cookie consent bar with Accept / Necessary only / Learn more; choice remembered | First visit (or clear localStorage) | C |
| 9 | Floating back-to-top and feedback buttons | Scroll down; click the speech-bubble | C |
| 10 | General feedback dialog with validation and server-side captcha | Feedback button → submit empty form → errors | S + C |
| 11 | Server-generated SVG verification code; answer never sent to the browser; single use; 10-minute expiry | Refresh the code image; reuse a code → rejected | S |
| 12 | Footer with all links, WeChat "copy link" share, Weibo share window | Footer icons | C |
| 13 | Lazy-loaded images with placeholders for missing files | Network tab while scrolling | C |
| 14 | Responsive layout (desktop 1440, laptop 1280, tablet, phone 375) | Resize the window / device toolbar | UI |
| 15 | Custom 404 page | Open `/abc.html` | S |

## B. Home

| # | Feature | How to demo | Type |
|---|---|---|---|
| 16 | Hero carousel with autoplay, line indicators, pause on hover, swipe on touch | Watch / hover the banner | C |
| 17 | "Welcome" panel: today's opening hours and ticket price change with the season (Apr–Oct vs Nov–Mar) | Compare with Visit page table | C |
| 18 | What's On carousel with previous/next arrows and "peek" of the next slide | Arrows on the image | C |
| 19 | Collection teaser links only to objects that exist in the database, otherwise to the list | Click the teaser cards | S + C |

## C. Collection list

| # | Feature | How to demo | Type |
|---|---|---|---|
| 20 | Highlight strip: hover/focus expands a card (accordion); click opens zoomable viewer | Hover the five highlight images | C |
| 21 | Multi-select filters for Category (25), Period (21) and Colour (41 swatches), with counts and collapsible panels | Tick Jade + Enamels, Qing dynasty | S + C |
| 22 | Colour filter powered by colours extracted from every object photo at build time | Pick a blue swatch | S |
| 23 | Keyword search inside the collection (title, object number, category, period, description), debounced as you type | Type "龙" (dragon) | S + C |
| 24 | Active-filter chips with one-click removal; "Clear All" | Remove a chip | C |
| 25 | Grid (masonry, shortest-column placement) / list view toggle; list view shows object number / category / period | Toggle the two buttons | C |
| 26 | Pagination with ellipsis, previous/next, jump-to-page "GO"; page number clamped by the server | Go to page 3, type 99 → last page | S + C |
| 27 | Whole filter state kept in the URL; Back/Forward restore earlier results; shareable links | Filter, then press Back | C |
| 28 | Out-of-order response protection (only the latest request is rendered) | Click filters quickly | C |

## D. Collection object detail

| # | Feature | How to demo | Type |
|---|---|---|---|
| 29 | Detail page at the original URL shape `/<Category>/<id>.html` with breadcrumb, category/period links back to filtered list | Open any object | S |
| 30 | Full-screen image viewer: wheel/pinch zoom around the pointer, drag to pan, rotate, 1:1/fit, keyboard + / − / Esc | Click the image or ⤢ | C |
| 31 | "Show All Details" expand/collapse for long descriptions | Object with a long description | C |
| 32 | Previous / next object navigation | Arrows on the image area | S + C |
| 33 | Relevant Recommendations (related objects from the source site, topped up from the same category) | Bottom of the page | S |
| 34 | "Suggest Feedback" form (page part, feedback type, text, name, email, captcha) persisted in `data/runtime/palace-museum.sqlite3` | Submit a suggestion, then view it in /admin.html | S + C |

## E. Visit

| # | Feature | How to demo | Type |
|---|---|---|---|
| 35 | Opening hours and ticket tables; current season highlighted automatically | Visit page | C |
| 36 | Interactive service map: 16 legend icons drop animated pins at the original coordinates; hover a pin for its label | Click "Lavatories" | C |
| 37 | Visitor trails switch the map to the 2-hour / half-day / one-day routes; "Plan Your Visit" | Click "Two-hour Tour" | C |
| 38 | Map zoom (+/−) with scrolling, map download | Buttons on the map | C |

## F. Explore

| # | Feature | How to demo | Type |
|---|---|---|---|
| 39 | 3-D coverflow carousel of building highlights (arrow navigation; hovering zooms the photograph in place without moving the card) | Explore → Highlights | C |
| 40 | Centred "peek" carousel of craft videos; click the centred card to play the video in a dialog | Explore → Culture | C |
| 41 | Topic banner slider with round dot indicators (white idle, red active) | Bottom banner | C |

## G. What's On, exhibitions, news, about

| # | Feature | How to demo | Type |
|---|---|---|---|
| 42 | What's On hub: latest 4 news, current-exhibition carousel, period halls mosaic, galleries grid — all from the API | What's On | S + C |
| 43 | Exhibitions: featured slider; Current / Previous tabs (status computed from end dates); pagination; URL `?type=2` | What's On → Exhibitions | S + C |
| 44 | Exhibition detail with Related Exhibitions (closest dates) / Galleries tabs; Related Exhibitions is selected by default and the active tab is red with a red underline | Open an exhibition | S + C |
| 45 | News list with pagination (6 per page) and history support | News | S + C |
| 46 | News detail with sanitised article body and Galleries sidebar | Open a news item | S + C |
| 47 | Gallery and period-hall pages with "others" cards | Galleries → The Ceramics Gallery | S + C |
| 48 | About: administration tab list (click or ↑/↓ keys) switches the biography panel | About | C |

## H. Ticket booking (demo of the museum's external ticketing site)

| # | Feature | How to demo | Type |
|---|---|---|---|
| 49 | 7-day availability calendar: closed Mondays (except holidays), special closed days, remaining quota of 40,000/day | Tickets | S + C |
| 50 | Up to 5 visitors per order; adult / concession / child prices by season; live order summary | Add visitors | C |
| 51 | Server rules: no same-day tickets, booking window, closed days, captcha and no duplicate passport per day; an immediate SQLite transaction checks quota and inserts the booking atomically to prevent overselling | Try booking today / same passport twice | S |
| 52 | Booking code, masked passport numbers, look-up by code + email, cancellation (not on/after the visit day) | Find / cancel | S + C |
| 53 | Admin page (token) listing feedback, bookings and tickets sold per day | /admin.html, token `iems5731` | S |

## I. Engineering

| # | Item |
|---|---|
| 54 | Cross-platform (Windows / macOS / Linux) Java 17 backend using JDK HttpServer and bundled SQLite JDBC/SLF4J dependencies; layered controller/service/repository architecture, thread pool, gzip, ETag/304 caching, path-traversal protection and JSON-only POSTs |
| 55 | SQLite persistence: first start automatically creates the schema and imports 292 collection records from `site-data.json`; feedback, bookings, visitors and quota usage persist in `data/runtime/palace-museum.sqlite3`. Existing `bookings.json` and `feedback.json` files are migrated once using an idempotent marker, while repeated starts use primary keys and `INSERT OR IGNORE` to avoid duplicates or overwriting user data |
| 56 | Data pipeline: polite scraper (`tools/fetch_site.py`) → normaliser + colour extraction (`tools/build_db.py`) → `data/site-data.json` |
| 57 | 16 automated API tests plus SQLite integration tests (`ApiTest.java` and `DatabaseTest.java`, run with `build.bat test` / `sh build.sh test`), covering validation, captcha reuse, initialization, idempotency, legacy migration, persistence, collection-ID integrity, quota transactions and traversal protection |
