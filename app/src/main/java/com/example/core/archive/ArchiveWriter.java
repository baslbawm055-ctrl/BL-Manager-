package com.example.core.archive;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;

import java.io.*;
import java.util.*;

public class ArchiveWriter {

    public interface ProgressCallback {
        void onProgress(String message, int percentage);
        void onComplete();
        void onFailure(String errorMessage);
    }

    public static void createZip(File outputZip, List<File> sourceFiles, ProgressCallback callback) {
        try {
            int totalFiles = 0;
            for (File f : sourceFiles) {
                totalFiles += countFiles(f);
            }

            try (ZipArchiveOutputStream zos = new ZipArchiveOutputStream(new BufferedOutputStream(new FileOutputStream(outputZip)))) {
                int[] processedCount = {0};
                for (File file : sourceFiles) {
                    writeToZip(file, file.getName(), zos, callback, processedCount, totalFiles);
                }
            }

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ أثناء إنشاء الأرشيف.");
            }
        }
    }

    public static void addFilesToZip(File zipFile, List<File> filesToAdd, String destFolderInZip, ProgressCallback callback) {
        try {
            Map<String, File> toAdd = new HashMap<>();
            String baseFolder = destFolderInZip;
            if (!baseFolder.isEmpty() && !baseFolder.endsWith("/")) {
                baseFolder = baseFolder + "/";
            }

            for (File file : filesToAdd) {
                toAdd.put(baseFolder + file.getName(), file);
            }

            modifyZip(zipFile, null, null, null, null, toAdd, callback);

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ أثناء إضافة الملفات.");
            }
        }
    }

    public static void deleteEntriesFromZip(File zipFile, List<String> entryNames, ProgressCallback callback) {
        try {
            modifyZip(zipFile, entryNames, null, null, null, null, callback);

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ أثناء حذف الملفات.");
            }
        }
    }

    public static void renameEntryInZip(File zipFile, String oldEntryName, String newEntryName, ProgressCallback callback) {
        try {
            modifyZip(zipFile, null, null, oldEntryName, newEntryName, null, callback);

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ أثناء إعادة التسمية.");
            }
        }
    }

    public static void replaceFileInZip(File zipFile, String entryName, File localFile, ProgressCallback callback) {
        try {
            Map<String, File> toReplace = new HashMap<>();
            toReplace.put(entryName, localFile);

            modifyZip(zipFile, null, toReplace, null, null, null, callback);

            if (callback != null) {
                callback.onComplete();
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onFailure(e.getMessage() != null ? e.getMessage() : "حدث خطأ أثناء استبدال الملف.");
            }
        }
    }

    private static int countFiles(File file) {
        if (file.isFile()) return 1;
        int count = 0;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                count += countFiles(child);
            }
        }
        return count;
    }

    private static void writeToZip(File file, String baseName, ZipArchiveOutputStream zos, ProgressCallback callback, int[] processedCount, int totalFiles) throws IOException {
        if (file.isDirectory()) {
            String dirName = baseName + (baseName.endsWith("/") ? "" : "/");
            ZipArchiveEntry entry = new ZipArchiveEntry(dirName);
            entry.setTime(file.lastModified());
            zos.putArchiveEntry(entry);
            zos.closeArchiveEntry();

            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    writeToZip(child, dirName + child.getName(), zos, callback, processedCount, totalFiles);
                }
            }
        } else {
            ZipArchiveEntry entry = new ZipArchiveEntry(baseName);
            entry.setTime(file.lastModified());
            zos.putArchiveEntry(entry);
            try (InputStream is = new BufferedInputStream(new FileInputStream(file))) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) != -1) {
                    zos.write(buf, 0, len);
                }
            }
            zos.closeArchiveEntry();
            processedCount[0]++;
            if (callback != null && totalFiles > 0) {
                callback.onProgress(file.getName(), (processedCount[0] * 100) / totalFiles);
            }
        }
    }

    private static void modifyZip(
            File zipFile,
            List<String> toDelete,
            Map<String, File> toReplace,
            String oldRename, String newRename,
            Map<String, File> toAdd,
            ProgressCallback callback
    ) throws IOException {
        File tempFile = File.createTempFile("zip_mod_", ".tmp", zipFile.getParentFile());

        try {
            int totalEntries = 0;
            if (zipFile.exists()) {
                try (ZipFile original = new ZipFile(zipFile)) {
                    Enumeration<ZipArchiveEntry> enumEntries = original.getEntries();
                    while (enumEntries.hasMoreElements()) {
                        enumEntries.nextElement();
                        totalEntries++;
                    }
                }
            }

            int currentEntry = 0;

            try (ZipFile original = zipFile.exists() ? new ZipFile(zipFile) : null;
                 ZipArchiveOutputStream zos = new ZipArchiveOutputStream(new BufferedOutputStream(new FileOutputStream(tempFile)))) {

                if (original != null) {
                    Enumeration<ZipArchiveEntry> enumEntries = original.getEntries();
                    while (enumEntries.hasMoreElements()) {
                        ZipArchiveEntry entry = enumEntries.nextElement();
                        String name = entry.getName();

                        currentEntry++;
                        if (callback != null && totalEntries > 0) {
                            callback.onProgress(name, (currentEntry * 100) / totalEntries);
                        }

                        if (toDelete != null && shouldSkipOrModify(name, toDelete)) {
                            continue;
                        }

                        if (toReplace != null && toReplace.containsKey(name)) {
                            File localReplacement = toReplace.get(name);
                            ZipArchiveEntry newEntry = new ZipArchiveEntry(name);
                            newEntry.setTime(localReplacement.lastModified());
                            zos.putArchiveEntry(newEntry);
                            try (InputStream is = new BufferedInputStream(new FileInputStream(localReplacement))) {
                                byte[] buf = new byte[8192];
                                int len;
                                while ((len = is.read(buf)) != -1) {
                                    zos.write(buf, 0, len);
                                }
                            }
                            zos.closeArchiveEntry();
                            continue;
                        }

                        if (oldRename != null && (name.equals(oldRename) || name.startsWith(oldRename + "/"))) {
                            String newName;
                            if (name.equals(oldRename)) {
                                newName = newRename;
                            } else {
                                newName = newRename + name.substring(oldRename.length());
                            }
                            ZipArchiveEntry newEntry = new ZipArchiveEntry(newName);
                            newEntry.setTime(entry.getTime());
                            zos.putArchiveEntry(newEntry);
                            try (InputStream is = original.getInputStream(entry)) {
                                byte[] buf = new byte[8192];
                                int len;
                                while ((len = is.read(buf)) != -1) {
                                    zos.write(buf, 0, len);
                                }
                            }
                            zos.closeArchiveEntry();
                            continue;
                        }

                        ZipArchiveEntry newEntry = new ZipArchiveEntry(name);
                        newEntry.setTime(entry.getTime());
                        zos.putArchiveEntry(newEntry);
                        try (InputStream is = original.getInputStream(entry)) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = is.read(buf)) != -1) {
                                zos.write(buf, 0, len);
                            }
                        }
                        zos.closeArchiveEntry();
                    }
                }

                if (toAdd != null && !toAdd.isEmpty()) {
                    int addIndex = 0;
                    for (Map.Entry<String, File> entryToAdd : toAdd.entrySet()) {
                        String destInZip = entryToAdd.getKey();
                        File file = entryToAdd.getValue();

                        addIndex++;
                        if (callback != null) {
                            callback.onProgress(file.getName(), 90 + (addIndex * 10 / toAdd.size()));
                        }

                        addRecursive(file, destInZip, zos);
                    }
                }
            }

            if (zipFile.exists() && !zipFile.delete()) {
                throw new IOException("فشل حذف ملف الأرشيف القديم أثناء التعديل.");
            }
            if (!tempFile.renameTo(zipFile)) {
                throw new IOException("فشل استبدال ملف الأرشيف بالملف المعدل.");
            }

        } finally {
            if (tempFile.exists()) {
                tempFile.delete();
            }
        }
    }

    private static boolean shouldSkipOrModify(String entryName, List<String> targets) {
        for (String target : targets) {
            if (entryName.equals(target) || entryName.startsWith(target + "/")) {
                return true;
            }
        }
        return false;
    }

    private static void addRecursive(File file, String destPath, ZipArchiveOutputStream zos) throws IOException {
        if (file.isDirectory()) {
            String dirName = destPath + (destPath.endsWith("/") ? "" : "/");
            ZipArchiveEntry entry = new ZipArchiveEntry(dirName);
            entry.setTime(file.lastModified());
            zos.putArchiveEntry(entry);
            zos.closeArchiveEntry();

            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    addRecursive(child, dirName + child.getName(), zos);
                }
            }
        } else {
            ZipArchiveEntry entry = new ZipArchiveEntry(destPath);
            entry.setTime(file.lastModified());
            zos.putArchiveEntry(entry);
            try (InputStream is = new BufferedInputStream(new FileInputStream(file))) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) != -1) {
                    zos.write(buf, 0, len);
                }
            }
            zos.closeArchiveEntry();
        }
    }
}
