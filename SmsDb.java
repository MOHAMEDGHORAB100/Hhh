package com.hakim.eila;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.text.TextUtils;

/**
 * SmsDb — التعامل مع مخزن الرسائل النصية الرسمي.
 *
 * ✅ V2.1 — التحسينات:
 *  - 🆕 recentJson مع LIMIT
 *  - 🆕 deleteAll للصيانة
 *  - 🆕 حماية من limit غير صحيح
 *  - كل الوظائف السابقة كما هي
 */
public class SmsDb {

    public static final Uri URI = Uri.parse("content://sms");
    public static final int TYPE_INBOX = 1;
    public static final int TYPE_SENT = 2;

    public static void save(Context c, String address, String body, int type, long time) {
        try {
            ContentResolver cr = c.getContentResolver();
            ContentValues v = new ContentValues();
            v.put("address", address == null ? "" : address);
            v.put("body", body == null ? "" : body);
            v.put("date", time);
            v.put("date_sent", time);
            v.put("read", type == TYPE_INBOX ? 0 : 1);
            v.put("seen", 1);
            v.put("type", type);
            cr.insert(URI, v);
        } catch (Exception ignored) {
        }
    }

    /**
     * ✅ V2.1: recentJson مع LIMIT
     */
    public static String recentJson(Context c, int limit) {
        if (limit <= 0 || limit > 500) limit = 100;

        StringBuilder sb = new StringBuilder("[");
        Cursor cur = null;
        int n = 0;
        try {
            cur = c.getContentResolver().query(URI,
											   new String[]{"address", "body", "date", "type"},
											   null, null,
											   "date DESC LIMIT " + limit);
            if (cur != null) {
                while (cur.moveToNext() && n < limit) {
                    String addr = cur.getString(0);
                    String body = cur.getString(1);
                    long date = cur.getLong(2);
                    int type = cur.getInt(3);
                    if (n > 0) sb.append(",");
                    sb.append("{\"from\":\"").append(Sync.json(addr))
						.append("\",\"text\":\"").append(Sync.json(body))
						.append("\",\"date\":").append(date)
						.append(",\"type\":").append(type).append("}");
                    n++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            close(cur);
        }
        return sb.append("]").toString();
    }

    public static int countAll(Context c) {
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(URI, new String[]{"_id"}, null, null, null);
            return cur == null ? 0 : cur.getCount();
        } catch (Exception e) {
            return 0;
        } finally {
            close(cur);
        }
    }

    /**
     * ✅ V2.1: حذف جميع الرسائل (للصيانة فقط)
     */
    public static int deleteAll(Context c) {
        try {
            return c.getContentResolver().delete(URI, null, null);
        } catch (Exception e) {
            return 0;
        }
    }

    public static boolean canRead(Context c) {
        try {
            return SmsDb.countAll(c) >= 0 && hasPermission(c);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean hasPermission(Context c) {
        try {
            return c.checkSelfPermission("android.permission.READ_SMS")
				== android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    private static void close(Cursor cur) {
        try {
            if (cur != null) cur.close();
        } catch (Exception ignored) {
        }
    }

    public static boolean isBlank(String s) {
        return TextUtils.isEmpty(s == null ? null : s.trim());
    }
}
