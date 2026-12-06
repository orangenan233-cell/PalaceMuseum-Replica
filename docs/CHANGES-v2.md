# Second-round corrections (v2)

This copy is `PalaceMuseum-Replica-v2`; it was created from `PalaceMuseum-Replica-fixed`
(the first corrected version) and only the points below were changed.

| # | Where | Change |
|---|---|---|
| 1 | `templates/explore.html` | The **Highlights → More** link now opens the original page <https://intl.dpm.org.cn/explore/build_maps.html>. |
| 2 | `static/js/pages/explore.js`, `static/css/fixes.css` | The highlights coverflow no longer moves a hovered card to the centre. Hovering only zooms the photograph in place (`scale(1.06)`); the arrows still change the active card. |
| 3a | `templates/explore.html`, `static/css/fixes.css` | The **Culture** heading has no *More* link again (as on the original site); the extra positioning rule was removed. |
| 3b | `static/css/fixes.css` | The topic banner uses the original **round dots** (8 × 8 px, white when idle, red when active) instead of the thin line indicators. |
| 4 | `static/js/pages/collection_detail.js`, `static/css/fixes.css` | Removed the `Source: The Palace Museum website · <url>` line from the collection object page; the *Suggest Feedback* button stays, right-aligned. |
| 5 | `templates/news_detail.html` | Removed the **Previous / Next** article block from the news detail page. |
| 6 | `static/css/fixes.css` | The featured *Temporary Closure* card on `exhibition/list.html` is the original black translucent panel (`rgba(0,0,0,.5)`, white text, pill badge). |
| 7 | `static/css/fixes.css` | On the Gallery, Period Hall and Exhibition detail pages the active bottom tab (Related Exhibitions by default) is red `#9d0e00` with a 3 px red underline; the other tab stays grey. |

## Regression fixed along the way

`static/js/common.js` — the slider's dot updater called `$('button', dots).forEach(...)`
(`$` = `querySelector`, so a single element, not a list). Every slider with dots threw a
`TypeError` inside `go()`, which also stopped the rest of that page's script:
the home hero never auto-played and the Explore page never loaded the **Culture** carousel.
It is now `$$('button', dots)`, which also restores the `slick-active` class used by the dots.

## How to check

Start the site (`START-Windows.bat`, or `java -jar dpm-replica.jar`) and open:

1. `/explore.html` — *More* at Highlights, no *More* at Culture, round dots on the bottom banner, hover a highlight photo.
2. `/GoldandSilver/29836.html` — no *Source:* line.
3. `/news/detail/148654.html` — no *Previous / Next* block.
4. `/exhibition/list.html` — the *Temporary Closure* panel is black and translucent.
5. `/galleries/details/322.html`, `/hallsinfo/378.html`, `/exhibition/details/63381.html` — red active tab with red underline, *Related Exhibitions* selected first.

## Follow-up (header search)

| Where | Change |
|---|---|
| `templates/partials/header.html` | The navigation search input has **no placeholder** any more (the original field is blank). |
| `templates/partials/header.html`, `static/css/fixes.css`, `static/js/common.js` | Submitting the header search with an **empty** keyword opens the original *Please enter keywords* dialog (white box, ✕ close, **Confirm** button) instead of going to `/searchs/keywords.html?keywords=`. Esc, ✕, Confirm or a click on the mask closes it and returns focus to the field. |
| `static/css/fixes.css` | The header field now expands from the magnifier as an **overlay**, so the navigation never reflows or wraps while it is open (the menu fades out behind it). |
| `templates/search.html` | Fixed the results page (v1 regression): the form control is named `keywords`, so `form.q` was undefined — `run()` threw and no results were rendered. It now uses `form.elements['keywords']`, so a real search really lists collection / news / exhibition results. |

## Notes on the earlier v2 work

The changes above were requested in a follow-up round and are already included in this copy;
no Java code or jar change was needed for them.

