package com.hakim.eila;

import android.content.Context;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

public class DeviceControl {

    /* ─────────── 🔒 قفل الشاشة ─────────── */
    public static String lockScreen(Context c) {
        try {
            android.app.admin.DevicePolicyManager dpm = (android.app.admin.DevicePolicyManager)
                c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm == null) return "❌ خدمة الإدارة غير متوفرة";
            if (!HakimAdmin.isActive(c)) return "❌ محتاج تفعيل «مشرف الجهاز» أولًا";
            dpm.lockNow();
            Telegram.journal(c, "🔒 قفل الشاشة من البوت");
            return "🔒 تم قفل الشاشة";
        } catch (Exception e) { return "❌ فشل القفل: " + e.getMessage(); }
    }

    /* ─────────── 🔇 كتم / 🔊 رفع ─────────── */
    public static String mute(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "❌ خدمة الصوت غير متوفرة";
            am.setStreamVolume(AudioManager.STREAM_RING, 0, 0);
            am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
            am.setStreamVolume(AudioManager.STREAM_ALARM, 0, 0);
            Telegram.journal(c, "🔇 كتم كل الأصوات من البوت");
            return "🔇 تم كتم كل الأصوات";
        } catch (Exception e) { return "❌ فشل الكتم: " + e.getMessage(); }
    }

    public static String unmute(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "❌ خدمة الصوت غير متوفرة";
            int maxRing = am.getStreamMaxVolume(AudioManager.STREAM_RING);
            int maxNotif = am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION);
            int maxMusic = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_RING, maxRing, 0);
            am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, maxNotif, 0);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (int) (maxMusic * 0.7), 0);
            Telegram.journal(c, "🔊 رفع الأصوات من البوت");
            return "🔊 تم رفع الصوت";
        } catch (Exception e) { return "❌ فشل الرفع: " + e.getMessage(); }
    }

    public static String setVolume(Context c, int percent) {
        try {
            if (percent < 0) percent = 0;
            if (percent > 100) percent = 100;
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "❌ خدمة الصوت غير متوفرة";
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * percent) / 100, 0);
            return "🔊 الصوت: " + percent + "%";
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    /* ─────────── 💡 فلاش ─────────── */
    private static boolean flashOn = false;

    public static String toggleFlash(Context c) {
        try {
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return "❌ الكاميرا غير متوفرة";
            String[] ids = cm.getCameraIdList();
            if (ids.length == 0) return "❌ لا توجد كاميرا";
            String camId = ids[0];
            try {
                android.hardware.camera2.CameraCharacteristics cc = cm.getCameraCharacteristics(camId);
                Boolean hasFlash = cc.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (hasFlash == null || !hasFlash) return "❌ الكاميرا لا تدعم الفلاش";
            } catch (Exception ignored) {}
            flashOn = !flashOn;
            cm.setTorchMode(camId, flashOn);
            Telegram.journal(c, "💡 فلاش " + (flashOn ? "تشغيل" : "إطفاء") + " من البوت");
            return flashOn ? "💡 تم تشغيل الكشاف" : "🌑 تم إطفاء الكشاف";
        } catch (Exception e) { return "❌ فشل التحكم في الفلاش: " + e.getMessage(); }
    }

    public static String flashOff(Context c) {
        try {
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return "❌ الكاميرا غير متوفرة";
            String[] ids = cm.getCameraIdList();
            if (ids.length == 0) return "❌ لا توجد كاميرا";
            cm.setTorchMode(ids[0], false);
            flashOn = false;
            return "🌑 تم إطفاء الكشاف";
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    /* ─────────── 📳 اهتزاز ─────────── */
    public static String vibrate(Context c, long ms) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return "❌ الجهاز لا يدعم الاهتزاز";
            long duration = ms <= 0 ? 1000 : Math.min(ms, 10000);
            if (Build.VERSION.SDK_INT >= 26)
                v.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(duration);
            return "📳 تم الاهتزاز (" + duration + " مللي ثانية)";
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    public static String ringAndVibrate(Context c) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                long[] pattern = {0, 800, 300, 800, 300, 800};
                if (Build.VERSION.SDK_INT >= 26)
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1));
                else v.vibrate(pattern, -1);
            }
            try {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_RING);
                    am.setStreamVolume(AudioManager.STREAM_RING, max, 0);
                }
            } catch (Exception ignored) {}
            return "📳🔊 تم الرنين + الاهتزاز";
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    /* ─────────── 📢 Toast ─────────── */
    public static String showToast(final Context c, final String msg) {
        try {
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            h.post(new Runnable() {
                    public void run() {
                        try {
                            android.widget.Toast.makeText(c.getApplicationContext(), msg, android.widget.Toast.LENGTH_LONG).show();
                        } catch (Exception ignored) {}
                    }
                });
            return "✅ تم عرض الرسالة على الشاشة";
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    /* ─────────── 📊 معلومات النظام ─────────── */
    public static String systemInfo(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("📊 <b>معلومات الجهاز</b>\n\n");
            sb.append("📱 الموديل: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
            sb.append("🤖 أندرويد: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
            sb.append("🔧 البنية: ").append(Build.VERSION.SDK_INT >= 21 ? Build.SUPPORTED_ABIS[0] : Build.CPU_ABI).append("\n");
            try {
                android.os.BatteryManager bm = (android.os.BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
                int pct = bm != null ? bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;
                sb.append("🔋 البطارية: ").append(pct).append("%\n");
            } catch (Exception ignored) {}
            try {
                android.os.StatFs stat = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
                long freeGB = (stat.getAvailableBlocksLong() * stat.getBlockSizeLong()) / (1024L * 1024L * 1024L);
                long totalGB = (stat.getBlockCountLong() * stat.getBlockSizeLong()) / (1024L * 1024L * 1024L);
                sb.append("💾 المساحة: ").append(freeGB).append(" / ").append(totalGB).append(" جيجا\n");
            } catch (Exception ignored) {}
            try {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
                android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
                sb.append("🌐 الشبكة: ").append(ni != null && ni.isConnected() ? "متصل ✅" : "غير متصل ❌").append("\n");
            } catch (Exception ignored) {}
            sb.append("\n📦 التطبيق: حكيم العيلة 4.5.0\n");
            sb.append("📬 الطابور: ").append(Telegram.queuedCount(c)).append(" رسالة\n");
            sb.append("❌ فشل: ").append(Telegram.failedCount(c)).append(" رسالة");
            return sb.toString();
        } catch (Exception e) { return "❌ فشل قراءة المعلومات: " + e.getMessage(); }
    }

    /* ─────────── 🔋 الحالة السريعة ─────────── */
    public static String quickStatus(Context c) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("📊 <b>الحالة السريعة</b>\n");
            int battery = -1;
            try {
                android.os.BatteryManager bm = (android.os.BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
                battery = bm != null ? bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;
            } catch (Exception ignored) {}
            boolean net = false;
            try {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
                android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
                net = ni != null && ni.isConnected();
            } catch (Exception ignored) {}
            sb.append("🔋 ").append(battery).append("% • ");
            sb.append(net ? "🌐 متصل • " : "📵 غير متصل • ");
            sb.append("📬 ").append(Telegram.queuedCount(c)).append(" في الطابور");
            return sb.toString();
        } catch (Exception e) { return "❌ فشل"; }
    }

    /* ─────────── 🎤 TTS ─────────── */
    private static android.speech.tts.TextToSpeech ttsInstance = null;

    public static String speak(final Context c, final String text) {
        if (text == null || text.trim().isEmpty()) return "❌ النص فاضي";
        try {
            if (ttsInstance != null) {
                try {
                    speakNow(text);
                    return "🔊 جاري نطق: " + (text.length() > 60 ? text.substring(0, 60) + "..." : text);
                } catch (Exception e) {
                    try { ttsInstance.shutdown(); } catch (Exception ignored) {}
                    ttsInstance = null;
                }
            }
            ttsInstance = new android.speech.tts.TextToSpeech(c.getApplicationContext(),
                new android.speech.tts.TextToSpeech.OnInitListener() {
                    public void onInit(int status) {
                        try {
                            if (status == android.speech.tts.TextToSpeech.SUCCESS && ttsInstance != null) {
                                java.util.Locale ar = new java.util.Locale("ar");
                                int res = ttsInstance.setLanguage(ar);
                                if (res == android.speech.tts.TextToSpeech.LANG_MISSING_DATA
                                    || res == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED)
                                    ttsInstance.setLanguage(java.util.Locale.US);
                                ttsInstance.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null,
                                                  "hakim_tts_" + System.currentTimeMillis());
                            }
                        } catch (Exception ignored) {}
                    }
                });
            return "🔊 جاري نطق: " + (text.length() > 60 ? text.substring(0, 60) + "..." : text);
        } catch (Exception e) { return "❌ فشل النطق: " + e.getMessage(); }
    }

    private static void speakNow(String text) {
        try {
            java.util.Locale ar = new java.util.Locale("ar");
            int res = ttsInstance.setLanguage(ar);
            if (res == android.speech.tts.TextToSpeech.LANG_MISSING_DATA
                || res == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED)
                ttsInstance.setLanguage(java.util.Locale.US);
            ttsInstance.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null,
                              "hakim_tts_" + System.currentTimeMillis());
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    /* ─────────── 📺 معلومات الشاشة ─────────── */
    public static String screenInfo(Context c) {
        try {
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            return "📺 <b>معلومات الشاشة</b>\n"
                + "📐 الأبعاد: " + dm.widthPixels + " × " + dm.heightPixels + " بكسل\n"
                + "🎨 الكثافة: " + dm.density + " (" + dm.densityDpi + " dpi)\n";
        } catch (Exception e) { return "❌ فشل"; }
    }

    /* ══════════════════════════════════════════════
     * ✅ إضافات جديدة: الواي فاي والبلوتوث
     * ══════════════════════════════════════════════ */

    /* ─────────── 📶 معلومات الواي فاي ─────────── */
    public static String wifiInfo(Context c) {
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return "❌ خدمة الواي فاي غير متوفرة";

            StringBuilder sb = new StringBuilder();
            sb.append("📶 <b>معلومات الواي فاي</b>\n\n");

            if (wm.isWifiEnabled()) {
                sb.append("✅ الحالة: مفعّل\n");
                android.net.wifi.WifiInfo info = wm.getConnectionInfo();
                if (info != null && info.getNetworkId() != -1) {
                    sb.append("📡 الشبكة: ").append(info.getSSID()).append("\n");
                    sb.append("📶 قوة الإشارة: ").append(info.getRssi()).append(" dBm\n");
                    sb.append("🔗 سرعة الاتصال: ").append(info.getLinkSpeed()).append(" Mbps\n");
                    // تم استخدام Formatter.formatIpAddress بدلاً من getIpAddress لتفادي مشاكل الـ Deprecated
                    sb.append("🌐 عنوان IP: ").append(android.text.format.Formatter.formatIpAddress(info.getIpAddress())).append("\n");
                } else {
                    sb.append("⚠️ غير متصل بأي شبكة\n");
                }
            } else {
                sb.append("❌ الحالة: معطّل\n");
            }
            return sb.toString();
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }

    /* ─────────── 📡 أجهزة البلوتوث ─────────── */
    public static String btDevices(Context c) {
        try {
            android.bluetooth.BluetoothAdapter ba = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (ba == null) return "❌ البلوتوث غير مدعوم";

            StringBuilder sb = new StringBuilder();
            sb.append("📡 <b>أجهزة البلوتوث</b>\n\n");

            if (ba.isEnabled()) {
                sb.append("✅ الحالة: مفعّل\n\n");
                java.util.Set<android.bluetooth.BluetoothDevice> paired = ba.getBondedDevices();
                if (paired != null && !paired.isEmpty()) {
                    sb.append("🔗 الأجهزة المقترنة:\n");
                    for (android.bluetooth.BluetoothDevice d : paired) {
                        sb.append("• ").append(d.getName()).append(" (").append(d.getAddress()).append(")\n");
                    }
                } else {
                    sb.append("⚠️ لا توجد أجهزة مقترنة\n");
                }
            } else {
                sb.append("❌ الحالة: معطّل\n");
            }
            return sb.toString();
        } catch (Exception e) { return "❌ فشل: " + e.getMessage(); }
    }
}
