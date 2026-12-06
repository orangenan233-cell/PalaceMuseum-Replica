package com.iems5731.palace.repo;

import com.iems5731.palace.json.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** SQLite persistence for user data and the collection catalogue. */
@SuppressWarnings("unchecked")
public final class SqliteDatabase {
    private final Path file;

    public SqliteDatabase(Path file, ContentRepository seed, Path runtimeDir) throws IOException {
        this.file = file;
        Files.createDirectories(file.getParent());
        try {
            Class.forName("org.sqlite.JDBC");
            try (Connection c = open()) {
                schema(c);
                importCollections(c, seed);
                migrateLegacy(c, runtimeDir.resolve("bookings.json"), runtimeDir.resolve("feedback.json"));
            }
        } catch (ClassNotFoundException | SQLException e) {
            throw new IOException("Cannot initialise SQLite database " + file + ": " + e.getMessage(), e);
        }
    }

    public Path file() { return file; }

    private Connection open() throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("transaction_mode", "IMMEDIATE");
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath(), properties);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000");
        }
        return c;
    }

    private static void schema(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS schema_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS collection_items (id INTEGER PRIMARY KEY, title TEXT NOT NULL, catalogue_number TEXT, category TEXT NOT NULL, period TEXT, description_text TEXT, search_text TEXT NOT NULL, sort_order INTEGER NOT NULL UNIQUE, json TEXT NOT NULL)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS collection_colors (item_id INTEGER NOT NULL REFERENCES collection_items(id) ON DELETE CASCADE, color TEXT NOT NULL, PRIMARY KEY(item_id,color))");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_collection_category ON collection_items(category)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_collection_period ON collection_items(period)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_collection_color ON collection_colors(color,item_id)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_collection_search ON collection_items(search_text)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS bookings (code TEXT PRIMARY KEY, visit_date TEXT NOT NULL, quantity INTEGER NOT NULL CHECK(quantity > 0), email TEXT NOT NULL, total INTEGER NOT NULL CHECK(total >= 0), status TEXT NOT NULL CHECK(status IN ('paid','cancelled')), created_at TEXT NOT NULL)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_bookings_date_status ON bookings(visit_date,status)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_bookings_email ON bookings(email)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS booking_visitors (id INTEGER PRIMARY KEY AUTOINCREMENT, booking_code TEXT NOT NULL REFERENCES bookings(code) ON DELETE CASCADE, name TEXT NOT NULL, passport TEXT NOT NULL, type TEXT NOT NULL, price INTEGER NOT NULL CHECK(price >= 0), UNIQUE(booking_code,passport))");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_visitors_passport ON booking_visitors(passport)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS feedback (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, part TEXT, type TEXT, text TEXT NOT NULL, name TEXT, email TEXT, page TEXT, item_id TEXT, created_at TEXT NOT NULL, ip TEXT)");
        }
    }

    private static void importCollections(Connection c, ContentRepository seed) throws SQLException {
        c.setAutoCommit(false);
        String sql = "INSERT OR IGNORE INTO collection_items(id,title,catalogue_number,category,period,description_text,search_text,sort_order,json) VALUES(?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement item = c.prepareStatement(sql);
             PreparedStatement color = c.prepareStatement("INSERT OR IGNORE INTO collection_colors(item_id,color) VALUES(?,?)")) {
            for (Map<String, Object> row : seed.items()) {
                long id = ContentRepository.num(row.get("id"));
                String category = text(row.get("category")), period = text(row.get("period"));
                Map<String, Object> cat = seed.category(category), per = seed.period(period);
                String search = String.join("\n", text(row.get("title")), text(row.get("number")), text(row.get("description_text")),
                        cat == null ? "" : text(cat.get("name_en")) + " " + text(cat.get("name_zh")),
                        per == null ? "" : text(per.get("name_en")) + " " + text(per.get("name_zh"))).toLowerCase(java.util.Locale.ROOT);
                item.setLong(1, id); item.setString(2, text(row.get("title"))); item.setString(3, text(row.get("number")));
                item.setString(4, category); item.setString(5, period.isEmpty() ? null : period); item.setString(6, text(row.get("description_text")));
                item.setString(7, search); item.setLong(8, ContentRepository.num(row.get("sort"))); item.setString(9, Json.stringify(row)); item.addBatch();
                for (Object value : (List<Object>) row.getOrDefault("colors", List.of())) {
                    color.setLong(1, id); color.setString(2, text(value).toLowerCase(java.util.Locale.ROOT)); color.addBatch();
                }
            }
            item.executeBatch(); color.executeBatch(); c.commit();
        } catch (SQLException e) { c.rollback(); throw e; }
        finally { c.setAutoCommit(true); }
    }

    private static void migrateLegacy(Connection c, Path bookings, Path feedback) throws IOException, SQLException {
        if (meta(c, "legacy_json_migrated") != null) return;
        c.setAutoCommit(false);
        try {
            for (Map<String, Object> b : readRows(bookings)) insertBooking(c, b, true);
            for (Map<String, Object> f : readRows(feedback)) insertFeedback(c, f, true);
            try (PreparedStatement p = c.prepareStatement("INSERT INTO schema_meta(key,value) VALUES('legacy_json_migrated',datetime('now'))")) { p.executeUpdate(); }
            c.commit();
        } catch (Exception e) {
            c.rollback();
            if (e instanceof SQLException se) throw se;
            throw new IOException("Cannot migrate legacy JSON data", e);
        } finally { c.setAutoCommit(true); }
    }

    private static String meta(Connection c, String key) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("SELECT value FROM schema_meta WHERE key=?")) {
            p.setString(1, key); try (ResultSet r = p.executeQuery()) { return r.next() ? r.getString(1) : null; }
        }
    }

    private static List<Map<String, Object>> readRows(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) == 0) return List.of();
        return (List<Map<String, Object>>) (List<?>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public List<Map<String, Object>> collectionItems() { return jsonRows("SELECT json FROM collection_items ORDER BY sort_order"); }

    /** Database-side collection filtering/search. All values are bound parameters. */
    public List<Map<String, Object>> searchCollections(Set<String> categories, Set<String> periods, Set<String> colors, String[] terms) {
        StringBuilder sql=new StringBuilder("SELECT i.json FROM collection_items i WHERE 1=1");
        List<String> values=new ArrayList<>();
        appendIn(sql,values,"i.category",categories);
        appendIn(sql,values,"i.period",periods);
        if(!colors.isEmpty()){
            sql.append(" AND EXISTS (SELECT 1 FROM collection_colors cc WHERE cc.item_id=i.id AND cc.color IN (");
            placeholders(sql,colors.size()); sql.append("))"); values.addAll(colors);
        }
        for(String term:terms){sql.append(" AND i.search_text LIKE ? ESCAPE '\\'");values.add("%"+escapeLike(term.toLowerCase(java.util.Locale.ROOT))+"%");}
        sql.append(" ORDER BY i.sort_order");
        List<Map<String,Object>> out=new ArrayList<>();
        try(Connection c=open();PreparedStatement p=c.prepareStatement(sql.toString())){
            for(int i=0;i<values.size();i++)p.setString(i+1,values.get(i));
            try(ResultSet r=p.executeQuery()){while(r.next())out.add(Json.parseObject(r.getString(1)));}
            return out;
        }catch(SQLException e){throw failure(e);}
    }

    private static void appendIn(StringBuilder sql,List<String> values,String column,Set<String> set){
        if(set.isEmpty())return; sql.append(" AND ").append(column).append(" IN (");placeholders(sql,set.size());sql.append(')');values.addAll(set);
    }
    private static void placeholders(StringBuilder sql,int count){for(int i=0;i<count;i++){if(i>0)sql.append(',');sql.append('?');}}
    private static String escapeLike(String value){return value.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");}

    public Map<String, Object> collectionItem(long id) {
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("SELECT json FROM collection_items WHERE id=?")) {
            p.setLong(1, id); try (ResultSet r = p.executeQuery()) { return r.next() ? Json.parseObject(r.getString(1)) : null; }
        } catch (SQLException e) { throw failure(e); }
    }

    public int collectionCount() {
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM collection_items")) { return r.next() ? r.getInt(1) : 0; }
        catch (SQLException e) { throw failure(e); }
    }

    private List<Map<String, Object>> jsonRows(String sql) {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            while (r.next()) out.add(Json.parseObject(r.getString(1)));
            return out;
        } catch (SQLException e) { throw failure(e); }
    }

    public int sold(String date) {
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("SELECT COALESCE(SUM(quantity),0) FROM bookings WHERE visit_date=? AND status='paid'")) {
            p.setString(1, date); try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : 0; }
        } catch (SQLException e) { throw failure(e); }
    }

    public void createBooking(Map<String, Object> booking, int quota) throws IOException {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                String date = text(booking.get("visit_date"));
                int quantity = ((Number) booking.get("quantity")).intValue();
                try (PreparedStatement p = c.prepareStatement("SELECT COALESCE(SUM(quantity),0) FROM bookings WHERE visit_date=? AND status='paid'")) {
                    p.setString(1, date); try (ResultSet r = p.executeQuery()) { if (r.next() && r.getInt(1) + quantity > quota) throw new Conflict("Tickets for this day are sold out."); }
                }
                for (Map<String, Object> v : (List<Map<String, Object>>) booking.get("visitors")) {
                    try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM booking_visitors v JOIN bookings b ON b.code=v.booking_code WHERE b.visit_date=? AND b.status='paid' AND v.passport=? LIMIT 1")) {
                        p.setString(1, date); p.setString(2, text(v.get("passport"))); try (ResultSet r = p.executeQuery()) { if (r.next()) throw new Conflict("One of these visitors already has a ticket for this day."); }
                    }
                }
                insertBooking(c, booking, false);
                c.commit();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof Conflict conflict) throw conflict;
                if (e instanceof SQLException se) throw se;
                throw e;
            } finally { c.setAutoCommit(true); }
        } catch (Conflict e) { throw e; }
        catch (Exception e) { throw new IOException("Cannot save booking", e); }
    }

    private static void insertBooking(Connection c, Map<String, Object> b, boolean ignore) throws SQLException {
        String verb = ignore ? "INSERT OR IGNORE" : "INSERT";
        try (PreparedStatement p = c.prepareStatement(verb + " INTO bookings(code,visit_date,quantity,email,total,status,created_at) VALUES(?,?,?,?,?,?,?)")) {
            p.setString(1,text(b.get("code"))); p.setString(2,text(b.get("visit_date"))); p.setInt(3,((Number)b.getOrDefault("quantity",0)).intValue());
            p.setString(4,text(b.get("email"))); p.setInt(5,((Number)b.getOrDefault("total",0)).intValue()); p.setString(6,text(b.getOrDefault("status","paid"))); p.setString(7,text(b.get("created_at")));
            int inserted = p.executeUpdate(); if (inserted == 0) return;
        }
        for (Map<String, Object> v : (List<Map<String, Object>>) b.getOrDefault("visitors", List.of())) {
            try (PreparedStatement p = c.prepareStatement("INSERT OR IGNORE INTO booking_visitors(booking_code,name,passport,type,price) VALUES(?,?,?,?,?)")) {
                p.setString(1,text(b.get("code"))); p.setString(2,text(v.get("name"))); p.setString(3,text(v.get("passport"))); p.setString(4,text(v.get("type"))); p.setInt(5,((Number)v.getOrDefault("price",0)).intValue()); p.executeUpdate();
            }
        }
    }

    public Map<String, Object> findBooking(String code, String email) {
        for (Map<String, Object> b : allBookings()) if (code.equalsIgnoreCase(text(b.get("code"))) && email.trim().equalsIgnoreCase(text(b.get("email")))) return b;
        return null;
    }

    public boolean cancelBooking(String code, String email) throws IOException {
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("UPDATE bookings SET status='cancelled' WHERE lower(code)=lower(?) AND lower(email)=lower(?) AND status='paid'")) {
            p.setString(1, code); p.setString(2, email.trim()); return p.executeUpdate() == 1;
        } catch (SQLException e) { throw new IOException("Cannot cancel booking", e); }
    }

    public List<Map<String, Object>> allBookings() {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT code,visit_date,quantity,email,total,status,created_at FROM bookings ORDER BY rowid")) {
            while (r.next()) {
                Map<String,Object> b=new LinkedHashMap<>(); b.put("code",r.getString(1)); b.put("visit_date",r.getString(2)); b.put("quantity",r.getInt(3)); b.put("email",r.getString(4)); b.put("total",r.getInt(5)); b.put("status",r.getString(6)); b.put("created_at",r.getString(7));
                List<Map<String,Object>> visitors=new ArrayList<>();
                try (PreparedStatement p=c.prepareStatement("SELECT name,passport,type,price FROM booking_visitors WHERE booking_code=? ORDER BY id")) { p.setString(1,r.getString(1)); try(ResultSet vr=p.executeQuery()){ while(vr.next()){ Map<String,Object> v=new LinkedHashMap<>(); v.put("name",vr.getString(1));v.put("passport",vr.getString(2));v.put("type",vr.getString(3));v.put("price",vr.getInt(4));visitors.add(v); } } }
                b.put("visitors",visitors); out.add(b);
            }
            return out;
        } catch (SQLException e) { throw failure(e); }
    }

    public long addFeedback(Map<String, Object> row) throws IOException {
        try (Connection c = open()) { return insertFeedback(c, row, false); }
        catch (SQLException e) { throw new IOException("Cannot save feedback", e); }
    }

    private static long insertFeedback(Connection c, Map<String, Object> f, boolean preserveId) throws SQLException {
        String sql = preserveId && f.get("id") instanceof Number ? "INSERT OR IGNORE INTO feedback(id,kind,part,type,text,name,email,page,item_id,created_at,ip) VALUES(?,?,?,?,?,?,?,?,?,?,?)" : "INSERT INTO feedback(kind,part,type,text,name,email,page,item_id,created_at,ip) VALUES(?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            int k=1; if(preserveId && f.get("id") instanceof Number) p.setLong(k++,((Number)f.get("id")).longValue());
            for(String key:new String[]{"kind","part","type","text","name","email","page","item_id","created_at","ip"}) p.setString(k++,text(f.get(key)));
            p.executeUpdate(); try(ResultSet keys=p.getGeneratedKeys()){ return keys.next()?keys.getLong(1):((Number)f.getOrDefault("id",0)).longValue(); }
        }
    }

    public List<Map<String, Object>> allFeedback() {
        List<Map<String,Object>> out=new ArrayList<>();
        try(Connection c=open();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id,kind,part,type,text,name,email,page,item_id,created_at,ip FROM feedback ORDER BY id")){
            while(r.next()){Map<String,Object> f=new LinkedHashMap<>();f.put("id",r.getLong(1));f.put("kind",r.getString(2));f.put("part",r.getString(3));f.put("type",r.getString(4));f.put("text",r.getString(5));f.put("name",r.getString(6));f.put("email",r.getString(7));f.put("page",r.getString(8));f.put("item_id",r.getString(9));f.put("created_at",r.getString(10));f.put("ip",r.getString(11));out.add(f);} return out;
        }catch(SQLException e){throw failure(e);}
    }

    private static String text(Object value) { return value == null ? "" : String.valueOf(value); }
    private static IllegalStateException failure(SQLException e) { return new IllegalStateException("SQLite operation failed: " + e.getMessage(), e); }

    /** Expected booking conflict raised while a write transaction holds the quota lock. */
    public static final class Conflict extends IOException { public Conflict(String message) { super(message); } }
}
