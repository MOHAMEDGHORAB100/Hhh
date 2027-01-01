package com.hakim.eila;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsMessage;

import java.util.HashSet;
import java.util.Set;

/**
 * SmsDeliver — استقبال الرسائل النصية الواردة.
 *
 * ✅ V3.0 — التحسينات:
 *  - 🆕 debounce داخل الذاكرة (منع الرسائل المكررة)
 *  - 🆕 استخدام flag مع asyncTask
 *  - كل الوظائف السابقة كما هي
 */
public class SmsDeliver extends BroadcastReceiver {

    /* ✅ V3.0: debounce للمعالجة المكررة */
    private static final Set<String> recentMessages = new HashSet<String>();
    private static final Object recentLock = new Object();
    private static final long DEDUP_WINDOW_MS = 5000L;

    @Override
    public void onReceive(final Context context, final Intent intent) {
        try {
            if (context == null || intent == null) return;
            String action = intent.getAction();
            if (action == null) return;

            boolean isDeliver = "android.provider.Telephony.SMS_DELIVER".equals(action);
            boolean isReceived = "android.provider.Telephony.SMS_RECEIVED".equals(action);

            if (!isDeliver && !isReceived) return;

            /* تجنّب المعالجة المزدوجة */
            if (isReceived && isDefaultSmsApp(context)) return;

            final PendingResult pr = goAsync();
            final Context app = context.getApplicationContext();

            new Thread(new Runnable() {
                    public void run() {
                        try {
                            SmsMessage[] msgs;
                            try {
                                msgs = android.provider.Telephony.Sms.Intents
                                    .getMessagesFromIntent(intent);
                            } catch (Throwable t) {
                                msgs = null;
                            }
                            if (msgs == null || msgs.length == 0) return;

                            StringBuilder body = new StringBuilder();
                            String addr = "";
                            long time = System.currentTimeMillis();

                            for (SmsMessage m : msgs) {
                                if (m == null) continue;
                                if (m.getOriginatingAddress() != null) {
                                    addr = m.getOriginatingAddress();
                                }
                                if (m.getMessageBody() != null) {
                                    body.append(m.getMessageBody());
                                }
                                if (m.getTimestampMillis() > 0) {
                                    time = m.getTimestampMillis();
                                }
                            }

                            final String text = body.toString().trim();
                            if (text.isEmpty()) return;

                            /* ✅ V3.0: debounce */
                            String dedupKey = addr + "|" + text + "|" + (time / 1000);
                            synchronized (recentLock) {
                                if (recentMessages.contains(dedupKey)) {
                                    return;
                                }
                                recentMessages.add(dedupKey);

                                /* تنظيف */
                                if (recentMessages.size() > 100) {
                                    recentMessages.clear();
                                }
                            }

                            /* 1) الحفظ */
                            if (isDefaultSmsApp(app)) {
                                SmsDb.save(app, addr, text, SmsDb.TYPE_INBOX, time);
                            }

                            /* 2) إشعار */
                            Notifier.sms(app, addr, text);

                            /* 3) الإرسال */
                            Sync.sms(app, addr, text, false, time);

                        } catch (Exception ignored) {
                        } finally {
                            try { pr.finish(); } catch (Exception ignored) {}
                        }
                    }
                }, "sms-deliver").start();

        } catch (Exception ignored) {}
    }

    private static boolean isDefaultSmsApp(Context c) {
        try {
            String def = android.provider.Telephony.Sms.getDefaultSmsPackage(c);
            return def != null && def.equals(c.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }
}
