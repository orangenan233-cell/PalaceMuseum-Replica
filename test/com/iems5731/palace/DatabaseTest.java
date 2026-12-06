package com.iems5731.palace;

import com.iems5731.palace.json.Json;
import com.iems5731.palace.repo.ContentRepository;
import com.iems5731.palace.repo.SqliteDatabase;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** SQLite-specific integration tests; runs without JUnit. */
public final class DatabaseTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static Map<String, Object> booking(String code, String date, int quantity, String passport) {
        Map<String,Object> b=new LinkedHashMap<>();
        b.put("code",code); b.put("visit_date",date); b.put("quantity",quantity); b.put("email",code.toLowerCase()+"@test.example");
        b.put("total",0); b.put("status","paid"); b.put("created_at","2026-01-01T00:00:00");
        b.put("visitors", passport == null ? List.of() : List.of(Map.of("name",code,"passport",passport,"type","adult","price",0)));
        return b;
    }

    public static void main(String[] args) throws Exception {
        Path root=App.findRoot(args.length>0?args[0]:null), runtime=Files.createTempDirectory("dpm-db-test");
        Files.writeString(runtime.resolve("bookings.json"), Json.stringify(List.of(booking("LEGACY1","2027-01-05",1,"OLD12345"))));
        Map<String,Object> legacyFeedback=new LinkedHashMap<>();
        legacyFeedback.put("id",7); legacyFeedback.put("kind","general"); legacyFeedback.put("part",""); legacyFeedback.put("type","");
        legacyFeedback.put("text","Legacy feedback"); legacyFeedback.put("name",""); legacyFeedback.put("email",""); legacyFeedback.put("page","/");
        legacyFeedback.put("item_id",""); legacyFeedback.put("created_at","2026-01-01T00:00:00"); legacyFeedback.put("ip","127.0.0.1");
        Files.writeString(runtime.resolve("feedback.json"), Json.stringify(List.of(legacyFeedback)));
        ContentRepository seed=new ContentRepository(root.resolve("data/site-data.json"));
        Path dbFile=runtime.resolve("palace-museum.sqlite3");
        SqliteDatabase db=new SqliteDatabase(dbFile,seed,runtime);
        check(Files.isRegularFile(dbFile),"database created");
        check(db.collectionCount()==seed.items().size(),"all collection rows imported");
        Set<Long> jsonIds=new HashSet<>(), dbIds=new HashSet<>();
        for(Map<String,Object> row:seed.items()) jsonIds.add(ContentRepository.num(row.get("id")));
        for(Map<String,Object> row:db.collectionItems()) dbIds.add(ContentRepository.num(row.get("id")));
        check(jsonIds.equals(dbIds),"collection IDs exactly match JSON seed");
        check(db.allBookings().size()==1 && db.allFeedback().size()==1,"legacy data migrated");

        SqliteDatabase reopened=new SqliteDatabase(dbFile,seed,runtime);
        check(reopened.collectionCount()==seed.items().size(),"repeat startup does not duplicate collections");
        check(reopened.allBookings().size()==1 && reopened.allFeedback().size()==1,"repeat startup does not duplicate legacy data");
        reopened.createBooking(booking("PERSIST1","2027-01-06",1,"NEW12345"),40000);
        check(new SqliteDatabase(dbFile,seed,runtime).findBooking("PERSIST1","persist1@test.example")!=null,"booking persists after reopen");

        String quotaDate=LocalDate.now().plusDays(3).toString();
        reopened.createBooking(booking("QUOTA_BASE",quotaDate,39999,null),40000);
        CountDownLatch ready=new CountDownLatch(2), go=new CountDownLatch(1); AtomicInteger success=new AtomicInteger(), rejected=new AtomicInteger();
        Runnable reserve=()->{String suffix=Thread.currentThread().getName();ready.countDown();try{go.await();reopened.createBooking(booking("RACE"+suffix,quotaDate,1,"PASS"+suffix),40000);success.incrementAndGet();}catch(SqliteDatabase.Conflict e){rejected.incrementAndGet();}catch(Exception e){throw new RuntimeException(e);}};
        Thread a=new Thread(reserve,"A"), b=new Thread(reserve,"B"); a.start();b.start();ready.await();go.countDown();a.join();b.join();
        check(success.get()==1 && rejected.get()==1,"transaction prevents quota oversell");
        check(reopened.sold(quotaDate)==40000,"quota stops exactly at daily limit");
        System.out.println("OK — SQLite initialization, idempotency, migration, persistence, collection integrity and quota transaction passed");
    }
}
