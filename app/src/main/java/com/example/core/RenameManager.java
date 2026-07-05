package com.example.core;

import java.io.File;

public class RenameManager {

    public interface RenameCallback {
        void onSuccess(File renamedFile);
        void onFailure(String errorMessage);
    }

    public static void rename(final File targetFile, final String newName, final RenameCallback callback) {
        if (targetFile == null || !targetFile.exists()) {
            if (callback != null) callback.onFailure("الملف المراد تعديل اسمه غير موجود.");
            return;
        }

        if (newName == null || newName.trim().isEmpty()) {
            if (callback != null) callback.onFailure("الاسم الجديد لا يمكن أن يكون فارغاً.");
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                File parentDir = targetFile.getParentFile();
                File destination = new File(parentDir, newName.trim());

                if (destination.exists()) {
                    if (callback != null) callback.onFailure("يوجد ملف أو مجلد آخر بنفس الاسم بالفعل.");
                    return;
                }

                boolean success = targetFile.renameTo(destination);
                if (success) {
                    if (callback != null) callback.onSuccess(destination);
                } else {
                    if (callback != null) callback.onFailure("فشل تعديل الاسم. تحقق من الصلاحيات.");
                }
            }
        }).start();
    }
}
