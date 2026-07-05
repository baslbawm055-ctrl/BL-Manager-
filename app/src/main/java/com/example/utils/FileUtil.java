package com.example.utils;

import android.content.Context;
import android.os.Environment;
import com.example.data.FileItem;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FileUtil {

    public static String formatSize(long size) {
        if (size <= 0) return "0 ب";
        final String[] units = new String[]{"ب", "ك.ب", "م.ب", "ج.ب", "ت.ب"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return String.format(Locale.getDefault(), "%.1f %s", size / Math.pow(1024, digitGroups), units[digitGroups]);
    }

    public static String formatDate(long timeInMillis) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault());
        return sdf.format(new Date(timeInMillis));
    }

    public static File getAppRootFolder(Context context) {
        File root;
        if (Environment.getExternalStorageState().equals(Environment.MEDIA_MOUNTED)) {
            root = new File(Environment.getExternalStorageDirectory(), "BL Manager");
        } else {
            root = new File(context.getExternalFilesDir(null), "BL Manager");
        }
        return root;
    }

    public static void createAppDirectories(Context context) {
        File root = getAppRootFolder(context);
        
        String[] folders = {"Projects", "Backup", "Temp", "Plugins", "Logs"};
        for (String f : folders) {
            File dir = new File(root, f);
            if (!dir.exists()) {
                dir.mkdirs();
            }
        }
    }

    public static void sortFiles(List<FileItem> fileItems, final String sortBy, final boolean isAscending) {
        Collections.sort(fileItems, new Comparator<FileItem>() {
            @Override
            public int compare(FileItem f1, FileItem f2) {
                // Directories always come first
                if (f1.isDirectory() && !f2.isDirectory()) {
                    return -1;
                } else if (!f1.isDirectory() && f2.isDirectory()) {
                    return 1;
                }

                int result = 0;
                switch (sortBy) {
                    case "SIZE":
                        result = Long.compare(f1.getSize(), f2.getSize());
                        break;
                    case "DATE":
                        result = Long.compare(f1.getLastModified(), f2.getLastModified());
                        break;
                    case "TYPE":
                        result = f1.getExtension().compareToIgnoreCase(f2.getExtension());
                        break;
                    case "NAME":
                    default:
                        result = f1.getName().compareToIgnoreCase(f2.getName());
                        break;
                }

                return isAscending ? result : -result;
            }
        });
    }
}
