package com.hakim.eila;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class KeywordLogTextUtils {

    private static final int MAX_LEN = 400;

    public static final String[] EMPTY_HINTS = {
        "مراسلة", "message", "اكتب رسالة", "type a message",
        "type a message...", "type message", "رسالة"
    };

    public static final String[] MEDIA_HINTS = {
        "صورة", "photo", "image", "فيديو", "video",
        "رسالة صوتية", "voice message", "audio",
        "مستند", "document", "file", "ملصق", "sticker",
        "جهة اتصال", "contact", "موقع", "location",
        "وسائط", "media", "GIF"
    };

    public static final String[] NOT_A_CHAT = {
        "الرسائل غير المقروءة", "unread messages",
        "الرسائل المقروءة", "read messages",
        "الرسائل المؤرشفة", "archived",
        "المفضلة", "favorites",
        "الرسائل المحذوفة", "deleted messages",
        "قائمة الحظر", "blocked contacts",
        "الإعدادات", "settings",
        "الملف الشخصي", "profile",
        "جهات الاتصال", "contacts",
        "المجموعات", "groups",
        "البث", "broadcast",
        "الحالة", "status",
        "المكالمات", "calls",
        "الكاميرا", "camera",
        "الأرشيف", "archive",
        "المزيد", "more",
        "جديد", "new chat",
        "محادثة جديدة", "new conversation",
        "جهازي", "my device",
        "الأجهزة المرتبطة", "linked devices",
        "الأجهزة", "devices",
        "الجهاز", "device",
        "المرتبطة", "linked"
    };

    public static final String[] NOISE_TEXTS = {
        "رسالة واحدة غير مقروءة", "1 رسالة واحدة غير مقروءة",
        "رسائل غير مقروءة", "unread message", "unread messages",
        "اضغط لتحميل", "tap to download",
        "انتظر التحميل", "waiting for download",
        "جاري التحميل", "downloading",
        "تم الحذف", "deleted",
        "رسالة محذوفة", "message deleted",
        "🔒 الرسائل والمكالمات مشفرة تماما بين الطرفين، ولا يمكن إلا للأشخاص المشاركين في هذه الدردشة قراءتها أو الاستماع إليها أو مشاركتها. معرفة المزيد",
        "🔒 الرسائل والمكالمات مشفرة تماماً بين الطرفين، ولا يمكن إلا للأشخاص المشاركين في هذه الدردشة قراءتها أو الاستماع إليها أو مشاركتها. معرفة المزيد",
        "الرسائل والمكالمات مشفرة", "الرسائل والمكالمات مشفرة تماماً",
        "معرفة المزيد", "learn more",
        "غير مقروءة", "غير مقروء", "unread"
    };

    public static final String[] CHECK_KEYWORDS = {
        "sent", "delivered", "read", "sending", "pending", "clock", "waiting",
        "check", "double check", "تم الإرسال", "تم التسليم", "تم الاستلام",
        "تم القراءة", "قُرئت", "قيد الإرسال", "جاري الإرسال", "في الانتظار",
        "أُرسلت", "أُسلمت"
    };

    public static final String[] UNREAD_KEYWORDS = {
        "غير مقروء", "غير مقروءة", "unread",
        "رسالة غير مقروءة", "رسائل غير مقروءة",
        "unread message", "unread messages"
    };

    public static final String[] DELETED_MESSAGES = {
        "تم حذف هذه الرسالة", "🚫 تم حذف هذه الرسالة", "🚫 تم حذف هذه الرسالة.",
        "حُذفت هذه الرسالة", "حذف هذه الرسالة", "لقد حذفت هذه الرسالة",
        "تم حذف الرسالة", "🚫 تم حذف رسالة", "هذه الرسالة تم حذفها",
        "رسالة محذوفة", "رسالة تم حذفها",
        "this message was deleted", "🚫 this message was deleted",
        "you deleted this message", "🚫 you deleted this message",
        "message deleted", "this message has been deleted",
        "deleted message"
    };

    public static final String[] WAITING_MESSAGES = {
        "في انتظار هذه الرسالة",
        "في انتظار هذه الرسالة، قد يستغرق ذلك بعض الوقت. معرفة المزيد",
        "في انتظار هذه الرسالة، قد يستغرق ذلك بعض الوقت",
        "في انتظار هذه الرسالة ، قد يستغرق ذلك بعض الوقت . معرفة المزيد",
        "في انتظار هذه الرسالة. قد يستغرق ذلك بعض الوقت. معرفة المزيد",
        "في انتظار هذه الرسالة. قد يستغرق ذلك بعض الوقت",
        "⏳ في انتظار هذه الرسالة",
        "⏳ في انتظار هذه الرسالة، قد يستغرق ذلك بعض الوقت. معرفة المزيد",
        "انتظار هذه الرسالة", "انتظر هذه الرسالة",
        "هذه الرسالة في انتظار", "في انتظار الرسالة",
        "waiting for this message",
        "waiting for this message. this may take a while. learn more",
        "waiting for this message, this may take a while",
        "waiting for this message. this may take a while",
        "⏳ waiting for this message",
        "this message is waiting", "waiting for message"
    };

    private static final String[] CALL_KEYWORDS = {
        "اضغط لمعاودة الاتصال", "اضغط لمعاودة الإتصال", "اضغط لمعاودة اتصال",
        "مكالمة صوتية فائتة", "مكالمة فيديو فائتة",
        "مكالمة صوتية صادرة", "مكالمة فيديو صادرة",
        "مكالمة صوتية واردة", "مكالمة فيديو واردة",
        "مكالمة صوتية", "مكالمة فيديو", "مكالمة فائتة",
        "missed voice call", "missed video call", "tap to call back",
        "tap to call", "voice call", "video call", "call back", "missed call"
    };

    private static final String[] FORWARDED_TAGS = {
        "مُعاد توجيهها", "معاد توجيهها", "مُعاد توجيهه", "معاد توجيهه",
        "إعادة توجيه", "اعادة توجيه", "forwarded", "forwarded message"
    };

    private static final String[] CONTACT_CARD_KEYWORDS = {
        "ليس ضمن جهات الاتصال", "لا توجد مجموعات مشتركة", "أدوات الأمان",
        "ادوات الامان", "not in your contacts", "no groups in common",
        "security tools", "رقم هاتف من"
    };

    private static final String[] DEVICE_CARD_KEYWORDS = {
        "جهازي", "my device", "الجهاز الحالي", "current device",
        "الأجهزة المرتبطة", "linked devices", "إدارة الأجهزة", "manage devices",
        "تسجيل الخروج من جميع الأجهزة", "log out of all devices",
        "متصفح", "browser", "whatsapp web", "واتساب ويب",
        "windows", "macos", "linux", "chrome", "firefox", "safari", "opera", "edge"
    };

    public static String cleanInvisible(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\u200E' || ch == '\u200F' || ch == '\u200B'
                || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF' || ch == '\u00A0') continue;
            sb.append(ch);
        }
        return sb.toString().trim();
    }

    public static String readTextFromNodeExact(AccessibilityNodeInfo node) {
        if (node == null) return null;
        try {
            CharSequence txt = node.getText();
            if (txt != null && txt.length() > 0) return txt.toString();
            CharSequence desc = node.getContentDescription();
            if (desc != null && desc.length() > 0) return desc.toString();
            return null;
        } catch (Exception x) { return null; }
    }

    public static String getAllTextFromNode(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 5) return "";
        StringBuilder sb = new StringBuilder();
        try {
            CharSequence t = node.getText();
            if (t != null && t.length() > 0) sb.append(t).append(" ");
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { sb.append(getAllTextFromNode(child, depth + 1)).append(" "); child.recycle(); }
            }
        } catch (Exception ignored) {}
        return sb.toString().trim();
    }

    public static String textOf(AccessibilityEvent e) {
        try {
            List<CharSequence> list = e.getText();
            if (list == null || list.isEmpty()) return "";
            StringBuilder b = new StringBuilder();
            for (CharSequence cs : list) if (cs != null) b.append(cs);
            return b.toString().trim();
        } catch (Exception x) { return ""; }
    }

    public static String cleanMessageText(String text, String kind) {
        if (text == null) return "";
        String t = text.trim();
        t = t.replaceAll("\\s*\\d{1,2}:\\d{2}\\s*(ص|م|AM|PM)?\\s*$", "");
        t = t.replaceAll("\\s*(تم التعديل|edited)\\s*$", "");
        return t.trim();
    }

    public static String normalizeForCompare(String text) {
        if (text == null) return "";
        String t = cleanInvisible(text);
        t = t.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "");
        t = t.replaceAll("^[\\p{P}\\s]+|[\\p{P}\\s]+$", "");
        t = t.replaceAll("\\s+", " ").trim();
        return t.toLowerCase(Locale.US);
    }

    public static boolean isSameMessageText(String a, String b) {
        if (a == null || b == null) return false;
        String na = normalizeForCompare(a);
        String nb = normalizeForCompare(b);
        if (na.isEmpty() || nb.isEmpty()) return false;
        return na.equals(nb);
    }

    public static boolean isForwardedTag(String text) {
        if (text == null) return false;
        String t = cleanInvisible(text).trim();
        if (t.isEmpty() || t.length() > 30) return false;
        String lower = t.toLowerCase(Locale.US);
        String stripped = lower.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").trim();
        for (String f : FORWARDED_TAGS) {
            String fl = f.toLowerCase(Locale.US);
            if (lower.equals(fl) || stripped.equals(fl)) return true;
        }
        return false;
    }

    public static boolean hasForwardedTag(String text) {
        if (text == null) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US);
        for (String f : FORWARDED_TAGS) {
            if (t.contains(f.toLowerCase(Locale.US))) return true;
        }
        return false;
    }

    public static String extractRealContentFromBubble(AccessibilityNodeInfo bubble) {
        if (bubble == null) return null;
        try {
            List<String> all = new ArrayList<String>();
            collectAllTexts(bubble, all, 0);
            StringBuilder sb = new StringBuilder();
            for (String t : all) {
                if (t == null || t.trim().isEmpty()) continue;
                if (isForwardedTag(t) || isEmptyHint(t) || isCheckMarkText(t) || isTimestamp(t) || isKnownWhatsAppUI(t)) continue;
                if (sb.length() > 0) sb.append(" ");
                sb.append(t.trim());
            }
            String result = sb.toString().trim();
            return result.isEmpty() ? null : result;
        } catch (Exception e) { return null; }
    }

    private static void collectAllTexts(AccessibilityNodeInfo node, List<String> out, int depth) {
        if (node == null || depth > 8) return;
        try {
            CharSequence text = node.getText();
            if (text != null && text.length() > 0) {
                String t = cleanInvisible(text.toString());
                if (!t.isEmpty()) out.add(t);
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { collectAllTexts(child, out, depth + 1); child.recycle(); }
            }
        } catch (Exception ignored) {}
    }

    public static boolean isContactInfoCard(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US);
        int matches = 0;
        for (String kw : CONTACT_CARD_KEYWORDS) if (t.contains(kw.toLowerCase(Locale.US))) matches++;
        if (matches >= 2) return true;
        if (t.length() > 60 && t.contains("•") && t.contains("رقم")) return true;
        return false;
    }

    public static boolean isDeviceInfoCard(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        if (t.length() > 200) return false;
        int matches = 0;
        for (String kw : DEVICE_CARD_KEYWORDS) if (t.contains(kw.toLowerCase(Locale.US))) matches++;
        return matches >= 2;
    }

    public static boolean isWhatsAppCall(String text) {
        if (text == null) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        if (t.isEmpty() || t.length() > 120) return false;
        for (String k : CALL_KEYWORDS) if (t.contains(k.toLowerCase(Locale.US))) return true;
        return false;
    }

    public static String getCallType(String text) {
        if (text == null) return "voice";
        String t = cleanInvisible(text).toLowerCase(Locale.US);
        if (t.contains("فيديو") || t.contains("video")) return "video";
        return "voice";
    }

    public static boolean isMissedCall(String text) {
        if (text == null) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        if (t.contains("مرفوضة") || t.contains("ملغاة") || t.contains("rejected") || t.contains("declined") || t.contains("cancelled") || t.contains("canceled")) return false;
        if (t.contains("فائتة") || t.contains("فايتة") || t.contains("missed")) return true;
        if (t.contains("اضغط لمعاودة")) return true;
        if (t.contains("صادرة") || t.contains("outgoing")) return false;
        return false;
    }

    public static boolean isRejectedCall(String text) {
        if (text == null) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        return t.contains("مرفوضة") || t.contains("ملغاة") || t.contains("rejected") || t.contains("declined") || t.contains("cancelled") || t.contains("canceled");
    }

    public static String describeCall(String text) {
        if (text == null) return "📞 مكالمة";
        String t = cleanInvisible(text).toLowerCase(Locale.US);
        boolean video = t.contains("فيديو") || t.contains("video");
        String typeLabel = video ? "فيديو" : "صوتية";
        if (isRejectedCall(text)) return "🚫 مكالمة " + typeLabel + " مرفوضة";
        if (isMissedCall(text)) return "❌ مكالمة " + typeLabel + " فائتة";
        if (t.contains("صادرة") || t.contains("outgoing")) return "📤 مكالمة " + typeLabel + " صادرة";
        if (t.contains("اضغط لمعاودة")) return "❌ مكالمة " + typeLabel + " فائتة";
        return "📞 مكالمة " + typeLabel;
    }

    public static boolean isDeletedMessage(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        String stripped = t.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").trim();
        for (String d : DELETED_MESSAGES) {
            String dl = d.toLowerCase(Locale.US).trim();
            String dlStripped = dl.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").trim();
            if (t.equals(dl) || stripped.equals(dlStripped)) return true;
            if (d.length() > 15 && (t.contains(dl) || stripped.contains(dlStripped))) return true;
        }
        return false;
    }

    public static boolean isWaitingMessage(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        String t = cleanInvisible(text).toLowerCase(Locale.US).trim();
        String stripped = t.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").trim();
        for (String w : WAITING_MESSAGES) {
            String wl = w.toLowerCase(Locale.US).trim();
            String wlStripped = wl.replaceAll("[\\p{So}\\p{Cn}\\p{Cs}\\p{Sk}]", "").trim();
            if (t.equals(wl) || stripped.equals(wlStripped)) return true;
        }
        if (t.contains("في انتظار هذه الرسالة") || stripped.contains("في انتظار هذه الرسالة")) return true;
        if (t.contains("waiting for this message") || stripped.contains("waiting for this message")) return true;
        return false;
    }

    public static boolean shouldSkipMessage(String text) {
        return isDeletedMessage(text) || isWaitingMessage(text);
    }

    public static boolean isEmptyHint(String text) {
        if (text == null) return true;
        String t = cleanInvisible(text).toLowerCase(Locale.US);
        if (t.isEmpty()) return true;
        for (String h : EMPTY_HINTS) if (t.equals(h.toLowerCase(Locale.US))) return true;
        return false;
    }

    public static boolean isTimestamp(String t) {
        if (t == null) return true;
        if (t.matches(".*\\d{1,2}:\\d{2}.*")) return true;
        if (t.matches(".*\\d{1,2}/\\d{1,2}.*")) return true;
        if (t.matches(".*\\d{1,2}-\\d{1,2}.*")) return true;
        String[] timeWords = {"اليوم", "أمس", "الآن", "Today", "Yesterday", "Now"};
        for (String w : timeWords) if (t.equalsIgnoreCase(w)) return true;
        return false;
    }

    public static boolean isKnownWhatsAppUI(String text) {
        if (text == null) return true;
        String t = cleanInvisible(text.trim());
        String[] ignore = {
            "WhatsApp", "واتساب", "الرسائل", "Chats", "المحادثات",
            "Status", "الحالة", "Calls", "المكالمات", "Online", "متصل الآن",
            "typing...", "يكتب...", "Search", "بحث", "Camera", "الكاميرا",
            "Attach", "إرفاق", "الرد", "Reply", "Forward", "تحويل",
            "Copy", "نسخ", "Delete", "حذف", "Info", "معلومات",
            "Group", "مجموعة", "Mute", "كتم", "Unmute", "إلغاء الكتم",
            "Exit", "خروج", "Media", "وسائط", "Links", "روابط",
            "Docs", "مستندات", "Archive", "أرشفة", "Pin", "تثبيت",
            "Mark as read", "تحديد كمقروء", "Select all", "تحديد الكل",
            "إرسال", "مراسلة", "Message", "Type a message", "اكتب رسالة",
            "جهازي", "My device",
            "الأجهزة المرتبطة", "Linked devices",
            "الأجهزة", "Devices",
            "الرسائل غير المقروءة", "Unread messages",
            "الرسائل المقروءة", "Read messages",
            "المرتبطة", "Linked"
        };
        for (String s : ignore) if (t.equalsIgnoreCase(s)) return true;
        return false;
    }

    public static boolean isNoiseText(String t) {
        if (t == null || t.trim().isEmpty()) return true;
        String lower = t.trim().toLowerCase(Locale.US);
        for (String n : NOISE_TEXTS) if (lower.equals(n.toLowerCase(Locale.US))) return true;
        for (String n : NOISE_TEXTS) if (n.length() > 20 && lower.contains(n.toLowerCase(Locale.US))) return true;
        if (lower.matches("^\\d+\\s*(رسالة|رسائل|message|messages).*")) return true;
        if (lower.contains("غير مقروء") || lower.contains("unread")) {
            if (lower.length() < 40) return true;
        }
        if (lower.contains("الرسائل والمكالمات مشفرة")) return true;
        if (lower.contains("messages and calls are end-to-end encrypted")) return true;
        return false;
    }

    public static boolean isEncryptionNotice(String t) {
        if (t == null) return false;
        String lower = t.toLowerCase(Locale.US);
        return lower.contains("الرسائل والمكالمات مشفرة") || lower.contains("messages and calls are end-to-end encrypted") || lower.contains("🔒 الرسائل");
    }

    public static boolean isNotAChat(String title) {
        if (title == null) return true;
        String t = cleanInvisible(title).toLowerCase(Locale.US).trim();
        for (String n : NOT_A_CHAT) if (t.equals(n.toLowerCase(Locale.US))) return true;
        if (t.contains("غير المقروء") || t.contains("unread")) return true;
        if (t.equals("جهازي") || t.equals("my device")) return true;
        return false;
    }

    public static boolean isCheckMarkText(String t) {
        if (t == null) return false;
        String trimmed = t.trim().replace("\uFE0F", "");
        if (trimmed.isEmpty()) return false;
        return isStatusMark(trimmed);
    }

    public static boolean isStatusMark(String t) {
        if (t == null || t.isEmpty()) return false;
        String trimmed = t.trim().replace("\uFE0F", "");
        if (trimmed.isEmpty()) return false;
        return trimmed.equals("✓") || trimmed.equals("✓✓") || trimmed.equals("✔") || trimmed.equals("✔✔")
            || trimmed.equals("√") || trimmed.equals("√√") || trimmed.equals("⏱") || trimmed.equals("⏱️")
            || trimmed.equals("🕐") || trimmed.equals("🕓") || trimmed.equals("🕕") || trimmed.equals("🕗")
            || trimmed.equals("⏰") || trimmed.equals("❌") || trimmed.equals("❗")
            || trimmed.contains("✓") || trimmed.contains("✔") || trimmed.contains("√");
    }

    public static boolean hasAnyStatusMark(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            CharSequence text = node.getText();
            if (text != null && isStatusMark(text.toString())) return true;
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().toLowerCase(Locale.US);
                for (String kw : CHECK_KEYWORDS) if (d.contains(kw.toLowerCase(Locale.US))) return true;
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasAnyStatusMark(child); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String detectStatusMark(AccessibilityNodeInfo node) {
        if (node == null) return "";
        try {
            CharSequence text = node.getText();
            if (text != null) { String t = text.toString().trim(); if (isCheckMarkText(t)) return t; }
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().toLowerCase(Locale.US);
                if (d.contains("read") || d.contains("مقروءة") || d.contains("قراءة")) return "✓✓";
                if (d.contains("delivered") || d.contains("تسليم") || d.contains("وصلت")) return "✓✓";
                if (d.contains("sent") || d.contains("أرسلت") || d.contains("إرسال")) return "✓";
                if (d.contains("pending") || d.contains("انتظار") || d.contains("clock")) return "🕐";
                if (d.contains("failed") || d.contains("فشل")) return "❌";
            }
            CharSequence cls = node.getClassName();
            if (cls != null && cls.toString().contains("ImageView")) {
                Rect b = new Rect(); node.getBoundsInScreen(b);
                if (b.width() < 50 && b.height() < 50 && b.width() > 0) {
                    CharSequence cd = node.getContentDescription();
                    if (cd != null) {
                        String d = cd.toString().toLowerCase(Locale.US);
                        if (d.contains("read") || d.contains("مقروء")) return "✓✓";
                        if (d.contains("sent") || d.contains("أرسل")) return "✓";
                        if (d.contains("pending") || d.contains("انتظار")) return "🕐";
                        if (d.contains("failed") || d.contains("فشل")) return "❌";
                    }
                }
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { String r = detectStatusMark(child); child.recycle(); if (r != null && !r.isEmpty()) return r; }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static String detectKindFromText(String text) {
        if (text == null) return "text";
        String t = text.toLowerCase(Locale.US);
        for (String hint : MEDIA_HINTS) if (t.equals(hint.toLowerCase(Locale.US))) return kindFromHint(hint);
        if (t.length() < 25) {
            if (t.contains("صورة") || t.contains("photo") || t.contains("image")) return "image";
            if (t.contains("فيديو") || t.contains("video")) return "video";
            if (t.contains("صوت") || t.contains("voice") || t.contains("audio")) return "voice";
            if (t.contains("مستند") || t.contains("document") || t.contains("file")) return "file";
            if (t.contains("ملصق") || t.contains("sticker")) return "sticker";
            if (t.contains("جهة اتصال") || t.contains("contact")) return "contact";
            if (t.contains("موقع") || t.contains("location")) return "location";
        }
        return "text";
    }

    public static String kindFromHint(String hint) {
        String h = hint.toLowerCase(Locale.US);
        if (h.contains("صورة") || h.contains("photo") || h.contains("image")) return "image";
        if (h.contains("فيديو") || h.contains("video")) return "video";
        if (h.contains("صوت") || h.contains("voice") || h.contains("audio")) return "voice";
        if (h.contains("مستند") || h.contains("document") || h.contains("file")) return "file";
        if (h.contains("ملصق") || h.contains("sticker")) return "sticker";
        if (h.contains("جهة") || h.contains("contact")) return "contact";
        if (h.contains("موقع") || h.contains("location")) return "location";
        if (h.contains("gif") || h.contains("متحركة")) return "image";
        return "text";
    }

    public static String detectKindFromImages(AccessibilityNodeInfo node) {
        if (hasClass(node, "VideoView")) return "video";
        if (hasClass(node, "android.widget.ImageView")) return "image";
        return "text";
    }

    public static boolean hasClass(AccessibilityNodeInfo node, String cls) {
        if (node == null) return false;
        try {
            CharSequence c = node.getClassName();
            if (c != null && c.toString().contains(cls)) return true;
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasClass(child, cls); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String kindToLabel(String kind) {
        if ("image".equals(kind)) return "📷 صورة";
        if ("voice".equals(kind)) return "🎙️ رسالة صوتية";
        if ("video".equals(kind)) return "🎥 فيديو";
        if ("file".equals(kind)) return "📎 مستند";
        if ("sticker".equals(kind)) return "🎨 ملصق";
        if ("contact".equals(kind)) return "👤 جهة اتصال";
        if ("location".equals(kind)) return "📍 موقع";
        if ("call".equals(kind)) return "📞 مكالمة";
        return "📎 مرفق";
    }

    public static boolean hasRealMedia(AccessibilityNodeInfo bubble) {
        if (bubble == null) return false;
        return hasLargeImage(bubble, 0);
    }

    public static boolean hasLargeImage(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 6) return false;
        try {
            CharSequence cls = node.getClassName();
            if (cls != null && cls.toString().contains("ImageView")) {
                Rect b = new Rect(); node.getBoundsInScreen(b);
                if (b.width() > 100 && b.height() > 100) return true;
            }
            if (cls != null && cls.toString().contains("VideoView")) return true;
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasLargeImage(child, depth + 1); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String detectFullKindFromBubble(AccessibilityNodeInfo bubble) {
        if (bubble == null) return "text";
        try {
            String desc = collectAllDescriptions(bubble, 0).toLowerCase(Locale.US);
            if (desc.contains("رسالة صوتية") || desc.contains("voice message") || desc.contains("voice note") || desc.contains("صوتية") || desc.contains("audio message")) return "voice";
            if (desc.contains("فيديو") || desc.contains("video") || desc.contains("مقطع مرئي")) return "video";
            if (desc.contains("صورة") || desc.contains("photo") || desc.contains("image")) return "image";
            if (desc.contains("مستند") || desc.contains("document") || desc.contains("ملف") || desc.contains("file")) return "file";
            if (hasClass(bubble, "VideoView") || hasClass(bubble, "SurfaceView")) return "video";
            boolean hasPlay = hasPlayButton(bubble);
            if (hasPlay) {
                if (hasWaveform(bubble)) return "voice";
                long durationSec = extractDurationSeconds(bubble);
                if (durationSec > 60) return "video";
                if (hasLargeImage(bubble, 0)) {
                    if (durationSec > 0 && durationSec <= 60) return "voice";
                    return "video";
                }
                return "voice";
            }
            if (hasLargeImage(bubble, 0)) return "image";
            if (hasDocumentIcon(bubble)) return "file";
        } catch (Exception ignored) {}
        return "text";
    }

    private static String collectAllDescriptions(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 8) return "";
        StringBuilder sb = new StringBuilder();
        try {
            CharSequence d = node.getContentDescription();
            if (d != null && d.length() > 0) sb.append(d).append(" | ");
            CharSequence t = node.getText();
            if (t != null && t.length() > 0 && t.length() < 50) sb.append(t).append(" | ");
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { sb.append(collectAllDescriptions(child, depth + 1)); child.recycle(); }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private static boolean hasWaveform(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            CharSequence cls = node.getClassName();
            String clsName = cls == null ? "" : cls.toString();
            if (clsName.contains("View") && !clsName.contains("ImageView") && !clsName.contains("VideoView") && !clsName.contains("Button")) {
                Rect b = new Rect(); node.getBoundsInScreen(b);
                if (b.width() > 100 && b.height() > 0 && b.height() < 80) {
                    CharSequence desc = node.getContentDescription();
                    if (desc == null || desc.length() == 0) return true;
                }
            }
            String vid = node.getViewIdResourceName();
            if (vid != null) {
                String v = vid.toLowerCase(Locale.US);
                if (v.contains("voice") || v.contains("waveform") || v.contains("audio") || v.contains("progress")) return true;
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasWaveform(child); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static class DurationCandidate {
        long seconds;
        int score;
    }

    public static long extractDurationSeconds(AccessibilityNodeInfo node) {
        if (node == null) return 0L;
        try {
            List<DurationCandidate> candidates = new ArrayList<DurationCandidate>();
            collectDurationCandidates(node, candidates, 0);
            if (candidates.isEmpty()) return 0L;
            DurationCandidate best = null;
            for (DurationCandidate c : candidates) if (best == null || c.score > best.score) best = c;
            return best != null ? best.seconds : 0L;
        } catch (Exception ignored) {}
        return 0L;
    }

    private static void collectDurationCandidates(AccessibilityNodeInfo node, List<DurationCandidate> out, int depth) {
        if (node == null || depth > 10) return;
        try {
            CharSequence text = node.getText();
            if (text != null) {
                String t = text.toString().trim();
                long sec = parseDurationStrict(t);
                if (sec > 0) {
                    DurationCandidate c = new DurationCandidate();
                    c.seconds = sec; c.score = 10;
                    try {
                        AccessibilityNodeInfo parent = node.getParent();
                        if (parent != null) {
                            if (hasWaveform(parent)) c.score += 50;
                            if (hasPlayButton(parent)) c.score += 20;
                            parent.recycle();
                        }
                    } catch (Exception ignored) {}
                    if (!containsAmPm(t)) c.score += 30;
                    if (t.length() <= 7) c.score += 10;
                    out.add(c);
                }
            }
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().trim();
                long sec = parseDurationStrict(d);
                if (sec > 0) {
                    DurationCandidate c = new DurationCandidate();
                    c.seconds = sec; c.score = 5;
                    if (!containsAmPm(d)) c.score += 20;
                    out.add(c);
                }
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { collectDurationCandidates(child, out, depth + 1); child.recycle(); }
            }
        } catch (Exception ignored) {}
    }

    private static boolean containsAmPm(String text) {
        if (text == null) return false;
        String t = text.toLowerCase(Locale.US).trim();
        if (t.matches(".*\\d{1,2}:\\d{2}\\s*[صم].*")) return true;
        if (t.matches(".*\\d{1,2}:\\d{2}\\s*(am|pm|a\\.m|p\\.m).*")) return true;
        return false;
    }

    private static long parseDurationStrict(String text) {
        if (text == null || text.isEmpty()) return 0L;
        try {
            String t = text.trim();
            if (containsAmPm(t)) return 0L;
            java.util.regex.Pattern p1 = java.util.regex.Pattern.compile("^(\\d{1,2}):(\\d{2})$");
            java.util.regex.Matcher m1 = p1.matcher(t);
            if (m1.find()) {
                long m = Long.parseLong(m1.group(1)); long s = Long.parseLong(m1.group(2));
                if (s >= 60 || m >= 60) return 0L;
                return m * 60 + s;
            }
            java.util.regex.Pattern p2 = java.util.regex.Pattern.compile("^(\\d{1,2}):(\\d{2}):(\\d{2})$");
            java.util.regex.Matcher m2 = p2.matcher(t);
            if (m2.find()) {
                long h = Long.parseLong(m2.group(1)); long m = Long.parseLong(m2.group(2)); long s = Long.parseLong(m2.group(3));
                if (m >= 60 || s >= 60) return 0L;
                if (h >= 1) return h * 3600 + m * 60 + s;
                return 0L;
            }
            java.util.regex.Pattern p3 = java.util.regex.Pattern.compile("^(\\d+)\\s*(?:ثانية|ث|seconds|sec|s)$");
            java.util.regex.Matcher m3 = p3.matcher(t.toLowerCase(Locale.US));
            if (m3.find()) {
                long sec = Long.parseLong(m3.group(1));
                if (sec > 0 && sec < 3600) return sec;
            }
        } catch (Exception ignored) {}
        return 0L;
    }

    public static boolean hasPlayButton(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().toLowerCase(Locale.US);
                if (d.contains("تشغيل") || d.contains("play") || d.contains("استمع") || d.contains("listen") || d.contains("مشاهدة") || d.contains("watch")) return true;
            }
            CharSequence cls = node.getClassName();
            if (cls != null) {
                String c = cls.toString();
                if (c.contains("PlayButton") || c.contains("MediaController")) return true;
            }
            String vid = node.getViewIdResourceName();
            if (vid != null) { String v = vid.toLowerCase(Locale.US); if (v.contains("play")) return true; }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasPlayButton(child); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static boolean hasDocumentIcon(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().toLowerCase(Locale.US);
                if (d.contains("مستند") || d.contains("document") || d.contains("ملف") || d.contains("file")) return true;
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { boolean r = hasDocumentIcon(child); child.recycle(); if (r) return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String getPrimaryTextFromBubble(AccessibilityNodeInfo bubble) {
        try {
            List<String> candidates = new ArrayList<String>();
            collectTextCandidates(bubble, candidates, 0);
            String best = "";
            for (String c : candidates) if (c.length() > best.length()) best = c;
            return best;
        } catch (Exception e) { return ""; }
    }

    public static void collectTextCandidates(AccessibilityNodeInfo node, List<String> out, int depth) {
        if (node == null || depth > 6) return;
        try {
            CharSequence cls = node.getClassName();
            if (cls != null && cls.toString().contains("TextView") && !cls.toString().contains("EditText")) {
                CharSequence text = node.getText();
                if (text != null && text.length() > 0) {
                    String t = cleanInvisible(text.toString());
                    if (t.length() >= 2 && !isTimestamp(t) && !isKnownWhatsAppUI(t) && !t.matches("^\\d+$") && !t.matches("^[\\p{P}\\s\\d]+$") && !isEmptyHint(t) && !isNoiseText(t) && !isCheckMarkText(t) && !isEncryptionNotice(t)) out.add(t);
                }
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { collectTextCandidates(child, out, depth + 1); child.recycle(); }
            }
        } catch (Exception ignored) {}
    }

    public static boolean isUnreadDivider(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            String text = getAllTextFromNode(node, 0).toLowerCase(Locale.US);
            if (text.isEmpty() || text.length() > 100) return false;
            for (String kw : UNREAD_KEYWORDS) {
                if (text.contains(kw.toLowerCase(Locale.US)) && text.length() < 60) return true;
            }
            if (text.matches(".*\\d+\\s*(غير مقروء|unread).*")) return true;
        } catch (Exception ignored) {}
        return false;
    }

    public static String extractPhoneNumber(String text) {
        if (text == null) return null;
        try {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile("(\\+?\\d[\\d\\s\\-]{6,18}\\d)");
            java.util.regex.Matcher m = p.matcher(text);
            while (m.find()) {
                String digits = m.group(1).replaceAll("[^0-9+]", "");
                if (digits.length() >= 8 && digits.length() <= 15) return digits;
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static String extractNumberFromTree(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 3) return null;
        try {
            CharSequence cls = node.getClassName();
            if (cls != null) {
                String cs = cls.toString();
                if (cs.contains("Bubble") || cs.contains("MessageText") || cs.contains("Button") || cs.contains("ImageButton")) return null;
            }
            CharSequence text = node.getText();
            if (text != null) {
                String num = extractPhoneNumber(text.toString());
                if (num != null) return num;
            }
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String num = extractPhoneNumber(desc.toString());
                if (num != null) return num;
            }
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) { String r = extractNumberFromTree(child, depth + 1); child.recycle(); if (r != null) return r; }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static String prettyChatName(String chatName) {
        if (chatName == null) return "";
        if (chatName.isEmpty()) return chatName;
        boolean hasPlus = chatName.contains("+"), hasSpaces = chatName.contains(" ");
        if (hasPlus || hasSpaces) {
            String digitsOnly = chatName.replaceAll("[^0-9]", "");
            if (digitsOnly.length() >= 7 && digitsOnly.length() <= 15) return digitsOnly;
        }
        return chatName;
    }

    public static boolean isBrowserNoise(String title) {
        if (title == null || title.isEmpty()) return true;
        String lower = title.toLowerCase(Locale.US).trim();
        String[] chromeInternal = { "رمز التطبيق", "app icon", "chrome://", "chrome:", "about:blank", "about:", "new tab", "صفحة جديدة", "تبويب جديد", "الصفحة الرئيسية", "home page", "إعدادات", "settings", "preferences", "المفضلة", "bookmarks", "favorites", "سجل التصفح", "history", "التنزيلات", "downloads", "تخصيص", "customize", "إشارات مرجعية", "بحث Google", "google search" };
        for (String n : chromeInternal) if (lower.equals(n.toLowerCase(Locale.US))) return true;
        String[] chromeTips = { "هل تريد ترجمة", "ترجمة الصفحة", "translate this", "translate page", "ترجمة هذه", "ترجم هذه", "حفظ كلمة المرور", "خيارات ملء", "ملء تلقائي", "ملء بديلة", "حفظ كلمة السر", "save password", "autofill", "fill options", "اقتراح كلمة المرور", "password suggestion", "خيارات ملء بديلة أعلى لوحة المفاتيح", "أعلى لوحة المفاتيح", "يمكنك العثور على خيار", "العثور على خيار", "can find the option", "قد يكون هذا الموقع", "is not secure", "not secure", "غير آمن", "هذا الموقع غير آمن", "تحذير أمني", "security warning", "تحديث Chrome", "chrome update", "تحديث المتصفح", "برنامج Chrome جاهز للاستخدام", "منع الإعلانات", "ads blocked", "blocked ads", "تم حظر", "blocked", "لا يوجد اتصال", "no internet", "connection lost", "مفيش نت", "جاري التحميل", "loading", "جارٍ التحميل", "اتصال آمن", "secure connection", "من فضلك انتظر", "please wait", "اضغط للبحث", "tap to search", "اضغط للترجمة", "tap to translate", "نصيحة", "tip", "hint", "تعلم", "learn", "help", "مساعدة", "لغات أخرى", "other languages" };
        for (String n : chromeTips) if (lower.contains(n.toLowerCase(Locale.US))) return true;
        if (title.length() > 80) return true;
        if (title.endsWith("?") || title.endsWith("؟")) return true;
        if (title.startsWith("هل ") || title.startsWith("Do you") || title.startsWith("Would you") || title.startsWith("Are you") || title.startsWith("Can you") || title.startsWith("Do we") || title.startsWith("كيف ") || title.startsWith("لماذا ") || title.startsWith("متى ") || title.startsWith("أين ")) return true;
        if (title.length() < 4) return true;
        if (title.matches("^[\\p{P}\\s\\d]+$")) return true;
        return false;
    }

    public static boolean isSocialNoise(String text) {
        if (text == null || text.isEmpty()) return true;
        String lower = text.toLowerCase(Locale.US).trim();
        String[] noise = { "بحث", "search", "ابحث", "اكتب للبحث", "type to search", "search here", "ما الذي تبحث عنه", "what are you looking for", "استكشف", "explore", "استكشاف", "ابحث في", "search in", "الرئيسية", "home", "shorts", "اشتراكات", "subscriptions", "مكتبتي", "library", "أنا", "you", "me", "الاتجاهات", "trending", "ترند", "ألعاب", "gaming", "أفلام", "movies", "موسيقى", "music", "رياضة", "sports", "البث المباشر", "live", "الأصدقاء", "friends", "المجموعات", "groups", "الصفحات", "pages", "الحسابات", "accounts", "الإشعارات", "notifications", "القائمة", "menu", "منشورك", "your post", "marketplace", "السوق", "ريلز", "reels", "reel", "الرسائل", "messages", "الملف الشخصي", "profile", "القصص", "stories", "المنشورات", "posts", "grok", "المزيد", "more", "قوائم", "lists", "الإشارات", "mentions", "استكشاف", "inbox", "متابع", "following", "لك", "for you", "الكاميرا", "camera", "الدردشة", "chat", "الخريطة", "map", "العدسة", "lens", "اكتشف", "discover", "سبوت لايت", "spotlight", "شبكتي", "my network", "الوظائف", "jobs", "messaging", "مقالات", "articles", "popular", "الشائع", "جميع", "all", "الأفكار", "ideas", "أنشئ", "create", "محفوظات", "saved" };
        for (String n : noise) if (lower.equals(n.toLowerCase(Locale.US))) return true;
        if (text.length() > 100) return true;
        if (text.matches("^[\\p{P}\\s\\d]+$")) return true;
        if (text.length() < 2) return true;
        return false;
    }
}
