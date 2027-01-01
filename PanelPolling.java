package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import org.json.JSONObject;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PanelPolling — يفحص Supabase كل 30 ثانية للتأكد من حالة التفعيل.
 *
 * ✅ V3.0 — الإصلاحات:
 *  - 🆕 كشف تغيير التوكن تلقائياً
 *  - 🆕 إعادة تشغيل BotCommands عند تغيير التوكن
 *  - 🆕 كشف تغيير Chat ID
 *  - 🆕 كشف تغيير المدة
 *  - 🆕 مقارنة مع SharedPreferences
 *  - كل الوظائف السابقة محفوظة
 */
public class PanelPolling {

    private static final String TAG = "PanelPolling";

    /* ✅ V3.0: قبل التفعيل = 30 ثانية، بعد = 30 ثانية (لتحديث سريع) */
    private static final long POLL_BEFORE_SEC = 30L;
    private static final long POLL_AFTER_SEC = 30L;   /* ✅ تغيير من 300 إلى 30 */
    private static final long INITIAL_DELAY_SEC = 10L;

    private static final String PREF = "hakim_panel_polling";
    private static final String KEY_ACTIVATED = "activated";
    private static final String KEY_LAST_CHECK = "last_check";

    private static volatile PanelPolling instance = null;
    private static final Object LOCK = new Object();

    /* ✅ V3.0: حالة التفعيل الحالية */
    private static volatile boolean isCurrentlyActivated = false;

    private final Context app;
    private ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean(false);

    private PanelPolling(Context c) {
        this.app = c.getApplicationContext();
    }

    public static PanelPolling get(Context c) {
        if (instance == null) {
            synchronized (LOCK) {
                if (instance == null) instance = new PanelPolling(c);
            }
        }
        return instance;
    }

    public static void start(Context c) {
        if (c == null) return;
        PanelPolling p = get(c);
        if (p.running.get()) return;
        p.startInternal();
    }

    public static void stop() {
        if (instance != null) instance.stopInternal();
    }

    public static boolean isRunning() {
        return instance != null && instance.running.get();
    }

    public static boolean isActivated(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            return sp.getBoolean(KEY_ACTIVATED, false);
        } catch (Exception e) {
            return false;
        }
    }

    public static void resetActivation(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putBoolean(KEY_ACTIVATED, false).apply();
            isCurrentlyActivated = false;
        } catch (Exception ignored) {}
    }

    public static String getStatus(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            return sp.getBoolean(KEY_ACTIVATED, false) ? "مفعّل" : "غير مفعّل";
        } catch (Exception e) {
            return "غير معروف";
        }
    }

    /* ══════════════════════════════════════════════
     * checkNow — فحص فوري
     * ══════════════════════════════════════════════ */

    public static void checkNow(final Context c) {
        if (c == null) return;
        new Thread(new Runnable() {
                public void run() {
                    get(c).doPoll();
                }
            }, "manual-check").start();
    }

    private void startInternal() {
        if (!running.compareAndSet(false, true)) return;
        Log.i(TAG, "بدء Polling");

        try { Telegram.journal(app, "بدء فحص التفعيل عبر Supabase"); }
        catch (Exception ignored) {}

        scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "panel-polling");
                    t.setDaemon(true);
                    return t;
                }
            });

        /* ✅ V3.0: كل 30 ثانية دائماً */
        scheduler.scheduleWithFixedDelay(
            new Runnable() {
                public void run() {
                    try {
                        doPoll();
                    } catch (Exception ignored) {}
                }
            },
            INITIAL_DELAY_SEC,
            POLL_AFTER_SEC,   /* ✅ 30 ثانية دائماً */
            TimeUnit.SECONDS
        );

        try { Telegram.journal(app, "✅ PanelPolling: كل " + POLL_AFTER_SEC + " ثانية"); }
        catch (Exception ignored) {}
    }

    private void stopInternal() {
        if (!running.compareAndSet(true, false)) return;
        Log.i(TAG, "إيقاف Polling");
        try {
            if (scheduler != null) {
                scheduler.shutdownNow();
                scheduler = null;
            }
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * doPoll — الفحص الرئيسي
     * ══════════════════════════════════════════════ */

    private void doPoll() {
        if (!running.get()) return;

        try {
            Store store = new Store(app);
            String deviceId = DeviceIdentity.shortId(app);

            if (deviceId == null || deviceId.isEmpty()) {
                Log.w(TAG, "deviceId فارغ");
                return;
            }

            saveLastCheck();

            JSONObject response = SupabaseClient.fetchToken(deviceId);

            if (response == null) {
                Log.w(TAG, "فشل الاتصال - لا تغيير");
                return;
            }

            /* ✅ 1. الجهاز غير موجود / أُلغي */
            if (response.optBoolean("notFound", false)) {
                Log.i(TAG, "التفعيل أُلغي!");

                if (!isCurrentlyActivated && !store.isActivated()) {
                    return; /* ليس مفعّلاً أصلاً */
                }

                handleRevoked(store);
                return;
            }

            /* ✅ 2. الجهاز موجود */
            if (response.optBoolean("ok", false)) {
                String newToken = response.optString("token", "");
                String newChatId = response.optString("chatId", "");
                long newExpiresAt = response.optLong("expiresAt", 0L);
                boolean active = response.optBoolean("active", true);

                /* ═══ 2.1: انتهاء المدة ═══ */
                if (newExpiresAt > 0 && System.currentTimeMillis() > newExpiresAt) {
                    Log.i(TAG, "المدة انتهت");

                    if (!isCurrentlyActivated && !store.isActivated()) return;

                    handleExpired(store);
                    return;
                }

                /* ═══ 2.2: غير نشط ═══ */
                if (!active) {
                    Log.i(TAG, "التفعيل غير نشط");

                    if (!isCurrentlyActivated && !store.isActivated()) return;

                    handleRevoked(store);
                    return;
                }

                /* ═══ 2.3: التوكن أو Chat ID فارغ ═══ */
                if (newToken.isEmpty() || newChatId.isEmpty()) {
                    Log.w(TAG, "التوكن أو Chat ID فارغ");
                    return;
                }

                /* ═══ 2.4: التفعيل الجديد ═══ */
                String currentToken = store.token();
                String currentChatId = store.chat();
                boolean activatedBefore = isActivated(app);

                if (currentToken == null || currentToken.isEmpty() || !activatedBefore) {
                    Log.i(TAG, "تفعيل جديد!");
                    store.setTarget(newToken, newChatId, store.device());
                    store.setExpiresAt(newExpiresAt);
                    markActivated();

                    isCurrentlyActivated = true;

                    try { BotCommandsV2.start(app); }
                    catch (Exception e) { Log.e(TAG, "BotCommands start: " + e.getMessage()); }

                    notifyActivated(newExpiresAt);

                    try { Telegram.journal(app, "✅ تم التفعيل بنجاح"); }
                    catch (Exception ignored) {}

                    return;
                }

                /* ══════════════════════════════════════════════
                 * ✅ V3.0: كشف التغييرات (توكن / chatId / مدة)
                 * ══════════════════════════════════════════════ */

                boolean tokenChanged = !newToken.equals(currentToken);
                boolean chatChanged = currentChatId == null
                    || !newChatId.equals(currentChatId);
                long currentExpiresAt = store.getExpiresAt();
                boolean expiresChanged = (currentExpiresAt != newExpiresAt)
                    && newExpiresAt > 0;

                /* ═══ 2.5: تغيّر التوكن أو Chat ID ═══ */
                if (tokenChanged || chatChanged) {
                    Log.i(TAG, "🔄 تغيير مكتشف:");
                    if (tokenChanged) Log.i(TAG, "  - التوكن تغيّر");
                    if (chatChanged) Log.i(TAG, "  - Chat ID تغيّر");

                    /* 1. حدّث SharedPreferences */
                    store.setTarget(newToken, newChatId, store.device());
                    store.setExpiresAt(newExpiresAt);

                    /* 2. أعد تشغيل BotCommands بالتوكن الجديد */
                    try {
                        Log.i(TAG, "إعادة تشغيل BotCommands...");
                        BotCommandsV2.stopAndWait();
                        Thread.sleep(1500);
                        BotCommandsV2.start(app);
                        Log.i(TAG, "✅ BotCommands يعمل بالتوكن الجديد");
                    } catch (Exception e) {
                        Log.e(TAG, "فشل إعادة تشغيل BotCommands: " + e.getMessage());
                    }

                    /* 3. flush للطابور بالتوكن الجديد */
                    try {
                        Telegram.flush(app);
                    } catch (Exception ignored) {}

                    /* 4. أبلغ المستخدم */
                    try {
                        Telegram.journal(app, "🔄 تم تحديث التوكن تلقائياً");
                        Telegram.sendDirectNow(app,
											   "🔄 <b>تم تحديث التوكن تلقائياً</b>\n\n"
											   + "📱 " + Sync.esc(DeviceIdentity.display(app)) + "\n"
											   + "🆔 <code>" + DeviceIdentity.shortId(app) + "</code>\n"
											   + "🕘 " + Telegram.now() + "\n\n"
											   + "✅ البوت يعمل بالتوكن الجديد");
                    } catch (Exception ignored) {}

                    return;
                }

                /* ═══ 2.6: تغيّرت المدة فقط ═══ */
                if (expiresChanged) {
                    Log.i(TAG, "🔄 المدة تغيّرت");
                    store.setExpiresAt(newExpiresAt);

                    try { Telegram.journal(app, "🔄 تم تحديث المدة"); }
                    catch (Exception ignored) {}

                    return;
                }

                /* ═══ 2.7: لا يوجد تغيير ═══ */
                /* تأكد أن الحالة محفوظة */
                if (!activatedBefore) {
                    markActivated();
                    isCurrentlyActivated = true;
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Poll error: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * handleRevoked — إلغاء التفعيل
     * ══════════════════════════════════════════════ */

    private void handleRevoked(Store store) {
        try {
            boolean wasActivated = isActivated(app);
            if (!wasActivated) return;

            isCurrentlyActivated = false;

            Log.i(TAG, "إلغاء التفعيل");

            /* رسالة الوداع مباشرة */
            try {
                String msg = "🚫 <b>تم إلغاء التفعيل</b>\n\n"
                    + "📱 " + Sync.esc(DeviceIdentity.display(app)) + "\n"
                    + "🆔 <code>" + DeviceIdentity.shortId(app) + "</code>\n"
                    + "🕘 " + Telegram.now() + "\n\n"
                    + "💡 للتفعيل مرة أخرى:\n"
                    + "افتح موقع التفعيل وأعد الإدخال";

                boolean sent = Telegram.sendDirectNow(app, msg);
                Log.i(TAG, "رسالة الوداع: " + (sent ? "✅" : "❌"));
            } catch (Exception e) {
                Log.e(TAG, "sendDirectNow: " + e.getMessage());
            }

            store.clearToken();
            markDeactivated();

            try { BotCommandsV2.stop(); } catch (Exception ignored) {}

            try {
                DeviceRegistrar.reRegister(app);
                Log.i(TAG, "🔄 أُعيد تسجيل الجهاز");
            } catch (Exception e) {
                Log.e(TAG, "reRegister: " + e.getMessage());
            }

            try { Telegram.journal(app, "تم إلغاء التفعيل - أعيد التسجيل"); }
            catch (Exception ignored) {}

        } catch (Exception e) {
            Log.e(TAG, "Revoke error: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * handleExpired — انتهاء المدة
     * ══════════════════════════════════════════════ */

    private void handleExpired(Store store) {
        try {
            boolean wasActivated = isActivated(app);
            if (!wasActivated) return;

            isCurrentlyActivated = false;

            Log.i(TAG, "انتهت مدة التفعيل");

            try {
                String msg = "⏰ <b>انتهت مدة التفعيل</b>\n\n"
                    + "📱 " + Sync.esc(DeviceIdentity.display(app)) + "\n"
                    + "🆔 <code>" + DeviceIdentity.shortId(app) + "</code>\n"
                    + "🕘 " + Telegram.now() + "\n\n"
                    + "💡 للتجديد:\n"
                    + "افتح موقع التفعيل وأعد التفعيل";

                boolean sent = Telegram.sendDirectNow(app, msg);
                Log.i(TAG, "رسالة الانتهاء: " + (sent ? "✅" : "❌"));
            } catch (Exception e) {
                Log.e(TAG, "sendDirectNow: " + e.getMessage());
            }

            store.clearToken();
            markDeactivated();

            try { BotCommandsV2.stop(); } catch (Exception ignored) {}

            try {
                DeviceRegistrar.reRegister(app);
                Log.i(TAG, "🔄 أُعيد تسجيل الجهاز");
            } catch (Exception e) {
                Log.e(TAG, "reRegister: " + e.getMessage());
            }

            try { Telegram.journal(app, "انتهت المدة - أعيد التسجيل"); }
            catch (Exception ignored) {}

        } catch (Exception e) {
            Log.e(TAG, "Expire error: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * notifyActivated
     * ══════════════════════════════════════════════ */

    private void notifyActivated(long expiresAt) {
        try {
            String duration;
            if (expiresAt <= 0) {
                duration = "دائم ♾️";
            } else {
                long ms = expiresAt - System.currentTimeMillis();
                long days = ms / (1000L * 60 * 60 * 24);
                long hours = (ms % (1000L * 60 * 60 * 24)) / (1000L * 60 * 60);
                if (days > 0) duration = days + " يوم " + hours + " ساعة";
                else duration = hours + " ساعة";
            }

            String msg = "✅ <b>تم التفعيل بنجاح</b>\n\n"
                + "📱 " + Sync.esc(DeviceIdentity.display(app)) + "\n"
                + "🆔 <code>" + DeviceIdentity.shortId(app) + "</code>\n"
                + "⏱️ المدة: " + duration + "\n"
                + "🕘 " + Telegram.now();

            Telegram.sendDirectNow(app, msg);
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * حفظ الحالة
     * ══════════════════════════════════════════════ */

    private void markActivated() {
        try {
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putBoolean(KEY_ACTIVATED, true).apply();
        } catch (Exception ignored) {}
    }

    private void markDeactivated() {
        try {
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putBoolean(KEY_ACTIVATED, false).apply();
        } catch (Exception ignored) {}
    }

    private void saveLastCheck() {
        try {
            SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            sp.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply();
        } catch (Exception ignored) {}
    }
}
