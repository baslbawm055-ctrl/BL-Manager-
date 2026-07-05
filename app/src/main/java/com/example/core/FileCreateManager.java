package com.example.core;

import java.io.File;
import java.io.IOException;

public class FileCreateManager {

    public interface CreateCallback {
        void onSuccess(File createdFile);
        void onFailure(String errorMessage);
    }

    public static void createFolder(final File parentDir, final String folderName, final CreateCallback callback) {
        if (parentDir == null || !parentDir.exists() || !parentDir.isDirectory()) {
            if (callback != null) callback.onFailure("المجلد الأب غير موجود أو ليس مجلداً صالحاً.");
            return;
        }

        if (folderName == null || folderName.trim().isEmpty()) {
            if (callback != null) callback.onFailure("اسم المجلد لا يمكن أن يكون فارغاً.");
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                File newFolder = new File(parentDir, folderName.trim());
                if (newFolder.exists()) {
                    if (callback != null) callback.onFailure("المجلد موجود بالفعل.");
                    return;
                }

                boolean success = newFolder.mkdirs();
                if (success) {
                    if (callback != null) callback.onSuccess(newFolder);
                } else {
                    if (callback != null) callback.onFailure("فشل إنشاء المجلد. تحقق من الصلاحيات.");
                }
            }
        }).start();
    }

    public static void createFile(final File parentDir, final String fileName, final CreateCallback callback) {
        if (parentDir == null || !parentDir.exists() || !parentDir.isDirectory()) {
            if (callback != null) callback.onFailure("المجلد الأب غير موجود.");
            return;
        }

        if (fileName == null || fileName.trim().isEmpty()) {
            if (callback != null) callback.onFailure("اسم الملف لا يمكن أن يكون فارغاً.");
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                File newFile = new File(parentDir, fileName.trim());
                if (newFile.exists()) {
                    if (callback != null) callback.onFailure("الملف موجود بالفعل بنفس الاسم.");
                    return;
                }

                try {
                    boolean success = newFile.createNewFile();
                    if (success) {
                        if (callback != null) callback.onSuccess(newFile);
                    } else {
                        if (callback != null) callback.onFailure("فشل إنشاء الملف.");
                    }
                } catch (IOException e) {
                    if (callback != null) callback.onFailure("حدث خطأ أثناء الإنشاء: " + e.getLocalizedMessage());
                }
            }
        }).start();
    }
}
