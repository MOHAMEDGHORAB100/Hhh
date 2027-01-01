package com.hakim.eila;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.provider.CallLog;

/**
 * SecretDial — الفتح السري بالاتصال برمز.
 *
 * ✅ V5.1 — التحسينات:
 *  - 🆕 حماية من null
 *  - 🆕 حفظ آخر مكالمة معالجة
 *  - 🆕 forceShow محسّنة
 *  - كل الوظائف السابقة كما هي
 */
public class SecretDial {

    private static final String TAG = "SecretDial";
    public static final String DEFAULT_CODE = "0000";

    private static final Object LOCK = new Object();
    private static ContentObserver obs;

    public static String getCode(Context context) {
        if (context == null) return DEFAULT_CODE;
        try {
            String v = new Store(context).getSecretCode();
            if (v == null || v.trim().isEmpty()) return DEFAULT_CODE;
            return v.trim();
        } catch (Exception e) {
            return DEFAULT_CODE;
        }
    }

    public static boolean setCode(Context context, String newCode) {
        if (context == null || newCode == null) return false;

        String clean = newCode.trim();
        if (clean.length() < 3 || clean.length() > 8) return false;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c < '0' || c > '9') return false;
        }

        if (clean.equals("911") || clean.equals("112")
            || clean.equals("999") || clean.equals("110")) {
            return false;
        }

        try {
            new Store(context).setSecretCode(clean);
            resetLastHandled(context);
            android.util.Log.i(TAG, "✅ تم تغيير الرمز إلى: " + clean);
            return true;
        } catch (Exception e) {
            android.util.Log.e(TAG, "setCode: " + e.getMessage());
            return false;
        }
    }

    public static void resetLastHandled(Context context) {
        if (context == null) return;
        try {
            SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences("hakim_secret", Context.MODE_PRIVATE);
            sp.edit().putLong("last_id", -1L).apply();
        } catch (Exception ignored) {}
    }

    public static void watch(Context context) {
        if (context == null) return;
        try {
            final Context app = context.getApplicationContext();
            if (obs != null) return;
            Handler h = new Handler(Looper.getMainLooper());
            obs = new ContentObserver(h) {
                @Override
                public void onChange(boolean selfChange) { check(app); }

                @Override
                public void onChange(boolean selfChange, Uri uri) { check(app); }
            };
            app.getContentResolver().registerContentObserver(
                CallLog.Calls.CONTENT_URI, true, obs);
            android.util.Log.i(TAG, "👁️ بدأ مراقبة سجل المكالمات");
        } catch (Exception e) {
            android.util.Log.e(TAG, "watch: " + e.getMessage());
        }
    }

    public static void checkAsync(final Context context) {
        if (context == null) return;
        try {
            final Context app = context.getApplicationContext();
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
					public void run() { check(app); }
				}, 800L);
        } catch (Exception ignored) {}
    }

    public static void check(Context context) {
        if (context == null) return;
        synchronized (LOCK) {
            Cursor cur = null;
            try {
                final Context c = context.getApplicationContext();
                final String code = getCode(c);

                cur = c.getContentResolver().query(
                    CallLog.Calls.CONTENT_URI,
                    new String[]{
                        CallLog.Calls._ID,
                        CallLog.Calls.NUMBER,
                        CallLog.Calls.TYPE
                    },
                    null, null, CallLog.Calls._ID + " DESC");
                if (cur == null) return;

                final SharedPreferences sp = c.getSharedPreferences(
                    "hakim_secret", Context.MODE_PRIVATE);
                final long lastHandled = sp.getLong("last_id", -1L);

                int checked = 0;
                while (cur.moveToNext() && checked < 10) {
                    checked++;
                    long id = cur.getLong(0);
                    String number = cur.getString(1);
                    int type = cur.getInt(2);

                    if (type != CallLog.Calls.OUTGOING_TYPE) continue;

                    boolean matched = matches(number, code);
                    android.util.Log.i(TAG,
									   "فحص: id=" + id + " number=" + number
									   + " code=" + code + " matched=" + matched);

                    if (!matched) continue;
                    if (id == lastHandled) return;

                    sp.edit().putLong("last_id", id).apply();
                    open(c, code);
                    return;
                }
            } catch (Exception e) {
                android.util.Log.e(TAG, "check: " + e.getMessage());
            } finally {
                try { if (cur != null) cur.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static void open(Context context, String code) {
        try {
            final Context c = context.getApplicationContext();

            try {
                HideManager.forceShow(c);
            } catch (Exception e) {
                android.util.Log.w(TAG, "forceShow: " + e.getMessage());
            }

            Intent i = new Intent(c, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                       | Intent.FLAG_ACTIVITY_SINGLE_TOP
                       | Intent.FLAG_ACTIVITY_CLEAR_TOP
                       | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            c.startActivity(i);

            try {
                LockGate.unlock();
            } catch (Exception ignored) {}

            try {
                Telegram.journal(c, "🔓 تم فتح التطبيق من رمز الاتصال " + code);
            } catch (Exception ignored) {}

        } catch (Exception e) {
            android.util.Log.e(TAG, "open: " + e.getMessage());
        }
    }

    private static boolean matches(String number, String code) {
        if (number == null || code == null) return false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(ch);
        }
        return code.equals(sb.toString());
    }
}
