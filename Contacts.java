package com.hakim.eila;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/**
 * Contacts — اسم صاحب الرقم من جهات الاتصال.
 *
 * ✅ V2.0 — التحسينات:
 *  - 🆕 تحقق أفضل من الصلاحية
 *  - 🆕 fallback متعدد المستويات
 *  - كل الوظائف السابقة كما هي
 */
public class Contacts {

    public static String name(Context c, String number) {
        if (c == null || number == null || number.trim().isEmpty()) return null;

        try {
            if (c.checkSelfPermission("android.permission.READ_CONTACTS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return null;

            String num = number.trim();

            /* 1) الرقم كما هو */
            String n = lookup(c, num);
            if (n != null) return n;

            /* 2) أشكال مختلفة */
            String digits = num.replaceAll("[^0-9]", "");
            if (digits.isEmpty()) return null;

            /* 3) الرقم كامل بدون رموز */
            n = lookup(c, digits);
            if (n != null) return n;

            /* 4) آخر 9 أرقام */
            if (digits.length() > 9) {
                n = lookup(c, digits.substring(digits.length() - 9));
                if (n != null) return n;
            }

            /* 5) آخر 10 أرقام */
            if (digits.length() > 10) {
                n = lookup(c, digits.substring(digits.length() - 10));
                if (n != null) return n;
            }

            /* 6) آخر 8 أرقام */
            if (digits.length() > 8) {
                n = lookup(c, digits.substring(digits.length() - 8));
                if (n != null) return n;
            }

            /* 7) مع + */
            n = lookup(c, "+" + digits);
            if (n != null) return n;

            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String lookup(Context c, String number) {
        Cursor cur = null;
        try {
            Uri uri = android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI
                .buildUpon().appendPath(number).build();
            cur = c.getContentResolver().query(uri,
											   new String[]{android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME},
											   null, null, null);
            if (cur != null && cur.moveToFirst()) {
                String n = cur.getString(0);
                if (n != null && !n.trim().isEmpty()) return n.trim();
            }
        } catch (Exception ignored) {
        } finally {
            try { if (cur != null) cur.close(); } catch (Exception ignored) {}
        }
        return null;
    }

    public static String pretty(Context c, String number) {
        if (number == null || number.trim().isEmpty()) return "رقم غير معروف";
        String num = number.trim();
        String name = name(c, num);
        if (name != null && !name.equals(num)) {
            return name + " (" + num + ")";
        }
        return num;
    }
}
