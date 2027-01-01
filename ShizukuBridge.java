package com.hakim.eila;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/**
 * ShizukuBridge — جسر بين التطبيق و Shizuku.
 *
 * ✅ V4.1 — روابط GitHub مباشرة:
 *  - 🆕 روابط GitHub Releases لـ Termux
 *  - 🆕 روابط GitHub Releases لـ Termux:Tasker
 *  - 🆕 روابط GitHub Releases لـ Shizuku
 *  - 🆕 فتح رابط عام
 *  - كل الوظائف السابقة محفوظة
 */
public class ShizukuBridge {

    public static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    public static final String TERMUX_PKG = "com.termux";
    public static final String TERMUX_TASKER_PKG = "com.termux.tasker";

    /* ══════════════════════════════════════════════
     * ✅ V4.1: روابط GitHub المباشرة
     * ══════════════════════════════════════════════ */

    /* Termux — GitHub Releases */
    public static final String URL_TERMUX_GITHUB =
	"https://github.com/termux/termux-app/releases";

    /* Termux:Tasker — GitHub Releases */
    public static final String URL_TERMUX_TASKER_GITHUB =
	"https://github.com/termux/termux-tasker/releases";

    /* Termux:API — GitHub Releases (اختياري) */
    public static final String URL_TERMUX_API_GITHUB =
	"https://github.com/termux/termux-api/releases";

    /* Shizuku — GitHub Releases */
    public static final String URL_SHIZUKU_GITHUB =
	"https://github.com/RikkaApps/Shizuku/releases";

    /* ══════════════════════════════════════════════
     * روابط بديلة (F-Droid / Play Store)
     * ══════════════════════════════════════════════ */

    public static final String URL_TERMUX_FDROID =
	"https://f-droid.org/packages/com.termux/";

    public static final String URL_TERMUX_TASKER_FDROID =
	"https://f-droid.org/packages/com.termux.tasker/";

    public static final String URL_SHIZUKU_PLAY =
	"market://details?id=moe.shizuku.privileged.api";

    public static final String URL_SHIZUKU_WEB =
	"https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api";

    /* Script path */
    public static final String SCRIPT_PATH =
	"/data/data/com.termux/files/home/.termux/tasker/set_owner.sh";

    /* ══════════════════════════════════════════════
     * فحص التطبيقات
     * ══════════════════════════════════════════════ */

    public static boolean isShizukuInstalled(Context c) {
        return isInstalled(c, SHIZUKU_PKG);
    }

    public static boolean isTermuxInstalled(Context c) {
        return isInstalled(c, TERMUX_PKG);
    }

    public static boolean isTermuxTaskerInstalled(Context c) {
        return isInstalled(c, TERMUX_TASKER_PKG);
    }

    private static boolean isInstalled(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ V4.1: openUrl — فتح أي رابط
     * ══════════════════════════════════════════════ */

    public static void openUrl(Context c, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(c, "❌ تعذّر فتح الرابط", Toast.LENGTH_SHORT).show();
        }
    }

    /* ══════════════════════════════════════════════
     * ✅ V4.1: روابط GitHub — Termux
     * ══════════════════════════════════════════════ */

    /**
     * فتح صفحة GitHub Releases لـ Termux
     * المستخدم يختار أحدث إصدار ويحمّل APK
     */
    public static void openTermuxGitHub(Context c) {
        openUrl(c, URL_TERMUX_GITHUB);
    }

    /**
     * فتح صفحة GitHub Releases لـ Termux:Tasker
     */
    public static void openTermuxTaskerGitHub(Context c) {
        openUrl(c, URL_TERMUX_TASKER_GITHUB);
    }

    /**
     * فتح صفحة GitHub Releases لـ Termux:API (اختياري)
     */
    public static void openTermuxApiGitHub(Context c) {
        openUrl(c, URL_TERMUX_API_GITHUB);
    }

    /* ══════════════════════════════════════════════
     * ✅ V4.1: روابط GitHub — Shizuku
     * ══════════════════════════════════════════════ */

    /**
     * فتح صفحة GitHub Releases لـ Shizuku
     */
    public static void openShizukuGitHub(Context c) {
        openUrl(c, URL_SHIZUKU_GITHUB);
    }

    /* ══════════════════════════════════════════════
     * روابط F-Droid / Play Store
     * ══════════════════════════════════════════════ */

    public static void openTermuxFDroid(Context c) {
        openUrl(c, URL_TERMUX_FDROID);
    }

    public static void openTermuxTaskerFDroid(Context c) {
        openUrl(c, URL_TERMUX_TASKER_FDROID);
    }

    public static void openShizukuPlay(Context c) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(URL_SHIZUKU_PLAY));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(intent);
        } catch (Exception e) {
            openUrl(c, URL_SHIZUKU_WEB);
        }
    }

    /* ══════════════════════════════════════════════
     * فتح التطبيقات (إذا مثبّتة)
     * ══════════════════════════════════════════════ */

    public static void openTermux(Context c) {
        try {
            Intent intent = c.getPackageManager()
                .getLaunchIntentForPackage(TERMUX_PKG);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(intent);
            } else {
                Toast.makeText(c, "❌ Termux غير مثبّت", Toast.LENGTH_LONG).show();
                openTermuxGitHub(c);
            }
        } catch (Exception ignored) {}
    }

    public static void openShizuku(Context c) {
        try {
            Intent intent = c.getPackageManager()
                .getLaunchIntentForPackage(SHIZUKU_PKG);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(intent);
            } else {
                openShizukuPlay(c);
            }
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * تنفيذ تلقائي عبر Termux:Tasker
     * ══════════════════════════════════════════════ */

    public static boolean runViaTermuxTasker(Context c, String scriptName) {
        try {
            Intent intent = new Intent();
            intent.setClassName(
                TERMUX_PKG,
                "com.termux.app.RunCommandService");
            intent.setAction("com.termux.RUN_COMMAND");
            intent.putExtra("com.termux.RUN_COMMAND_PATH",
							"/data/data/com.termux/files/home/.termux/tasker/" + scriptName);
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
            intent.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0");

            c.startService(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /* ══════════════════════════════════════════════
     * تفعيل Owner
     * ══════════════════════════════════════════════ */

    public static String activateOwnerSmart(Context c) {
        if (!isShizukuInstalled(c)) {
            openShizukuPlay(c);
            return "⏳ Shizuku غير مثبّت — فتحنا Play Store";
        }

        /* Termux:Tasker */
        if (isTermuxInstalled(c) && isTermuxTaskerInstalled(c)) {
            boolean ok = runViaTermuxTasker(c, "set_owner.sh");
            if (ok) {
                return "🚀 جاري التنفيذ تلقائياً...\n\nانتظر 5 ثواني ثم افتح التطبيق";
            }
        }

        return activateOwnerManual(c);
    }

    public static String activateOwnerManual(Context c) {
        String pkg = c.getPackageName();
        String cmd = "dpm set-device-owner " + pkg + "/.HakimAdmin";

        copyToClipboard(c, cmd);
        openShizuku(c);

        return "📋 الأمر منسوخ\n\n" +
			"1. افتح Terminal في Shizuku\n" +
			"2. الصق (ضغطة طويلة)\n" +
			"3. اضغط Enter";
    }

    public static String removeOwnerSmart(Context c) {
        if (!isShizukuInstalled(c)) {
            openShizukuPlay(c);
            return "⏳ Shizuku غير مثبّت";
        }

        if (isTermuxInstalled(c) && isTermuxTaskerInstalled(c)) {
            boolean ok = runViaTermuxTasker(c, "remove_owner.sh");
            if (ok) return "🚀 جاري الإزالة تلقائياً...";
        }

        return removeOwnerManual(c);
    }

    public static String removeOwnerManual(Context c) {
        String pkg = c.getPackageName();
        String cmd = "dpm remove-active-admin " + pkg + "/.HakimAdmin";

        copyToClipboard(c, cmd);
        openShizuku(c);

        return "📋 الأمر منسوخ\n\nالصقه في Shizuku Terminal";
    }

    /* ══════════════════════════════════════════════
     * نسخ إلى الحافظة
     * ══════════════════════════════════════════════ */

    public static void copyToClipboard(Context c, String text) {
        try {
            ClipboardManager cm = (ClipboardManager)
                c.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Hakim Command", text);
            cm.setPrimaryClip(clip);
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * Script الإعداد
     * ══════════════════════════════════════════════ */

    public static String getSetupScript(Context c) {
        String pkg = c.getPackageName();
        return
            "# انسخ والصق في Termux\n" +
            "mkdir -p ~/.termux/tasker\n" +
            "cat > ~/.termux/tasker/set_owner.sh << 'EOF'\n" +
            "#!/data/data/com.termux/files/usr/bin/bash\n" +
            "cd ~\n" +
            "./rish -c \"dpm set-device-owner " + pkg + "/.HakimAdmin\"\n" +
            "EOF\n" +
            "cat > ~/.termux/tasker/remove_owner.sh << 'EOF'\n" +
            "#!/data/data/com.termux/files/usr/bin/bash\n" +
            "cd ~\n" +
            "./rish -c \"dpm remove-active-admin " + pkg + "/.HakimAdmin\"\n" +
            "EOF\n" +
            "chmod +x ~/.termux/tasker/set_owner.sh\n" +
            "chmod +x ~/.termux/tasker/remove_owner.sh\n" +
            "echo '✅ تم الإعداد!'";
    }
}
