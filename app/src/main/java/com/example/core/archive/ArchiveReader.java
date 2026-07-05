package com.example.core.archive;

import com.example.data.archive.ArchiveEntryModel;
import com.example.data.archive.ArchiveType;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

import java.io.*;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

public class ArchiveReader {

    public static List<ArchiveEntryModel> getEntries(File archiveFile) throws IOException {
        List<ArchiveEntryModel> list = new ArrayList<>();
        ArchiveType type = ArchiveTypeDetector.detect(archiveFile);
        String nameLower = archiveFile.getName().toLowerCase();

        switch (type) {
            case ZIP:
            case JAR:
            case WAR:
            case EAR:
            case APK:
                try (ZipFile zipFile = new ZipFile(archiveFile)) {
                    Enumeration<ZipArchiveEntry> entries = zipFile.getEntries();
                    while (entries.hasMoreElements()) {
                        ZipArchiveEntry entry = entries.nextElement();
                        String name = entry.getName();
                        long size = entry.getSize();
                        long compressedSize = entry.getCompressedSize();
                        long time = entry.getTime();
                        boolean isDir = entry.isDirectory();

                        String[] parsed = parsePath(name, isDir);
                        list.add(new ArchiveEntryModel(parsed[0], name, size, compressedSize, time, isDir, parsed[1]));
                    }
                }
                break;

            case SEVEN_Z:
                try (SevenZFile sevenZFile = new SevenZFile(archiveFile)) {
                    Iterable<SevenZArchiveEntry> entries = sevenZFile.getEntries();
                    for (SevenZArchiveEntry entry : entries) {
                        String name = entry.getName();
                        long size = entry.getSize();
                        long compressedSize = size;
                        long time = entry.getLastModifiedDate() != null ? entry.getLastModifiedDate().getTime() : 0;
                        boolean isDir = entry.isDirectory();

                        String[] parsed = parsePath(name, isDir);
                        list.add(new ArchiveEntryModel(parsed[0], name, size, compressedSize, time, isDir, parsed[1]));
                    }
                }
                break;

            case TAR:
                InputStream wrappedTar = new BufferedInputStream(new FileInputStream(archiveFile));
                if (nameLower.endsWith(".tar.gz") || nameLower.endsWith(".tgz")) {
                    wrappedTar = new GzipCompressorInputStream(wrappedTar);
                } else if (nameLower.endsWith(".tar.bz2") || nameLower.endsWith(".tbz2")) {
                    wrappedTar = new BZip2CompressorInputStream(wrappedTar);
                } else if (nameLower.endsWith(".tar.xz") || nameLower.endsWith(".txz")) {
                    wrappedTar = new XZCompressorInputStream(wrappedTar);
                }

                try (TarArchiveInputStream tais = new TarArchiveInputStream(wrappedTar)) {
                    TarArchiveEntry entry;
                    while ((entry = tais.getNextTarEntry()) != null) {
                        String name = entry.getName();
                        long size = entry.getSize();
                        long compressedSize = size;
                        long time = entry.getLastModifiedDate() != null ? entry.getLastModifiedDate().getTime() : 0;
                        boolean isDir = entry.isDirectory();

                        String[] parsed = parsePath(name, isDir);
                        list.add(new ArchiveEntryModel(parsed[0], name, size, compressedSize, time, isDir, parsed[1]));
                    }
                }
                break;

            case GZIP:
            case BZIP2:
            case XZ:
                // Single compressor file (represents exactly one stream)
                String innerName = archiveFile.getName();
                if (innerName.endsWith(".gz")) innerName = innerName.substring(0, innerName.length() - 3);
                else if (innerName.endsWith(".gzip")) innerName = innerName.substring(0, innerName.length() - 5);
                else if (innerName.endsWith(".bz2")) innerName = innerName.substring(0, innerName.length() - 4);
                else if (innerName.endsWith(".bzip2")) innerName = innerName.substring(0, innerName.length() - 6);
                else if (innerName.endsWith(".xz")) innerName = innerName.substring(0, innerName.length() - 3);
                else innerName = "extracted_file";

                list.add(new ArchiveEntryModel(innerName, innerName, archiveFile.length(), archiveFile.length(), archiveFile.lastModified(), false, ""));
                break;

            default:
                throw new IOException("صيغة الأرشيف غير مدعومة للقراءة.");
        }

        return list;
    }

    public static String[] parsePath(String fullName, boolean isDir) {
        String cleanName = fullName;
        if (cleanName.endsWith("/")) {
            cleanName = cleanName.substring(0, cleanName.length() - 1);
        }
        int slashIndex = cleanName.lastIndexOf('/');
        String simpleName;
        String parentPath;
        if (slashIndex >= 0) {
            simpleName = cleanName.substring(slashIndex + 1);
            parentPath = fullName.substring(0, slashIndex + 1);
        } else {
            simpleName = cleanName;
            parentPath = "";
        }
        return new String[]{simpleName, parentPath};
    }
}
