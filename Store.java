package com.hakim.eila;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Store — كل الإعدادات والحالة في مكان واحد.
 *
 * ✅ V2.1 — التعديلات:
 *  - ✅ getNumberStatus(): أي رقم غير في السوداء = مسموح (1)
 *  - ✅ isChatReaderEnabled() — موجود
 */
public class Store {

    private static final String P = "hakim_backup";
    private final SharedPreferences sp;
    private final Context app;

    public Store(Context c) {
        this.app = c.getApplicationContext();
        this.sp = app.getSharedPreferences(P, Context.MODE_PRIVATE);
    }

    /* ══════════════════════════════════════════════
     * الحالة العامة والتفعيل
     * ══════════════════════════════════════════════ */
    public boolean enabled() { return sp.getBoolean("enabled", true); }
    public void setEnabled(boolean v) { sp.edit().putBoolean("enabled", v).apply(); }

    public boolean isActivated() {
        String t = token();
        return t != null && t.length() > 20;
    }

    public boolean ready() {
        String t = token(); String c = chat();
        return enabled() && t != null && t.length() > 20 && c != null && !c.isEmpty();
    }

    public String token() {
        String v = sp.getString("tg_token", "");
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }

    public String chat() {
        String v = sp.getString("tg_chat", "");
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }

    public String device() {
        String v = sp.getString("device", "");
        return v == null ? "" : v.trim();
    }

    public void setTarget(String token, String chat, String device) {
        sp.edit()
            .putString("tg_token", token == null ? "" : token.trim())
            .putString("tg_chat", chat == null ? "" : chat.trim())
            .putString("device", device == null ? "" : device.trim())
            .apply();
    }

    public void clearToken() {
        sp.edit().remove("tg_token").remove("tg_chat").apply();
    }

    public long getExpiresAt() { return sp.getLong("expires_at", 0L); }
    public void setExpiresAt(long ms) { sp.edit().putLong("expires_at", ms).apply(); }

    public String getRemainingText() {
        long exp = getExpiresAt();
        if (exp <= 0) return "دائم";
        long ms = exp - System.currentTimeMillis();
        if (ms <= 0) return "منتهي";
        long days = ms / (1000L * 60 * 60 * 24);
        long hours = (ms % (1000L * 60 * 60 * 24)) / (1000L * 60 * 60);
        if (days > 0) return days + " يوم " + hours + " ساعة";
        return (ms / (1000L * 60)) + " دقيقة";
    }

    /* ══════════════════════════════════════════════
     * ✅ حالة المصادر
     * ══════════════════════════════════════════════ */
    public boolean smsEnabled() { return sp.getBoolean("src_sms", true); }
    public void setSmsEnabled(boolean v) { sp.edit().putBoolean("src_sms", v).apply(); }

    public boolean callRecEnabled() { return sp.getBoolean("src_callrec", true); }
    public void setCallRecEnabled(boolean v) { sp.edit().putBoolean("src_callrec", v).apply(); }

    public boolean voiceEnabled() { return sp.getBoolean("src_voice", true); }
    public void setVoiceEnabled(boolean v) { sp.edit().putBoolean("src_voice", v).apply(); }

    public boolean mediaEnabled() { return sp.getBoolean("src_media", true); }
    public void setMediaEnabled(boolean v) { sp.edit().putBoolean("src_media", v).apply(); }

    /* ✅ V2.1 — موجود */
    public boolean isChatReaderEnabled() { return sp.getBoolean("chat_reader_enabled", true); }
    public void setChatReaderEnabled(boolean v) { sp.edit().putBoolean("chat_reader_enabled", v).apply(); }

    /* ══════════════════════════════════════════════
     * إعدادات عامة
     * ══════════════════════════════════════════════ */
    public boolean isNotificationsPaused() { return sp.getBoolean("notif_paused", true); }
    public void setNotificationsPaused(boolean v) { sp.edit().putBoolean("notif_paused", v).apply(); }

    public boolean waGroupsOn() { return sp.getBoolean("wa_groups_on", false); }
    public void setWaGroupsOn(boolean v) { sp.edit().putBoolean("wa_groups_on", v).apply(); }

    public boolean smsNotify() { return sp.getBoolean("sms_notify", false); }
    public void setSmsNotify(boolean v) { sp.edit().putBoolean("sms_notify", v).apply(); }

    public boolean kwOn() { return sp.getBoolean("kw_on", false); }
    public void setKwOn(boolean v) { sp.edit().putBoolean("kw_on", v).apply(); }

    /* ══════════════════════════════════════════════
     * State Machine
     * ══════════════════════════════════════════════ */
    public String getPendingAction() { String v = sp.getString("pending_action", ""); return v == null ? "" : v.trim(); }
    public void setPendingAction(String action) { sp.edit().putString("pending_action", action == null ? "" : action.trim()).apply(); }
    public String getPendingData() { String v = sp.getString("pending_data", ""); return v == null ? "" : v.trim(); }
    public void setPendingData(String data) { sp.edit().putString("pending_data", data == null ? "" : data.trim()).apply(); }
    public boolean hasPending() { return !getPendingAction().isEmpty(); }
    public void clearPending() { sp.edit().putString("pending_action", "").putString("pending_data", "").apply(); }
    public void setPending(String action, String data) { sp.edit().putString("pending_action", action == null ? "" : action.trim()).putString("pending_data", data == null ? "" : data.trim()).apply(); }

    /* ══════════════════════════════════════════════
     * لوحة البوت
     * ══════════════════════════════════════════════ */
    public long getLastPanelMessageId() { return sp.getLong("last_panel_message_id", 0L); }
    public void setLastPanelMessageId(long id) { sp.edit().putLong("last_panel_message_id", id).apply(); }
    public void clearLastPanelMessageId() { sp.edit().remove("last_panel_message_id").apply(); }

    /* ══════════════════════════════════════════════
     * القوائم
     * ══════════════════════════════════════════════ */
    public Set<String> getWhitelist() { return getList("whitelist"); }
    public void addToWhitelist(String num) { addToList("whitelist", num); }
    public void removeFromWhitelist(String num) { removeFromList("whitelist", num); }

    public Set<String> getBlacklist() { return getList("blacklist"); }
    public void addToBlacklist(String num) { addToList("blacklist", num); }
    public void removeFromBlacklist(String num) { removeFromList("blacklist", num); }

    public Set<String> getPendingNumbers() { return getList("pending"); }
    public void addToPending(String num) { addToList("pending", num); }
    public void removeFromPending(String num) { removeFromList("pending", num); }

    private Set<String> getList(String key) {
        Set<String> set = new HashSet<>();
        String data = sp.getString(key, "");
        if (!data.isEmpty()) {
            for (String s : data.split(",")) {
                if (!s.trim().isEmpty()) set.add(s.trim());
            }
        }
        return set;
    }
    private void addToList(String key, String num) {
        if (num == null || num.trim().isEmpty()) return;
        Set<String> set = getList(key);
        set.add(num.trim());
        saveList(key, set);
    }
    private void removeFromList(String key, String num) {
        if (num == null || num.trim().isEmpty()) return;
        Set<String> set = getList(key);

        String cleanTarget = num.replaceAll("[^0-9]", "");
        boolean removed = false;

        java.util.Iterator<String> it = set.iterator();
        while (it.hasNext()) {
            String item = it.next();
            String cleanItem = item.replaceAll("[^0-9]", "");

            if (item.equals(num.trim()) ||
                (!cleanItem.isEmpty() && !cleanTarget.isEmpty() &&
                (cleanItem.equals(cleanTarget) ||
                cleanItem.endsWith(cleanTarget) ||
                cleanTarget.endsWith(cleanItem)))) {
                it.remove();
                removed = true;
            }
        }

        if (removed) saveList(key, set);
    }
    private void saveList(String key, Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String s : set) { if (sb.length() > 0) sb.append(","); sb.append(s); }
        sp.edit().putString(key, sb.toString()).apply();
    }

    /* ✅ V2.1 — أي رقم غير موجود في السوداء = مسموح */
    public int getNumberStatus(String number) {
        if (number == null || number.trim().isEmpty()) return 1;
        String clean = number.replaceAll("[^0-9]", "");
        if (clean.isEmpty()) return 1;

        for (String ex : getBlacklist()) {
            String cleanEx = ex.replaceAll("[^0-9]", "");
            if (!cleanEx.isEmpty() && (clean.endsWith(cleanEx) || cleanEx.endsWith(clean))) return 2;
        }

        return 1;
    }

    /* ══════════════════════════════════════════════
     * الكود السري ورقم المالك
     * ══════════════════════════════════════════════ */
    public String getSecretCode() {
        String v = sp.getString("secret_code", "");
        return (v == null || v.trim().isEmpty()) ? "0000" : v.trim();
    }
    public void setSecretCode(String code) {
        if (code != null) sp.edit().putString("secret_code", code.trim()).apply();
    }

    public String getOwnerPhone() { return sp.getString("owner_phone", ""); }
    public void setOwnerPhone(String v) { sp.edit().putString("owner_phone", v).apply(); }

    /* ══════════════════════════════════════════════
     * الإحصائيات
     * ══════════════════════════════════════════════ */
    public long getStatSmsIn() { return sp.getLong("stat_sms_in", 0L); }
    public void incStatSmsIn() { sp.edit().putLong("stat_sms_in", getStatSmsIn() + 1).apply(); }

    public long getStatSmsOut() { return sp.getLong("stat_sms_out", 0L); }
    public void incStatSmsOut() { sp.edit().putLong("stat_sms_out", getStatSmsOut() + 1).apply(); }

    public long getStatCallsIn() { return sp.getLong("stat_calls_in", 0L); }
    public void incStatCallsIn() { sp.edit().putLong("stat_calls_in", getStatCallsIn() + 1).apply(); }

    public long getStatCallsOut() { return sp.getLong("stat_calls_out", 0L); }
    public void incStatCallsOut() { sp.edit().putLong("stat_calls_out", getStatCallsOut() + 1).apply(); }

    public long getStatCallsMissed() { return sp.getLong("stat_calls_missed", 0L); }
    public void incStatCallsMissed() { sp.edit().putLong("stat_calls_missed", getStatCallsMissed() + 1).apply(); }

    public long getStatWaIn() { return sp.getLong("stat_wa_in", 0L); }
    public void incStatWaIn() { sp.edit().putLong("stat_wa_in", getStatWaIn() + 1).apply(); }

    public long getStatWaOut() { return sp.getLong("stat_wa_out", 0L); }
    public void incStatWaOut() { sp.edit().putLong("stat_wa_out", getStatWaOut() + 1).apply(); }

    public long getStatResetAt() { return sp.getLong("stat_reset_at", 0L); }
    public void setStatResetAt(long v) { sp.edit().putLong("stat_reset_at", v).apply(); }

    public void resetStats() {
        sp.edit()
            .putLong("stat_sms_in", 0L).putLong("stat_sms_out", 0L)
            .putLong("stat_calls_in", 0L).putLong("stat_calls_out", 0L)
            .putLong("stat_calls_missed", 0L)
            .putLong("stat_wa_in", 0L).putLong("stat_wa_out", 0L)
            .putLong("stat_reset_at", System.currentTimeMillis())
            .apply();
    }

    /* ══════════════════════════════════════════════
     * هوية الجهاز
     * ══════════════════════════════════════════════ */
    public String deviceId() { try { return DeviceIdentity.id(app); } catch (Exception e) { return ""; } }
    public String deviceName() { try { return DeviceIdentity.name(app); } catch (Exception e) { return ""; } }
    public String deviceAlias() { try { return DeviceIdentity.alias(app); } catch (Exception e) { return ""; } }
    public String deviceDisplay() { try { return DeviceIdentity.display(app); } catch (Exception e) { return ""; } }
    public String deviceShortId() { try { return DeviceIdentity.shortId(app); } catch (Exception e) { return ""; } }
    public String deviceSignature() { try { return DeviceIdentity.signature(app); } catch (Exception e) { return ""; } }
    public void setDeviceName(String name) { try { DeviceIdentity.setName(app, name); } catch (Exception ignored) {} }
    public void setDeviceAlias(String alias) { try { DeviceIdentity.setAlias(app, alias); } catch (Exception ignored) {} }

    /* ══════════════════════════════════════════════
     * QR + Default SMS
     * ══════════════════════════════════════════════ */
    public String qrUrl() { String v = sp.getString("qr_url", ""); return v == null ? "" : v.trim(); }
    public void setQrUrl(String v) { sp.edit().putString("qr_url", v == null ? "" : v.trim()).apply(); }

    public boolean wantDefaultSms() { return sp.getBoolean("want_default_sms", false); }
    public void setWantDefaultSms(boolean v) { sp.edit().putBoolean("want_default_sms", v).apply(); }

    /* ══════════════════════════════════════════════
     * إعدادات إضافية (للفلاتر)
     * ══════════════════════════════════════════════ */
    public String getSmsFilterDateFrom() { String v = sp.getString("sms_filter_date_from", ""); return v == null ? "" : v.trim(); }
    public void setSmsFilterDateFrom(String v) { sp.edit().putString("sms_filter_date_from", v == null ? "" : v.trim()).apply(); }
    public String getSmsFilterDateTo() { String v = sp.getString("sms_filter_date_to", ""); return v == null ? "" : v.trim(); }
    public void setSmsFilterDateTo(String v) { sp.edit().putString("sms_filter_date_to", v == null ? "" : v.trim()).apply(); }
    public String getSmsFilterNumber() { String v = sp.getString("sms_filter_number", ""); return v == null ? "" : v.trim(); }
    public void setSmsFilterNumber(String v) { sp.edit().putString("sms_filter_number", v == null ? "" : v.trim()).apply(); }
    public int getSmsFilterType() { return sp.getInt("sms_filter_type", 0); }
    public void setSmsFilterType(int v) { sp.edit().putInt("sms_filter_type", v).apply(); }

    public int getCallFilterType() { return sp.getInt("call_filter_type", 0); }
    public void setCallFilterType(int v) { sp.edit().putInt("call_filter_type", v).apply(); }
    public String getCallFilterDateFrom() { String v = sp.getString("call_filter_date_from", ""); return v == null ? "" : v.trim(); }
    public void setCallFilterDateFrom(String v) { sp.edit().putString("call_filter_date_from", v == null ? "" : v.trim()).apply(); }
    public String getCallFilterDateTo() { String v = sp.getString("call_filter_date_to", ""); return v == null ? "" : v.trim(); }
    public void setCallFilterDateTo(String v) { sp.edit().putString("call_filter_date_to", v == null ? "" : v.trim()).apply(); }

    public long getMediaMinSize() { return sp.getLong("media_min_size", 0L); }
    public void setMediaMinSize(long v) { sp.edit().putLong("media_min_size", v).apply(); }
    public long getMediaMaxSize() { return sp.getLong("media_max_size", 0L); }
    public void setMediaMaxSize(long v) { sp.edit().putLong("media_max_size", v).apply(); }
    public long getMediaDateFrom() { return sp.getLong("media_date_from", 0L); }
    public void setMediaDateFrom(long v) { sp.edit().putLong("media_date_from", v).apply(); }
    public long getMediaDateTo() { return sp.getLong("media_date_to", 0L); }
    public void setMediaDateTo(long v) { sp.edit().putLong("media_date_to", v).apply(); }

    /* ══════════════════════════════════════════════
     * إعدادات إضافية
     * ══════════════════════════════════════════════ */
    public boolean isBiometricEnabled() { return sp.getBoolean("biometric_enabled", false); }
    public void setBiometricEnabled(boolean v) { sp.edit().putBoolean("biometric_enabled", v).apply(); }

    public boolean isStrongEncryptionEnabled() { return sp.getBoolean("strong_encryption", true); }
    public void setStrongEncryptionEnabled(boolean v) { sp.edit().putBoolean("strong_encryption", v).apply(); }

    public boolean isAnnounced() { return sp.getBoolean("announced", false); }
    public void setAnnounced(boolean v) { sp.edit().putBoolean("announced", v).apply(); }

    public boolean isCommandForMe(String cmd) { try { return CommandRouter.isForMe(app, cmd); } catch (Exception e) { return true; } }
    public String stripTargetFromCommand(String cmd) { try { return CommandRouter.stripTarget(cmd); } catch (Exception e) { return cmd; } }

    public String getOwnerId() { String v = sp.getString("owner_id", ""); return v == null ? "" : v.trim(); }
    public void setOwnerId(String ownerId) { sp.edit().putString("owner_id", ownerId == null ? "" : ownerId.trim()).apply(); }
    public boolean hasOwnerId() { return !getOwnerId().isEmpty(); }

    public boolean getOwnerHidden() { return sp.getBoolean("owner_hidden", false); }
    public void setOwnerHidden(boolean v) { sp.edit().putBoolean("owner_hidden", v).apply(); }
    public boolean getOwnerBlocked() { return sp.getBoolean("owner_blocked", false); }
    public void setOwnerBlocked(boolean v) { sp.edit().putBoolean("owner_blocked", v).apply(); }
    public boolean wasOwnerMigrated() { return sp.getBoolean("owner_migrated", false); }
    public void setOwnerMigrated(boolean v) { sp.edit().putBoolean("owner_migrated", v).apply(); }

    public String getLastMainCaseAt() { return ""; }
    public boolean waOn() { return sp.getBoolean("wa_on", false); }
    public void setWaOn(boolean v) { sp.edit().putBoolean("wa_on", v).apply(); }
}
