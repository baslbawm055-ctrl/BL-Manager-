package com.example.core.archive;

import com.example.data.archive.ArchiveEntryModel;
import com.example.data.archive.ArchiveType;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ArchiveManager {
    private final File archiveFile;
    private final ArchiveType archiveType;
    private String currentPath = ""; // Empty string represents root
    private List<ArchiveEntryModel> allEntries = new ArrayList<>();

    public ArchiveManager(File archiveFile) throws IOException {
        this.archiveFile = archiveFile;
        this.archiveType = ArchiveTypeDetector.detect(archiveFile);
        reload();
    }

    public void reload() throws IOException {
        this.allEntries = ArchiveReader.getEntries(archiveFile);
    }

    public File getArchiveFile() {
        return archiveFile;
    }

    public ArchiveType getArchiveType() {
        return archiveType;
    }

    public String getCurrentPath() {
        return currentPath;
    }

    public void setCurrentPath(String currentPath) {
        if (currentPath == null) {
            this.currentPath = "";
        } else {
            this.currentPath = currentPath;
        }
    }

    public void navigateUp() {
        if (currentPath.isEmpty()) return;
        
        String cleanPath = currentPath;
        if (cleanPath.endsWith("/")) {
            cleanPath = cleanPath.substring(0, cleanPath.length() - 1);
        }
        
        int lastSlash = cleanPath.lastIndexOf('/');
        if (lastSlash >= 0) {
            currentPath = cleanPath.substring(0, lastSlash + 1);
        } else {
            currentPath = "";
        }
    }

    public List<ArchiveEntryModel> getVisibleEntries(String query, String sortBy, boolean ascending) {
        List<ArchiveEntryModel> visible = new ArrayList<>();
        Set<String> addedDirs = new HashSet<>();

        for (ArchiveEntryModel entry : allEntries) {
            String fullName = entry.getFullName();
            if (fullName.startsWith(currentPath) && !fullName.equals(currentPath)) {
                String rel = fullName.substring(currentPath.length());
                int firstSlash = rel.indexOf('/');
                if (firstSlash == -1) {
                    // Direct file child
                    if (matchesQuery(entry.getName(), query)) {
                        visible.add(entry);
                    }
                } else if (firstSlash == rel.length() - 1) {
                    // Direct folder child
                    if (matchesQuery(entry.getName(), query)) {
                        visible.add(entry);
                    }
                } else {
                    // Subdirectory file child, compile virtual folder
                    String dirName = rel.substring(0, firstSlash + 1); // e.g., "sub/"
                    String dirFullName = currentPath + dirName;
                    if (!addedDirs.contains(dirFullName)) {
                        addedDirs.add(dirFullName);
                        String simpleDirName = dirName.substring(0, dirName.length() - 1);
                        if (matchesQuery(simpleDirName, query)) {
                            visible.add(new ArchiveEntryModel(
                                    simpleDirName,
                                    dirFullName,
                                    0, 0, 0,
                                    true,
                                    currentPath
                            ));
                        }
                    }
                }
            }
        }

        // Sort directories first, then by selected sort criteria
        Collections.sort(visible, new Comparator<ArchiveEntryModel>() {
            @Override
            public int compare(ArchiveEntryModel o1, ArchiveEntryModel o2) {
                if (o1.isDirectory() != o2.isDirectory()) {
                    return o1.isDirectory() ? -1 : 1;
                }
                int result;
                switch (sortBy != null ? sortBy : "NAME") {
                    case "SIZE":
                        result = Long.compare(o1.getSize(), o2.getSize());
                        break;
                    case "DATE":
                        result = Long.compare(o1.getLastModified(), o2.getLastModified());
                        break;
                    default:
                        result = o1.getName().compareToIgnoreCase(o2.getName());
                        break;
                }
                return ascending ? result : -result;
            }
        });

        return visible;
    }

    private boolean matchesQuery(String name, String query) {
        if (query == null || query.trim().isEmpty()) return true;
        return name.toLowerCase().contains(query.toLowerCase());
    }

    public boolean isEditable() {
        return archiveType == ArchiveType.ZIP || 
               archiveType == ArchiveType.JAR || 
               archiveType == ArchiveType.WAR || 
               archiveType == ArchiveType.EAR || 
               archiveType == ArchiveType.APK;
    }
}
