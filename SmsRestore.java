package com.hakim.eila;

import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

/**
 * نسخة محلية من الرسائل النصية + استعادتها لمخزن الرسائل
 * (بفحص تكرار يمنع النسخ المزدوجة).
 *
 * ✅ V2.0:
 *  - تشفير AES-256-GCM + ضغط GZIP.
 *  - ترحيل تلقائي من JSON القديم.
 */
public class SmsRestore {

    private static File file(android.content.Context c) {
        return new File(c.getApplicationContext().getFilesDir(), "sms_backup.json");
    }

    /** حفظ كل الرسائل الحالية في ملف داخلي — يرجع عدد الرسائل، أو -1 لو فشل، أو 0 لو المخزن فاضي */
    public static int snapshot(android.content.Context c) {
        int n = 0;
        StringBuilder sb = new StringBuilder("[");
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(Uri.parse("content://sms"),
											   new String[]{"address", "body", "date", "type"}, null, null, "date ASC");
            if (cur != null) {
                while (cur.moveToNext()) {
                    if (n > 0) sb.append(",");
                    sb.append("{\"a\":\"").append(Sync.json(cur.getString(0)))
						.append("\",\"b\":\"").append(Sync.json(cur.getString(1)))
						.append("\",\"d\":").append(cur.getLong(2))
						.append(",\"t\":").append(cur.getInt(3)).append("}");
                    n++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            close(cur);
        }
        sb.append("]");
        if (n == 0) return 0;

        try {
            // ✅ حفظ مشفّر
            SecureStore.writeText(c, file(c), sb.toString());
            return n;
        } catch (Exception e) {
            return -1;
        }
    }

    /** عدد الرسائل في آخر نسخة محلية محفوظة — أو -1 لو مفيش نسخة */
    public static int backupCount(android.content.Context c) {
        try {
            String data = loadBackup(c);
            if (data == null) return -1;
            return new JSONArray(data).length();
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * استعادة الرسائل: بيرجّع للرسائل اللي مش موجودة في المخزن (بيفحص كل واحدة بالتاريخ + الرقم + النص).
     * الكتابة في مخزن الرسائل شرط النظام فيها إن التطبيق يكون برنامج الرسائل الافتراضي وقت الاستعادة فقط.
     * يرجع عدد المسترجع، 0 = كله موجود، -1 = مفيش نسخة، -2 = مش افتراضي (مرفوض من النظام).
     */
    public static int restore(android.content.Context c) {
        String data;
        try {
            data = loadBackup(c);
            if (data == null) return -1;
        } catch (Exception e) {
            return -1;
        }
        int n = 0;
        try {
            JSONArray arr = new JSONArray(data);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String a = o.optString("a", "");
                String b = o.optString("b", "");
                long d = o.optLong("d", 0L);
                int t = o.optInt("t", 1);
                if (b == null || b.trim().isEmpty()) continue;
                if (exists(c, a, b, d)) continue;
                try {
                    SmsDb.save(c, a, b, t, d);
                    n++;
                } catch (Exception e) {
                    return -2; // النظام رفض الكتابة (مش برنامج الرسائل الافتراضي)
                }
            }
        } catch (Exception e) {
            if (n == 0) return -1;
        }
        return n;
    }

    private static boolean exists(android.content.Context c, String addr, String body, long date) {
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(Uri.parse("content://sms"),
											   new String[]{"_id"},
											   "date=? AND address=? AND body=?",
											   new String[]{String.valueOf(date), addr == null ? "" : addr, body == null ? "" : body},
											   null);
            return cur != null && cur.moveToFirst();
        } catch (Exception e) {
            return false;
        } finally {
            close(cur);
        }
    }

    /* ══════════════════════════════════════════════
     * قراءة النسخة — مشفّرة أو قديمة
     * ══════════════════════════════════════════════ */

    private static String loadBackup(android.content.Context c) {
        try {
            File f = file(c);
            if (!f.exists()) return null;

            // 1) جرّب التشفير الجديد
            if (SecureStore.isEncrypted(f)) {
                return SecureStore.readText(c, f);
            }

            // 2) ملف قديم → اقرأه وارحّله
            String old = readOldJson(f);
            if (old != null && !old.isEmpty()) {
                // ترحيل تلقائي
                SecureStore.writeText(c, f, old);
            }
            return old;
        } catch (Exception e) {
            return null;
        }
    }

    /* ══════════════════════════════════════════════
     * قراءة JSON قديم (بدون تشفير)
     * ══════════════════════════════════════════════ */

    private static String readOldJson(File f) {
        if (f == null || !f.exists()) return null;
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    private static void close(java.io.Closeable c) {
        try {
            if (c != null) c.close();
        } catch (Exception ignored) {
        }
    }
}
