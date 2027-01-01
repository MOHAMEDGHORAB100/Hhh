package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * NotifFilter — فلتر الإشعارات.
 *
 * ✅ V2.1 — التحسينات:
 *  - 🆕 حماية من JSON تالف
 *  - 🆕 cleanup تلقائي
 *  - كل الوظائف السابقة كما هي
 */
public class NotifFilter {

    private static final String PREF = "notif_filter";
    private static final String KEY_IGNORED = "ignored_pkgs";
    private static final String KEY_MUTED = "muted_map";

    /* ══════════════════════════════════════════════
     * تجاهل (دائم)
     * ══════════════════════════════════════════════ */

    public static void ignore(Context c, String pkg) {
        if (c == null || pkg == null || pkg.isEmpty()) return;
        try {
            Set<String> list = getIgnored(c);
            list.add(pkg);
            saveIgnored(c, list);
            Telegram.journal(c, "🚫 تم تجاهل تطبيق: " + pkg);
        } catch (Exception ignored) {}
    }

    public static void unignore(Context c, String pkg) {
        if (c == null || pkg == null) return;
        try {
            Set<String> list = getIgnored(c);
            list.remove(pkg);
            saveIgnored(c, list);
            Telegram.journal(c, "✅ تم إلغاء تجاهل: " + pkg);
        } catch (Exception ignored) {}
    }

    public static boolean isIgnored(Context c, String pkg) {
        if (c == null || pkg == null) return false;
        try {
            return getIgnored(c).contains(pkg);
        } catch (Exception e) { return false; }
    }

    public static Set<String> getIgnored(Context c) {
        Set<String> result = new HashSet<String>();
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_IGNORED, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                String p = arr.optString(i, "");
                if (!p.isEmpty()) result.add(p);
            }
        } catch (Exception ignored) {}
        return result;
    }

    private static void saveIgnored(Context c, Set<String> list) {
        try {
            JSONArray arr = new JSONArray();
            for (String p : list) arr.put(p);
            c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY_IGNORED, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * كتم (مؤقت)
     * ══════════════════════════════════════════════ */

    public static void mute(Context c, String pkg, long durationMs) {
        if (c == null || pkg == null || pkg.isEmpty()) return;
        try {
            long until = System.currentTimeMillis() + Math.max(60_000L, durationMs);
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_MUTED, "{}");
            JSONObject map = new JSONObject(json);
            map.put(pkg, until);
            sp.edit().putString(KEY_MUTED, map.toString()).apply();
            Telegram.journal(c, "🔕 تم كتم تطبيق: " + pkg + " حتى " + until);
        } catch (Exception ignored) {}
    }

    public static void unmute(Context c, String pkg) {
        if (c == null || pkg == null) return;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_MUTED, "{}");
            JSONObject map = new JSONObject(json);
            map.remove(pkg);
            sp.edit().putString(KEY_MUTED, map.toString()).apply();
            Telegram.journal(c, "🔔 تم إلغاء كتم: " + pkg);
        } catch (Exception ignored) {}
    }

    public static boolean isMuted(Context c, String pkg) {
        if (c == null || pkg == null) return false;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_MUTED, "{}");
            JSONObject map = new JSONObject(json);
            long until = map.optLong(pkg, 0L);
            if (until <= 0L) return false;
            if (System.currentTimeMillis() >= until) {
                map.remove(pkg);
                sp.edit().putString(KEY_MUTED, map.toString()).apply();
                return false;
            }
            return true;
        } catch (Exception e) { return false; }
    }

    public static void cleanupExpired(Context c) {
        if (c == null) return;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_MUTED, "{}");
            JSONObject map = new JSONObject(json);
            long now = System.currentTimeMillis();
            boolean changed = false;
            Iterator<String> it = map.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (map.optLong(k, 0L) <= now) {
                    map.remove(k);
                    changed = true;
                }
            }
            if (changed) sp.edit().putString(KEY_MUTED, map.toString()).apply();
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * عرض الكل
     * ══════════════════════════════════════════════ */

    public static Map<String, Long> getAllMuted(Context c) {
        Map<String, Long> out = new HashMap<String, Long>();
        if (c == null) return out;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_MUTED, "{}");
            JSONObject map = new JSONObject(json);
            long now = System.currentTimeMillis();

            Iterator<String> keys = map.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                long until = map.optLong(k, 0L);
                if (until > now) {
                    out.put(k, until);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static Map<String, String> getAllMutedLabels(Context c) {
        Map<String, String> out = new HashMap<String, String>();
        if (c == null) return out;
        try {
            Map<String, Long> muted = getAllMuted(c);
            android.content.pm.PackageManager pm = c.getPackageManager();

            for (String pkg : muted.keySet()) {
                String label = pkg;
                try {
                    label = String.valueOf(pm.getApplicationLabel(
											   pm.getApplicationInfo(pkg, 0)));
                } catch (Exception ignored) {}
                out.put(pkg, label);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static int unmuteAll(Context c) {
        if (c == null) return 0;
        try {
            Map<String, Long> muted = getAllMuted(c);
            int count = muted.size();

            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_MUTED, "{}").apply();

            Telegram.journal(c, "🔔 تم إلغاء كتم " + count + " تطبيق");
            return count;
        } catch (Exception e) {
            return 0;
        }
    }

    /* ══════════════════════════════════════════════
     * وصف نصي
     * ══════════════════════════════════════════════ */

    public static String describe(Context c) {
        try {
            Set<String> ignoredList = getIgnored(c);
            Map<String, Long> muted = getAllMuted(c);
            StringBuilder sb = new StringBuilder();
            sb.append("🔔 <b>فلتر الإشعارات</b>\n\n");
            sb.append("🚫 متجاهَل: <b>").append(ignoredList.size()).append("</b>\n");
            if (!ignoredList.isEmpty()) {
                int n = 0;
                for (String p : ignoredList) {
                    if (n >= 10) break;
                    sb.append("   • <code>").append(Sync.esc(p)).append("</code>\n");
                    n++;
                }
                if (ignoredList.size() > 10) {
                    sb.append("   ... و").append(ignoredList.size() - 10).append(" آخر\n");
                }
            }
            sb.append("\n🔕 مكتوم: <b>").append(muted.size()).append("</b>\n");
            if (!muted.isEmpty()) {
                long now = System.currentTimeMillis();
                for (Map.Entry<String, Long> e : muted.entrySet()) {
                    long left = e.getValue() - now;
                    String dur = formatDuration(left);
                    sb.append("   • <code>").append(Sync.esc(e.getKey()))
						.append("</code> — ").append(dur).append("\n");
                }
            }
            return sb.toString();
        } catch (Exception e) { return "❌ فشل"; }
    }

    private static String formatDuration(long ms) {
        if (ms <= 0) return "منتهي";
        long sec = ms / 1000;
        if (sec < 60) return sec + " ثانية";
        long min = sec / 60;
        if (min < 60) return min + " دقيقة";
        long hr = min / 60;
        if (hr < 24) return hr + " ساعة";
        long days = hr / 24;
        return days + " يوم";
    }
}
