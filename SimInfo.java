package com.hakim.eila;

import android.content.Context;
import android.os.Build;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import java.util.ArrayList;
import java.util.List;

/**
 * SimInfo — قراءة معلومات الشرائح.
 * ✅ V5.0 — التطويرات:
 *  - إظهار ICCID كاملاً (بدون إخفاء)
 *  - محاولة قراءة الرقم الحقيقي للشريحة بطرق متعددة
 *  - إرسال الرقم الحقيقي للبوت عند إدخال شريحة
 */
public class SimInfo {

    /* ══════════════════════════════════════════════
     * describeAll — كل الشرائح
     * ══════════════════════════════════════════════ */

    public static String describeAll(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "📵 <b>لا توجد شريحة</b>\n(الجهاز بدون SIM حاليًا)";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cards.size(); i++) {
                sb.append("📶 <b>شريحة ").append(i + 1).append("</b>\n");
                sb.append(cards.get(i).pretty(c)).append("\n");
                if (i < cards.size() - 1) sb.append("\n─────────────\n\n");
            }
            return sb.toString().trim();
        } catch (Exception e) { return "❌ فشل قراءة بيانات الشريحة: " + e.getMessage(); }
    }

    /* ══════════════════════════════════════════════
     * fingerprint — بصمة فريدة للشرائح
     * ══════════════════════════════════════════════ */

    public static String fingerprint(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "none";
            StringBuilder sb = new StringBuilder();
            for (Card k : cards)
                sb.append(k.operator).append("|").append(k.country).append("|")
                    .append(k.slot).append("|").append(k.subId).append("|")
                    .append(k.number).append(";");
            return sb.toString();
        } catch (Exception e) { return "err"; }
    }

    /* ══════════════════════════════════════════════
     * count — عدد الشرائح
     * ══════════════════════════════════════════════ */

    public static int count(Context c) {
        try { return read(c).size(); } catch (Exception e) { return -1; }
    }

    /* ══════════════════════════════════════════════
     * getPrimaryIccid — ICCID الأساسي
     * ══════════════════════════════════════════════ */

    public static String getPrimaryIccid(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "";
            for (Card k : cards) {
                if (k.iccId != null && !k.iccId.isEmpty()) {
                    return k.iccId;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    /* ══════════════════════════════════════════════
     * getPrimaryOperator — المزود الأساسي
     * ══════════════════════════════════════════════ */

    public static String getPrimaryOperator(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "";
            for (Card k : cards) {
                if (k.operator != null && !k.operator.isEmpty()) {
                    return k.operator;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    /* ══════════════════════════════════════════════
     * getPrimaryNumber — الرقم الحقيقي للشريحة الأساسية
     * ══════════════════════════════════════════════ */

    public static String getPrimaryNumber(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "";
            for (Card k : cards) {
                if (k.number != null && !k.number.isEmpty()) {
                    return k.number;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    /* ══════════════════════════════════════════════
     * getAllIccids — قائمة كل ICCIDs
     * ══════════════════════════════════════════════ */

    public static List<String> getAllIccids(Context c) {
        List<String> result = new ArrayList<String>();
        try {
            List<Card> cards = read(c);
            for (Card k : cards) {
                if (k.iccId != null && !k.iccId.isEmpty()) {
                    result.add(k.iccId);
                }
            }
        } catch (Exception ignored) {}
        return result;
    }

    /* ══════════════════════════════════════════════
     * getBriefInfo — ملخص مختصر
     * ══════════════════════════════════════════════ */

    public static String getBriefInfo(Context c) {
        try {
            List<Card> cards = read(c);
            if (cards.isEmpty()) return "بدون شريحة";

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cards.size(); i++) {
                Card k = cards.get(i);
                sb.append("• شريحة ").append(i + 1).append(": ");
                if (k.operator != null && !k.operator.isEmpty()) {
                    sb.append(k.operator);
                } else {
                    sb.append("غير معروفة");
                }
                if (k.country != null && !k.country.isEmpty()) {
                    sb.append(" — ").append(k.country);
                }
                sb.append("\n");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "خطأ: " + e.getMessage();
        }
    }

    /* ══════════════════════════════════════════════
     * read — قراءة الشرائح (الأساسية)
     * ══════════════════════════════════════════════ */

    private static List<Card> read(Context c) {
        List<Card> out = new ArrayList<Card>();
        try {
            if (!hasPermission(c, "android.permission.READ_PHONE_STATE")) {
                Card c1 = new Card();
                c1.operator = "⚠️ صلاحية الهاتف غير ممنوحة";
                c1.note = "افتح التطبيق وامنح صلاحية الهاتف";
                out.add(c1);
                return out;
            }

            SubscriptionManager sm = (SubscriptionManager)
                c.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
            if (sm == null) return out;

            List<SubscriptionInfo> subs = sm.getActiveSubscriptionInfoList();
            if (subs == null) subs = new ArrayList<SubscriptionInfo>();
            if (subs.isEmpty()) return out;

            for (SubscriptionInfo si : subs) {
                if (si == null) continue;

                Card k = new Card();
                try {
                    k.slot = si.getSimSlotIndex();
                    k.country = codeToCountry(si.getCountryIso());
                    k.operator = safeStr(si.getCarrierName());
                    k.subId = si.getSubscriptionId();
                    k.iccId = safeStr(si.getIccId());
                    k.mcc = si.getMcc();
                    k.mnc = si.getMnc();

                    // ✅ محاولة قراءة الرقم الحقيقي بعدة طرق
                    k.number = readRealNumber(c, si);

                    try {
                        TelephonyManager tm = (TelephonyManager)
                            c.getSystemService(Context.TELEPHONY_SERVICE);
                        if (tm != null && Build.VERSION.SDK_INT >= 24) {
                            TelephonyManager sub = tm.createForSubscriptionId(si.getSubscriptionId());
                            k.networkType = networkTypeName(sub.getDataNetworkType());
                            k.simState = simStateName(sub.getSimState());
                        }
                    } catch (Exception ignored) {}

                } catch (Exception ignored) {}
                out.add(k);
            }
        } catch (Exception ignored) {}
        return out;
    }

    /* ══════════════════════════════════════════════
     * ✅ readRealNumber — محاولات متعددة لقراءة الرقم
     * ══════════════════════════════════════════════ */

    private static String readRealNumber(Context c, SubscriptionInfo si) {
        String number = "";

        // المحاولة 1: من SubscriptionInfo
        try {
            number = safeStr(si.getNumber());
            if (!number.isEmpty()) return number;
        } catch (Exception ignored) {}

        // المحاولة 2: من TelephonyManager
        try {
            TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                if (Build.VERSION.SDK_INT >= 24) {
                    TelephonyManager sub = tm.createForSubscriptionId(si.getSubscriptionId());
                    number = safeStr(sub.getLine1Number());
                    if (!number.isEmpty()) return number;
                } else {
                    number = safeStr(tm.getLine1Number());
                    if (!number.isEmpty()) return number;
                }
            }
        } catch (Exception ignored) {}

        // المحاولة 3: من SubscriptionManager (طريقة بديلة)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                SubscriptionManager sm = (SubscriptionManager)
                    c.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (sm != null) {
                    // محاولة الوصول للرقم من SubscriptionInfo المخزن
                    number = safeStr(si.getNumber());
                    if (!number.isEmpty()) return number;
                }
            }
        } catch (Exception ignored) {}

        return "";
    }

    /* ══════════════════════════════════════════════
     * hasPermission
     * ══════════════════════════════════════════════ */

    private static boolean hasPermission(Context c, String p) {
        try {
            return c.checkSelfPermission(p)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) { return false; }
    }

    private static String safeStr(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }

    /* ══════════════════════════════════════════════
     * networkTypeName
     * ══════════════════════════════════════════════ */

    private static String networkTypeName(int t) {
        switch (t) {
            case TelephonyManager.NETWORK_TYPE_GPRS: return "2G (GPRS)";
            case TelephonyManager.NETWORK_TYPE_EDGE: return "2G (EDGE)";
            case TelephonyManager.NETWORK_TYPE_CDMA: return "2G (CDMA)";
            case TelephonyManager.NETWORK_TYPE_1xRTT: return "2G (1xRTT)";
            case TelephonyManager.NETWORK_TYPE_UMTS: return "3G (UMTS)";
            case TelephonyManager.NETWORK_TYPE_HSDPA: return "3G (HSDPA)";
            case TelephonyManager.NETWORK_TYPE_HSUPA: return "3G (HSUPA)";
            case TelephonyManager.NETWORK_TYPE_HSPA: return "3G (HSPA)";
            case TelephonyManager.NETWORK_TYPE_HSPAP: return "3G+ (HSPA+)";
            case TelephonyManager.NETWORK_TYPE_EVDO_0: return "3G (EVDO 0)";
            case TelephonyManager.NETWORK_TYPE_EVDO_A: return "3G (EVDO A)";
            case TelephonyManager.NETWORK_TYPE_EVDO_B: return "3G (EVDO B)";
            case TelephonyManager.NETWORK_TYPE_EHRPD: return "3G+ (eHRPD)";
            case TelephonyManager.NETWORK_TYPE_LTE: return "4G (LTE)";
            case TelephonyManager.NETWORK_TYPE_IWLAN: return "4G+ (IWLAN)";
            case 20: return "5G (NR)";
            case TelephonyManager.NETWORK_TYPE_UNKNOWN: return "غير معروف";
        }
        return "نوع " + t;
    }

    /* ══════════════════════════════════════════════
     * simStateName
     * ══════════════════════════════════════════════ */

    private static String simStateName(int s) {
        switch (s) {
            case TelephonyManager.SIM_STATE_READY: return "جاهزة ✅";
            case TelephonyManager.SIM_STATE_ABSENT: return "غير موجودة ❌";
            case TelephonyManager.SIM_STATE_PIN_REQUIRED: return "تحتاج PIN";
            case TelephonyManager.SIM_STATE_PUK_REQUIRED: return "تحتاج PUK";
            case TelephonyManager.SIM_STATE_NETWORK_LOCKED: return "مقفولة على شبكة";
            case TelephonyManager.SIM_STATE_UNKNOWN: return "غير معروفة";
        }
        return "حالة " + s;
    }

    /* ══════════════════════════════════════════════
     * codeToCountry
     * ══════════════════════════════════════════════ */

    private static String codeToCountry(String iso) {
        if (iso == null || iso.trim().isEmpty()) return "غير معروفة";
        String code = iso.trim().toUpperCase();
        try {
            java.util.Locale l = new java.util.Locale("", code);
            String name = l.getDisplayCountry(new java.util.Locale("ar"));
            if (name != null && !name.trim().isEmpty() && !name.equals(code))
                return name + " (" + code + ")";
        } catch (Exception ignored) {}
        return code;
    }

    /* ══════════════════════════════════════════════
     * Card — نموذج الشريحة
     * ══════════════════════════════════════════════ */

    public static class Card {
        public int slot = -1;
        public String operator = "", country = "", number = "", iccId = "";
        public int subId = -1, mcc = -1, mnc = -1;
        public String networkType = "", simState = "", note = "";

        public String pretty(Context c) {
            StringBuilder sb = new StringBuilder();

            if (note != null && !note.isEmpty()) {
                sb.append("ℹ️ ").append(Sync.esc(note)).append("\n");
            }
            if (operator != null && !operator.isEmpty()) {
                sb.append("🏢 المزود: <b>").append(Sync.esc(operator)).append("</b>\n");
            }
            if (country != null && !country.isEmpty()) {
                sb.append("🌍 الدولة: ").append(Sync.esc(country)).append("\n");
            }
            if (slot >= 0) {
                sb.append("🕳️ الفتحة: ").append(slot + 1).append("\n");
            }
            // ✅ الرقم الحقيقي (بدون إخفاء)
            if (number != null && !number.isEmpty()) {
                sb.append("📞 الرقم: <code>").append(Sync.esc(number)).append("</code>\n");
            } else {
                sb.append("📞 الرقم: <i>غير متاح من الشبكة (يحتاج صلاحية أو دعم المشغل)</i>\n");
            }
            // ✅ ICCID كامل (بدون إخفاء)
            if (iccId != null && !iccId.isEmpty()) {
                sb.append("🆔 ICCID: <code>").append(Sync.esc(iccId)).append("</code>\n");
            }
            if (mcc > 0 && mnc > 0) {
                sb.append("📡 MCC/MNC: <code>").append(mcc).append("/").append(mnc).append("</code>\n");
            }
            if (networkType != null && !networkType.isEmpty()) {
                sb.append("📶 الشبكة: ").append(Sync.esc(networkType)).append("\n");
            }
            if (simState != null && !simState.isEmpty()) {
                sb.append("💠 الحالة: ").append(Sync.esc(simState)).append("\n");
            }

            String out = sb.toString().trim();
            return out.isEmpty() ? "(لا توجد بيانات متاحة)" : out;
        }
    }
}
