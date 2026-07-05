package com.example.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FileOperationManager {

    public enum ConflictResolution {
        REPLACE,
        RENAME,
        SKIP
    }

    public interface OperationProgressCallback {
        void onProgress(String currentFileName, int progressPercent);
        void onComplete();
        void onFailure(String errorMessage);
        
        // This is called on the UI thread when a paste conflict occurs
        void onConflictDetected(File conflictFile, ConflictDecisionCallback decisionCallback);
    }

    public interface ConflictDecisionCallback {
        void onDecision(ConflictResolution resolution, boolean applyToAll);
    }

    public interface DeleteCallback {
        void onProgress(int deletedCount, int totalCount);
        void onComplete();
        void onFailure(String errorMessage);
    }

    // Singleton / Clipboard state
    private static FileOperationManager instance;
    private final List<File> clipboard = new ArrayList<>();
    private boolean isCutMode = false;

    private FileOperationManager() {}

    public static synchronized FileOperationManager getInstance() {
        if (instance == null) {
            instance = new FileOperationManager();
        }
        return instance;
    }

    public void setClipboard(List<File> files, boolean isCut) {
        this.clipboard.clear();
        if (files != null) {
            this.clipboard.addAll(files);
        }
        this.isCutMode = isCut;
    }

    public boolean hasClipboardItems() {
        return !clipboard.isEmpty();
    }

    public boolean isCutMode() {
        return isCutMode;
    }

    public List<File> getClipboardFiles() {
        return clipboard;
    }

    public void clearClipboard() {
        clipboard.clear();
        isCutMode = false;
    }

    // Delete operation
    public void delete(final List<File> filesToDelete, final DeleteCallback callback) {
        if (filesToDelete == null || filesToDelete.isEmpty()) {
            if (callback != null) callback.onComplete();
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                // First, count all files recursively to show progress
                int totalFiles = 0;
                for (File f : filesToDelete) {
                    totalFiles += countFilesRecursively(f);
                }

                final int[] deletedCount = {0};
                final int finalTotal = totalFiles;

                try {
                    for (File f : filesToDelete) {
                        deleteRecursively(f, deletedCount, finalTotal, callback);
                    }
                    if (callback != null) {
                        callback.onComplete();
                    }
                } catch (Exception e) {
                    if (callback != null) {
                        callback.onFailure("خطأ أثناء الحذف: " + e.getLocalizedMessage());
                    }
                }
            }
        }).start();
    }

    private int countFilesRecursively(File file) {
        if (!file.isDirectory()) return 1;
        int count = 1; // Count directory itself
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                count += countFilesRecursively(child);
            }
        }
        return count;
    }

    private void deleteRecursively(File file, int[] deletedCount, int totalFiles, DeleteCallback callback) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child, deletedCount, totalFiles, callback);
                }
            }
        }
        boolean success = file.delete();
        if (success) {
            deletedCount[0]++;
            if (callback != null) {
                callback.onProgress(deletedCount[0], totalFiles);
            }
        }
    }

    // Paste / Copy & Move operations
    private ConflictResolution globalResolution = null;
    private boolean applyGlobalResolution = false;

    public void paste(final File destinationDir, final OperationProgressCallback callback) {
        if (clipboard.isEmpty()) {
            if (callback != null) callback.onFailure("حافظة الملفات فارغة.");
            return;
        }

        if (destinationDir == null || !destinationDir.exists() || !destinationDir.isDirectory()) {
            if (callback != null) callback.onFailure("المجلد الوجهة غير صالح.");
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                // Reset conflict flags
                globalResolution = null;
                applyGlobalResolution = false;

                // Count total files recursively for progress calculation
                int totalFiles = 0;
                for (File f : clipboard) {
                    totalFiles += countFilesRecursively(f);
                }

                int[] progressCount = {0};
                int totalProgress = totalFiles;

                try {
                    for (File sourceFile : clipboard) {
                        // Avoid pasting directory inside itself
                        if (destinationDir.getAbsolutePath().startsWith(sourceFile.getAbsolutePath())) {
                            if (callback != null) {
                                callback.onFailure("لا يمكن نسخ مجلد إلى داخله.");
                            }
                            return;
                        }

                        processPaste(sourceFile, destinationDir, progressCount, totalProgress, callback);
                    }

                    // If it was CUT, clear the source clipboard files since we moved them
                    if (isCutMode) {
                        clearClipboard();
                    }

                    if (callback != null) {
                        callback.onComplete();
                    }
                } catch (Exception e) {
                    if (callback != null) {
                        callback.onFailure("فشلت عملية اللصق: " + e.getLocalizedMessage());
                    }
                }
            }
        }).start();
    }

    private void processPaste(File source, File destDir, int[] progressCount, int totalProgress, OperationProgressCallback callback) throws Exception {
        File targetFile = new File(destDir, source.getName());

        if (targetFile.exists()) {
            ConflictResolution resolution = ConflictResolution.SKIP;

            if (applyGlobalResolution && globalResolution != null) {
                resolution = globalResolution;
            } else {
                // We must block and wait for UI callback
                final ConflictResolution[] chosenResolution = new ConflictResolution[1];
                final boolean[] applyToAll = new boolean[1];
                final Object lock = new Object();
                final boolean[] completed = {false};

                if (callback != null) {
                    callback.onConflictDetected(targetFile, new ConflictDecisionCallback() {
                        @Override
                        public void onDecision(ConflictResolution res, boolean all) {
                            synchronized (lock) {
                                chosenResolution[0] = res;
                                applyToAll[0] = all;
                                completed[0] = true;
                                lock.notifyAll();
                            }
                        }
                    });
                }

                synchronized (lock) {
                    while (!completed[0]) {
                        try {
                            lock.wait();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }

                resolution = chosenResolution[0];
                if (applyToAll[0]) {
                    applyGlobalResolution = true;
                    globalResolution = resolution;
                }
            }

            if (resolution == ConflictResolution.SKIP) {
                progressCount[0] += countFilesRecursively(source);
                if (callback != null) {
                    callback.onProgress(source.getName(), (progressCount[0] * 100) / totalProgress);
                }
                return;
            } else if (resolution == ConflictResolution.RENAME) {
                targetFile = getUniqueRenameFile(destDir, source.getName());
            }
            // If REPLACE, we just proceed (overwriting or deleting destination first)
            else if (resolution == ConflictResolution.REPLACE) {
                if (targetFile.isDirectory()) {
                    // Delete target recursively to replace
                    int[] dummy = {0};
                    deleteRecursively(targetFile, dummy, 1, null);
                } else {
                    targetFile.delete();
                }
            }
        }

        // Perform the copy or move
        if (isCutMode) {
            moveRecursively(source, targetFile, progressCount, totalProgress, callback);
        } else {
            copyRecursively(source, targetFile, progressCount, totalProgress, callback);
        }
    }

    private void copyRecursively(File source, File dest, int[] progressCount, int totalProgress, OperationProgressCallback callback) throws IOException {
        if (source.isDirectory()) {
            if (!dest.exists()) {
                dest.mkdirs();
            }
            progressCount[0]++;
            if (callback != null) {
                callback.onProgress(source.getName(), (progressCount[0] * 100) / totalProgress);
            }

            File[] children = source.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyRecursively(child, new File(dest, child.getName()), progressCount, totalProgress, callback);
                }
            }
        } else {
            // Copy file bytes
            try (FileInputStream in = new FileInputStream(source);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buffer = new byte[1024 * 64];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) > 0) {
                    out.write(buffer, 0, bytesRead);
                }
            }
            progressCount[0]++;
            if (callback != null) {
                callback.onProgress(source.getName(), (progressCount[0] * 100) / totalProgress);
            }
        }
    }

    private void moveRecursively(File source, File dest, int[] progressCount, int totalProgress, OperationProgressCallback callback) throws Exception {
        // Try direct rename first (much faster)
        if (source.renameTo(dest)) {
            progressCount[0] += countFilesRecursively(source);
            if (callback != null) {
                callback.onProgress(source.getName(), (progressCount[0] * 100) / totalProgress);
            }
            return;
        }

        // If direct rename fails (different mount/storage partitions), copy and then delete
        copyRecursively(source, dest, progressCount, totalProgress, callback);
        int[] dummy = {0};
        deleteRecursively(source, dummy, 1, null);
    }

    private File getUniqueRenameFile(File parentDir, String originalName) {
        int dotIndex = originalName.lastIndexOf('.');
        String baseName = dotIndex > 0 ? originalName.substring(0, dotIndex) : originalName;
        String extension = dotIndex > 0 ? originalName.substring(dotIndex) : "";

        int counter = 1;
        File file;
        do {
            file = new File(parentDir, baseName + "_نسخة_" + counter + extension);
            counter++;
        } while (file.exists());

        return file;
    }
}
