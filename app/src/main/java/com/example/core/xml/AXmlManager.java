package com.example.core.xml;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * AXmlManager: مدير العمليات الرئيسي لمحرك AXML.
 * يتولى قراءة الملفات من APK وفك تشفيرها، والتحقق من صحتها، وترميزها وحفظها بشكل آمن مع تراجع تلقائي عند الفشل.
 */
public class AXmlManager {

    /**
     * قراءة ملف Binary XML من داخل APK وفك تشفيره إلى نص XML مقروء.
     */
    public static String readXmlFromApk(File apkFile, String entryPath) throws Exception {
        if (apkFile == null || !apkFile.exists() || !apkFile.isFile()) {
            throw new IllegalArgumentException("ملف APK غير موجود أو غير صالح.");
        }

        try (ZipFile zipFile = new ZipFile(apkFile)) {
            ZipEntry entry = zipFile.getEntry(entryPath);
            if (entry == null) {
                throw new IOException("الملف " + entryPath + " غير موجود داخل الـ APK.");
            }

            try (InputStream is = zipFile.getInputStream(entry)) {
                return AXmlDecompiler.decompile(is);
            }
        }
    }

    /**
     * حفظ وتحويل نص XML العادي وتجميعه إلى Binary XML وحفظه مباشرة داخل الـ APK بشكل آمن تماماً.
     */
    public static void saveXmlToApk(File apkFile, String entryPath, String xmlText) throws Exception {
        if (apkFile == null || !apkFile.exists() || !apkFile.isFile()) {
            throw new IllegalArgumentException("ملف APK غير موجود أو غير صالح.");
        }

        // 1. التحقق من صحة النص وهيكلية الـ XML أولاً لمنع تلف الملفات
        AXmlValidator.ValidationResult validation = AXmlValidator.validate(xmlText);
        if (!validation.isValid) {
            throw new IllegalArgumentException("خطأ في التحقق من XML (السطر " + validation.lineNumber + "): " + validation.errorMessage);
        }

        // 2. تجميع وترميز الـ XML إلى Binary XML (AXML)
        byte[] compiledBytes = AXmlCompiler.compile(xmlText);

        // 3. تحديث الـ APK بأمان تام (طريقة الاستبدال المؤقتة والنسخ الاحتياطي)
        replaceZipEntry(apkFile, entryPath, compiledBytes);
    }

    /**
     * استبدال ملف أو إدخال معين داخل الـ APK بأمان دون فك ضغط التطبيق بالكامل.
     * يستخدم ملفات مؤقتة ونسخاً احتياطياً لضمان عدم تلف الـ APK الأصلي في حالة انقطاع العملية.
     */
    private static void replaceZipEntry(File zipFile, String entryName, byte[] newContent) throws Exception {
        File tempFile = File.createTempFile("bl_apk_mod_", ".apk", zipFile.getParentFile());

        try {
            try (ZipFile originalZip = new ZipFile(zipFile);
                 ZipOutputStream tempZip = new ZipOutputStream(new FileOutputStream(tempFile))) {

                Enumeration<? extends ZipEntry> entries = originalZip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();

                    // نسخ خصائص الإدخال الأصلي
                    ZipEntry newEntry = new ZipEntry(entry.getName());
                    newEntry.setMethod(entry.getMethod());
                    newEntry.setExtra(entry.getExtra());
                    newEntry.setComment(entry.getComment());

                    // إذا كان الملف المضغوط لا يحتاج لضغط إضافي (مخزن فقط)
                    if (entry.getMethod() == ZipEntry.STORED) {
                        newEntry.setSize(entry.getSize());
                        newEntry.setCrc(entry.getCrc());
                    }

                    tempZip.putNextEntry(newEntry);

                    if (entry.getName().equals(entryName)) {
                        // كتابة المحتوى الثنائي الجديد المعدل للملف المستهدف
                        tempZip.write(newContent);
                    } else {
                        // نسخ المحتوى الأصلي للملفات الأخرى كما هي
                        try (InputStream is = originalZip.getInputStream(entry)) {
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = is.read(buffer)) != -1) {
                                tempZip.write(buffer, 0, read);
                            }
                        }
                    }
                    tempZip.closeEntry();
                }
            }

            // إنشاء نسخة احتياطية مؤقتة من الملف الأصلي قبل الاستبدال
            File backupFile = new File(zipFile.getAbsolutePath() + ".bak");
            if (backupFile.exists()) {
                backupFile.delete();
            }

            if (!zipFile.renameTo(backupFile)) {
                throw new IOException("تعذر إنشاء نسخة احتياطية مؤقتة من التطبيق.");
            }

            // تسمية الملف المؤقت الجديد باسم الملف الأصلي
            if (!tempFile.renameTo(zipFile)) {
                // فشل الاستبدال: استعادة النسخة الاحتياطية تلقائياً لمنع التلف
                backupFile.renameTo(zipFile);
                throw new IOException("تعذر إكمال عملية كتابة التطبيق الجديد.");
            }

            // نجاح العملية: إزالة النسخة الاحتياطية لتوفير المساحة
            backupFile.delete();

        } catch (Exception e) {
            // تنظيف الملفات المؤقتة في حالة حدوث أي استثناء
            if (tempFile.exists()) {
                tempFile.delete();
            }
            throw e;
        }
    }
}
