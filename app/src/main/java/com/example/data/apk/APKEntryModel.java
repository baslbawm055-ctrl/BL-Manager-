package com.example.data.apk;

import java.io.Serializable;

public class APKEntryModel implements Serializable {
    private final String name;
    private final String fullName;
    private final long size;
    private final long compressedSize;
    private final boolean isDirectory;
    private final long lastModified;

    public APKEntryModel(String name, String fullName, long size, long compressedSize, boolean isDirectory, long lastModified) {
        this.name = name;
        this.fullName = fullName;
        this.size = size;
        this.compressedSize = compressedSize;
        this.isDirectory = isDirectory;
        this.lastModified = lastModified;
    }

    public String getName() {
        return name;
    }

    public String getFullName() {
        return fullName;
    }

    public long getSize() {
        return size;
    }

    public long getCompressedSize() {
        return compressedSize;
    }

    public boolean isDirectory() {
        return isDirectory;
    }

    public long getLastModified() {
        return lastModified;
    }

    public String getParentPath() {
        if (fullName == null || fullName.isEmpty()) {
            return "";
        }
        // Normalize slash
        String path = fullName;
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        int idx = path.lastIndexOf('/');
        if (idx == -1) {
            return "";
        }
        return path.substring(0, idx + 1);
    }
}
