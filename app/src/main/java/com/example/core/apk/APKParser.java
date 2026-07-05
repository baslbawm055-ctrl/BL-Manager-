package com.example.core.apk;

import com.example.data.apk.APKEntryModel;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class APKParser {

    public static List<APKEntryModel> parseEntries(File apkFile) throws IOException {
        List<APKEntryModel> list = new ArrayList<>();
        if (apkFile == null || !apkFile.exists()) {
            return list;
        }

        try (ZipFile zipFile = new ZipFile(apkFile)) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String fullName = entry.getName();

                String name = fullName;
                if (name.endsWith("/")) {
                    name = name.substring(0, name.length() - 1);
                }
                int idx = name.lastIndexOf('/');
                if (idx != -1) {
                    name = name.substring(idx + 1);
                }

                APKEntryModel model = new APKEntryModel(
                        name,
                        fullName,
                        entry.getSize(),
                        entry.getCompressedSize(),
                        entry.isDirectory(),
                        entry.getTime()
                );
                list.add(model);
            }
        }
        return list;
    }

    public static InputStream getEntryInputStream(File apkFile, String entryName) throws IOException {
        final ZipFile zipFile = new ZipFile(apkFile);
        ZipEntry entry = zipFile.getEntry(entryName);
        if (entry == null) {
            zipFile.close();
            throw new IOException("العنصر غير موجود داخل ملف الـ APK: " + entryName);
        }
        
        final InputStream is = zipFile.getInputStream(entry);
        return new InputStream() {
            @Override
            public int read() throws IOException {
                return is.read();
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                return is.read(b, off, len);
            }

            @Override
            public void close() throws IOException {
                try {
                    is.close();
                } finally {
                    zipFile.close();
                }
            }
        };
    }
}
