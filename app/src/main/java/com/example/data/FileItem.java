package com.example.data;

import java.io.File;

public class FileItem {
    private String name;
    private String path;
    private long size;
    private long lastModified;
    private boolean isDirectory;
    private int itemCount;
    private boolean isSelected;
    private String extension;

    public FileItem(File file) {
        this.name = file.getName();
        this.path = file.getAbsolutePath();
        this.isDirectory = file.isDirectory();
        this.lastModified = file.lastModified();
        this.isSelected = false;

        if (this.isDirectory) {
            this.size = 0;
            this.extension = "";
            File[] files = file.listFiles();
            this.itemCount = (files != null) ? files.length : 0;
        } else {
            this.size = file.length();
            this.itemCount = 0;
            this.extension = getFileExtension(this.name);
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null) return "";
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0 && lastDot < filename.length() - 1) {
            return filename.substring(lastDot + 1).toLowerCase();
        }
        return "";
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public long getSize() {
        return size;
    }

    public long getLastModified() {
        return lastModified;
    }

    public boolean isDirectory() {
        return isDirectory;
    }

    public int getItemCount() {
        return itemCount;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }

    public String getExtension() {
        return extension;
    }
}
