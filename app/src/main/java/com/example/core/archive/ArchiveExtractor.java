package com.example.core.archive;

import com.example.data.archive.ArchiveType;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

import java.io.*;
import java.util.Enumeration;
import java.util.List;

public class ArchiveExtractor {

    public interface ProgressCallback {
        void onProgress(String fileName, int percentage);
        void onComplete();
        void onFailure(String errorMessage);
    }

    public static void extract(File archiveFile, List<String> entryNames, File destDir, ProgressCallback callback) {
        try {
            if (!destDir.exists()) {
                destDir.mkdirs();
            }

            ArchiveType type = ArchiveTypeDetector.detect(archiveFile);
            String nameLower = archiveFile.getName().toLowerCase();

            switch (type) {
                case ZIP:
                case JAR:
                case WAR:
                case EAR:
                case APK:
                    extractZip(archiveFile, entryNames, destDir, callback);
                    break;
                case SEVEN_Z:
                    extractSevenZ(archiveFile, entryNames, destDir, callback);
                    break;
                case TAR:
                    extractTar(archiveFile, entryNames, destDir, callback);
                    break;
                case GZIP:
                case BZIP2:
                case XZ:
                    extractSingleCompressor(archiveFile, type, destDir, callback);
                    break;
                default:
                    throw new IOException("صيغة الأرشيف غير مدعومة للاستخراج.");
            }

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ غير معروف أثناء الاستخراج.");
            }
        }
    }

    private static boolean shouldExtract(String entryName, List<String> entryNames) {
        if (entryNames == null || entryNames.isEmpty()) {
            return true;
        }
        for (String target : entryNames) {
            if (entryName.equals(target) || entryName.startsWith(target + "/")) {
                return true;
            }
        }
        return false;
    }

    private static void extractZip(File archiveFile, List<String> entryNames, File destDir, ProgressCallback callback) throws IOException {
        try (ZipFile zipFile = new ZipFile(archiveFile)) {
            Enumeration<ZipArchiveEntry> entries = zipFile.getEntries();
            int total = 0;
            while (entries.hasMoreElements()) {
                entries.nextElement();
                total++;
            }

            entries = zipFile.getEntries();
            int current = 0;
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                if (shouldExtract(entry.getName(), entryNames)) {
                    File destFile = new File(destDir, entry.getName());
                    
                    // Zip Slip prevention
                    String canonicalDestPath = destDir.getCanonicalPath();
                    String canonicalEntryPath = destFile.getCanonicalPath();
                    if (!canonicalEntryPath.startsWith(canonicalDestPath + File.separator) && !canonicalEntryPath.equals(canonicalDestPath)) {
                        throw new SecurityException("محاولة اختراق المسار (Zip Slip): " + entry.getName());
                    }

                    if (entry.isDirectory()) {
                        if (!destFile.exists()) {
                            destFile.mkdirs();
                        }
                    } else {
                        File parent = destFile.getParentFile();
                        if (parent != null && !parent.exists()) {
                            parent.mkdirs();
                        }
                        try (InputStream is = zipFile.getInputStream(entry);
                             OutputStream os = new BufferedOutputStream(new FileOutputStream(destFile))) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = is.read(buf)) != -1) {
                                os.write(buf, 0, len);
                            }
                        }
                    }
                }
                current++;
                if (callback != null && total > 0) {
                    callback.onProgress(entry.getName(), (int) ((current * 100.0) / total));
                }
            }
        }
    }

    private static void extractSevenZ(File archiveFile, List<String> entryNames, File destDir, ProgressCallback callback) throws IOException {
        int total = 0;
        try (SevenZFile sevenZFile = new SevenZFile(archiveFile)) {
            Iterable<SevenZArchiveEntry> entries = sevenZFile.getEntries();
            for (SevenZArchiveEntry e : entries) {
                total++;
            }
        }

        try (SevenZFile sevenZFile = new SevenZFile(archiveFile)) {
            SevenZArchiveEntry entry;
            int current = 0;
            while ((entry = sevenZFile.getNextEntry()) != null) {
                if (shouldExtract(entry.getName(), entryNames)) {
                    File destFile = new File(destDir, entry.getName());

                    // Zip Slip prevention
                    String canonicalDestPath = destDir.getCanonicalPath();
                    String canonicalEntryPath = destFile.getCanonicalPath();
                    if (!canonicalEntryPath.startsWith(canonicalDestPath + File.separator) && !canonicalEntryPath.equals(canonicalDestPath)) {
                        throw new SecurityException("محاولة اختراق المسار (Zip Slip): " + entry.getName());
                    }

                    if (entry.isDirectory()) {
                        if (!destFile.exists()) {
                            destFile.mkdirs();
                        }
                    } else {
                        File parent = destFile.getParentFile();
                        if (parent != null && !parent.exists()) {
                            parent.mkdirs();
                        }
                        try (OutputStream os = new BufferedOutputStream(new FileOutputStream(destFile))) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = sevenZFile.read(buf)) != -1) {
                                os.write(buf, 0, len);
                            }
                        }
                    }
                }
                current++;
                if (callback != null && total > 0) {
                    callback.onProgress(entry.getName(), (int) ((current * 100.0) / total));
                }
            }
        }
    }

    private static void extractTar(File archiveFile, List<String> entryNames, File destDir, ProgressCallback callback) throws IOException {
        String nameLower = archiveFile.getName().toLowerCase();
        InputStream wrappedTar = new BufferedInputStream(new FileInputStream(archiveFile));
        if (nameLower.endsWith(".tar.gz") || nameLower.endsWith(".tgz")) {
            wrappedTar = new GzipCompressorInputStream(wrappedTar);
        } else if (nameLower.endsWith(".tar.bz2") || nameLower.endsWith(".tbz2")) {
            wrappedTar = new BZip2CompressorInputStream(wrappedTar);
        } else if (nameLower.endsWith(".tar.xz") || nameLower.endsWith(".txz")) {
            wrappedTar = new XZCompressorInputStream(wrappedTar);
        }

        try (TarArchiveInputStream tais = new TarArchiveInputStream(wrappedTar)) {
            TarArchiveEntry entry;
            while ((entry = tais.getNextTarEntry()) != null) {
                if (shouldExtract(entry.getName(), entryNames)) {
                    File destFile = new File(destDir, entry.getName());

                    // Zip Slip prevention
                    String canonicalDestPath = destDir.getCanonicalPath();
                    String canonicalEntryPath = destFile.getCanonicalPath();
                    if (!canonicalEntryPath.startsWith(canonicalDestPath + File.separator) && !canonicalEntryPath.equals(canonicalDestPath)) {
                        throw new SecurityException("محاولة اختراق المسار (Zip Slip): " + entry.getName());
                    }

                    if (entry.isDirectory()) {
                        if (!destFile.exists()) {
                            destFile.mkdirs();
                        }
                    } else {
                        File parent = destFile.getParentFile();
                        if (parent != null && !parent.exists()) {
                            parent.mkdirs();
                        }
                        try (OutputStream os = new BufferedOutputStream(new FileOutputStream(destFile))) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = tais.read(buf)) != -1) {
                                os.write(buf, 0, len);
                            }
                        }
                    }
                }
                if (callback != null) {
                    callback.onProgress(entry.getName(), 50);
                }
            }
        }
    }

    private static void extractSingleCompressor(File archiveFile, ArchiveType type, File destDir, ProgressCallback callback) throws IOException {
        String innerName = archiveFile.getName();
        if (innerName.endsWith(".gz")) innerName = innerName.substring(0, innerName.length() - 3);
        else if (innerName.endsWith(".gzip")) innerName = innerName.substring(0, innerName.length() - 5);
        else if (innerName.endsWith(".bz2")) innerName = innerName.substring(0, innerName.length() - 4);
        else if (innerName.endsWith(".bzip2")) innerName = innerName.substring(0, innerName.length() - 6);
        else if (innerName.endsWith(".xz")) innerName = innerName.substring(0, innerName.length() - 3);
        else innerName = "extracted_file";

        File destFile = new File(destDir, innerName);
        InputStream is = new BufferedInputStream(new FileInputStream(archiveFile));
        if (type == ArchiveType.GZIP) {
            is = new GzipCompressorInputStream(is);
        } else if (type == ArchiveType.BZIP2) {
            is = new BZip2CompressorInputStream(is);
        } else if (type == ArchiveType.XZ) {
            is = new XZCompressorInputStream(is);
        }

        try (InputStream finalIs = is;
             OutputStream os = new BufferedOutputStream(new FileOutputStream(destFile))) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = finalIs.read(buf)) != -1) {
                os.write(buf, 0, len);
            }
        }

        if (callback != null) {
            callback.onProgress(innerName, 100);
        }
    }
}
