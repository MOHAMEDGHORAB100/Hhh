package com.hakim.eila;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * سجل تاريخي للشرائح (SIM History).
 *
 * ✅ V2.1 — التحسينات:
 *  - 🆕 MAX_EVENTS = 300 (كان 500)
 *  - 🆕 describe: عرض 20 حدث كحد أقصى
 *  - 🆕 تشفير AES-256-GCM + ضغط GZIP
 *  - كل الوظائف السابقة كما هي
 */
public class SimHistory {

    private static final String FILE_NAME = "sim_history.json";
    private static final int MAX_EVENTS = 300;
    private static final int MAX_DISPLAY = 20;

    public static void add(Context c, String event, String details, String location) {
        try {
            List<Event> events = load(c);

            Event ev = new Event();
            ev.time = System.currentTimeMillis();
            ev.event = event;
            ev.details = details;
            ev.location = location;
            events.add(ev);

            while (events.size() > MAX_EVENTS) events.remove(0);

            save(c, events);
        } catch (Exception ignored) {}
    }

    public static String describe(Context c, int days) {
        try {
            List<Event> events = load(c);
            if (events.isEmpty()) return "📋 <b>سجل الشرائح فاضي</b>";

            long cutoff = days > 0
                ? System.currentTimeMillis() - (days * 24L * 60L * 60L * 1000L)
                : 0L;

            StringBuilder sb = new StringBuilder();
            sb.append("📋 <b>سجل الشرائح</b>\n");
            if (days > 0) sb.append("📅 آخر ").append(days).append(" يوم\n");
            sb.append("🕘 ").append(Telegram.now()).append("\n\n");

            SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.US);
            int count = 0;

            for (int i = events.size() - 1; i >= 0 && count < MAX_DISPLAY; i--) {
                Event ev = events.get(i);
                if (ev == null) continue;
                if (cutoff > 0 && ev.time < cutoff) continue;

                sb.append("━━━━━━━━━━━━━━━\n");
                sb.append("🕘 ").append(fmt.format(new Date(ev.time))).append("\n");
                sb.append("📌 ").append(Sync.esc(ev.event)).append("\n");
                if (ev.details != null && !ev.details.isEmpty()) {
                    sb.append("ℹ️ ").append(Sync.esc(ev.details)).append("\n");
                }
                if (ev.location != null && !ev.location.isEmpty()) {
                    sb.append("📍 ").append(Sync.esc(ev.location)).append("\n");
                }
                count++;
            }

            sb.append("━━━━━━━━━━━━━━━\n");
            sb.append("\n📊 معروض: <b>").append(count).append("</b>");
            if (events.size() > count) {
                sb.append(" من أصل ").append(events.size());
            }

            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل قراءة السجل: " + e.getMessage();
        }
    }

    public static String stats(Context c) {
        try {
            List<Event> events = load(c);
            if (events.isEmpty()) return "📊 لا توجد أحداث مسجّلة";

            long now = System.currentTimeMillis();
            long dayMs = 24L * 60L * 60L * 1000L;
            int last24h = 0, last7d = 0, last30d = 0;

            for (Event ev : events) {
                if (ev == null) continue;
                long diff = now - ev.time;
                if (diff <= dayMs) last24h++;
                if (diff <= 7 * dayMs) last7d++;
                if (diff <= 30 * dayMs) last30d++;
            }

            StringBuilder sb = new StringBuilder();
            sb.append("📊 <b>إحصائيات الشرائح</b>\n\n");
            sb.append("📅 آخر 24 ساعة: <b>").append(last24h).append("</b>\n");
            sb.append("📅 آخر 7 أيام: <b>").append(last7d).append("</b>\n");
            sb.append("📅 آخر 30 يوم: <b>").append(last30d).append("</b>\n");
            sb.append("📦 إجمالي الأحداث: <b>").append(events.size()).append("</b>\n");
            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل: " + e.getMessage();
        }
    }

    public static void clear(Context c) {
        try {
            File f = file(c);
            if (f.exists()) f.delete();
        } catch (Exception ignored) {}
    }

    private static File file(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), FILE_NAME);
    }

    private static List<Event> load(Context c) {
        List<Event> out = new ArrayList<Event>();
        try {
            File f = file(c);
            if (!f.exists()) return out;

            String json = null;

            if (SecureStore.isEncrypted(f)) {
                json = SecureStore.readText(c, f);
            } else {
                json = readOldJson(f);
                if (json != null && !json.isEmpty()) {
                    SecureStore.writeText(c, f, json);
                }
            }

            if (json == null || json.isEmpty()) return out;

            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Event ev = new Event();
                ev.time = o.optLong("t", 0L);
                ev.event = o.optString("e", "");
                ev.details = o.optString("d", "");
                ev.location = o.optString("l", "");
                out.add(ev);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void save(Context c, List<Event> events) {
        try {
            JSONArray arr = new JSONArray();
            for (Event ev : events) {
                JSONObject o = new JSONObject();
                o.put("t", ev.time);
                o.put("e", ev.event == null ? "" : ev.event);
                o.put("d", ev.details == null ? "" : ev.details);
                o.put("l", ev.location == null ? "" : ev.location);
                arr.put(o);
            }

            SecureStore.writeText(c, file(c), arr.toString());
        } catch (Exception ignored) {
        }
    }

    private static String readOldJson(File f) {
        if (f == null || !f.exists()) return null;
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int read = in.read(buf);
            if (read <= 0) return null;
            return new String(buf, 0, read, "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    public static class Event {
        public long time;
        public String event = "";
        public String details = "";
        public String location = "";
    }
}
