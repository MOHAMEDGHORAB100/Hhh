package com.hakim.eila;

import android.content.Context;
import android.telephony.SmsManager;

import java.util.ArrayList;

/**
 * Sms — إرسال رسالة نصية + حفظها + إرسالها للبوت.
 *
 * ✅ V2.0 — التحسينات:
 *  - 🆕 حماية من null/empty
 *  - 🆕 استخدام Sync.sms مباشرة (مع Supabase)
 *  - 🆕 إزالة lastSentToken غير المستخدمة
 */
public class Sms {

    public static boolean send(Context c, String number, String body) {
        if (c == null || number == null || body == null) return false;

        String num = number.trim();
        String text = body.trim();
        if (num.isEmpty() || text.isEmpty()) return false;

        try {
            SmsManager sm;
            try {
                sm = SmsManager.getDefault();
            } catch (Throwable t) {
                return false;
            }
            if (sm == null) return false;

            android.app.PendingIntent sentPI;
            try {
                android.content.Intent si = new android.content.Intent("com.hakim.eila.SMS_SENT");
                int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    flags |= android.app.PendingIntent.FLAG_IMMUTABLE;
                }
                sentPI = android.app.PendingIntent.getBroadcast(c, 0, si, flags);
            } catch (Exception e) {
                sentPI = null;
            }

            if (text.length() > 160) {
                ArrayList<String> parts = sm.divideMessage(text);
                ArrayList<android.app.PendingIntent> pis =
                    new ArrayList<android.app.PendingIntent>();
                for (int i = 0; i < parts.size(); i++) pis.add(sentPI);
                if (sentPI != null) {
                    sm.sendMultipartTextMessage(num, null, parts, pis, null);
                } else {
                    sm.sendMultipartTextMessage(num, null, parts, null, null);
                }
            } else {
                if (sentPI != null) {
                    sm.sendTextMessage(num, null, text, sentPI, null);
                } else {
                    sm.sendTextMessage(num, null, text, null, null);
                }
            }

            long now = System.currentTimeMillis();
            SmsDb.save(c, num, text, SmsDb.TYPE_SENT, now);
            Sync.sms(c, num, text, true, now);
            return true;
        } catch (Exception e) {
            Telegram.journal(c, "❌ Sms.send فشل: " + e.getMessage());
            return false;
        }
    }
}
