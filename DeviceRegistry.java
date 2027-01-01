package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * DeviceRegistry — إدارة الأجهزة + إعلانات منظّمة.
 *
 * ✅ V4.1 — التعديلات:
 *  - 🆕 sendBotInfo() — بديل DeviceBus.status
 *  - 🆕 maskToken() — إخفاء جزء من التوكن
 *  - إصلاح: sendBotInfo(final Context c) — لإصلاح خطأ AIDE
 *  - حذف LocalBroadcast.broadcast
 *  - الإعلانات الآن تُرسل فقط إلى Telegram
 *  - كل الوظائف الأخرى كما هي
 */
public class DeviceRegistry {

    private static final String PREF = "hakim_registry";
    private static final String KEY_DEVICES = "devices_json";
    private static final String KEY_FIRST_SEEN = "first_seen";
    private static final String KEY_LAST_SEEN = "last_seen";
    private static final String KEY_ANNOUNCED = "announced";
    public static final String ANNOUNCE_PREFIX = "[ANNOUNCE:";
    public static final String ANNOUNCE_SUFFIX = "]";
    private static final long ONLINE_WINDOW_MS = 10 * 60 * 1000L;

    /* ─────────── نموذج الجهاز ─────────── */
    public static class Device {
        public String shortId = "", display = "", model = "", alias = "";
        public long lastSeen = 0L;

        public JSONObject toJson() {
            try {
                JSONObject o = new JSONObject();
                o.put("id", shortId); o.put("d", display);
                o.put("m", model); o.put("a", alias); o.put("t", lastSeen);
                return o;
            } catch (Exception e) { return new JSONObject(); }
        }

        public static Device fromJson(JSONObject o) {
            Device d = new Device();
            d.shortId = o.optString("id", "");
            d.display = o.optString("d", "");
            d.model = o.optString("m", "");
            d.alias = o.optString("a", "");
            d.lastSeen = o.optLong("t", 0L);
            return d;
        }

        public boolean isOnline() { return (System.currentTimeMillis() - lastSeen) < ONLINE_WINDOW_MS; }
        public String statusIcon() { return isOnline() ? "🟢" : "⚫"; }
    }

    /* ─────────── إدارة القائمة ─────────── */
    public static List<Device> loadAll(Context c) {
        List<Device> out = new ArrayList<Device>();
        try {
            SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString(KEY_DEVICES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Device.fromJson(o));
            }
            Collections.sort(out, new Comparator<Device>() {
					public int compare(Device a, Device b) { return Long.compare(b.lastSeen, a.lastSeen); }
				});
        } catch (Exception ignored) {}
        return out;
    }

    public static void upsert(Context c, Device d) {
        if (d == null || d.shortId == null || d.shortId.isEmpty()) return;
        try {
            List<Device> list = loadAll(c);
            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).shortId.equals(d.shortId)) {
                    if (d.lastSeen >= list.get(i).lastSeen) list.set(i, d);
                    else {
                        Device existing = list.get(i);
                        if (d.display != null && !d.display.isEmpty()) existing.display = d.display;
                        if (d.alias != null && !d.alias.isEmpty()) existing.alias = d.alias;
                    }
                    found = true; break;
                }
            }
            if (!found) list.add(d);
            saveAll(c, list);
        } catch (Exception ignored) {}
    }

    public static void remove(Context c, String shortId) {
        try {
            List<Device> list = loadAll(c), out = new ArrayList<Device>();
            for (Device d : list) if (!d.shortId.equals(shortId)) out.add(d);
            saveAll(c, out);
        } catch (Exception ignored) {}
    }

    private static void saveAll(Context c, List<Device> list) {
        try {
            Collections.sort(list, new Comparator<Device>() {
					public int compare(Device a, Device b) { return Long.compare(b.lastSeen, a.lastSeen); }
				});
            JSONArray arr = new JSONArray();
            for (Device d : list) arr.put(d.toJson());
            c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit().putString(KEY_DEVICES, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * الإعلان — الآن يُرسل فقط لـ Telegram
     * ══════════════════════════════════════════════ */

    public static void announceSelf(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String model = DeviceIdentity.model(c), alias = DeviceIdentity.alias(c);
            String display = DeviceIdentity.display(c), shortId = DeviceIdentity.shortId(c);
            Device me = new Device();
            me.shortId = shortId; me.display = display;
            me.model = model; me.alias = alias;
            me.lastSeen = System.currentTimeMillis();
            upsert(c, me);
            if (!sp.getBoolean(KEY_ANNOUNCED, false)) {
                sp.edit().putBoolean(KEY_ANNOUNCED, true)
                    .putLong(KEY_FIRST_SEEN, System.currentTimeMillis()).apply();
                Telegram.journal(c, "🆕 إعلان أول لجهاز: " + display + " [" + shortId + "]");
            }
        } catch (Exception e) {
            Telegram.journal(c, "❌ فشل announceSelf: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * parseAnnounce — للتوافق الخلفي فقط
     * ══════════════════════════════════════════════ */

    public static boolean parseAnnounce(Context c, String text) {
        if (text == null) return false;
        try {
            String clean = text.trim();
            if (!clean.startsWith(ANNOUNCE_PREFIX) || !clean.endsWith(ANNOUNCE_SUFFIX)) return false;
            String inner = clean.substring(ANNOUNCE_PREFIX.length(), clean.length() - ANNOUNCE_SUFFIX.length());
            String[] parts = inner.split(":", 5);
            if (parts.length < 5) return false;
            String shortId = parts[0].trim(), display = parts[1].trim();
            String model = parts[2].trim(), alias = parts[3].trim();
            long ts;
            try { ts = Long.parseLong(parts[4].trim()); } catch (Exception e) { ts = System.currentTimeMillis(); }
            if (shortId.isEmpty()) return false;

            if (shortId.equals(DeviceIdentity.shortId(c))) return true;

            boolean isNew = true;
            try {
                for (Device existing : loadAll(c)) {
                    if (existing.shortId.equals(shortId)) { isNew = false; break; }
                }
            } catch (Exception ignored) {}

            Device d = new Device();
            d.shortId = shortId;
            d.display = display.isEmpty() ? model : display;
            d.model = model; d.alias = alias; d.lastSeen = ts;
            upsert(c, d);

            Telegram.journal(c, "📥 استُقبل إعلان جهاز: " + d.display + " [" + shortId + "]");

            try {
                StringBuilder sb = new StringBuilder();
                if (isNew) {
                    sb.append("📣 <b>جهاز جديد ظهر</b>\n");
                } else {
                    sb.append("🟢 <b>جهاز متصل</b>\n");
                }
                sb.append("━━━━━━━━━━━━━━━\n");
                sb.append("📱 <b>").append(Sync.esc(d.display)).append("</b>\n");
                sb.append("🆔 <code>").append(shortId).append("</code>\n");
                if (!alias.isEmpty() && !alias.equals("-")) {
                    sb.append("🏷️ الاسم البديل: <b>").append(Sync.esc(alias)).append("</b>\n");
                }
                sb.append("🕘 ").append(Telegram.now()).append("\n");
                sb.append("━━━━━━━━━━━━━━━");

                Telegram.sendForce(c, sb.toString());
            } catch (Exception ignored) {}

            return true;
        } catch (Exception e) { return false; }
    }

    /* ══════════════════════════════════════════════
     * Heartbeat
     * ══════════════════════════════════════════════ */

    public static void heartbeat(Context c, boolean force) {
        try {
            SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
            long last = sp.getLong(KEY_LAST_SEEN, 0L), now = System.currentTimeMillis();
            if (!force && (now - last) < 60L * 60L * 1000L) return;
            sp.edit().putLong(KEY_LAST_SEEN, now).apply();
            Device me = new Device();
            me.shortId = DeviceIdentity.shortId(c);
            me.display = DeviceIdentity.display(c);
            me.model = DeviceIdentity.model(c);
            me.alias = DeviceIdentity.alias(c);
            me.lastSeen = now;
            upsert(c, me);

            if (force) {
                sendHeartbeatReport(c, me);
            }
        } catch (Exception ignored) {}
    }

    private static void sendHeartbeatReport(final Context c, final Device me) {
        new Thread(new Runnable() {
				public void run() {
					try {
						StringBuilder sb = new StringBuilder();
						sb.append("💚 <b>الجهاز يعمل</b>\n");
						sb.append("━━━━━━━━━━━━━━━\n\n");
						sb.append("📱 <b>").append(Sync.esc(me.display)).append("</b>\n");
						sb.append("🆔 <code>").append(me.shortId).append("</code>\n");
						if (me.alias != null && !me.alias.isEmpty()) {
							sb.append("🏷️ ").append(Sync.esc(me.alias)).append("\n");
						}
						sb.append("🕘 ").append(Telegram.now()).append("\n\n");
						sb.append("━━━━━━━━━━━━━━━\n");

						try {
							boolean online = isOnline(c);
							sb.append("🌐 الشبكة: ").append(online ? "✅ متصلة" : "❌ غير متصلة").append("\n");
						} catch (Exception ignored) {}

						try {
							android.os.BatteryManager bm = (android.os.BatteryManager)
								c.getSystemService(Context.BATTERY_SERVICE);
							if (bm != null) {
								int pct = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
								if (pct >= 0) {
									sb.append("🔋 البطارية: <b>").append(pct).append("%</b>");
									int status = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_STATUS);
									if (status == android.os.BatteryManager.BATTERY_STATUS_CHARGING) sb.append(" ⚡");
									else if (status == android.os.BatteryManager.BATTERY_STATUS_FULL) sb.append(" ✅");
									sb.append("\n");
								}
							}
						} catch (Exception ignored) {}

						try {
							int q = Telegram.queuedCount(c);
							if (q > 0) {
								sb.append("⏳ معلّق: ").append(q).append(" رسالة\n");
							}
						} catch (Exception ignored) {}

						sb.append("━━━━━━━━━━━━━━━\n");
						sb.append("✨ كل شيء يعمل بشكل طبيعي");

						Telegram.sendForce(c, sb.toString());
					} catch (Exception ignored) {}
				}
			}, "heartbeat-report").start();
    }

    /**
     * فحص بسيط للإنترنت
     */
    private static boolean isOnline(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) { return false; }
    }

    private static String safe(String s) {
        if (s == null) return "";
        return s.replace(":", "_").replace("\n", " ").trim();
    }

    /* ─────────── مساعدات ─────────── */
    public static String shortStatus(Context c) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("📱 ").append(DeviceIdentity.display(c)).append("\n");
            sb.append("🆔 ").append(DeviceIdentity.shortId(c)).append("\n");
            sb.append("📱 ").append(Telegram.label(c)).append("\n");
            sb.append(DeviceControl.quickStatus(c));
            return sb.toString();
        } catch (Exception e) { return "❌ فشل قراءة الحالة"; }
    }

    public static void sendJournalToAll(final Context c) {
        try {
            String log = Telegram.journalText(c);
            if (log == null || log.trim().isEmpty()) log = "(لا يوجد سجل)";
            String msg = "📋 <b>سجل الجهاز</b>\n\n"
                + "📱 " + Sync.esc(DeviceIdentity.display(c)) + "\n"
                + "🆔 <code>" + DeviceIdentity.shortId(c) + "</code>\n"
                + "🕘 " + Telegram.now() + "\n\n"
                + "──────────────\n"
                + Sync.esc(log);
            Telegram.send(c, msg);
        } catch (Exception ignored) {}
    }

    /* ─────────── قائمة الأجهزة ─────────── */
    public static String devicesPanelText(Context c) {
        try {
            List<Device> list = loadAll(c);
            StringBuilder sb = new StringBuilder();
            sb.append("📱 <b>قائمة الأجهزة</b> (").append(list.size()).append(")\n");
            sb.append("🕘 ").append(Telegram.now()).append("\n\n");
            for (Device d : list) {
                sb.append(d.statusIcon()).append(" <b>").append(Sync.esc(d.display)).append("</b>\n");
                sb.append("   🆔 <code>").append(d.shortId).append("</code>\n");
                long mins = (System.currentTimeMillis() - d.lastSeen) / 60000L;
                sb.append("   🕑 آخر ظهور: ").append(mins < 1 ? "الآن" : mins + " دقيقة").append("\n\n");
            }
            return sb.toString();
        } catch (Exception e) { return "❌ فشل قراءة قائمة الأجهزة"; }
    }

    public static org.json.JSONObject devicesListPanel(Context c) {
        try {
            org.json.JSONObject markup = new org.json.JSONObject();
            org.json.JSONArray rows = new org.json.JSONArray();
            for (Device d : loadAll(c)) {
                org.json.JSONArray row = new org.json.JSONArray();
                row.put(new org.json.JSONObject()
                        .put("text", d.statusIcon() + " " + d.display)
                        .put("callback_data", "dev:panel_of:" + d.shortId));
                rows.put(row);
            }
            org.json.JSONArray last = new org.json.JSONArray();
            last.put(new org.json.JSONObject()
                     .put("text", "🔄 تحديث القائمة").put("callback_data", "dev:refresh_devices"));
            last.put(new org.json.JSONObject()
                     .put("text", "🔙 رجوع").put("callback_data", "dev:main"));
            rows.put(last);
            markup.put("inline_keyboard", rows);
            return markup;
        } catch (Exception e) { return null; }
    }

    /* ══════════════════════════════════════════════
     * ✅ V4.1: sendBotInfo — بديل DeviceBus.status
     * ══════════════════════════════════════════════
     *
     * يُستخدم عند أمر "بوتي" في البوت.
     * يعرض معلومات التوكن والدردشة الحاليين (مُقنّعة جزئياً).
     *
     * ⚠️ Context c لازم يكون final — لأن يُستخدم في كلاس داخلي (Runnable).
     */
    public static void sendBotInfo(final Context c) {
        new Thread(new Runnable() {
				public void run() {
					try {
						Store st = new Store(c);
						String token = st.token();
						String chat = st.chat();

						StringBuilder sb = new StringBuilder();
						sb.append("🔌 <b>إعداد البوت الحالي</b>\n\n");
						sb.append("📱 <b>").append(Sync.esc(DeviceIdentity.display(c))).append("</b>\n");
						sb.append("🆔 <code>").append(DeviceIdentity.shortId(c)).append("</code>\n\n");
						sb.append("🔑 التوكن: <code>").append(Sync.esc(maskToken(token))).append("</code>\n");
						sb.append("💬 الدردشة: <code>").append(Sync.esc(chat == null ? "—" : chat)).append("</code>\n\n");
						sb.append("🕘 ").append(Telegram.now()).append("\n\n");
						sb.append("💡 التفعيل من الموقع فقط");
						Sync.plainForce(c, sb.toString());
					} catch (Exception e) {
						Sync.plain(c, "❌ فشل قراءة الإعداد");
					}
				}
			}, "bot-info").start();
    }

    /**
     * ✅ V4.1: إخفاء جزء من التوكن (للعرض فقط)
     * مثال: 123456789:AAH...xyz → 123456789:•••••xyz
     */
    private static String maskToken(String token) {
        if (token == null || token.isEmpty()) return "—";
        int c = token.indexOf(':');
        if (c < 0) return token;
        String head = token.substring(0, c);
        String tail = token.length() > 4 ? token.substring(token.length() - 4) : token;
        return head + ":•••••" + tail;
    }
}
