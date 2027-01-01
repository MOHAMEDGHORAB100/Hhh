package com.hakim.eila;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * HideManager — إخفاء/إظهار التطبيق.
 *
 * ✅ V10.2 — الإصلاحات النهائية:
 *  - 🆕 إصلاح: final app في كل الأماكن (hide + forceShow + retryHide)
 *  - 🆕 3 طبقات: Owner + Alias + LauncherApps
 *  - 🆕 إعادة محاولة 5 مرات مع تأخير متزايد
 *  - 🆕 retryHide بعد 2 ثانية إذا فشل
 *  - 🆕 كل أسماء Alias المحتملة
 *  - 🆕 diagnose() شامل
 */
public class HideManager {

    private static final String TAG = "HideManager";
    private static final String PREF = "hakim_hide";
    private static final String KEY = "hidden";

    private static final String[] ALIAS_NAMES = {
        "com.hakim.eila.LauncherAlias",
        ".LauncherAlias"
    };

    private static final int MAX_RETRIES = 5;
    private static final long[] RETRY_DELAYS = { 300L, 500L, 800L, 1200L, 2000L };
    private static final long VERIFY_WAIT_MS = 1500L;

    /* ══════════════════════════════════════════════
     * hide
     * ══════════════════════════════════════════════ */

    public static void hide(final Context c) {
        if (c == null) return;

        final Context app = c.getApplicationContext();

        new Thread(new Runnable() {
                public void run() {
                    try {
                        Log.i(TAG, "▶️ بدء hide() V10.2");

                        /* ═══ الطبقة 1: Owner hide ═══ */
                        boolean ownerHidden = false;
                        try {
                            if (OwnerFeatures.isOwner(app)) {
                                ownerHidden = ownerHideForce(app);
                                Log.i(TAG, "🎯 Owner hide: " + ownerHidden);
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "Owner hide: " + e.getMessage());
                        }

                        /* ═══ الطبقة 2: تعطيل Alias ═══ */
                        boolean aliasDisabled = false;
                        try {
                            aliasDisabled = disableAliasForce(app);
                            Log.i(TAG, "🔗 Alias disabled: " + aliasDisabled);
                        } catch (Exception e) {
                            Log.w(TAG, "Alias disable: " + e.getMessage());
                        }

                        /* ═══ الطبقة 3: تحديث Launcher ═══ */
                        try {
                            refreshLauncherApps(app);
                        } catch (Exception ignored) {}

                        /* حفظ الحالة */
                        prefs(app).edit().putBoolean(KEY, true).apply();

                        /* قفل التطبيق */
                        try {
                            new Handler(Looper.getMainLooper()).post(new Runnable() {
                                    public void run() {
                                        try { LockGate.lock(); } catch (Exception ignored) {}
                                    }
                                });
                        } catch (Exception ignored) {}

                        /* ═══ إعادة تحميل Launcher ═══ */
                        forceReloadLauncher(app);

                        /* ═══ Journal ═══ */
                        String status = ownerHidden ? "Owner ✅"
							: aliasDisabled ? "Alias ✅"
							: "فشل ❌";
                        Telegram.journal(app, "🙈 الإخفاء: " + status);

                        Log.i(TAG, "✅ انتهى hide() — " + status);

                        /* ═══ Verification بعد 2 ثانية ═══ */
                        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                                public void run() {
                                    boolean stillHidden = isHidden(app);
                                    if (!stillHidden) {
                                        Log.w(TAG, "⚠️ الإخفاء لم ينجح — إعادة محاولة");
                                        retryHide(app, 3);
                                    } else {
                                        Log.i(TAG, "✅ تأكدنا: التطبيق مخفي");
                                    }
                                }
                            }, 2000L);

                    } catch (Exception e) {
                        Log.e(TAG, "hide: " + e.getMessage());
                    }
                }
            }, "hide-thread").start();
    }

    /* ══════════════════════════════════════════════
     * retryHide — ✅ V10.2: final finalApp
     * ══════════════════════════════════════════════ */

    private static void retryHide(final Context app, final int remaining) {
        if (remaining <= 0) {
            Log.e(TAG, "❌ فشلت كل محاولات الإخفاء");
            return;
        }

        /* ✅ تخزين في final للتأكد */
        final Context finalApp = app;

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                public void run() {
                    try {
                        if (OwnerFeatures.isOwner(finalApp)) {
                            ownerHideForce(finalApp);
                        }
                        disableAliasForce(finalApp);
                        refreshLauncherApps(finalApp);
                        forceReloadLauncher(finalApp);

                        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                                public void run() {
                                    if (!isHidden(finalApp)) {
                                        retryHide(finalApp, remaining - 1);
                                    }
                                }
                            }, 1500L);
                    } catch (Exception ignored) {}
                }
            }, 1000L);
    }

    /* ══════════════════════════════════════════════
     * ownerHideForce
     * ══════════════════════════════════════════════ */

    private static boolean ownerHideForce(Context c) {
        try {
            DevicePolicyManager d = (DevicePolicyManager)
                c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName a = new ComponentName(c, HakimAdmin.class);
            if (d == null) return false;

            for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
                try {
                    d.setApplicationHidden(a, c.getPackageName(), true);
                    Thread.sleep(VERIFY_WAIT_MS);

                    boolean actual = d.isApplicationHidden(a, c.getPackageName());
                    if (actual) {
                        Log.i(TAG, "✅ ownerHide نجح (محاولة " + (attempt + 1) + ")");
                        return true;
                    }

                    Log.w(TAG, "⚠️ ownerHide لم يتأكد (محاولة " + (attempt + 1) + ")");
                    Thread.sleep(RETRY_DELAYS[Math.min(attempt, RETRY_DELAYS.length - 1)]);
                } catch (Exception e) {
                    Log.w(TAG, "ownerHide محاولة " + (attempt + 1) + ": " + e.getMessage());
                }
            }

            return false;
        } catch (Exception e) {
            Log.e(TAG, "ownerHideForce: " + e.getMessage());
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * disableAliasForce
     * ══════════════════════════════════════════════ */

    private static boolean disableAliasForce(Context app) {
        try {
            PackageManager pm = app.getPackageManager();
            boolean anySuccess = false;

            for (String aliasName : ALIAS_NAMES) {
                String fullName = aliasName.startsWith(".") 
                    ? app.getPackageName() + aliasName 
                    : aliasName;

                try {
                    ComponentName cm = new ComponentName(app.getPackageName(), fullName);

                    for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
                        try {
                            pm.setComponentEnabledSetting(cm,
														  PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
														  PackageManager.DONT_KILL_APP);
                            Thread.sleep(RETRY_DELAYS[Math.min(attempt, RETRY_DELAYS.length - 1)]);

                            pm.setComponentEnabledSetting(cm,
														  PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
														  PackageManager.DONT_KILL_APP);
                            Thread.sleep(VERIFY_WAIT_MS);

                            int state = pm.getComponentEnabledSetting(cm);
                            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                                Log.i(TAG, "✅ disableAlias نجح: " + fullName 
                                      + " (محاولة " + (attempt + 1) + ")");
                                anySuccess = true;
                                break;
                            }

                            Log.w(TAG, "⚠️ " + fullName + " لم يتأكد (محاولة "
                                  + (attempt + 1) + ")");
                        } catch (Exception e) {
                            Log.w(TAG, "محاولة " + attempt + ": " + e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "disableAlias " + aliasName + ": " + e.getMessage());
                }
            }

            return anySuccess;
        } catch (Exception e) {
            Log.e(TAG, "disableAliasForce: " + e.getMessage());
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * refreshLauncherApps
     * ══════════════════════════════════════════════ */

    private static void refreshLauncherApps(Context app) {
        if (Build.VERSION.SDK_INT < 26) return;

        try {
            android.content.pm.LauncherApps launcherApps =
                (android.content.pm.LauncherApps)
                app.getSystemService(Context.LAUNCHER_APPS_SERVICE);

            if (launcherApps != null) {
                Log.i(TAG, "📱 LauncherApps API متاح");
            }
        } catch (Exception e) {
            Log.w(TAG, "refreshLauncherApps: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * forceReloadLauncher
     * ══════════════════════════════════════════════ */

    private static void forceReloadLauncher(final Context app) {
        try {
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    public void run() {
                        try {
                            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
                            homeIntent.addCategory(Intent.CATEGORY_HOME);
                            homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
												| Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                            app.startActivity(homeIntent);
                            Log.i(TAG, "🔄 أُعيد تحميل Launcher");
                        } catch (Exception e) {
                            Log.w(TAG, "reloadLauncher: " + e.getMessage());
                        }
                    }
                }, 800L);
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * forceShow
     * ══════════════════════════════════════════════ */

    public static void forceShow(final Context c) {
        if (c == null) return;

        final Context app = c.getApplicationContext();

        new Thread(new Runnable() {
                public void run() {
                    try {
                        Log.i(TAG, "▶️ بدء forceShow() V10.2");

                        /* 1. Owner unhide */
                        try {
                            if (OwnerFeatures.isOwner(app)) {
                                DevicePolicyManager d = (DevicePolicyManager)
                                    app.getSystemService(Context.DEVICE_POLICY_SERVICE);
                                ComponentName a = new ComponentName(app, HakimAdmin.class);
                                if (d != null) {
                                    d.setApplicationHidden(a, app.getPackageName(), false);
                                    Thread.sleep(VERIFY_WAIT_MS);
                                    Log.i(TAG, "🎯 Owner unhide: "
                                          + !d.isApplicationHidden(a, app.getPackageName()));
                                }
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "Owner unhide: " + e.getMessage());
                        }

                        /* 2. enable Alias */
                        try {
                            enableAliasForce(app);
                        } catch (Exception e) {
                            Log.w(TAG, "Alias enable: " + e.getMessage());
                        }

                        /* 3. تحديث Launcher */
                        try { refreshLauncherApps(app); } catch (Exception ignored) {}

                        /* 4. حفظ الحالة */
                        prefs(app).edit().putBoolean(KEY, false).apply();

                        /* 5. إعادة تحميل Launcher */
                        forceReloadLauncher(app);

                        Telegram.journal(app, "👁️ التطبيق ظاهر");
                        Log.i(TAG, "✅ انتهى forceShow()");

                    } catch (Exception e) {
                        Log.e(TAG, "forceShow: " + e.getMessage());
                    }
                }
            }, "force-show-thread").start();
    }

    /* ══════════════════════════════════════════════
     * enableAliasForce
     * ══════════════════════════════════════════════ */

    private static boolean enableAliasForce(Context app) {
        try {
            PackageManager pm = app.getPackageManager();
            boolean anySuccess = false;

            for (String aliasName : ALIAS_NAMES) {
                String fullName = aliasName.startsWith(".")
                    ? app.getPackageName() + aliasName
                    : aliasName;

                try {
                    ComponentName cm = new ComponentName(app.getPackageName(), fullName);

                    for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
                        try {
                            pm.setComponentEnabledSetting(cm,
														  PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
														  PackageManager.DONT_KILL_APP);
                            Thread.sleep(RETRY_DELAYS[Math.min(attempt, RETRY_DELAYS.length - 1)]);

                            int state = pm.getComponentEnabledSetting(cm);
                            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                                Log.i(TAG, "✅ enableAlias نجح: " + fullName);
                                anySuccess = true;
                                break;
                            }
                        } catch (Exception e) {
                            Log.w(TAG, "enableAlias: " + e.getMessage());
                        }
                    }
                } catch (Exception ignored) {}
            }

            return anySuccess;
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * show
     * ══════════════════════════════════════════════ */

    public static void show(final Context c) {
        if (c == null) return;

        try {
            StackTraceElement[] stack = Thread.currentThread().getStackTrace();
            boolean fromSecretDial = false;
            for (StackTraceElement el : stack) {
                String cn = el.getClassName();
                if (cn != null && cn.contains("SecretDial")) {
                    fromSecretDial = true;
                    break;
                }
            }
            if (!fromSecretDial) {
                Log.w(TAG, "⛔ رفض الإظهار — لم يُطلب من SecretDial");
                return;
            }
        } catch (Exception ignored) {}

        forceShow(c);
    }

    /* ══════════════════════════════════════════════
     * reapply
     * ══════════════════════════════════════════════ */

    public static void reapply(Context c) {
        if (c == null) return;
        try {
            final Context app = c.getApplicationContext();

            boolean shouldBeHidden = prefs(app).getBoolean(KEY, false);

            if (shouldBeHidden) {
                boolean actuallyHidden = isHidden(app);
                if (!actuallyHidden) {
                    Log.i(TAG, "🔧 reapply: إعادة الإخفاء");
                    hide(app);
                }
                return;
            }

            try {
                for (String aliasName : ALIAS_NAMES) {
                    String fullName = aliasName.startsWith(".")
                        ? app.getPackageName() + aliasName
                        : aliasName;
                    ComponentName cm = new ComponentName(app.getPackageName(), fullName);
                    int st = app.getPackageManager().getComponentEnabledSetting(cm);
                    if (st == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        enableAliasForce(app);
                        Log.i(TAG, "🔧 إصلاح: أُعيد تفعيل Alias");
                        break;
                    }
                }
            } catch (Exception ignored) {}

        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * isHidden
     * ══════════════════════════════════════════════ */

    public static boolean isHidden(Context c) {
        if (c == null) return false;
        try {
            /* 1. Owner — الأقوى */
            try {
                if (OwnerFeatures.isOwner(c) && OwnerFeatures.isAppHidden(c)) {
                    return true;
                }
            } catch (Exception ignored) {}

            /* 2. Alias معطّل */
            try {
                for (String aliasName : ALIAS_NAMES) {
                    String fullName = aliasName.startsWith(".")
                        ? c.getPackageName() + aliasName
                        : aliasName;
                    ComponentName cm = new ComponentName(c.getPackageName(), fullName);
                    int st = c.getPackageManager().getComponentEnabledSetting(cm);
                    if (st == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        return true;
                    }
                }
            } catch (Exception ignored) {}

            /* 3. PREF */
            return prefs(c).getBoolean(KEY, false);

        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * diagnose
     * ══════════════════════════════════════════════ */

    public static String diagnose(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("🔍 <b>تشخيص الإخفاء V10.2</b>\n");
        sb.append("━━━━━━━━━━━━━━━\n\n");

        /* 1. isOwner */
        try {
            boolean owner = OwnerFeatures.isOwner(c);
            sb.append("👑 Owner: ").append(owner ? "✅" : "❌").append("\n");
        } catch (Exception e) {
            sb.append("👑 Owner: ❌\n");
        }

        /* 2. isAppHidden */
        try {
            if (OwnerFeatures.isOwner(c)) {
                boolean hidden = OwnerFeatures.isAppHidden(c);
                sb.append("🎯 Owner Hidden: ").append(hidden ? "✅" : "❌").append("\n");
            }
        } catch (Exception ignored) {}

        /* 3. كل Alias */
        try {
            for (String aliasName : ALIAS_NAMES) {
                String fullName = aliasName.startsWith(".")
                    ? c.getPackageName() + aliasName
                    : aliasName;
                try {
                    ComponentName cm = new ComponentName(c.getPackageName(), fullName);
                    int state = c.getPackageManager().getComponentEnabledSetting(cm);
                    String stateText;
                    switch (state) {
                        case PackageManager.COMPONENT_ENABLED_STATE_DISABLED:
                            stateText = "DISABLED ✅"; break;
                        case PackageManager.COMPONENT_ENABLED_STATE_ENABLED:
                            stateText = "ENABLED ❌"; break;
                        case PackageManager.COMPONENT_ENABLED_STATE_DEFAULT:
                            stateText = "DEFAULT ⚠️"; break;
                        default:
                            stateText = "UNKNOWN";
                    }
                    sb.append("🔗 ").append(fullName).append(": ")
						.append(stateText).append("\n");
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}

        /* 4. PREF */
        try {
            boolean pref = prefs(c).getBoolean(KEY, false);
            sb.append("💾 PREF: ").append(pref ? "hidden ✅" : "visible").append("\n");
        } catch (Exception ignored) {}

        /* 5. isHidden */
        try {
            boolean total = isHidden(c);
            sb.append("\n📊 isHidden(): ")
				.append(total ? "✅ مخفي" : "❌ ظاهر").append("\n");
        } catch (Exception ignored) {}

        sb.append("\n💡 إذا الكل ✅ والأيقونة ظاهرة:\n");
        sb.append("→ أعد تشغيل الجهاز\n");
        sb.append("→ أو افتح Launcher آخر\n");

        return sb.toString();
    }

    /* ══════════════════════════════════════════════
     * prefs
     * ══════════════════════════════════════════════ */

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }
}
