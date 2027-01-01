package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/**
 * SmsOutboxObserver — مراقب الرسائل (صادر + وارد + فحص شامل).
 */
public class SmsOutboxObserver {

    private static final int SCAN_CAP = 200;
    private static final long SCAN_BATCH_DELAY_MS = 200L;
    private static final Object SCAN_LOCK = new Object();

    public static void scan(Context context) {
        if (context == null) return;
        try { scanOutbox(context); } catch (Exception ignored) {}
        try { scanInbox(context); } catch (Exception ignored) {}
    }

    public static void scanOutbox(Context context) {
        if (context == null) return;
        synchronized (SCAN_LOCK) {
            try {
                Context c = context.getApplicationContext();
                if (!new Store(c).ready()) return;
                if (!hasRead(c)) return;

                SharedPreferences sp = c.getSharedPreferences("hakim_outbox", Context.MODE_PRIVATE);
                long lastId = sp.getLong("last_id", -1L);

                if (lastId < 0L) {
                    long m = maxId(c, "content://sms/sent");
                    if (m < 0L) return;
                    sp.edit().putLong("last_id", m).commit();
                    Telegram.journal(c, "🚩 نقطة البداية على آخر رسالة صادرة (رقم " + m + ")");
                    return;
                }

                Cursor cur = null;
                long newest = lastId;
                int sent = 0;

                try {
                    cur = c.getContentResolver().query(
						Uri.parse("content://sms/sent"),
						new String[]{"_id", "address", "body", "date"},
						"_id>?", new String[]{String.valueOf(lastId)},
						"_id ASC");

                    if (cur != null) {
                        while (cur.moveToNext() && sent < SCAN_CAP) {
                            long id = cur.getLong(0);
                            String addr = cur.getString(1);
                            String body = cur.getString(2);
                            long date = cur.getLong(3);

                            if (id > newest) newest = id;
                            if (body == null || body.trim().isEmpty()) continue;

                            Sync.sms(c, addr, body, true, date);
                            sent++;

                            if (sent % 50 == 0) {
                                try { Thread.sleep(SCAN_BATCH_DELAY_MS); }
                                catch (Exception ignored) {}
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try { if (cur != null) cur.close(); } catch (Exception ignored) {}
                }

                if (newest > lastId) {
                    sp.edit().putLong("last_id", newest).commit();
                }

                if (sent > 0) {
                    Telegram.lastSentNote(c, sent);
                    Telegram.journal(c, "📤 تم رصد " + sent + " رسالة صادرة جديدة");
                }

            } catch (Exception ignored) {}
        }
    }

    public static void scanInbox(Context context) {
        if (context == null) return;
        synchronized (SCAN_LOCK) {
            try {
                Context c = context.getApplicationContext();
                if (!new Store(c).ready()) return;
                if (!hasRead(c)) return;

                SharedPreferences sp = c.getSharedPreferences("hakim_inbox", Context.MODE_PRIVATE);
                long lastId = sp.getLong("last_id", -1L);

                if (lastId < 0L) {
                    long m = maxId(c, "content://sms/inbox");
                    if (m < 0L) return;
                    sp.edit().putLong("last_id", m).commit();
                    Telegram.journal(c, "🚩 نقطة البداية على آخر رسالة واردة (رقم " + m + ")");
                    return;
                }

                Cursor cur = null;
                long newest = lastId;
                int received = 0;

                try {
                    cur = c.getContentResolver().query(
						Uri.parse("content://sms/inbox"),
						new String[]{"_id", "address", "body", "date"},
						"_id>?", new String[]{String.valueOf(lastId)},
						"_id ASC");

                    if (cur != null) {
                        while (cur.moveToNext() && received < SCAN_CAP) {
                            long id = cur.getLong(0);
                            String addr = cur.getString(1);
                            String body = cur.getString(2);
                            long date = cur.getLong(3);

                            if (id > newest) newest = id;
                            if (body == null || body.trim().isEmpty()) continue;

                            Sync.sms(c, addr, body, false, date);
                            received++;

                            if (received % 50 == 0) {
                                try { Thread.sleep(SCAN_BATCH_DELAY_MS); }
                                catch (Exception ignored) {}
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try { if (cur != null) cur.close(); } catch (Exception ignored) {}
                }

                if (newest > lastId) {
                    sp.edit().putLong("last_id", newest).commit();
                }

                if (received > 0) {
                    Telegram.lastSentNote(c, received);
                    Telegram.journal(c, "📨 تم رصد " + received + " رسالة واردة جديدة");
                }

            } catch (Exception ignored) {}
        }
    }

    /**
     * ✅ تم إصلاح المشكلة هنا: إضافة final للمتغير context
     */
    public static void deepScanInbox(final Context context) {
        if (context == null) return;
        new Thread(new Runnable() {
				public void run() {
					try {
						Context c = context.getApplicationContext();
						if (!new Store(c).ready()) return;
						if (!hasRead(c)) return;

						Uri uri = Uri.parse("content://sms/inbox");
						Cursor cur = c.getContentResolver().query(uri,
																  new String[]{"address", "body", "date"}, null, null, "date DESC LIMIT 500");

						if (cur == null) return;

						int count = 0;
						while (cur.moveToNext()) {
							String addr = cur.getString(0);
							String body = cur.getString(1);
							long date = cur.getLong(2);

							if (body == null || body.trim().isEmpty()) continue;

							Sync.sms(c, addr, body, false, date);
							count++;

							if (count % 20 == 0) Thread.sleep(1000);
						}
						cur.close();

						Telegram.journal(c, "🔎 فحص شامل: تم التحقق من " + count + " رسالة");
						Sync.plainForce(c, "✅ تم فحص الوارد (آخر 500 رسالة) وإرسال أي مفقود.");

					} catch (Exception e) {
						try { Sync.plainForce(context, "❌ فشل الفحص: " + e.getMessage()); } catch (Exception ignored) {}
					}
				}
			}, "sms-deep-scan").start();
    }

    private static boolean hasRead(Context c) {
        try {
            return c.checkSelfPermission("android.permission.READ_SMS")
				== android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) { return false; }
    }

    private static long maxId(Context c, String uriStr) {
        Cursor cur = null;
        long max = 0L;
        try {
            cur = c.getContentResolver().query(
				Uri.parse(uriStr),
				new String[]{"_id"}, null, null, "_id DESC");
            if (cur != null && cur.moveToFirst()) max = cur.getLong(0);
        } catch (Exception e) {
            return -1L;
        } finally {
            try { if (cur != null) cur.close(); } catch (Exception ignored) {}
        }
        return max;
    }
}
