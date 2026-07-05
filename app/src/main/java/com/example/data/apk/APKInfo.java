package com.example.data.apk;

import android.graphics.drawable.Drawable;
import java.io.Serializable;

public class APKInfo implements Serializable {
    private final String appName;
    private final String packageName;
    private final String versionName;
    private final int versionCode;
    private final int minSdkVersion;
    private final int targetSdkVersion;
    private final long fileSize;
    private final long lastModified;
    private transient final Drawable appIcon; // Transient as it is not serializable
    private final String[] requestedPermissions;

    public APKInfo(String appName, String packageName, String versionName, int versionCode,
                   int minSdkVersion, int targetSdkVersion, long fileSize, long lastModified,
                   Drawable appIcon, String[] requestedPermissions) {
        this.appName = appName;
        this.packageName = packageName;
        this.versionName = versionName;
        this.versionCode = versionCode;
        this.minSdkVersion = minSdkVersion;
        this.targetSdkVersion = targetSdkVersion;
        this.fileSize = fileSize;
        this.lastModified = lastModified;
        this.appIcon = appIcon;
        this.requestedPermissions = requestedPermissions;
    }

    public String getAppName() {
        return appName;
    }

    public String getPackageName() {
        return packageName;
    }

    public String getVersionName() {
        return versionName;
    }

    public int getVersionCode() {
        return versionCode;
    }

    public int getMinSdkVersion() {
        return minSdkVersion;
    }

    public int getTargetSdkVersion() {
        return targetSdkVersion;
    }

    public long getFileSize() {
        return fileSize;
    }

    public long getLastModified() {
        return lastModified;
    }

    public Drawable getAppIcon() {
        return appIcon;
    }

    public String[] getRequestedPermissions() {
        return requestedPermissions != null ? requestedPermissions : new String[0];
    }
}
