package com.hakim.eila;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * يوزّع الأوامر حسب الجهاز.
 *
 * ✅ V4.0 — الإصلاحات:
 *  - إضافة أوامر "من أنا" / "whoami" للاستثناءات
 *  - عدم اعتبار "أنا" اسم جهاز
 *  - معالجة أفضل للأوامر النصية القصيرة
 */
public class CommandRouter {

    /** الكلمات المحجوزة — مش أسماء أجهزة */
    private static final String[] RESERVED = {
        // أوامر إنجليزية
        "photo","selfie","voice","video","location","status","sim","network",
        "lock","mute","unmute","flash","vibrate","sms","call","sos","start",
        "stop","pause","resume","devices","device","queue","journal","weekly",
        "search","purge","sweep","rules","js","eval","config","whoami",
        "announce","token","chat","alias","rename","mybot","botinfo",
        "test",
        // أوامر عربية
        "الكل","الجهاز","جهاز","أجهزة","الأجهزة",
        "سمني","سمّني","غير","سمي","سمّي",
        "ابحث","اقرأ","اتصل","صوت","فيديو",
        "توكن","دردشة","بوتي","اختبار",
        // ✅ V4.0: أوامر "من أنا"
        "من", "أنا", "انا", "من_أنا",
        // الإحصائيات
        "إحصائيات", "احصائيات", "stats",
        "المزامنة", "sync_stats",
        "الإشعارات", "الاشعارات", "فلتر", "فلاتر",
        "الفلاتر", "notif_filter",
        // التفعيل
        "التفعيل", "تفعيل", "panel",
        "كود", "أكواد", "اكواد", "codes",
        "أكوادي", "اكوادي", "mycodes",
        "إلغاء_أكوادي", "الغاء_اكوادي",
        "إلغاء_كود", "الغاء_كود"
    };

    /** ✅ أوامر لا تحتاج فلتر جهاز */
    private static final String[] NO_DEVICE_COMMANDS = {
        // أوامر الهوية
        "سمني", "سمّني", "alias", "rename",
        "غير", "سمي", "سمّي",
        // ✅ V4.0: من أنا
        "من", "أنا", "انا",
        // أوامر البحث والنطق
        "ابحث", "search",
        "اقرأ", "say",
        // أوامر الاتصال والرسائل
        "call", "اتصل",
        "sms", "رسالة", "رساله",
        // أوامر الميديا
        "صوت", "voice",
        "فيديو", "video",
        // أوامر الاختبار
        "اختبار", "test",
        // إعداد البوت
        "توكن", "دردشة", "بوتي", "token", "chat",
        // الإحصائيات
        "إحصائيات", "احصائيات", "stats",
        "المزامنة", "sync_stats",
        "فلتر", "فلاتر", "الفلاتر",
        "الإشعارات", "الاشعارات", "notif_filter",
        // التفعيل
        "التفعيل", "تفعيل", "panel",
        "كود", "codes",
        "أكواد", "اكواد",
        "أكوادي", "اكوادي", "mycodes"
    };

    /** ✅ V4.0: الأوامر التي لا تحتاج فلتر جهاز (بادئات) */
    private static final String[] NO_FILTER_PREFIXES = {
        "من أنا",
        "من انا",
        "منأنا",
        "من_أنا",
        "whoami",
        "who am i",
        "who am i?"
    };

    /* ══════════════════════════════════════════════
     * هل الأمر موجّه لهذا الجهاز؟
     * ══════════════════════════════════════════════ */

    public static boolean isForMe(Context c, String fullCommand) {
        try {
            if (fullCommand == null || fullCommand.trim().isEmpty()) return true;

            // ✅ V4.0: استثناء أوامر "من أنا" من الفلتر
            String lowerTrim = fullCommand.trim().toLowerCase(Locale.US);
            for (String prefix : NO_FILTER_PREFIXES) {
                if (lowerTrim.startsWith(prefix.toLowerCase(Locale.US))) {
                    return true;
                }
            }

            String[] tokens = fullCommand.trim().split("\\s+");
            if (tokens.length < 2) return true;

            String firstWord = tokens[0].toLowerCase(Locale.US).trim();
            if (isNoDeviceCommand(firstWord)) {
                return true;
            }

            String firstArg = tokens[1].toLowerCase(Locale.US).trim();

            if (firstArg.equals("all") || firstArg.equals("الكل")) return true;

            // ✅ V4.0: استثناء "أنا" من اعتبارها اسم جهاز
            if (firstArg.equals("أنا") || firstArg.equals("انا")
                || firstArg.equals("أنا.") || firstArg.equals("أنا،")
                || firstArg.equals("انا.") || firstArg.equals("انا،")) {
                return true;
            }

            if (firstArg.contains(",")) {
                String[] parts = firstArg.split(",");
                for (String p : parts) {
                    if (DeviceIdentity.matches(c, p.trim())) return true;
                }
                return false;
            }

            if (!looksLikeDeviceName(firstArg)) return true;

            return DeviceIdentity.matches(c, firstArg);
        } catch (Exception e) {
            return true;
        }
    }

    /** ✅ هل الأمر من الأوامر اللي مش محتاجة فلتر جهاز؟ */
    private static boolean isNoDeviceCommand(String word) {
        if (word == null) return false;
        String w = word.toLowerCase(Locale.US).trim();
        for (String cmd : NO_DEVICE_COMMANDS) {
            if (w.equals(cmd.toLowerCase(Locale.US))) return true;
        }
        return false;
    }

    /** يرجّع أسماء الأجهزة المحدّدة في الأمر */
    public static List<String> targets(String fullCommand) {
        List<String> result = new ArrayList<>();
        try {
            if (fullCommand == null || fullCommand.trim().isEmpty()) return result;

            // ✅ V4.0: استثناء "من أنا"
            String lowerTrim = fullCommand.trim().toLowerCase(Locale.US);
            for (String prefix : NO_FILTER_PREFIXES) {
                if (lowerTrim.startsWith(prefix.toLowerCase(Locale.US))) {
                    return result;
                }
            }

            String[] tokens = fullCommand.trim().split("\\s+");
            if (tokens.length < 2) return result;

            String firstWord = tokens[0].toLowerCase(Locale.US).trim();
            if (isNoDeviceCommand(firstWord)) return result;

            String firstArg = tokens[1].toLowerCase(Locale.US).trim();

            if (firstArg.equals("all") || firstArg.equals("الكل")) {
                result.add("all");
                return result;
            }

            // ✅ V4.0: استثناء "أنا"
            if (firstArg.equals("أنا") || firstArg.equals("انا")) {
                return result;
            }

            if (firstArg.contains(",")) {
                for (String p : firstArg.split(",")) {
                    result.add(p.trim().toLowerCase(Locale.US));
                }
                return result;
            }
            if (looksLikeDeviceName(firstArg)) {
                result.add(firstArg);
            }
        } catch (Exception ignored) {}
        return result;
    }

    /** هل هذا الاسم يشبه اسم جهاز؟ */
    private static boolean looksLikeDeviceName(String token) {
        if (token == null || token.isEmpty()) return false;
        if (token.matches("\\d+")) return false;

        for (String r : RESERVED) {
            if (r.equalsIgnoreCase(token)) return false;
        }

        if (token.length() < 3 || token.length() > 40) return false;
        if (!token.matches("[a-z0-9_\\-\\u0600-\\u06FF]+")) return false;

        return true;
    }

    /** يستخرج الأمر بدون اسم الجهاز */
    public static String stripTarget(String fullCommand) {
        try {
            if (fullCommand == null) return "";

            // ✅ V4.0: استثناء "من أنا"
            String lowerTrim = fullCommand.trim().toLowerCase(Locale.US);
            for (String prefix : NO_FILTER_PREFIXES) {
                if (lowerTrim.startsWith(prefix.toLowerCase(Locale.US))) {
                    return fullCommand;
                }
            }

            String[] tokens = fullCommand.trim().split("\\s+");
            if (tokens.length < 2) return fullCommand;

            String firstWord = tokens[0].toLowerCase(Locale.US).trim();
            if (isNoDeviceCommand(firstWord)) {
                return fullCommand;
            }

            String firstArg = tokens[1].toLowerCase(Locale.US).trim();

            // ✅ V4.0: استثناء "أنا"
            if (firstArg.equals("أنا") || firstArg.equals("انا")) {
                return fullCommand;
            }

            if (firstArg.equals("all") || firstArg.equals("الكل")
                || looksLikeDeviceName(firstArg)) {
                StringBuilder sb = new StringBuilder(tokens[0]);
                for (int i = 2; i < tokens.length; i++) {
                    sb.append(" ").append(tokens[i]);
                }
                return sb.toString();
            }
            return fullCommand;
        } catch (Exception e) {
            return fullCommand;
        }
    }

    /* ══════════════════════════════════════════════
     * توجيه صريح [DEVICE:hkm_xxx] أمر
     * ══════════════════════════════════════════════ */

    public static String extractDevicePrefix(String cmd) {
        if (cmd == null) return null;
        String t = cmd.trim();
        if (t.startsWith("[DEVICE:") && t.contains("]")) {
            int end = t.indexOf(']');
            String id = t.substring(8, end).trim();
            return id.isEmpty() ? null : id;
        }
        return null;
    }

    public static String removeDevicePrefix(String cmd) {
        if (cmd == null) return "";
        String t = cmd.trim();
        if (t.startsWith("[DEVICE:") && t.contains("]")) {
            int end = t.indexOf(']');
            return t.substring(end + 1).trim();
        }
        return t;
    }
}
