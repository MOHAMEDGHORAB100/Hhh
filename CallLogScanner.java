package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.CallLog;

/**
 * CallLogScanner — fallback للمكالمات التي فوّتها CallEvents.
 *
 * ✅ V4.1 — التعديلات:
 *  - 🆕 نافذة "حديثة" 30 ثانية (CallEvents مسؤول عن الفوري)
 *  - 🆕 فقط للمكالمات القديمة (تطبيق مغلق / CallEvents فشلت)
 */
public class CallLogScanner {

    private static final Object LOCK = new Object();
    private static final int CAP = 40;

    /** 🆕 30 ثانية — CallEvents يتعامل مع الفوري */
    private static final long RECENT_WINDOW_MS = 30_000L;

    public static void scan(Context context) {
        if (context == null) return;
        synchronized (LOCK) {
            try {
                final Context c = context.getApplicationContext();
                if (!new Store(c).ready()) return;
                if (!hasPerm(c)) return;

                SharedPreferences sp = c.getSharedPreferences("hakim_calllog", Context.MODE_PRIVATE);
                long last = sp.getLong("last_id", -1L);

                if (last < 0L) {
                    long m = maxId(c);
                    if (m < 0L) return;
                    sp.edit().putLong("last_id", m).commit();
                    Telegram.journal(c, "🚩 ضبط نقطة بداية سجل المكالمات (رقم " + m + ")");
                    return;
                }

                Cursor cur = null;
                long newest = last;
                int n = 0;
                int skipped = 0;
                long now = System.currentTimeMillis();

                try {
                    cur = c.getContentResolver().query(
                        CallLog.Calls.CONTENT_URI,
                        new String[]{CallLog.Calls._ID, CallLog.Calls.NUMBER,
                            CallLog.Calls.TYPE, CallLog.Calls.DURATION, CallLog.Calls.DATE},
                        CallLog.Calls._ID + ">?", new String[]{String.valueOf(last)},
                        CallLog.Calls._ID + " ASC");
                    if (cur != null) {
                        while (cur.moveToNext() && n < CAP) {
                            long id = cur.getLong(0);
                            if (id > newest) newest = id;
                            String number = cur.getString(1);
                            int type = cur.getInt(2);
                            long durSec = cur.getLong(3);
                            long when = cur.getLong(4);

                            /* 🆕 تجاهل المكالمات الحديثة (CallEvents تعاملت معها) */
                            if ((now - when) < RECENT_WINDOW_MS) {
                                skipped++;
                                continue;
                            }

                            long durationMs = durSec * 1000L;

                            Sync.callWithType(c, number, type, durationMs, when);
                            n++;
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try {
                        if (cur != null) cur.close();
                    } catch (Exception ignored) {}
                }

                if (newest > last) sp.edit().putLong("last_id", newest).commit();
                if (n > 0) {
                    Telegram.journal(c, "📞 تم رصد " + n + " مكالمة قديمة من السجل"
                                     + (skipped > 0 ? " (تجاهل " + skipped + " حديثة)" : ""));
                }
            } catch (Exception ignored) {}
        }
    }

    private static boolean hasPerm(Context c) {
        try {
            return c.checkSelfPermission("android.permission.READ_CALL_LOG")
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    private static long maxId(Context c) {
        Cursor cur = null;
        long max = 0L;
        try {
            cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI,
                                               new String[]{CallLog.Calls._ID}, null, null, CallLog.Calls._ID + " DESC");
            if (cur != null && cur.moveToFirst()) max = cur.getLong(0);
        } catch (Exception e) {
            return -1L;
        } finally {
            try {
                if (cur != null) {
                    cur.close();
                }
            } catch (Exception ignored) {}
        }
        return max;
    }
}
