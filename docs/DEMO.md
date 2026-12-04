# Demo script (about 10 minutes)

Order required by the course: **1. Introduction → 2. Compare and contrast every page side by side → 3. Feature list + the most challenging feature in detail.**
Slides: the group's presentation deck (shared separately); slide numbers below refer to it.

## Before the demo (10 minutes early)

1. Start the site (`START-Windows.bat` / `START-Mac.command`) and check that <http://127.0.0.1:8000> opens. Use the address printed in the window if it moved to another port.
2. Open two browser windows side by side at the same width (about 1440 px): the original <https://intl.dpm.org.cn> on the left and the replica on the right.
3. In the replica, clear localStorage once (so the cookie bar appears again) and make sure the language is EN.
4. Keep a tab with `/admin.html` ready (token `iems5731`).
5. The replica works offline; only the videos on the Explore page need the Internet.

## 1. Introduction (≈ 1 min, slides 1–4)

> "Our target is the international website of the Palace Museum in Beijing. We chose it because it combines demanding visual design with real interactive features: a collection database with filters, an interactive service map, feedback forms and a ticketing system. We rebuilt 19 page types with a Java 17 back end and plain HTML, CSS and JavaScript, using no frameworks and no third-party libraries."

## 2. Compare and contrast (≈ 5 min, 15–25 s per page)

Open the same page in both windows and scroll them together.

| # | Original | Replica | Points to mention |
|---|---|---|---|
| 1 | `/index.html` | `/` | header, hero carousel, welcome panel, What's On carousel, collection block, footer |
| 2 | `/visit.html` | `/visit.html` | opening-hours table, ticket prices, tour routes, service map |
| 3 | `/explore.html` | `/explore.html` | 3-D coverflow, panorama entries, craftsmanship video carousel |
| 4 | `/collection_list.html` | `/collection_list.html` | highlight accordion, filter sidebar, masonry grid, pagination |
| 5 | `/Jade/97903.html` | `/Jade/97903.html` | large image, metadata, "read more", related objects |
| 6 | `/exhibition/whats_on.html` | `/exhibition/whats_on.html` | news, exhibition carousel, original-state halls, galleries |
| 7 | `/exhibition/list.html` | `/exhibition/list.html` | featured exhibition, current / previous tabs |
| 8 | an exhibition detail | `/exhibition/details/<id>.html` | text, images, related exhibitions |
| 9 | `/news.html` | `/news.html` | list and pagination |
| 10 | a news detail | `/news/detail/<id>.html` | article, gallery side column, previous / next |
| 11 | `/about_us.html` | `/about_us.html` | administration switcher (no real portraits copied) |
| 12 | `/sitemap.html`, privacy | `/sitemap.html`, `/detail/326.html` | |

## 3. Features (≈ 4 min)

Show the full list in `docs/FEATURES.md` (57 features, grouped by page), then demonstrate 6–8 of them live:

1. Header search (press `/`) → "Qing" → results page with highlighting and tabs.
2. Language switch to **简体中文**: all interface text changes; switch back to EN.
3. Accessibility toolbar → larger text, greyscale, read selected text aloud → reset.
4. Visit → service map: click "Lavatories" to show the pins; "Two-hour Tour" switches the route map.
5. Collection object → click the image: viewer with wheel zoom, drag and rotate.
6. Collection object → Suggest Feedback: submit empty (validation), then a valid entry → it appears in `/admin.html`.
7. Tickets: choose a date (Mondays disabled), add two visitors, submit → booking code; booking the same passport again is refused; look up and cancel.

### The most challenging feature: the collection query engine (≈ 2 min, slides 14–17)

1. **Colour data is computed.** The original filters by 41 colours; our data had none. `build_db.py` removes the photo background and maps pixels to the 41-colour palette using the redmean perceptual distance.
2. **One endpoint for every combination.** `CollectionService.search`: OR within a filter (set membership), AND across filters, colours from each object's computed colour set, literal keyword matching, title matches ranked first with a `Comparator`, and page clamping by the `Page` record.
3. **State in the URL.** Reload, share and Back all restore the result. Input is debounced; a request sequence number stops old responses from overwriting new ones; the masonry grid places cards by thumbnail aspect ratio.
4. Live: tick Jade + Qing dynasty + one colour → watch the URL change → press Back → the previous result returns.

## Likely questions

- **Where does the data come from?** The original site has no public API. We wrote a low-rate scraper (about one request per second) that collected a sample of data and images, used only for this classroom demo; each object page links to its source.
- **Why not Spring Boot?** The JDK's built-in HttpServer means any machine with JDK 17+ runs the project with `java -jar`, without downloading dependencies. The controller / service / repository layering mirrors a Spring application, and we wrote the routing, JSON, templates and concurrency control ourselves, so every step can be explained.
- **Is the ticket booking real?** No. The original uses a separate ticketing platform; we replicated its rules (closed days, daily quota, one booking per passport per day) and collect no payment information.
