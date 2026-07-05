package com.example.data.archive;

import java.io.Serializable;

public class ArchiveEntryModel implements Serializable {
    private final String name;
    private final String fullName;
    private final long size;
    private final long compressedSize;
    private final long lastModified;
    private final boolean isDirectory;
    private final String parentPath;

    public ArchiveEntryModel(String name, String fullName, long size, long compressedSize, long lastModified, boolean isDirectory, String parentPath) {
        this.name = name;
        this.fullName = fullName;
        this.size = size;
        this.compressedSize = compressedSize;
        this.lastModified = lastModified;
        this.isDirectory = isDirectory;
        this.parentPath = parentPath;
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

    public long getLastModified() {
        return lastModified;
    }

    public boolean isDirectory() {
        return isDirectory;
    }

    public String getParentPath() {
        return parentPath;
    }
}
