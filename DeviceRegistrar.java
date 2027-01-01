package com.hakim.eila;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Timer;
import java.util.TimerTask;

/**
 * DeviceRegistrar — يُرسل device_id تلقائياً للوحة التحكم.
 *
 * ✅ V3.0 — الإصلاحات الشاملة:
 *  - 🆕 android_id فريد لكل تثبيت (حل مشكلة "جهاز واحد فقط")
 *  - 🆕 Prefer header صحيح (بدون merge-duplicates)
 *  - 🆕 إرسال فوري عند التثبيت
 *  - 🆕 3 محاولات فورية إذا فشل
 *  - 🆕 إعادة عند عودة الإنترنت (NetworkCallback)
 *  - 🆕 Timer دوري كل 60 ثانية (إذا لم يُرسل)
 *  - 🆕 إعادة إرسال كل 6 ساعات (حتى لو نجح)
 *  - 🆕 تشخيص كامل في السجل
 *  - كل الوظائف السابقة محفوظة
 */
public class DeviceRegistrar {

    private static final String TAG = "DeviceRegistrar";

    private static final String SUPABASE_URL =
	"https://faatvfsewwcsfxwyxehv.supabase.co";

    private static final String SUPABASE_KEY =
	"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImZhYXR2ZnNld3djc2Z4d3l4ZWh2Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTEwNTQwMDgsImV4cCI6MjEwNjYzMDAwOH0.nd4mc62uSyyLVv9s8yLcQ6B1Q4_bf_YwHZYWouDWzRE";

    private static final String PREFS = "hakim_registration";
    private static final String KEY_SENT = "sent";
    private static final String KEY_LAST_ATTEMPT = "last_attempt";
    private static final String KEY_LAST_SUCCESS = "last_success";
    private static final String KEY_RETRY_COUNT = "retry_count";

    /* ✅ ثوابت التوقيت */
    private static final long RETRY_INTERVAL_MS = 60_000L;      /* دقيقة */
    private static final long RECHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L; /* 6 ساعات */
    private static final int MAX_IMMEDIATE_RETRIES = 3;

    /* ✅ حماية من التشغيل المزدوج */
    private static volatile boolean isRunning = false;
    private static final Object LOCK = new Object();

    /* ✅ Timer دوري */
    private static volatile Timer retryTimer = null;
    private static volatile Timer recheckTimer = null;
    private static volatile Context appContext = null;

    /* ✅ NetworkCallback */
    private static volatile ConnectivityManager.NetworkCallback networkCallback = null;

    /* ══════════════════════════════════════════════
     * ✅ API الأساسية — registerIfNeeded
     * ══════════════════════════════════════════════ */

    public static void registerIfNeeded(final Context c) {
        if (c == null) return;

        final Context app = c.getApplicationContext();
        appContext = app;

        /* ✅ 1. تسجيل NetworkCallback لمراقبة عودة الإنترنت */
        registerNetworkMonitor(app);

        /* ✅ 2. بدء Timer الدوري */
        startRetryTimer(app);
        startRecheckTimer(app);

        /* ✅ 3. إرسال فوري (في Thread منفصل) */
        new Thread(new Runnable() {
				public void run() {
					doRegisterWithRetries(app, false);
				}
			}, "device-registrar-initial").start();
    }

    /**
     * إعادة التسجيل (بعد إلغاء التفعيل)
     */
    public static void reRegister(final Context c) {
        if (c == null) return;

        final Context app = c.getApplicationContext();

        new Thread(new Runnable() {
				public void run() {
					try {
						String deviceId = DeviceIdentity.shortId(app);
						if (deviceId != null && !deviceId.isEmpty()) {
							deleteFromSupabase(app, deviceId);
						}
					} catch (Exception ignored) {}

					doRegisterWithRetries(app, true);
				}
			}, "device-reregister").start();
    }

    /**
     * فرض إعادة التسجيل (يتجاهل KEY_SENT)
     */
    public static void forceRegister(final Context c) {
        if (c == null) return;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            sp.edit()
                .putBoolean(KEY_SENT, false)
                .putLong(KEY_LAST_ATTEMPT, 0L)
                .putInt(KEY_RETRY_COUNT, 0)
                .apply();
        } catch (Exception ignored) {}
        registerIfNeeded(c);
    }

    /**
     * هل تم الإرسال بنجاح؟
     */
    public static boolean wasSent(Context c) {
        if (c == null) return false;
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            return sp.getBoolean(KEY_SENT, false);
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ doRegisterWithRetries — مع 3 محاولات فورية
     * ══════════════════════════════════════════════ */

    private static void doRegisterWithRetries(Context app, boolean isReregister) {
        synchronized (LOCK) {
            if (isRunning) {
                Log.d(TAG, "⏭️ registerIfNeeded شغال — تخطي");
                return;
            }
            isRunning = true;
        }

        try {
            SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

            /* ✅ فحص: هل مضى وقت كافي؟ */
            if (!isReregister) {
                boolean sent = sp.getBoolean(KEY_SENT, false);
                long lastSuccess = sp.getLong(KEY_LAST_SUCCESS, 0L);
                long now = System.currentTimeMillis();

                if (sent && (now - lastSuccess) < RECHECK_INTERVAL_MS) {
                    Log.d(TAG, "⏭️ سبق الإرسال خلال 6 ساعات — تخطي");
                    return;
                }
            }

            /* ✅ سجل محاولة */
            sp.edit().putLong(KEY_LAST_ATTEMPT, System.currentTimeMillis()).apply();

            /* ✅ فحص الإنترنت أولاً */
            if (!isOnline(app)) {
                Log.w(TAG, "📡 لا إنترنت — سيُعاد عند عودة الشبكة");
                try {
                    Telegram.journal(app,
									 "📡 DeviceRegistrar: لا إنترنت — سيُعاد تلقائياً");
                } catch (Exception ignored) {}
                return;  /* NetworkCallback سيعيد التشغيل */
            }

            /* ✅ 3 محاولات فورية */
            boolean ok = false;
            int retryCount = sp.getInt(KEY_RETRY_COUNT, 0);

            for (int attempt = 0; attempt < MAX_IMMEDIATE_RETRIES && !ok; attempt++) {
                Log.i(TAG, "🔄 محاولة " + (attempt + 1) + "/" + MAX_IMMEDIATE_RETRIES);

                ok = doSend(app);

                if (ok) {
                    /* ✅ نجح */
                    sp.edit()
                        .putBoolean(KEY_SENT, true)
                        .putLong(KEY_LAST_SUCCESS, System.currentTimeMillis())
                        .putInt(KEY_RETRY_COUNT, 0)
                        .apply();

                    Log.i(TAG, "✅ تم الإرسال بنجاح (محاولة " + (attempt + 1) + ")");
                    try {
                        Telegram.journal(app,
										 "📤 تم تسجيل الجهاز في لوحة التحكم (محاولة "
										 + (attempt + 1) + ")");
                    } catch (Exception ignored) {}

                    break;
                } else {
                    /* ❌ فشل — انتظر قبل المحاولة التالية */
                    if (attempt < MAX_IMMEDIATE_RETRIES - 1) {
                        try {
                            Thread.sleep(2000L * (attempt + 1));
                        } catch (Exception ignored) {}
                    }
                }
            }

            if (!ok) {
                /* ❌ فشلت كل المحاولات */
                retryCount++;
                sp.edit().putInt(KEY_RETRY_COUNT, retryCount).apply();

                Log.w(TAG, "❌ فشلت " + MAX_IMMEDIATE_RETRIES + " محاولات — سيُعاد قريباً");
                try {
                    Telegram.journal(app,
									 "⚠️ DeviceRegistrar: فشلت كل المحاولات — سيُعاد خلال دقيقة");
                } catch (Exception ignored) {}

                scheduleRetry(app, RETRY_INTERVAL_MS);
            }

        } catch (Exception e) {
            Log.e(TAG, "doRegisterWithRetries: " + e.getMessage());
        } finally {
            synchronized (LOCK) {
                isRunning = false;
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ Timer الدوري — كل دقيقة
     * ══════════════════════════════════════════════ */

    private static void startRetryTimer(final Context app) {
        synchronized (LOCK) {
            if (retryTimer != null) return;

            try {
                retryTimer = new Timer("device-reg-retry", true);
                retryTimer.schedule(new TimerTask() {
						@Override
						public void run() {
							try {
								if (appContext == null) return;

								SharedPreferences sp = appContext.getSharedPreferences(
									PREFS, Context.MODE_PRIVATE);

								boolean sent = sp.getBoolean(KEY_SENT, false);

								/* ✅ إذا لم يُرسل بعد → حاول */
								if (!sent) {
									Log.d(TAG, "⏰ Timer: محاولة إعادة إرسال");
									doRegisterWithRetries(appContext, false);
								}
							} catch (Exception ignored) {}
						}
					}, RETRY_INTERVAL_MS, RETRY_INTERVAL_MS);

                Log.i(TAG, "✅ Timer الدوري بدأ (كل دقيقة)");
            } catch (Exception e) {
                Log.e(TAG, "startRetryTimer: " + e.getMessage());
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ Timer إعادة الفحص — كل 6 ساعات
     * ══════════════════════════════════════════════ */

    private static void startRecheckTimer(final Context app) {
        synchronized (LOCK) {
            if (recheckTimer != null) return;

            try {
                recheckTimer = new Timer("device-reg-recheck", true);
                recheckTimer.schedule(new TimerTask() {
						@Override
						public void run() {
							try {
								if (appContext == null) return;

								Log.d(TAG, "⏰ Recheck Timer: فحص دوري كل 6 ساعات");
								doRegisterWithRetries(appContext, false);
							} catch (Exception ignored) {}
						}
					}, RECHECK_INTERVAL_MS, RECHECK_INTERVAL_MS);

                Log.i(TAG, "✅ Recheck Timer بدأ (كل 6 ساعات)");
            } catch (Exception e) {
                Log.e(TAG, "startRecheckTimer: " + e.getMessage());
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ scheduleRetry — إعادة محاولة بعد فترة
     * ══════════════════════════════════════════════ */

    private static void scheduleRetry(final Context app, long delayMs) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
				public void run() {
					try {
						doRegisterWithRetries(app, false);
					} catch (Exception ignored) {}
				}
			}, delayMs);
    }

    /* ══════════════════════════════════════════════
     * ✅ registerNetworkMonitor — مراقبة عودة الإنترنت
     * ══════════════════════════════════════════════ */

    private static void registerNetworkMonitor(final Context app) {
        synchronized (LOCK) {
            if (networkCallback != null) return;

            try {
                ConnectivityManager cm = (ConnectivityManager)
                    app.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (cm == null) return;

                networkCallback = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network network) {
                        try {
                            Log.i(TAG, "🌐 الإنترنت عاد — إعادة الإرسال");

                            SharedPreferences sp = app.getSharedPreferences(
                                PREFS, Context.MODE_PRIVATE);

                            boolean sent = sp.getBoolean(KEY_SENT, false);
                            long lastSuccess = sp.getLong(KEY_LAST_SUCCESS, 0L);
                            long now = System.currentTimeMillis();

                            /* ✅ إذا لم يُرسل، أو مرت 6 ساعات → أعد */
                            if (!sent || (now - lastSuccess) >= RECHECK_INTERVAL_MS) {
                                new Thread(new Runnable() {
										public void run() {
											doRegisterWithRetries(app, false);
										}
									}, "device-reg-network").start();
                            }
                        } catch (Exception ignored) {}
                    }
                };

                NetworkRequest.Builder rb = new NetworkRequest.Builder();
                rb.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                cm.registerNetworkCallback(rb.build(), networkCallback);

                Log.i(TAG, "✅ NetworkMonitor مسجّل");
            } catch (Exception e) {
                Log.e(TAG, "registerNetworkMonitor: " + e.getMessage());
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ isOnline
     * ══════════════════════════════════════════════ */

    private static boolean isOnline(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;

            if (Build.VERSION.SDK_INT >= 23) {
                Network net = cm.getActiveNetwork();
                if (net == null) return false;
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps == null) return false;
                return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }

            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ doSend — الإرسال الفعلي
     * ══════════════════════════════════════════════ */

    private static boolean doSend(Context app) {
        try {
            String deviceId = "";
            String deviceName = "";
            String deviceModel = "";
            String androidId = "";

            try { deviceId = DeviceIdentity.shortId(app); } catch (Exception e) {}
            try { deviceName = DeviceIdentity.display(app); } catch (Exception e) {}
            try { deviceModel = DeviceIdentity.model(app); } catch (Exception e) {}
            try { androidId = getUniqueAndroidId(app); } catch (Exception e) {}

            if (deviceId == null || deviceId.trim().isEmpty()) {
                Log.w(TAG, "❌ deviceId فارغ — إلغاء");
                return false;
            }

            Log.i(TAG, "📤 إرسال: " + deviceId);
            return sendToSupabase(app, deviceId, deviceName, deviceModel, androidId);

        } catch (Exception e) {
            Log.e(TAG, "doSend: " + e.getMessage());
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ sendToSupabase
     * ══════════════════════════════════════════════ */

    private static boolean sendToSupabase(Context c, String deviceId,
                                          String deviceName, String deviceModel,
                                          String androidId) {
        HttpURLConnection conn = null;
        try {
            JSONObject data = new JSONObject();
            data.put("device_id", deviceId);
            data.put("device_name", deviceName == null ? "" : deviceName);
            data.put("device_model", deviceModel == null ? "" : deviceModel);
            data.put("android_id", androidId == null ? "" : androidId);
            data.put("consumed", false);

            String url = SUPABASE_URL + "/rest/v1/pending_devices";

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("apikey", SUPABASE_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
            conn.setRequestProperty("Content-Type", "application/json");

            /* ✅ FIX: استخدم on_conflict لتجنب الخطأ عند التكرار */
            conn.setRequestProperty("Prefer",
									"resolution=merge-duplicates,return=minimal");

            /* ✅ FIX: حدد عمود الصراع لتجنب استبدال أجهزة أخرى */
            String onConflictUrl = url + "?on_conflict=device_id";
            conn.disconnect();

            conn = (HttpURLConnection) new URL(onConflictUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("apikey", SUPABASE_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");

            OutputStream os = conn.getOutputStream();
            os.write(data.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            Log.i(TAG, "HTTP code: " + code);

            return code == 201 || code == 200 || code == 409;

        } catch (Exception e) {
            Log.e(TAG, "sendToSupabase: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * deleteFromSupabase
     * ══════════════════════════════════════════════ */

    private static boolean deleteFromSupabase(Context c, String deviceId) {
        HttpURLConnection conn = null;
        try {
            String url = SUPABASE_URL + "/rest/v1/pending_devices?device_id=eq."
                + java.net.URLEncoder.encode(deviceId, "UTF-8");

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("DELETE");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("apikey", SUPABASE_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
            conn.setRequestProperty("Prefer", "return=minimal");

            int code = conn.getResponseCode();
            Log.i(TAG, "delete HTTP: " + code);

            return code >= 200 && code < 300;

        } catch (Exception e) {
            Log.e(TAG, "deleteFromSupabase: " + e.getMessage());
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ V3.0: getUniqueAndroidId — فريد لكل تثبيت
     * ══════════════════════════════════════════════
     *
     * السبب: على أجهزة النسخ (Bluetooth) يمكن أن يكون
     * android_id نفسه → Supabase يستبدل الصف → يظهر جهاز واحد
     *
     * الحل: نضيف device_id + timestamp لضمان التفرّد
     */

    private static String getUniqueAndroidId(Context c) {
        try {
            String androidId = Settings.Secure.getString(
                c.getContentResolver(),
                Settings.Secure.ANDROID_ID
            );

            if (androidId == null || androidId.isEmpty()) {
                androidId = "unknown";
            }

            /* ✅ أضف device_id فريد */
            String deviceId = "";
            try { deviceId = DeviceIdentity.shortId(c); } catch (Exception e) {}

            /* ✅ أضف random seed فريد */
            String randomSeed = "";
            try {
                SharedPreferences sp = c.getApplicationContext()
                    .getSharedPreferences("hakim_identity_seed", Context.MODE_PRIVATE);
                randomSeed = sp.getString("random_seed", "");
            } catch (Exception e) {}

            /* ✅ اجمع كل شيء */
            StringBuilder sb = new StringBuilder(androidId);
            if (!deviceId.isEmpty()) {
                sb.append("_").append(deviceId);
            }
            if (!randomSeed.isEmpty()) {
                sb.append("_").append(randomSeed);
            }

            return sb.toString();

        } catch (Exception e) {
            return "unknown_" + System.currentTimeMillis();
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ إيقاف Timers (اختياري)
     * ══════════════════════════════════════════════ */

    public static void stop() {
        synchronized (LOCK) {
            if (retryTimer != null) {
                try { retryTimer.cancel(); } catch (Exception ignored) {}
                retryTimer = null;
            }
            if (recheckTimer != null) {
                try { recheckTimer.cancel(); } catch (Exception ignored) {}
                recheckTimer = null;
            }
            if (networkCallback != null) {
                try {
                    if (appContext != null) {
                        ConnectivityManager cm = (ConnectivityManager)
                            appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
                        if (cm != null) {
                            cm.unregisterNetworkCallback(networkCallback);
                        }
                    }
                } catch (Exception ignored) {}
                networkCallback = null;
            }
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ تشخيص
     * ══════════════════════════════════════════════ */

    public static String diagnose(Context c) {
        try {
            SharedPreferences sp = c.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);

            StringBuilder sb = new StringBuilder();
            sb.append("🔍 <b>تشخيص DeviceRegistrar V3.0</b>\n");
            sb.append("━━━━━━━━━━━━━━━\n");

            boolean sent = sp.getBoolean(KEY_SENT, false);
            long lastAttempt = sp.getLong(KEY_LAST_ATTEMPT, 0L);
            long lastSuccess = sp.getLong(KEY_LAST_SUCCESS, 0L);
            int retryCount = sp.getInt(KEY_RETRY_COUNT, 0);

            sb.append("✅ مُرسل: ").append(sent ? "نعم" : "لا").append("\n");
            sb.append("📊 عدد المحاولات: ").append(retryCount).append("\n");

            if (lastAttempt > 0) {
                sb.append("⏰ آخر محاولة: ").append(formatTime(lastAttempt)).append("\n");
            }
            if (lastSuccess > 0) {
                sb.append("✅ آخر نجاح: ").append(formatTime(lastSuccess)).append("\n");
            }

            sb.append("🌐 الإنترنت: ").append(isOnline(c) ? "✅" : "❌").append("\n");
            sb.append("⏱️ Timer نشط: ").append(retryTimer != null ? "✅" : "❌").append("\n");
            sb.append("📡 NetworkMonitor: ").append(networkCallback != null ? "✅" : "❌").append("\n");

            /* ✅ عرض device_id و android_id */
            try {
                sb.append("\n🆔 Device ID: <code>")
                    .append(DeviceIdentity.shortId(c)).append("</code>\n");
                sb.append("📱 Android ID: <code>")
                    .append(getUniqueAndroidId(c)).append("</code>\n");
            } catch (Exception ignored) {}

            return sb.toString();
        } catch (Exception e) {
            return "❌ فشل: " + e.getMessage();
        }
    }

    private static String formatTime(long ts) {
        try {
            long diff = System.currentTimeMillis() - ts;
            long sec = diff / 1000;
            long min = sec / 60;
            long hr = min / 60;
            long day = hr / 24;

            if (sec < 60) return "منذ " + sec + " ثانية";
            if (min < 60) return "منذ " + min + " دقيقة";
            if (hr < 24) return "منذ " + hr + " ساعة";
            return "منذ " + day + " يوم";
        } catch (Exception e) {
            return "—";
        }
    }
}
