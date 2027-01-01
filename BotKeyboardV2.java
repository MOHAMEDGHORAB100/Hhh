package com.hakim.eila;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class BotKeyboardV2 {

    public static JSONObject mainPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r0 = new JSONArray();
            String display = "📱 جهازك";
            if (c != null) {
                try { display = "📱 " + DeviceIdentity.display(c); } catch (Exception ignored) {}
            }
            r0.put(btn(display, "dev:self"));
            rows.put(r0);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📸 وسائط", "dev:panel_media"));
            r1.put(btn("📞 اتصالات", "dev:panel_comm"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📊 معلومات", "dev:panel_info"));
            r2.put(btn("🎛️ تحكم", "dev:panel_control"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🎙️ صوت وتسجيل", "dev:panel_voice"));
            r3.put(btn("📬 الطابور", "dev:panel_queue"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("⚙️ إعدادات", "dev:panel_settings"));
            r4.put(btn("🔧 أدوات", "dev:panel_tools"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("🔄 تحديث", "dev:refresh"));
            r5.put(btn("🔔 نبضة", "cmd:ping:self"));
            rows.put(r5);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject mediaPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("📸 صورة", "cmd:photo:self"));
            r1.put(btn("🤳 سيلفي", "cmd:selfie:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📷 لقطة", "cmd:screenshot:self"));
            r2.put(btn("🎥 فيديو", "cmd:video:15:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🎙️ صوت", "cmd:voice:30:self"));
            r3.put(btn("📍 موقع", "cmd:location:self"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("📸 سحب صور", "cmd:sweep_photo"));
            r4.put(btn("🎥 سحب فيديو", "cmd:sweep_video"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("🎙️ سحب صوت", "cmd:sweep_audio"));
            r5.put(btn("⏸️ إيقاف السحب", "cmd:sweep_stop"));
            rows.put(r5);

            JSONArray r6 = new JSONArray();
            r6.put(btn("🔍 فلتر الوسائط", "dev:media_filter_panel"));
            rows.put(r6);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject commPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("✉️ رد SMS", "dev:sms_help"));
            r1.put(btn("📞 اتصل", "dev:call_help"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📦 سحب SMS", "dev:sms_export"));
            r2.put(btn("📞 سجل المكالمات", "dev:call_log_export"));
            rows.put(r2);

            JSONArray rScan = new JSONArray();
            rScan.put(btn("🔎 فحص الوارد المفقود", "dev:scan_inbox"));
            rows.put(rScan);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🔍 فلتر SMS", "dev:sms_filter_panel"));
            r3.put(btn("🔍 فلتر المكالمات", "dev:call_filter_panel"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("🎤 حالة التسجيل", "dev:call_rec_status"));
            r4.put(btn("🎤 تشغيل التسجيل", "dev:call_rec_on"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("⏸️ إيقاف التسجيل", "dev:call_rec_off"));
            r5.put(btn("🗑️ مسح التسجيلات", "dev:call_rec_purge"));
            rows.put(r5);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject infoPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("📊 حالة", "cmd:status:self"));
            r1.put(btn("📋 السجل", "cmd:journal:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📶 شريحة", "cmd:sim:self"));
            r2.put(btn("🌐 فحص النت", "cmd:net_check:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("📶 واي فاي", "cmd:wifi:self"));
            r3.put(btn("🔵 بلوتوث", "cmd:bluetooth:self"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("📋 سجل الشرائح", "cmd:sim_history:self"));
            r4.put(btn("📊 إحصائيات الشرائح", "cmd:sim_stats:self"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("📊 إحصائيات شاملة", "dev:stats_full"));
            r5.put(btn("📅 تقرير أسبوعي", "dev:stats_weekly"));
            rows.put(r5);

            JSONArray r6 = new JSONArray();
            r6.put(btn("📈 رسم بياني", "dev:stats_chart"));
            r6.put(btn("🔄 تصفير الإحصائيات", "dev:stats_reset"));
            rows.put(r6);

            JSONArray r7 = new JSONArray();
            r7.put(btn("📊 إحصائيات المزامنة", "cmd:sync_stats:self"));
            r7.put(btn("🔔 فلتر الإشعارات", "cmd:notif_filter:self"));
            rows.put(r7);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject controlPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("🔒 اقفل", "cmd:lock:self"));
            r1.put(btn("🔇 اكتم", "cmd:mute:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("🔊 ارفع", "cmd:unmute:self"));
            r2.put(btn("💡 فلاش", "cmd:flash:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("📳 اهتزاز", "cmd:vibrate:self"));
            r3.put(btn("🚨 طوارئ", "cmd:sos:self"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("🗣️ اقرأ نص", "dev:say_help"));
            r4.put(btn("🎵 صوت مخصص", "dev:voice_help"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("▶️ تشغيل", "dev:start_tracking"));
            r5.put(btn("⏸️ إيقاف", "dev:stop_tracking"));
            rows.put(r5);

            JSONArray r6 = new JSONArray();
            boolean paused = false;
            try { paused = new Store(c).isNotificationsPaused(); } catch (Exception ignored) {}
            String notifText = paused ? "🔔 تفعيل الإشعارات" : "🔕 إيقاف الإشعارات";
            r6.put(btn(notifText, "dev:toggle_notifications"));
            rows.put(r6);

            JSONArray r7 = new JSONArray();
            r7.put(btn("👆 بصمة الإصبع", "dev:biometric_toggle"));
            rows.put(r7);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject voicePanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("🎙️ حالة الصوت", "cmd:voice_status:self"));
            r1.put(btn("🗑️ مسح طابور الصوت", "cmd:voice_purge:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("🎤 حالة التسجيل", "dev:call_rec_status"));
            r2.put(btn("🗑️ مسح التسجيلات", "dev:call_rec_purge"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🧪 اختبار الصوت", "cmd:voice_test:self"));
            r3.put(btn("🧪 اختبار التسجيل", "dev:call_rec_test"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("🔔 مجموعات واتساب", "dev:wa_groups_toggle"));
            rows.put(r4);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject queuePanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("📬 حالة الطابور", "cmd:queue:self"));
            r1.put(btn("🗑️ مسح الطابور", "cmd:purge:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("🧹 تنظيف", "dev:clean"));
            r2.put(btn("🔄 تحديث", "dev:refresh"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🔕 إدارة كتم الإشعارات", "dev:mute_panel"));
            rows.put(r3);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject settingsPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("✏️ تغيير الاسم", "dev:alias"));
            r1.put(btn("ℹ️ معلوماتي", "dev:self_info"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("💾 نسخة احتياطية", "dev:backup"));
            r2.put(btn("♻️ استعادة", "dev:restore"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🙈 إخفاء اللوحة", "dev:hide_panel"));
            rows.put(r3);

            // ✅ أزرار القوائم
            JSONArray r9 = new JSONArray();
            r9.put(btn("✅ القائمة البيضاء", "dev:list_whitelist"));
            r9.put(btn("🚫 القائمة السوداء", "dev:list_blacklist"));
            rows.put(r9);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject toolsPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("📊 حالة", "cmd:status:self"));
            r1.put(btn("📋 السجل", "cmd:journal:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📶 شريحة", "cmd:sim:self"));
            r2.put(btn("🌐 فحص النت", "cmd:net_check:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🔔 نبضة", "cmd:ping:self"));
            r3.put(btn("🔄 تحديث", "dev:refresh"));
            rows.put(r3);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }
	public static JSONObject devicePanel(Context c, String deviceName) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            if (deviceName != null && !deviceName.isEmpty()) {
                JSONArray rInfo = new JSONArray();
                rInfo.put(btn("📱 " + deviceName, "dev:self"));
                rows.put(rInfo);
            }

            JSONArray r0 = new JSONArray();
            r0.put(btn("📱 معلوماتي", "dev:self_info"));
            rows.put(r0);

            JSONArray r1 = new JSONArray();
            r1.put(btn("✏️ تغيير الاسم", "dev:alias"));
            r1.put(btn("🔄 تحديث", "dev:refresh"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("🔙 رجوع", "dev:panel_main"));
            rows.put(r2);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject smsReplyPanel(String number) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            String cleanNum = sanitizeNumber(number);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📞 اتصال", "dev:calls:" + cleanNum));
            r1.put(btn("✉️ رسالة", "dev:replys:" + cleanNum));
            r1.put(btn("🚫 تجاهل", "dev:ignore"));
            rows.put(r1);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject callActionsPanel(String number) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            String cleanNum = sanitizeNumber(number);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📞 اتصال", "dev:calls:" + cleanNum));
            r1.put(btn("✉️ رسالة", "dev:replys:" + cleanNum));
            r1.put(btn("🚫 تجاهل", "dev:ignore"));
            rows.put(r1);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject smsFilterPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            Store st = new Store(c);
            int type = st.getSmsFilterType();
            String dateFrom = st.getSmsFilterDateFrom();
            String dateTo = st.getSmsFilterDateTo();
            String number = st.getSmsFilterNumber();

            JSONArray r0 = new JSONArray();
            r0.put(btn("🔍 فلتر SMS", "dev:ignore"));
            rows.put(r0);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📅 من تاريخ", "dev:sms_set_date_from"));
            r1.put(btn("📅 إلى تاريخ", "dev:sms_set_date_to"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📞 رقم محدد", "dev:sms_set_number"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("📥 واردة فقط", "dev:sms_set_type:1"));
            r3.put(btn("📤 صادرة فقط", "dev:sms_set_type:2"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("📊 الكل (بدون نوع)", "dev:sms_set_type:0"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("🗑️ إلغاء كل الفلاتر", "dev:sms_filter_clear"));
            rows.put(r5);

            JSONArray info = new JSONArray();
            StringBuilder s = new StringBuilder("الحالة: ");
            if (dateFrom.isEmpty() && dateTo.isEmpty() && number.isEmpty() && type == 0) s.append("بدون فلتر");
            else {
                if (!dateFrom.isEmpty()) s.append("من ").append(dateFrom).append(" | ");
                if (!dateTo.isEmpty()) s.append("إلى ").append(dateTo).append(" | ");
                if (!number.isEmpty()) s.append("رقم: ").append(number).append(" | ");
                if (type > 0) s.append("النوع: ").append(type == 1 ? "واردة" : "صادرة");
            }
            info.put(btn("ℹ️ " + s.toString(), "dev:ignore"));
            rows.put(info);

            JSONArray r6 = new JSONArray();
            r6.put(btn("✅ تطبيق الفلتر", "dev:sms_filter_apply"));
            rows.put(r6);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_comm"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject callFilterPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            Store st = new Store(c);
            int type = st.getCallFilterType();
            String dateFrom = st.getCallFilterDateFrom();
            String dateTo = st.getCallFilterDateTo();

            JSONArray r0 = new JSONArray();
            r0.put(btn("🔍 فلتر المكالمات", "dev:ignore"));
            rows.put(r0);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📅 من تاريخ", "dev:call_set_date_from"));
            r1.put(btn("📅 إلى تاريخ", "dev:call_set_date_to"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📥 واردة", "dev:call_set_type:1"));
            r2.put(btn("📤 صادرة", "dev:call_set_type:2"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("❌ فائتة", "dev:call_set_type:3"));
            r3.put(btn("🚫 مرفوضة", "dev:call_set_type:5"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("📊 الكل", "dev:call_set_type:0"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("🗑️ إلغاء كل الفلاتر", "dev:call_filter_clear"));
            rows.put(r5);

            JSONArray info = new JSONArray();
            StringBuilder s = new StringBuilder("الحالة: ");
            if (dateFrom.isEmpty() && dateTo.isEmpty() && type == 0) s.append("بدون فلتر");
            else {
                if (!dateFrom.isEmpty()) s.append("من ").append(dateFrom).append(" | ");
                if (!dateTo.isEmpty()) s.append("إلى ").append(dateTo).append(" | ");
                if (type > 0) {
                    String t = type == 1 ? "واردة" : type == 2 ? "صادرة" : type == 3 ? "فائتة" : "مرفوضة";
                    s.append("النوع: ").append(t);
                }
            }
            info.put(btn("ℹ️ " + s.toString(), "dev:ignore"));
            rows.put(info);

            JSONArray r6 = new JSONArray();
            r6.put(btn("✅ تطبيق الفلتر", "dev:call_filter_apply"));
            rows.put(r6);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_comm"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject mediaFilterPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            Store st = new Store(c);
            long minSize = st.getMediaMinSize();
            long maxSize = st.getMediaMaxSize();
            long dateFrom = st.getMediaDateFrom();
            long dateTo = st.getMediaDateTo();

            JSONArray r0 = new JSONArray();
            r0.put(btn("🔍 فلتر الوسائط", "dev:ignore"));
            rows.put(r0);

            JSONArray r1 = new JSONArray();
            r1.put(btn("📉 حد أدنى", "dev:media_set_min"));
            r1.put(btn("📈 حد أقصى", "dev:media_set_max"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📅 من تاريخ", "dev:media_set_date_from"));
            r2.put(btn("📅 إلى تاريخ", "dev:media_set_date_to"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🗑️ إلغاء كل الفلاتر", "dev:media_filter_clear"));
            rows.put(r3);

            JSONArray info = new JSONArray();
            StringBuilder s = new StringBuilder("الحالة: ");
            if (minSize == 0 && maxSize == 0 && dateFrom == 0 && dateTo == 0) s.append("بدون فلتر");
            else {
                if (minSize > 0) s.append("≥ ").append(formatSize(minSize)).append(" | ");
                if (maxSize > 0) s.append("≤ ").append(formatSize(maxSize)).append(" | ");
                if (dateFrom > 0) s.append("من ").append(formatDate(dateFrom)).append(" | ");
                if (dateTo > 0) s.append("إلى ").append(formatDate(dateTo));
            }
            info.put(btn("ℹ️ " + s.toString(), "dev:ignore"));
            rows.put(info);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_media"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject mutePanel(Context c, int page) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            List<AppInfo> apps = getAllApps(c);
            Map<String, Long> muted = NotifFilter.getAllMuted(c);
            int totalApps = apps.size();
            int totalMuted = muted.size();

            if (totalApps == 0) {
                JSONArray r = new JSONArray();
                r.put(btn("لا توجد تطبيقات", "dev:ignore"));
                rows.put(r);
                JSONArray back = new JSONArray();
                back.put(btn("🔙 رجوع", "dev:panel_queue"));
                rows.put(back);
                m.put("inline_keyboard", rows);
                return m;
            }

            int pageSize = 10;
            int totalPages = (totalApps + pageSize - 1) / pageSize;
            if (page < 0) page = 0;
            if (page >= totalPages) page = totalPages - 1;

            int start = page * pageSize;
            int end = Math.min(start + pageSize, totalApps);

            JSONArray info = new JSONArray();
            info.put(btn("📊 المكتوم: " + totalMuted + " / " + totalApps, "dev:mute_info"));
            rows.put(info);

            for (int i = start; i < end; i++) {
                AppInfo app = apps.get(i);
                boolean isMuted = muted.containsKey(app.pkg);
                String icon = isMuted ? "❌" : "📱";
                String text = icon + " " + app.label;
                String data = isMuted ? "dev:unmute_pkg:" + app.pkg : "dev:pick_pkg:" + app.pkg;
                JSONArray row = new JSONArray();
                row.put(btn(text, data));
                rows.put(row);
            }

            JSONArray nav = new JSONArray();
            if (page > 0) nav.put(btn("◀️ السابق", "dev:mute_page:" + (page - 1)));
            if (page < totalPages - 1) nav.put(btn("▶️ المزيد", "dev:mute_page:" + (page + 1)));
            if (nav.length() > 0) rows.put(nav);

            JSONArray infoRow = new JSONArray();
            infoRow.put(btn("📄 " + (page + 1) + "/" + totalPages, "dev:mute_info"));
            rows.put(infoRow);

            JSONArray back = new JSONArray();
            back.put(btn("🔙 رجوع", "dev:panel_queue"));
            rows.put(back);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject muteDurationPanel(String pkg, String label) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("🕐 ساعة", "dev:do_mute:" + pkg + ":60"));
            r1.put(btn("🕕 6 ساعات", "dev:do_mute:" + pkg + ":360"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("📅 يوم", "dev:do_mute:" + pkg + ":1440"));
            r2.put(btn("📅 أسبوع", "dev:do_mute:" + pkg + ":10080"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("♾️ دائم", "dev:do_mute:" + pkg + ":0"));
            r3.put(btn("🔙 رجوع", "dev:mute_panel"));
            rows.put(r3);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static List<AppInfo> getAllApps(Context c) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        try {
            PackageManager pm = c.getPackageManager();
            List<ApplicationInfo> list = pm.getInstalledApplications(0);
            for (ApplicationInfo app : list) {
                if ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                    if ((app.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) continue;
                }
                if (app.packageName.equals(c.getPackageName())) continue;
                String label = "";
                try { label = String.valueOf(pm.getApplicationLabel(app)); } catch (Exception ignored) {}
                if (label.isEmpty()) label = app.packageName;
                out.add(new AppInfo(app.packageName, label));
            }
            Collections.sort(out, new Comparator<AppInfo>() {
					public int compare(AppInfo a, AppInfo b) { return a.label.compareToIgnoreCase(b.label); }
				});
        } catch (Exception ignored) {}
        return out;
    }

    public static class AppInfo {
        public String pkg;
        public String label;
        public AppInfo(String p, String l) { pkg = p; label = l; }
    }

    public static JSONObject cancelPanel() {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            JSONArray r1 = new JSONArray();
            r1.put(btn("❌ إلغاء", "dev:cancel_pending"));
            rows.put(r1);
            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject waGroupsPanel(Context c) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            boolean isOn = true;
            try { isOn = new Store(c).waGroupsOn(); } catch (Exception ignored) {}
            String text = isOn ? "🔔 إشعارات المجموعات: ✅ مفعّل" : "🔇 إشعارات المجموعات: ❌ معطّل";
            JSONArray r1 = new JSONArray();
            r1.put(btn(text, "dev:wa_groups_toggle"));
            rows.put(r1);
            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject confirmPanel(String yesData, String noData) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            JSONArray r = new JSONArray();
            r.put(btn("✅ تأكيد", yesData));
            r.put(btn("❌ إلغاء", noData));
            rows.put(r);
            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject voiceDurationsPanel() {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("15 ث", "cmd:voice:15:self"));
            r1.put(btn("30 ث", "cmd:voice:30:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("60 ث", "cmd:voice:60:self"));
            r2.put(btn("120 ث", "cmd:voice:120:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("300 ث", "cmd:voice:300:self"));
            r3.put(btn("🔙 رجوع", "dev:panel_media"));
            rows.put(r3);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject videoDurationsPanel() {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("10 ث", "cmd:video:10:self"));
            r1.put(btn("15 ث", "cmd:video:15:self"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("30 ث", "cmd:video:30:self"));
            r2.put(btn("60 ث", "cmd:video:60:self"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("120 ث", "cmd:video:120:self"));
            r3.put(btn("🔙 رجوع", "dev:panel_media"));
            rows.put(r3);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject sweepOptionsPanel(String kind) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            JSONArray r1 = new JSONArray();
            r1.put(btn("5", "cmd:sweep_" + kind + "_5"));
            r1.put(btn("10", "cmd:sweep_" + kind + "_10"));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("20", "cmd:sweep_" + kind + "_20"));
            r2.put(btn("50", "cmd:sweep_" + kind + "_50"));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("100", "cmd:sweep_" + kind + "_100"));
            r3.put(btn("200", "cmd:sweep_" + kind + "_200"));
            rows.put(r3);

            JSONArray r4 = new JSONArray();
            r4.put(btn("500", "cmd:sweep_" + kind + "_500"));
            r4.put(btn("1000", "cmd:sweep_" + kind + "_1000"));
            rows.put(r4);

            JSONArray r5 = new JSONArray();
            r5.put(btn("الكل", "cmd:sweep_" + kind + "_all"));
            r5.put(btn("❌ إلغاء", "dev:panel_media"));
            rows.put(r5);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject notificationPanel(String pkg) {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();

            if (pkg == null || pkg.isEmpty()) {
                JSONArray r0 = new JSONArray();
                r0.put(btn("✅ تم", "dev:ignore"));
                rows.put(r0);
                m.put("inline_keyboard", rows);
                return m;
            }

            JSONArray r1 = new JSONArray();
            r1.put(btn("📋 نسخ", "notif:copy"));
            r1.put(btn("🚫 تجاهل التطبيق", "notif:ignore:" + sanitizePkg(pkg)));
            rows.put(r1);

            JSONArray r2 = new JSONArray();
            r2.put(btn("🔕 كتم ساعة", "notif:mute:60:" + sanitizePkg(pkg)));
            r2.put(btn("🔕 كتم يوم", "notif:mute:1440:" + sanitizePkg(pkg)));
            rows.put(r2);

            JSONArray r3 = new JSONArray();
            r3.put(btn("🔔 إلغاء الكتم", "notif:unmute:" + sanitizePkg(pkg)));
            r3.put(btn("✅ تم", "dev:ignore"));
            rows.put(r3);

            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    private static String sanitizePkg(String pkg) {
        if (pkg == null || pkg.isEmpty()) return "unknown";
        String clean = pkg.replace(":", "_").replace(",", "_").replace("|", "_");
        if (clean.length() > 40) return clean.substring(0, 40);
        return clean;
    }

    private static JSONObject btn(String text, String data) throws Exception {
        JSONObject o = new JSONObject();
        o.put("text", text);
        o.put("callback_data", data);
        return o;
    }

    public static String shortNum(String num) {
        if (num == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < num.length() && sb.length() < 15; i++) {
            char c = num.charAt(i);
            if (Character.isDigit(c) || c == '+') sb.append(c);
        }
        return sb.toString();
    }

    private static String sanitizeNumber(String num) {
        return shortNum(num);
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
        return String.format(java.util.Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0));
    }

    private static String formatDate(long ts) {
        try {
            return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date(ts));
        } catch (Exception e) { return "—"; }
    }

    public static JSONObject compact() {
        try {
            JSONObject m = new JSONObject();
            JSONArray rows = new JSONArray();
            JSONArray r1 = new JSONArray();
            r1.put(btn("🏠 اللوحة الرئيسية", "dev:main"));
            rows.put(r1);
            m.put("inline_keyboard", rows);
            return m;
        } catch (Exception e) { return null; }
    }

    public static JSONObject morePanel() { return compact(); }
    public static JSONObject morePlusPanel() { return compact(); }
    public static JSONObject allPanel() { return compact(); }

    public static JSONObject removePersistent() {
        try {
            JSONObject m = new JSONObject();
            m.put("remove_keyboard", true);
            return m;
        } catch (Exception e) { return null; }
    }
}
