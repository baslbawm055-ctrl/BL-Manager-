package com.example.data.archive;

public enum ArchiveType {
    ZIP("ZIP"),
    SEVEN_Z("7Z"),
    TAR("TAR"),
    GZIP("GZIP"),
    BZIP2("BZIP2"),
    XZ("XZ"),
    JAR("JAR"),
    WAR("WAR"),
    EAR("EAR"),
    APK("APK"),
    UNKNOWN("UNKNOWN");

    private final String displayName;

    ArchiveType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
