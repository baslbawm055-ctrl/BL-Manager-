package com.example.core.apk;

import com.example.data.apk.APKEntryModel;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class APKManager {

    public interface ProgressCallback {
        void onProgress(String fileName, int percentage);
        void onComplete();
        void onFailure(String error);
    }

    private final File apkFile;
    private List<APKEntryModel> allEntries = new ArrayList<>();
    private String currentPath = ""; // "" means root, otherwise format: "res/" or "res/drawable/"

    public APKManager(File apkFile) throws IOException {
        this.apkFile = apkFile;
        reload();
    }

    public void reload() throws IOException {
        this.allEntries = APKParser.parseEntries(apkFile);
    }

    public File getAPKFile() {
        return apkFile;
    }

    public String getCurrentPath() {
        return currentPath;
    }

    public void setCurrentPath(String currentPath) {
        if (currentPath == null) {
            currentPath = "";
        }
        if (!currentPath.isEmpty() && !currentPath.endsWith("/")) {
            currentPath += "/";
        }
        this.currentPath = currentPath;
    }

    public void navigateUp() {
        if (currentPath.isEmpty()) {
            return;
        }
        // Remove trailing slash
        String path = currentPath.substring(0, currentPath.length() - 1);
        int idx = path.lastIndexOf('/');
        if (idx == -1) {
            currentPath = "";
        } else {
            currentPath = path.substring(0, idx + 1);
        }
    }

    public List<APKEntryModel> getVisibleEntries(String searchQuery, final String sortBy, final boolean isAscending) {
        List<APKEntryModel> visible = new ArrayList<>();
        Set<String> addedDirs = new HashSet<>();

        String prefix = currentPath;
        int prefixLen = prefix.length();

        for (APKEntryModel entry : allEntries) {
            String fullName = entry.getFullName();
            if (fullName.equals(prefix)) {
                continue;
            }

            if (fullName.startsWith(prefix)) {
                String relative = fullName.substring(prefixLen);
                if (relative.isEmpty()) continue;

                int slashIdx = relative.indexOf('/');
                if (slashIdx != -1) {
                    // Sub-directory
                    String dirName = relative.substring(0, slashIdx);
                    String fullDirName = prefix + dirName + "/";
                    if (!addedDirs.contains(fullDirName)) {
                        addedDirs.add(fullDirName);
                        if (searchQuery == null || searchQuery.isEmpty() || dirName.toLowerCase().contains(searchQuery.toLowerCase())) {
                            visible.add(new APKEntryModel(dirName, fullDirName, 0, 0, true, entry.getLastModified()));
                        }
                    }
                } else {
                    // Direct child file
                    String name = relative;
                    if (searchQuery == null || searchQuery.isEmpty() || name.toLowerCase().contains(searchQuery.toLowerCase())) {
                        visible.add(entry);
                    }
                }
            }
        }

        // Sort: Folders always first, then by selected attribute
        Collections.sort(visible, new Comparator<APKEntryModel>() {
            @Override
            public int compare(APKEntryModel o1, APKEntryModel o2) {
                if (o1.isDirectory() && !o2.isDirectory()) {
                    return -1;
                }
                if (!o1.isDirectory() && o2.isDirectory()) {
                    return 1;
                }

                int comp = 0;
                switch (sortBy) {
                    case "SIZE":
                        comp = Long.compare(o1.getSize(), o2.getSize());
                        break;
                    case "DATE":
                        comp = Long.compare(o1.getLastModified(), o2.getLastModified());
                        break;
                    case "TYPE":
                        String ext1 = getExtension(o1.getName());
                        String ext2 = getExtension(o2.getName());
                        comp = ext1.compareTo(ext2);
                        break;
                    case "NAME":
                    default:
                        comp = o1.getName().compareToIgnoreCase(o2.getName());
                        break;
                }

                return isAscending ? comp : -comp;
            }

            private String getExtension(String name) {
                int dot = name.lastIndexOf('.');
                return dot == -1 ? "" : name.substring(dot + 1).toLowerCase();
            }
        });

        return visible;
    }

    public static void extractEntries(File apkFile, List<APKEntryModel> selectedEntries, File destDir, ProgressCallback callback) {
        if (selectedEntries == null || selectedEntries.isEmpty()) {
            if (callback != null) callback.onComplete();
            return;
        }

        try {
            // Find all matching entries inside ZIP to extract (recursively for directories)
            List<APKEntryModel> entriesToExtract = new ArrayList<>();
            try (java.util.zip.ZipFile zipFile = new java.util.zip.ZipFile(apkFile)) {
                java.util.Enumeration<? extends java.util.zip.ZipEntry> allZipEntries = zipFile.entries();
                while (allZipEntries.hasMoreElements()) {
                    java.util.zip.ZipEntry zipEntry = allZipEntries.nextElement();
                    String zipName = zipEntry.getName();

                    for (APKEntryModel selected : selectedEntries) {
                        if (selected.isDirectory()) {
                            if (zipName.startsWith(selected.getFullName())) {
                                entriesToExtract.add(new APKEntryModel(
                                        zipEntry.getName().substring(zipEntry.getName().lastIndexOf('/') + 1),
                                        zipEntry.getName(),
                                        zipEntry.getSize(),
                                        zipEntry.getCompressedSize(),
                                        zipEntry.isDirectory(),
                                        zipEntry.getTime()
                                ));
                            }
                        } else {
                            if (zipName.equals(selected.getFullName())) {
                                entriesToExtract.add(selected);
                            }
                        }
                    }
                }
            }

            if (entriesToExtract.isEmpty()) {
                if (callback != null) callback.onFailure("لم يتم العثور على أي ملفات للاستخراج.");
                return;
            }

            int total = entriesToExtract.size();
            int current = 0;

            for (APKEntryModel entry : entriesToExtract) {
                if (entry.isDirectory()) {
                    File dir = new File(destDir, entry.getFullName());
                    if (!dir.exists()) {
                        dir.mkdirs();
                    }
                } else {
                    File outFile = new File(destDir, entry.getFullName());
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }

                    try (InputStream is = APKParser.getEntryInputStream(apkFile, entry.getFullName());
                         OutputStream os = new FileOutputStream(outFile)) {
                        byte[] buffer = new byte[8192];
                        int length;
                        while ((length = is.read(buffer)) != -1) {
                            os.write(buffer, 0, length);
                        }
                    }
                }

                current++;
                if (callback != null) {
                    int percent = (int) ((current / (float) total) * 100);
                    callback.onProgress(entry.getName(), percent);
                }
            }

            if (callback != null) callback.onComplete();

        } catch (Exception e) {
            if (callback != null) callback.onFailure(e.getLocalizedMessage());
        }
    }
}
