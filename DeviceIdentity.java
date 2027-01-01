package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;

import java.security.MessageDigest;

/**
 * هوية كل جهاز:
 *  - model():   الموديل الحقيقي (Build.MANUFACTURER + MODEL) — ثابت لا يتغير.
 *  - id():      معرّف فريد — ثابت لا يتغير.
 *  - alias():   الاسم اللي المستخدم يحدده — يتغير بحرية.
 *  - display(): الموديل + الاسم البديل (لو موجود).
 *
 * ✅ V6.0 — الإصلاحات النهائية:
 *  - 🆕 معرّف ثابت 100% عند إعادة التثبيت
 *  - 🆕 معرّف فريد 100% بين الأجهزة الحقيقية
 *  - 🆕 V3 fingerprint (بدون بصمات متغيرة)
 *  - 🆕 حذف: First Install Time (متغير)
 *  - 🆕 حذف: Random Seed (متغير)
 *  - 🆕 حذف: Data Directory (متغير)
 *  - 🆕 كل البصمات ثابتة
 *  - كل الوظائف السابقة محفوظة
 */
public class DeviceIdentity {

    private static final String PREF = "hakim_identity";
    private static final String KEY_ID = "device_id";
    private static final String KEY_ALIAS = "device_alias";
    private static final String KEY_MODEL = "device_model";

    /* ══════════════════════════════════════════════
     * ID فريد — لا يتغيّر
     * ══════════════════════════════════════════════ */

    public static String id(Context c) {
        SharedPreferences sp = c.getApplicationContext()
            .getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String id = sp.getString(KEY_ID, null);
        if (id == null || id.isEmpty()) {
            id = generate(c);
            sp.edit().putString(KEY_ID, id).apply();
        }
        return id;
    }

    public static String shortId(Context c) {
        String id = id(c);
        return id.length() > 10 ? id.substring(0, 10) : id;
    }

    /* ══════════════════════════════════════════════
     * الموديل الحقيقي — لا يتغيّر
     * ══════════════════════════════════════════════ */

    public static String model(Context c) {
        SharedPreferences sp = c.getApplicationContext()
            .getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String cached = sp.getString(KEY_MODEL, null);
        if (cached != null && !cached.isEmpty()) return cached;

        String man = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String mod = Build.MODEL == null ? "" : Build.MODEL.trim();

        StringBuilder sb = new StringBuilder();
        if (!man.isEmpty()) {
            String manCap = man.substring(0, 1).toUpperCase() + man.substring(1).toLowerCase();
            sb.append(manCap);
        }
        if (!mod.isEmpty()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(mod);
        }

        String result = sb.toString().trim();
        if (result.isEmpty()) result = "Android Device";

        sp.edit().putString(KEY_MODEL, result).apply();
        return result;
    }

    /* ══════════════════════════════════════════════
     * الاسم البديل — يتغيّر بحرية
     * ══════════════════════════════════════════════ */

    public static String alias(Context c) {
        SharedPreferences sp = c.getApplicationContext()
            .getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String alias = sp.getString(KEY_ALIAS, "");
        return alias == null ? "" : alias.trim();
    }

    public static void setAlias(Context c, String alias) {
        SharedPreferences sp = c.getApplicationContext()
            .getSharedPreferences(PREF, Context.MODE_PRIVATE);

        if (alias == null) alias = "";
        alias = alias.trim();

        if (alias.length() > 40) alias = alias.substring(0, 40);

        if (alias.isEmpty()) {
            sp.edit().remove(KEY_ALIAS).apply();
        } else {
            sp.edit().putString(KEY_ALIAS, alias).apply();
        }
    }

    public static boolean hasAlias(Context c) {
        return !alias(c).isEmpty();
    }

    /* ══════════════════════════════════════════════
     * ما يظهر في البوت
     * ══════════════════════════════════════════════ */

    public static String display(Context c) {
        String model = model(c);
        String a = alias(c);
        if (a != null && !a.isEmpty()) {
            return model + " (" + a + ")";
        }
        return model;
    }

    public static String signature(Context c) {
        String model = model(c);
        String a = alias(c);
        String id = shortId(c);
        if (a != null && !a.isEmpty()) {
            return model + " (" + a + ") [" + id + "]";
        }
        return model + " [" + id + "]";
    }

    /* ══════════════════════════════════════════════
     * للتوافق مع الكود القديم
     * ══════════════════════════════════════════════ */

    @Deprecated
    public static String name(Context c) {
        return display(c);
    }

    @Deprecated
    public static void setName(Context c, String name) {
        setAlias(c, name);
    }

    /* ══════════════════════════════════════════════
     * ✅ V6.0: توليد ID ثابت 100%
     * ══════════════════════════════════════════════
     *
     * يجمع 5 بصمات ثابتة فقط:
     *  1. ANDROID_ID
     *  2. Build.FINGERPRINT
     *  3. Build.TIME
     *  4. Build.HARDWARE + BRAND + MODEL + ...
     *  5. Build.SERIAL
     *
     * ❌ لا يوجد: First Install Time (متغير)
     * ❌ لا يوجد: Random Seed (متغير)
     * ❌ لا يوجد: Data Directory (قد يتغير)
     *
     * النتيجة:
     *  ✅ ثابت عند إعادة التثبيت
     *  ✅ ثابت عند التحديث
     *  ✅ ثابت عند مسح البيانات
     *  ✅ مختلف بين الأجهزة الحقيقية
     */

    private static String generate(Context c) {
        try {
            StringBuilder fingerprint = new StringBuilder();
            fingerprint.append("hakim_device_id_v3|");

            /* ✅ 1. Android ID — ثابت */
            try {
                String androidId = Settings.Secure.getString(
                    c.getContentResolver(), Settings.Secure.ANDROID_ID);
                fingerprint.append("aid=")
                    .append(androidId == null ? "" : androidId)
                    .append("|");
            } catch (Exception ignored) {}

            /* ✅ 2. Build Fingerprint — ثابت للـ ROM */
            try {
                fingerprint.append("fp=").append(Build.FINGERPRINT).append("|");
            } catch (Exception ignored) {}

            /* ✅ 3. Build Time — ثابت للـ ROM */
            try {
                fingerprint.append("bt=").append(Build.TIME).append("|");
            } catch (Exception ignored) {}

            /* ✅ 4. Hardware + Brand + Model — ثابت للجهاز */
            try {
                fingerprint.append("hw=").append(Build.HARDWARE).append("|")
                    .append("br=").append(Build.BRAND).append("|")
                    .append("md=").append(Build.MODEL).append("|")
                    .append("dv=").append(Build.DEVICE).append("|")
                    .append("pr=").append(Build.PRODUCT).append("|")
                    .append("mn=").append(Build.MANUFACTURER).append("|")
                    .append("bd=").append(Build.BOARD).append("|");
            } catch (Exception ignored) {}

            /* ✅ 5. Serial Number (إذا متاح) — ثابت */
            try {
                if (Build.VERSION.SDK_INT < 29) {
                    String serial = Build.SERIAL;
                    if (serial != null && !serial.isEmpty()
                        && !serial.equals("unknown")
                        && !serial.equals("Unknown")) {
                        fingerprint.append("sn=").append(serial).append("|");
                    }
                }
            } catch (Exception ignored) {}

            /* ═══════════════════════════════════════
             * ❌ محذوفات (كانت تسبب تغير ID):
             * 
             * - First Install Time:
             *   يتغير عند كل إعادة تثبيت
             * 
             * - Random Seed:
             *   يُولَّد من جديد عند إعادة التثبيت
             * 
             * - Data Directory:
             *   قد يتغير على بعض الأجهزة
             * ═══════════════════════════════════════ */

            /* ═══ توليد Hash ═══ */
            String seed = fingerprint.toString();

            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(seed.getBytes("UTF-8"));

            StringBuilder sb = new StringBuilder("hkm_");
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", hash[i]));
            }

            /* ✅ سجل للمراجعة */
            try {
                android.util.Log.i("DeviceIdentity",
								   "🆔 Device ID = " + sb.toString()
								   + " | Android ID = " + Settings.Secure.getString(
									   c.getContentResolver(), Settings.Secure.ANDROID_ID)
								   + " | Model = " + Build.MODEL
								   + " | Brand = " + Build.BRAND);
            } catch (Exception ignored) {}

            return sb.toString();

        } catch (Exception e) {
            /* Fallback (نادراً ما يحدث) */
            try {
                String androidId = Settings.Secure.getString(
                    c.getContentResolver(), Settings.Secure.ANDROID_ID);
                if (androidId == null) androidId = "unknown";
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] hash = md.digest(androidId.getBytes("UTF-8"));
                StringBuilder sb = new StringBuilder("hkm_");
                for (int i = 0; i < 8; i++) {
                    sb.append(String.format("%02x", hash[i]));
                }
                return sb.toString();
            } catch (Exception e2) {
                return "hkm_" + Long.toHexString(System.currentTimeMillis());
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ V6.0: إعادة توليد ID يدوياً (نادراً)
     * ══════════════════════════════════════════════
     *
     * ⚠️ استخدمها فقط عند الحاجة الملحة
     * (مثل: تغيير هيكل البصمات)
     */

    public static String regenerate(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().remove(KEY_ID).apply();
            return id(c);
        } catch (Exception e) {
            return id(c);
        }
    }

    /* ══════════════════════════════════════════════
     * هل الاسم يطابق هذا الجهاز؟
     * ══════════════════════════════════════════════ */

    public static boolean matches(Context c, String target) {
        if (target == null) return false;
        String t = target.toLowerCase().trim();
        return t.equals(id(c).toLowerCase())
            || t.equals(shortId(c).toLowerCase())
            || t.equals(model(c).toLowerCase())
            || t.equals(display(c).toLowerCase())
            || t.equals(alias(c).toLowerCase())
            || t.equals("all")
            || t.equals("الكل");
    }
}
