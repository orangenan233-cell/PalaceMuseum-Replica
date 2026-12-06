# SQLite Database

The application uses the bundled Xerial SQLite JDBC driver. On first start it creates `data/runtime/palace-museum.sqlite3`; no external database service or SQLite installation is required.

## Schema

| Table | Purpose | Important constraints and indexes |
|---|---|---|
| `schema_meta` | Idempotent migration markers | `key` primary key |
| `collection_items` | Searchable collection catalogue plus API-compatible JSON | `id` primary key, unique `sort_order`; indexes on category, period and search text |
| `collection_colors` | Collection item colour relation | Composite primary key; foreign key with cascade; colour index |
| `bookings` | Booking header and quota quantity | `code` primary key; status and non-negative value checks; date/status and email indexes |
| `booking_visitors` | Visitors belonging to a booking | Foreign key with cascade; unique passport per booking; passport index |
| `feedback` | Suggestion and general feedback | Auto-incrementing primary key |

```text
collection_items 1 ─── * collection_colors

bookings         1 ─── * booking_visitors

feedback                    schema_meta
(independent)                (migration state)
```

`data/site-data.json` remains the authoritative seed and backup for collections, news, exhibitions and static site content. Collections are inserted with `INSERT OR IGNORE`, so restarts neither duplicate rows nor overwrite runtime data. Legacy `bookings.json` and `feedback.json` are imported transactionally once and are left intact.

Ticket creation uses an immediate database transaction: it checks paid quantity and duplicate passports, then inserts the booking and its visitors before committing. All external input is bound with `PreparedStatement`.
