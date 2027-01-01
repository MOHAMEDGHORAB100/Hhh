package com.hakim.eila;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * MmsDeliver — مستقبل MMS.
 *
 * ✅ V2.0 — التبسيط:
 *  - حذف الرسالة الوهمية للمستخدم (لا فائدة)
 *  - تسجيل فقط في السجل
 */
public class MmsDeliver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (context == null || intent == null) return;

            try {
                Telegram.journal(context.getApplicationContext(),
								 "📎 وصل MMS (غير مدعوم للاستقبال)");
            } catch (Exception ignored) {}

        } catch (Exception ignored) {}
    }
}
