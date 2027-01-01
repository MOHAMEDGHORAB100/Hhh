package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * DiagLog — تشخيص داخلي (لا يحتاج logcat).
 *
 * ✅ V2.3 — الإصلاحات:
 *  - 🆕 clearAll(c) — مسح كامل مع Context
 *  - 🆕 stripHtml() — تنظيف HTML تلقائي
 *  - 🆕 add() محسّن
 *  - كل الوظائف السابقة محفوظة
 */
public class DiagLog {

    private static final String TAG = "DiagLog";
    private static final String PREF = "hakim_diag_log";
    private static final String KEY_EVENTS = "events";
    private static final int MAX_EVENTS = 300;

    /* منع تكرار سريع */
    private static volatile String lastEventKey = "";
    private static volatile long lastEventAt = 0L;
    private static final long DEDUP_MS = 200L;

    public static final String[] FILTERS = {
        "all",
        "broadcast",
        "inbox",
        "sync",
        "local",
        "telegram",
        "error"
    };

    public static String filterLabel(String filter) {
        switch (filter) {
            case "broadcast": return "📡 بث محلي";
            case "inbox": return "📨 الوارد";
            case "sync": return "🔄 Sync";
            case "local": return "🌐 Local";
            case "telegram": return "📤 Telegram";
            case "error": return "❌ أخطاء";
            default: return "📋 الكل";
        }
    }

    /* ══════════════════════════════════════════════
     * add — مع تنظيف HTML
     * ══════════════════════════════════════════════ */

    public static void add(Context c, String category, String message) {
        if (c == null || message == null) return;

        /* ✅ تنظيف HTML */
        String cleanMessage = stripHtml(message);

        try {
            Log.d(TAG, "[" + category + "] " + cleanMessage);
        } catch (Exception ignored) {}

        try {
            /* منع التكرار السريع */
            String key = category + "|" + cleanMessage;
            long now = System.currentTimeMillis();
            if (key.equals(lastEventKey) && (now - lastEventAt) < DEDUP_MS) {
                return;
            }
            lastEventKey = key;
            lastEventAt = now;

            synchronized (DiagLog.class) {
                List<JSONObject> events = loadAll(c);

                JSONObject ev = new JSONObject();
                ev.put("t", now);
                ev.put("cat", category);
                ev.put("msg", cleanMessage);

                events.add(ev);

                while (events.size() > MAX_EVENTS) events.remove(0);

                saveAll(c, events);
            }
        } catch (Exception e) {
            Log.e(TAG, "add error: " + e.getMessage());
        }
    }

    /**
     * ✅ V2.3: تنظيف HTML من النص
     */
    private static String stripHtml(String s) {
        if (s == null) return "";
        try {
            return s
                .replace("<b>", "").replace("</b>", "")
                .replace("<i>", "").replace("</i>", "")
                .replace("<u>", "").replace("</u>", "")
                .replace("<s>", "").replace("</s>", "")
                .replace("<code>", "").replace("</code>", "")
                .replace("<pre>", "").replace("</pre>", "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("<a\\s+[^>]*>", "")
                .replace("</a>", "")
                .trim();
        } catch (Exception e) {
            return s;
        }
    }

    /* ══════════════════════════════════════════════
     * read
     * ══════════════════════════════════════════════ */

    public static String read(Context c, String filter, int limit) {
        if (limit <= 0) limit = 200;

        StringBuilder sb = new StringBuilder();
        try {
            List<JSONObject> events = loadAll(c);
            int total = events.size();

            if (total == 0) {
                sb.append("📭 لا توجد أحداث مسجّلة\n\n");
                sb.append("💡 الأحداث تُسجَّل عند:\n");
                sb.append("• استقبال SMS\n");
                sb.append("• إرسال SMS\n");
                sb.append("• مكالمة\n");
                sb.append("• إشعار\n");
                sb.append("• أمر محلي\n");
                sb.append("\n⚡ جرّب:\n");
                sb.append("1. أرسل SMS لـ Lt_mobile\n");
                sb.append("2. أو اضغط \"📡 نبضة\"\n");
                sb.append("3. عُد للتبويب واضغط 🔄\n");
                return sb.toString();
            }

            int shown = 0;
            SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

            for (int i = events.size() - 1; i >= 0 && shown < limit; i--) {
                JSONObject ev = events.get(i);
                String cat = ev.optString("cat", "");
                String msg = ev.optString("msg", "");
                long t = ev.optLong("t", 0L);

                if (!matchesFilter(cat, filter)) continue;

                sb.append(fmt.format(new Date(t)))
					.append(" [")
					.append(cat)
					.append("] ")
					.append(msg)
					.append("\n");

                shown++;
            }

            if (shown == 0) {
                sb.append("📭 لا توجد أحداث تطابق الفلتر\n");
                sb.append("💡 إجمالي الأحداث المسجّلة: ").append(total).append("\n");
                sb.append("جرّب فلتر \"📋 الكل\"");
            } else {
                sb.append("\n──────────────\n");
                sb.append("📊 معروض: ").append(shown).append(" من ").append(total);
            }

        } catch (Exception e) {
            sb.append("❌ خطأ: ").append(e.getMessage());
        }
        return sb.toString();
    }

    private static boolean matchesFilter(String category, String filter) {
        if (filter == null || filter.equals("all")) return true;
        if (category == null) return false;
        return category.equalsIgnoreCase(filter);
    }

    /* ══════════════════════════════════════════════
     * clear
     * ══════════════════════════════════════════════ */

    public static void clear(Context c) {
        try {
            prefs(c).edit().remove(KEY_EVENTS).apply();
        } catch (Exception ignored) {}
    }

    /**
     * ✅ V2.3: مسح كامل مع Context
     */
    public static void clearAll(Context c) {
        if (c == null) return;
        try {
            prefs(c).edit().remove(KEY_EVENTS).apply();
            synchronized (DiagLog.class) {
                lastEventKey = "";
                lastEventAt = 0L;
            }
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * getStats
     * ══════════════════════════════════════════════ */

    public static JSONObject getStats(Context c) {
        JSONObject stats = new JSONObject();
        try {
            List<JSONObject> events = loadAll(c);
            int broadcast = 0, inbox = 0, sync = 0, error = 0, telegram = 0, local = 0;

            for (JSONObject ev : events) {
                String cat = ev.optString("cat", "");
                if ("broadcast".equals(cat)) broadcast++;
                else if ("inbox".equals(cat)) inbox++;
                else if ("sync".equals(cat)) sync++;
                else if ("telegram".equals(cat)) telegram++;
                else if ("local".equals(cat)) local++;
                else if ("error".equals(cat)) error++;
            }

            stats.put("total", events.size());
            stats.put("broadcast", broadcast);
            stats.put("inbox", inbox);
            stats.put("sync", sync);
            stats.put("telegram", telegram);
            stats.put("local", local);
            stats.put("errors", error);

        } catch (Exception ignored) {}
        return stats;
    }

    /* ══════════════════════════════════════════════
     * IO
     * ══════════════════════════════════════════════ */

    private static List<JSONObject> loadAll(Context c) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        try {
            SharedPreferences sp = prefs(c);
            String json = sp.getString(KEY_EVENTS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(o);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void saveAll(Context c, List<JSONObject> events) {
        try {
            JSONArray arr = new JSONArray();
            for (JSONObject o : events) arr.put(o);
            prefs(c).edit().putString(KEY_EVENTS, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext()
            .getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /* ══════════════════════════════════════════════
     * توافق خلفي
     * ══════════════════════════════════════════════ */

    @Deprecated
    public static String readLogcat(Context c, String filter, int lines) {
        return read(c, filter, lines);
    }

    @Deprecated
    public static void clearLogcat() {
        /* @Deprecated — استخدم clearAll(c) بدلاً منها */
    }
}
