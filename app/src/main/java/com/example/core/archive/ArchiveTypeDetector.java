package com.example.core.archive;

import com.example.data.archive.ArchiveType;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

public class ArchiveTypeDetector {

    public static ArchiveType detect(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return ArchiveType.UNKNOWN;
        }

        String name = file.getName().toLowerCase();
        
        // Read first 6 bytes for magic number verification
        byte[] magic = new byte[6];
        try (FileInputStream fis = new FileInputStream(file)) {
            int read = fis.read(magic);
            if (read >= 2) {
                // Check GZIP: 1f 8b
                if ((magic[0] & 0xFF) == 0x1F && (magic[1] & 0xFF) == 0x8B) {
                    return ArchiveType.GZIP;
                }
                // Check BZIP2: 42 5a (BZ)
                if (magic[0] == 0x42 && magic[1] == 0x5A) {
                    return ArchiveType.BZIP2;
                }
            }
            if (read >= 4) {
                // Check ZIP/JAR/APK/WAR/EAR: 50 4b 03 04 (PK\3\4)
                if (magic[0] == 0x50 && magic[1] == 0x4B && magic[2] == 0x03 && magic[3] == 0x04) {
                    if (name.endsWith(".apk")) return ArchiveType.APK;
                    if (name.endsWith(".jar")) return ArchiveType.JAR;
                    if (name.endsWith(".war")) return ArchiveType.WAR;
                    if (name.endsWith(".ear")) return ArchiveType.EAR;
                    return ArchiveType.ZIP;
                }
            }
            if (read >= 6) {
                // Check 7Z: 37 7a bc af 27 1c
                if ((magic[0] & 0xFF) == 0x37 && (magic[1] & 0xFF) == 0x7A && 
                    (magic[2] & 0xFF) == 0xBC && (magic[3] & 0xFF) == 0xAF && 
                    (magic[4] & 0xFF) == 0x27 && (magic[5] & 0xFF) == 0x1C) {
                    return ArchiveType.SEVEN_Z;
                }
                // Check XZ: fd 37 7a 58 5a 00
                if ((magic[0] & 0xFF) == 0xFD && magic[1] == 0x37 && magic[2] == 0x7A && 
                    magic[3] == 0x58 && magic[4] == 0x5A && magic[5] == 0x00) {
                    return ArchiveType.XZ;
                }
            }
        } catch (IOException e) {
            // Fallback to extension check on exception
        }

        // Fallback to extension detection
        if (name.endsWith(".zip")) return ArchiveType.ZIP;
        if (name.endsWith(".7z")) return ArchiveType.SEVEN_Z;
        if (name.endsWith(".tar")) return ArchiveType.TAR;
        if (name.endsWith(".gz") || name.endsWith(".gzip")) return ArchiveType.GZIP;
        if (name.endsWith(".bz2") || name.endsWith(".bzip2")) return ArchiveType.BZIP2;
        if (name.endsWith(".xz")) return ArchiveType.XZ;
        if (name.endsWith(".jar")) return ArchiveType.JAR;
        if (name.endsWith(".war")) return ArchiveType.WAR;
        if (name.endsWith(".ear")) return ArchiveType.EAR;
        if (name.endsWith(".apk")) return ArchiveType.APK;

        return ArchiveType.UNKNOWN;
    }
}
