package com.example.core.apk;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public class ManifestReader {

    private static final int AXML_MAGIC = 0x00080003;
    
    private static final int CHUNK_STRING_POOL = 0x001C0001;
    private static final int CHUNK_XML_START_ELEMENT = 0x00100102;
    private static final int CHUNK_XML_END_ELEMENT = 0x00100103;

    public static String decodeManifest(InputStream is) {
        try {
            int available = is.available();
            if (available <= 0) available = 32768; // fallback
            byte[] buffer = new byte[8192];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            int read;
            while ((read = is.read(buffer)) != -1) {
                bos.write(buffer, 0, read);
            }
            return decodeManifest(bos.toByteArray());
        } catch (Exception e) {
            return "<!-- خطأ أثناء فك تشفير Manifest: " + e.getLocalizedMessage() + " -->";
        }
    }

    public static String decodeManifest(byte[] bytes) {
        if (bytes == null || bytes.length < 8) {
            return "<!-- ملف Manifest تالف أو فارغ -->";
        }

        try {
            ByteBuffer buf = ByteBuffer.wrap(bytes);
            buf.order(ByteOrder.LITTLE_ENDIAN);

            int magic = buf.getInt();
            if (magic != AXML_MAGIC) {
                return "<!-- ليس ملف Android Binary XML صالحاً -->";
            }

            int fileSize = buf.getInt();
            StringBuilder xml = new StringBuilder();
            xml.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");

            List<String> stringPool = new ArrayList<>();
            int indent = 0;

            while (buf.hasRemaining() && buf.position() < bytes.length - 8) {
                int chunkType = buf.getInt();
                int chunkSize = buf.getInt();
                int startPos = buf.position() - 8;

                if (chunkSize <= 0) {
                    break;
                }

                switch (chunkType) {
                    case CHUNK_STRING_POOL:
                        stringPool = parseStringPool(buf, startPos, chunkSize);
                        break;

                    case CHUNK_XML_START_ELEMENT:
                        buf.getInt(); // Line number
                        buf.getInt(); // Comment
                        int nsUriIndex = buf.getInt();
                        int nameIndex = buf.getInt();
                        buf.getInt(); // Attribute start
                        int attrSize = buf.getShort() & 0xFFFF;
                        buf.getShort(); // Id attribute
                        buf.getShort(); // Class attribute
                        buf.getShort(); // Style attribute

                        String ns = nsUriIndex != -1 ? getString(stringPool, nsUriIndex) : null;
                        String name = getString(stringPool, nameIndex);

                        xml.append(getIndent(indent));
                        xml.append("<");
                        xml.append(name);

                        if ("manifest".equals(name)) {
                            xml.append(" xmlns:android=\"http://schemas.android.com/apk/res/android\"");
                        }

                        // Attributes
                        for (int i = 0; i < attrSize; i++) {
                            int attrNsUriIndex = buf.getInt();
                            int attrNameIndex = buf.getInt();
                            int attrRawValueIndex = buf.getInt();
                            int attrType = buf.getInt();
                            int attrData = buf.getInt();

                            String attrNs = attrNsUriIndex != -1 ? getString(stringPool, attrNsUriIndex) : null;
                            String attrName = getString(stringPool, attrNameIndex);
                            String attrValue = attrRawValueIndex != -1 ? getString(stringPool, attrRawValueIndex) : null;

                            if (attrValue == null) {
                                if (attrType == 3) { // String
                                    attrValue = getString(stringPool, attrData);
                                } else if (attrType == 18) { // Boolean
                                    attrValue = attrData != 0 ? "true" : "false";
                                } else if (attrType == 16) { // Decimal Int
                                    attrValue = String.valueOf(attrData);
                                } else if (attrType == 17) { // Hex Int
                                    attrValue = "0x" + Integer.toHexString(attrData);
                                } else if (attrType == 1) { // Reference
                                    attrValue = "@ref/0x" + Integer.toHexString(attrData);
                                } else {
                                    attrValue = "0x" + Integer.toHexString(attrData);
                                }
                            }

                            xml.append(" ");
                            if (attrNs != null && attrNs.contains("android")) {
                                xml.append("android:");
                            }
                            xml.append(attrName).append("=\"").append(escapeXml(attrValue)).append("\"");
                        }

                        xml.append(">\n");
                        indent++;
                        break;

                    case CHUNK_XML_END_ELEMENT:
                        buf.getInt(); // Line
                        buf.getInt(); // Comment
                        buf.getInt(); // NS Uri
                        int endNameIndex = buf.getInt();
                        String endName = getString(stringPool, endNameIndex);

                        indent--;
                        xml.append(getIndent(indent));
                        xml.append("</").append(endName).append(">\n");
                        break;
                }

                buf.position(startPos + chunkSize);
            }

            return xml.toString();
        } catch (Exception e) {
            return "<!-- خطأ أثناء فك تشفير الـ XML الثنائي: " + e.getLocalizedMessage() + " -->";
        }
    }

    private static List<String> parseStringPool(ByteBuffer buf, int startPos, int chunkSize) {
        List<String> pool = new ArrayList<>();
        try {
            int stringCount = buf.getInt();
            int styleCount = buf.getInt();
            int flags = buf.getInt();
            int stringStart = buf.getInt();
            int styleStart = buf.getInt();

            int[] offsets = new int[stringCount];
            for (int i = 0; i < stringCount; i++) {
                offsets[i] = buf.getInt();
            }

            boolean isUtf8 = (flags & (1 << 8)) != 0;

            for (int i = 0; i < stringCount; i++) {
                int stringPos = startPos + stringStart + offsets[i];
                buf.position(stringPos);

                String str;
                if (isUtf8) {
                    getVarLength(buf); // String length
                    int byteLength = getVarLength(buf);
                    byte[] bytes = new byte[byteLength];
                    buf.get(bytes);
                    str = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                } else {
                    int length = getVarLengthUtf16(buf);
                    char[] chars = new char[length];
                    for (int c = 0; c < length; c++) {
                        chars[c] = buf.getChar();
                    }
                    str = new String(chars);
                }
                pool.add(str);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return pool;
    }

    private static int getVarLength(ByteBuffer buf) {
        int val = buf.get() & 0xFF;
        if ((val & 0x80) != 0) {
            val = ((val & 0x7F) << 8) | (buf.get() & 0xFF);
        }
        return val;
    }

    private static int getVarLengthUtf16(ByteBuffer buf) {
        int val = buf.getShort() & 0xFFFF;
        if ((val & 0x8000) != 0) {
            val = ((val & 0x7FFF) << 16) | (buf.getShort() & 0xFFFF);
        }
        return val;
    }

    private static String getString(List<String> pool, int index) {
        if (index >= 0 && index < pool.size()) {
            return pool.get(index);
        }
        return "";
    }

    private static String getIndent(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append("    ");
        }
        return sb.toString();
    }

    private static String escapeXml(String str) {
        if (str == null) return "";
        return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
