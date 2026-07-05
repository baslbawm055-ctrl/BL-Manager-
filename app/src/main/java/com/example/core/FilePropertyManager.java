package com.example.core;

import java.io.File;
import java.util.Date;
import com.example.utils.FileUtil;

public class FilePropertyManager {

    public static class FileProperties {
        public String name;
        public String absolutePath;
        public String fileType;
        public long size;
        public long lastModified;
        public boolean canRead;
        public boolean canWrite;
        public boolean canExecute;
        
        // If it is a directory
        public boolean isDirectory;
        public int totalFolders;
        public int totalFiles;
    }

    public interface PropertyCallback {
        void onPropertiesGathered(FileProperties properties);
    }

    public static void gatherProperties(final File file, final PropertyCallback callback) {
        if (file == null || !file.exists()) {
            if (callback != null) callback.onPropertiesGathered(null);
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                final FileProperties props = new FileProperties();
                props.name = file.getName();
                props.absolutePath = file.getAbsolutePath();
                props.isDirectory = file.isDirectory();
                props.lastModified = file.lastModified();
                props.canRead = file.canRead();
                props.canWrite = file.canWrite();
                props.canExecute = file.canExecute();

                if (props.isDirectory) {
                    props.fileType = "مجلد";
                    // Recursive counting
                    long[] counts = countElementsRecursively(file);
                    props.totalFolders = (int) counts[0];
                    props.totalFiles = (int) counts[1];
                    props.size = counts[2]; // Recursive size
                } else {
                    props.fileType = getFileTypeName(file);
                    props.size = file.length();
                    props.totalFolders = 0;
                    props.totalFiles = 0;
                }

                if (callback != null) {
                    callback.onPropertiesGathered(props);
                }
            }
        }).start();
    }

    private static long[] countElementsRecursively(File dir) {
        long folders = 0;
        long files = 0;
        long totalSize = 0;
        
        File[] innerFiles = dir.listFiles();
        if (innerFiles != null) {
            for (File f : innerFiles) {
                if (f.isDirectory()) {
                    folders++;
                    long[] subCounts = countElementsRecursively(f);
                    folders += subCounts[0];
                    files += subCounts[1];
                    totalSize += subCounts[2];
                } else {
                    files++;
                    totalSize += f.length();
                }
            }
        }
        return new long[]{folders, files, totalSize};
    }

    private static String getFileTypeName(File file) {
        String name = file.getName();
        int lastDot = name.lastIndexOf('.');
        if (lastDot > 0 && lastDot < name.length() - 1) {
            String ext = name.substring(lastDot + 1).toUpperCase();
            return ext + " ملف";
        }
        return "ملف غير معروف";
    }
}
