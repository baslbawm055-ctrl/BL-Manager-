package com.example.core.apk;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Build;

import com.example.data.apk.APKInfo;

import java.io.File;

public class APKInfoReader {

    public static APKInfo readAPKInfo(Context context, File apkFile) {
        if (apkFile == null || !apkFile.exists()) {
            return null;
        }

        String apkPath = apkFile.getAbsolutePath();
        PackageManager pm = context.getPackageManager();

        try {
            // Retrieve package archive info with metadata and permissions
            PackageInfo packageInfo = pm.getPackageArchiveInfo(apkPath, PackageManager.GET_META_DATA | PackageManager.GET_PERMISSIONS);
            if (packageInfo == null) {
                return null;
            }

            ApplicationInfo appInfo = packageInfo.applicationInfo;
            // Point source dirs to the local file to allow resource loading
            appInfo.sourceDir = apkPath;
            appInfo.publicSourceDir = apkPath;

            String appName = null;
            Drawable icon = null;

            try {
                // Try to load resources directly for the uninstalled APK
                Resources res = pm.getResourcesForApplication(appInfo);
                
                // Get App Name
                if (appInfo.labelRes != 0) {
                    try {
                        appName = res.getString(appInfo.labelRes);
                    } catch (Exception ignored) {}
                }
                
                // Get App Icon
                if (appInfo.icon != 0) {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            icon = res.getDrawable(appInfo.icon, context.getTheme());
                        } else {
                            icon = res.getDrawable(appInfo.icon);
                        }
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {
                // If resources cannot be resolved directly, fallback to standard PackageManager
            }

            // Fallback for app name
            if (appName == null || appName.isEmpty()) {
                try {
                    CharSequence label = pm.getApplicationLabel(appInfo);
                    if (label != null) {
                        appName = label.toString();
                    }
                } catch (Exception ignored) {}
            }
            if (appName == null || appName.isEmpty()) {
                appName = appInfo.nonLocalizedLabel != null ? appInfo.nonLocalizedLabel.toString() : apkFile.getName();
            }

            // Fallback for icon
            if (icon == null) {
                try {
                    icon = pm.getApplicationIcon(appInfo);
                } catch (Exception ignored) {}
            }

            String packageName = packageInfo.packageName;
            String versionName = packageInfo.versionName;
            int versionCode = packageInfo.versionCode;

            int minSdkVersion = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                minSdkVersion = appInfo.minSdkVersion;
            }
            int targetSdkVersion = appInfo.targetSdkVersion;

            long fileSize = apkFile.length();
            long lastModified = apkFile.lastModified();

            return new APKInfo(appName, packageName, versionName, versionCode, minSdkVersion, targetSdkVersion, fileSize, lastModified, icon, packageInfo.requestedPermissions);

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
