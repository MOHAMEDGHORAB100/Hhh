package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * StatsManager — إحصائيات متقدمة (SMS / مكالمات / واتساب).
 *
 * ✅ V2.1 — التحسينات:
 *  - 🆕 حماية من null
 *  - 🆕 weekly report محسّن
 *  - كل الوظائف السابقة كما هي
 */
public class StatsManager {

    private static final String PREF = "hakim_stats_v2";
    private static final String KEY_LAST_WEEKLY = "last_weekly_report";

    public static void init(Context c) {
        try {
            Store st = new Store(c);
            if (st.getStatResetAt() == 0L) {
                st.setStatResetAt(System.currentTimeMillis());
            }
        } catch (Exception ignored) {}
    }

    public static String fullReport(Context c) {
        try {
            Store st = new Store(c);

            long smsIn = st.getStatSmsIn();
            long smsOut = st.getStatSmsOut();
            long callsIn = st.getStatCallsIn();
            long callsOut = st.getStatCallsOut();
            long callsMissed = st.getStatCallsMissed();
            long waIn = st.getStatWaIn();
            long waOut = st.getStatWaOut();

            long totalSms = smsIn + smsOut;
            long totalCalls = callsIn + callsOut + callsMissed;
            long totalWa = waIn + waOut;

            StringBuilder sb = new StringBuilder();
            sb.append("📊 <b>إحصائيات شاملة</b>\n");
            sb.append("━━━━━━━━━━━━━━━\n");
            sb.append("📱 ").append(Sync.esc(DeviceIdentity.display(c))).append("\n");
            sb.append("🆔 <code>").append(DeviceIdentity.shortId(c)).append("</code>\n");
            sb.append("🕘 ").append(Telegram.now()).append("\n\n");

            sb.append("📨 <b>الرسائل النصية</b>\n");
            sb.append("   📥 واردة: <b>").append(smsIn).append("</b>\n");
            sb.append("   📤 صادرة: <b>").append(smsOut).append("</b>\n");
            sb.append("   📊 الإجمالي: <b>").append(totalSms).append("</b>\n\n");

            sb.append("📞 <b>المكالمات</b>\n");
            sb.append("   📥 واردة: <b>").append(callsIn).append("</b>\n");
            sb.append("   📤 صادرة: <b>").append(callsOut).append("</b>\n");
            sb.append("   ❌ فائتة: <b>").append(callsMissed).append("</b>\n");
            sb.append("   📊 الإجمالي: <b>").append(totalCalls).append("</b>\n\n");

            sb.append("💬 <b>واتساب</b>\n");
            sb.append("   📥 واردة: <b>").append(waIn).append("</b>\n");
            sb.append("   📤 صادرة: <b>").append(waOut).append("</b>\n");
            sb.append("   📊 الإجمالي: <b>").append(totalWa).append("</b>\n\n");

            sb.append("━━━━━━━━━━━━━━━\n");
            long resetAt = st.getStatResetAt();
            if (resetAt > 0) {
                sb.append("🔄 آخر تصفير: ").append(formatTimeShort(resetAt));
            }

            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل الإحصائيات: " + e.getMessage();
        }
    }

    public static String shortReport(Context c) {
        try {
            Store st = new Store(c);

            long smsIn = st.getStatSmsIn();
            long smsOut = st.getStatSmsOut();
            long callsIn = st.getStatCallsIn();
            long callsOut = st.getStatCallsOut();
            long callsMissed = st.getStatCallsMissed();
            long waIn = st.getStatWaIn();
            long waOut = st.getStatWaOut();

            StringBuilder sb = new StringBuilder();
            sb.append("📊 <b>ملخص سريع</b>\n");
            sb.append("━━━━━━━━━━━━━━━\n");
            sb.append("📨 SMS: <b>").append(smsIn + smsOut).append("</b>")
                .append(" (📥").append(smsIn).append(" / 📤").append(smsOut).append(")\n");
            sb.append("📞 مكالمات: <b>").append(callsIn + callsOut + callsMissed).append("</b>")
                .append(" (📥").append(callsIn).append(" / 📤").append(callsOut)
                .append(" / ❌").append(callsMissed).append(")\n");
            sb.append("💬 واتساب: <b>").append(waIn + waOut).append("</b>")
                .append(" (📥").append(waIn).append(" / 📤").append(waOut).append(")\n");

            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل: " + e.getMessage();
        }
    }

    public static void checkAndSendWeeklyReport(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            long last = sp.getLong(KEY_LAST_WEEKLY, 0L);
            long now = System.currentTimeMillis();
            long weekMs = 7L * 24L * 60L * 60L * 1000L;

            if (now - last < weekMs) return;

            sp.edit().putLong(KEY_LAST_WEEKLY, now).apply();

            sendWeeklyReport(c);
        } catch (Exception ignored) {}
    }

    public static void sendWeeklyReport(final Context c) {
        new Thread(new Runnable() {
                public void run() {
                    try {
                        Store st = new Store(c);

                        long smsIn = st.getStatSmsIn();
                        long smsOut = st.getStatSmsOut();
                        long callsIn = st.getStatCallsIn();
                        long callsOut = st.getStatCallsOut();
                        long callsMissed = st.getStatCallsMissed();
                        long waIn = st.getStatWaIn();
                        long waOut = st.getStatWaOut();

                        long totalSms = smsIn + smsOut;
                        long totalCalls = callsIn + callsOut + callsMissed;
                        long totalWa = waIn + waOut;

                        StringBuilder sb = new StringBuilder();
                        sb.append("📅 <b>التقرير الأسبوعي</b>\n");
                        sb.append("━━━━━━━━━━━━━━━\n");
                        sb.append("📱 ").append(Sync.esc(DeviceIdentity.display(c))).append("\n");
                        sb.append("🆔 <code>").append(DeviceIdentity.shortId(c)).append("</code>\n");
                        sb.append("🕘 ").append(Telegram.now()).append("\n\n");

                        sb.append("📨 <b>الرسائل النصية</b>\n");
                        sb.append("   📥 واردة: <b>").append(smsIn).append("</b>\n");
                        sb.append("   📤 صادرة: <b>").append(smsOut).append("</b>\n");
                        sb.append("   📊 الإجمالي: <b>").append(totalSms).append("</b>\n\n");

                        sb.append("📞 <b>المكالمات</b>\n");
                        sb.append("   📥 واردة: <b>").append(callsIn).append("</b>\n");
                        sb.append("   📤 صادرة: <b>").append(callsOut).append("</b>\n");
                        sb.append("   ❌ فائتة: <b>").append(callsMissed).append("</b>\n");
                        sb.append("   📊 الإجمالي: <b>").append(totalCalls).append("</b>\n\n");

                        sb.append("💬 <b>واتساب</b>\n");
                        sb.append("   📥 واردة: <b>").append(waIn).append("</b>\n");
                        sb.append("   📤 صادرة: <b>").append(waOut).append("</b>\n");
                        sb.append("   📊 الإجمالي: <b>").append(totalWa).append("</b>\n\n");

                        sb.append("━━━━━━━━━━━━━━━\n");
                        sb.append("✨ ملخص الأسبوع");

                        Sync.plainForce(c, sb.toString());

                        st.resetStats();

                        Telegram.journal(c, "📅 تم إرسال التقرير الأسبوعي");

                    } catch (Exception e) {
                        Telegram.journal(c, "❌ فشل التقرير الأسبوعي: " + e.getMessage());
                    }
                }
            }, "weekly-report").start();
    }

    public static String barChart(Context c) {
        try {
            Store st = new Store(c);

            long smsIn = st.getStatSmsIn();
            long smsOut = st.getStatSmsOut();
            long callsIn = st.getStatCallsIn();
            long callsOut = st.getStatCallsOut();
            long callsMissed = st.getStatCallsMissed();
            long waIn = st.getStatWaIn();
            long waOut = st.getStatWaOut();

            long max = Math.max(
                Math.max(Math.max(smsIn, smsOut), Math.max(callsIn, callsOut)),
                Math.max(Math.max(callsMissed, waIn), waOut)
            );

            if (max == 0) max = 1;

            StringBuilder sb = new StringBuilder();
            sb.append("📈 <b>رسم بياني</b>\n");
            sb.append("━━━━━━━━━━━━━━━\n\n");

            sb.append("📥 SMS:      ").append(makeBar(smsIn, max)).append(" ").append(smsIn).append("\n");
            sb.append("📤 SMS:      ").append(makeBar(smsOut, max)).append(" ").append(smsOut).append("\n");
            sb.append("📥 مكالمة:   ").append(makeBar(callsIn, max)).append(" ").append(callsIn).append("\n");
            sb.append("📤 مكالمة:   ").append(makeBar(callsOut, max)).append(" ").append(callsOut).append("\n");
            sb.append("❌ فائتة:    ").append(makeBar(callsMissed, max)).append(" ").append(callsMissed).append("\n");
            sb.append("📥 واتساب:   ").append(makeBar(waIn, max)).append(" ").append(waIn).append("\n");
            sb.append("📤 واتساب:   ").append(makeBar(waOut, max)).append(" ").append(waOut).append("\n");

            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل: " + e.getMessage();
        }
    }

    private static String makeBar(long value, long max) {
        try {
            if (value == 0) return "▫️▫️▫️▫️▫️";

            int bars = (int) Math.round((double) value / max * 10);
            if (bars < 1) bars = 1;
            if (bars > 10) bars = 10;

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < bars; i++) sb.append("🟩");
            for (int i = bars; i < 10; i++) sb.append("▫️");
            return sb.toString();
        } catch (Exception e) {
            return "—";
        }
    }

    public static void resetAll(Context c) {
        try {
            new Store(c).resetStats();
            Telegram.journal(c, "🔄 تم تصفير الإحصائيات");
            Sync.plainForce(c, "🔄 تم تصفير الإحصائيات");
        } catch (Exception e) {
            Sync.plainForce(c, "❌ فشل: " + e.getMessage());
        }
    }

    private static String formatTimeShort(long ts) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(ts));
        } catch (Exception e) {
            return "—";
        }
    }
}
