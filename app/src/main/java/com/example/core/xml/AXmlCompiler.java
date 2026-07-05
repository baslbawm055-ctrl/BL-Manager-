package com.example.core.xml;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * AXmlCompiler: المسؤول عن إعادة ترميز وتجميع نصوص XML المعدلة إلى صيغة Binary XML سليمة وصحيحة.
 */
public class AXmlCompiler {

    public static byte[] compile(String xmlText) throws Exception {
        // 1. تهيئة مفسر الـ DOM لقراءة نص XML
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        ByteArrayInputStream input = new ByteArrayInputStream(xmlText.getBytes(StandardCharsets.UTF_8));
        Document doc = builder.parse(input);
        Element root = doc.getDocumentElement();

        // 2. جمع كل النصوص الفريدة من نوعها داخل الملف لبناء الـ StringPool
        Set<String> strings = new LinkedHashSet<>();
        Set<String> androidAttrs = new LinkedHashSet<>();
        gatherStrings(root, strings, androidAttrs);

        // 3. فصل الخصائص التي تحمل Resource ID عن بقية النصوص
        List<String> categoryA = new ArrayList<>();
        List<Integer> resourceIds = new ArrayList<>();
        List<String> categoryB = new ArrayList<>();

        for (String attr : androidAttrs) {
            int resId = getAttributeResourceId(attr);
            if (resId != -1) {
                categoryA.add(attr);
                resourceIds.add(resId);
            } else {
                categoryB.add(attr);
            }
        }

        for (String s : strings) {
            if (!categoryA.contains(s)) {
                categoryB.add(s);
            }
        }

        // دمج الجميع في مصفوفة نصوص موحدة للـ StringPool
        List<String> stringPool = new ArrayList<>();
        stringPool.addAll(categoryA);
        stringPool.addAll(categoryB);

        // 4. ترميز الـ String Pool والـ Resource IDs
        byte[] stringPoolBytes = compileStringPool(stringPool);
        byte[] resourceIdMapBytes = compileResourceIdMap(resourceIds);

        // 5. بناء الـ XML Chunks للـ Elements والـ Namespaces تكرارياً
        LEDataOutputStream xmlChunks = new LEDataOutputStream();
        int[] lineCounter = new int[]{0};
        writeNode(root, stringPool, xmlChunks, lineCounter);

        // 6. تجميع الملف النهائي مع ترويسة الحجم والمؤشرات
        byte[] xmlBytes = xmlChunks.toByteArray();
        int totalSize = 8 + stringPoolBytes.length + resourceIdMapBytes.length + xmlBytes.length;

        LEDataOutputStream finalFile = new LEDataOutputStream();
        finalFile.writeInt(0x00080003); // Magic Number (ترويسة ملف الـ Binary XML)
        finalFile.writeInt(totalSize);   // الحجم الإجمالي للملف بالبايت
        finalFile.writeBytes(stringPoolBytes);
        finalFile.writeBytes(resourceIdMapBytes);
        finalFile.writeBytes(xmlBytes);

        return finalFile.toByteArray();
    }

    private static void gatherStrings(Node node, Set<String> strings, Set<String> androidAttrs) {
        if (node.getNodeType() == Node.ELEMENT_NODE) {
            Element element = (Element) node;

            // اسم العنصر
            String nodeName = element.getLocalName() != null ? element.getLocalName() : element.getNodeName();
            strings.add(nodeName);

            // نطاق التسمية الخاص بالعنصر
            String elNs = element.getNamespaceURI();
            if (elNs != null && !elNs.isEmpty()) {
                strings.add(elNs);
                String prefix = element.getPrefix();
                if (prefix != null && !prefix.isEmpty()) {
                    strings.add(prefix);
                }
            }

            // الخصائص
            NamedNodeMap attrs = element.getAttributes();
            for (int i = 0; i < attrs.getLength(); i++) {
                Node attr = attrs.item(i);
                String namespace = attr.getNamespaceURI();
                String localName = attr.getLocalName();
                String prefix = attr.getPrefix();
                String value = attr.getNodeValue();

                if (namespace != null && !namespace.isEmpty()) {
                    strings.add(namespace);
                    if (prefix != null && !prefix.isEmpty()) {
                        strings.add(prefix);
                    }
                }

                String name = localName != null ? localName : attr.getNodeName();
                if ("http://schemas.android.com/apk/res/android".equals(namespace)) {
                    androidAttrs.add(name);
                } else {
                    strings.add(name);
                }

                if (value != null) {
                    strings.add(value);
                }
            }

            // تكرار للأبناء
            NodeList children = element.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                gatherStrings(children.item(i), strings, androidAttrs);
            }
        }
    }

    private static int getAttributeResourceId(String name) {
        try {
            java.lang.reflect.Field field = android.R.attr.class.getField(name);
            return field.getInt(null);
        } catch (Exception e) {
            return -1;
        }
    }

    private static byte[] compileStringPool(List<String> strings) {
        LEDataOutputStream header = new LEDataOutputStream();
        LEDataOutputStream data = new LEDataOutputStream();

        int stringCount = strings.size();
        int[] offsets = new int[stringCount];

        for (int i = 0; i < stringCount; i++) {
            offsets[i] = data.size();
            String s = strings.get(i);
            int len = s.length();
            data.writeShort(len);
            for (int c = 0; c < len; c++) {
                data.writeShort(s.charAt(c));
            }
            data.writeShort(0); // Null terminator
        }

        // محاذاة البيانات على حدود 4 بايت
        while ((data.size() % 4) != 0) {
            data.writeShort(0);
        }

        int stringStart = 28 + stringCount * 4;
        int chunkSize = stringStart + data.size();

        header.writeInt(0x001C0001); // Chunk type
        header.writeInt(chunkSize);
        header.writeInt(stringCount);
        header.writeInt(0); // Style count
        header.writeInt(0); // Flags (UTF-16)
        header.writeInt(stringStart);
        header.writeInt(0); // Style start

        for (int offset : offsets) {
            header.writeInt(offset);
        }

        header.writeBytes(data.toByteArray());
        return header.toByteArray();
    }

    private static byte[] compileResourceIdMap(List<Integer> resourceIds) {
        LEDataOutputStream os = new LEDataOutputStream();
        os.writeInt(0x00080180);
        os.writeInt(8 + 4 * resourceIds.size());
        for (int id : resourceIds) {
            os.writeInt(id);
        }
        return os.toByteArray();
    }

    private static void writeNode(Node node, List<String> stringPool, LEDataOutputStream xmlChunks, int[] lineCounter) {
        if (node.getNodeType() == Node.ELEMENT_NODE) {
            Element element = (Element) node;
            lineCounter[0]++;
            int line = lineCounter[0];

            // استخراج نطاقات التسمية المعلنة في هذا العنصر
            List<NamespaceDecl> nsDecls = new ArrayList<>();
            NamedNodeMap attrs = element.getAttributes();
            for (int i = 0; i < attrs.getLength(); i++) {
                Node attr = attrs.item(i);
                String name = attr.getNodeName();
                if (name.startsWith("xmlns:")) {
                    String prefix = name.substring(6);
                    String uri = attr.getNodeValue();
                    nsDecls.add(new NamespaceDecl(prefix, uri));
                }
            }

            // كتابة ترويسة نطاق التسمية (Start Namespaces)
            for (NamespaceDecl decl : nsDecls) {
                int prefixIdx = stringPool.indexOf(decl.prefix);
                int uriIdx = stringPool.indexOf(decl.uri);
                xmlChunks.writeBytes(compileNamespaceChunk(0x00100100, line, prefixIdx, uriIdx));
            }

            // كتابة العنصر نفسه
            String localName = element.getLocalName() != null ? element.getLocalName() : element.getNodeName();
            int nameIdx = stringPool.indexOf(localName);
            String nsUri = element.getNamespaceURI();
            int nsUriIdx = nsUri != null && !nsUri.isEmpty() ? stringPool.indexOf(nsUri) : -1;

            List<AttributeEntry> attributes = new ArrayList<>();
            for (int i = 0; i < attrs.getLength(); i++) {
                Node attr = attrs.item(i);
                String attrName = attr.getNodeName();
                if (attrName.startsWith("xmlns:")) {
                    continue;
                }
                String attrLocalName = attr.getLocalName() != null ? attr.getLocalName() : attrName;
                String attrNs = attr.getNamespaceURI();
                String attrValue = attr.getNodeValue();
                attributes.add(parseAttribute(attrNs, attrLocalName, attrValue, stringPool));
            }

            xmlChunks.writeBytes(compileStartElementChunk(line, nsUriIdx, nameIdx, attributes));

            // تكرار مع الأبناء
            NodeList children = element.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                writeNode(children.item(i), stringPool, xmlChunks, lineCounter);
            }

            lineCounter[0]++;
            int endLine = lineCounter[0];

            // كتابة نهاية العنصر (End Element)
            xmlChunks.writeBytes(compileEndElementChunk(endLine, nsUriIdx, nameIdx));

            // إغلاق نطاق التسمية (End Namespaces)
            for (int i = nsDecls.size() - 1; i >= 0; i--) {
                NamespaceDecl decl = nsDecls.get(i);
                int prefixIdx = stringPool.indexOf(decl.prefix);
                int uriIdx = stringPool.indexOf(decl.uri);
                xmlChunks.writeBytes(compileNamespaceChunk(0x00100101, endLine, prefixIdx, uriIdx));
            }
        }
    }

    private static byte[] compileNamespaceChunk(int type, int line, int prefixIdx, int uriIdx) {
        LEDataOutputStream os = new LEDataOutputStream();
        os.writeInt(type);
        os.writeInt(24);
        os.writeInt(line);
        os.writeInt(-1);
        os.writeInt(prefixIdx);
        os.writeInt(uriIdx);
        return os.toByteArray();
    }

    private static byte[] compileStartElementChunk(int line, int nsUriIdx, int nameIdx, List<AttributeEntry> attributes) {
        LEDataOutputStream os = new LEDataOutputStream();
        int attrCount = attributes.size();
        int chunkSize = 36 + 20 * attrCount;

        os.writeInt(0x00100102);
        os.writeInt(chunkSize);
        os.writeInt(line);
        os.writeInt(-1);

        os.writeInt(nsUriIdx);
        os.writeInt(nameIdx);
        os.writeShort(20); // Attribute Start
        os.writeShort(20); // Attribute Size
        os.writeShort(attrCount);
        os.writeShort(0); // ID Attribute
        os.writeShort(0); // Class Attribute
        os.writeShort(0); // Style Attribute

        for (AttributeEntry attr : attributes) {
            os.writeInt(attr.nsUriIdx);
            os.writeInt(attr.nameIdx);
            os.writeInt(attr.rawValueIdx);
            os.writeByte(attr.type);
            os.writeByte(0); // Padding 1
            os.writeShort(0); // Padding 2
            os.writeInt(attr.data);
        }

        return os.toByteArray();
    }

    private static byte[] compileEndElementChunk(int line, int nsUriIdx, int nameIdx) {
        LEDataOutputStream os = new LEDataOutputStream();
        os.writeInt(0x00100103);
        os.writeInt(24);
        os.writeInt(line);
        os.writeInt(-1);
        os.writeInt(nsUriIdx);
        os.writeInt(nameIdx);
        return os.toByteArray();
    }

    private static AttributeEntry parseAttribute(String nsUri, String name, String value, List<String> stringPool) {
        AttributeEntry entry = new AttributeEntry();
        entry.nsUriIdx = nsUri != null && !nsUri.isEmpty() ? stringPool.indexOf(nsUri) : -1;
        entry.nameIdx = stringPool.indexOf(name);
        entry.rawValueIdx = stringPool.indexOf(value);

        if (value == null) {
            entry.type = 0;
            entry.data = -1;
            return entry;
        }

        if ("true".equalsIgnoreCase(value)) {
            entry.type = 18; // Boolean
            entry.data = 1;
        } else if ("false".equalsIgnoreCase(value)) {
            entry.type = 18; // Boolean
            entry.data = 0;
        } else if (value.startsWith("@")) {
            entry.type = 1; // Reference
            String refStr = value.substring(1);
            if (refStr.startsWith("ref/")) {
                refStr = refStr.substring(4);
            }
            try {
                if (refStr.startsWith("0x") || refStr.startsWith("0X")) {
                    entry.data = (int) Long.parseLong(refStr.substring(2), 16);
                } else {
                    entry.data = (int) Long.parseLong(refStr);
                }
            } catch (Exception e) {
                entry.type = 3;
                entry.data = entry.rawValueIdx;
            }
        } else if (value.startsWith("0x") || value.startsWith("0X")) {
            try {
                entry.type = 17; // Hex Int
                entry.data = (int) Long.parseLong(value.substring(2), 16);
            } catch (Exception e) {
                entry.type = 3;
                entry.data = entry.rawValueIdx;
            }
        } else {
            try {
                entry.type = 16; // Decimal Int
                entry.data = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                entry.type = 3; // String
                entry.data = entry.rawValueIdx;
            }
        }

        return entry;
    }

    public static class LEDataOutputStream {
        private final ByteArrayOutputStream bos = new ByteArrayOutputStream();

        public void writeInt(int v) {
            bos.write(v & 0xFF);
            bos.write((v >> 8) & 0xFF);
            bos.write((v >> 16) & 0xFF);
            bos.write((v >> 24) & 0xFF);
        }

        public void writeShort(int v) {
            bos.write(v & 0xFF);
            bos.write((v >> 8) & 0xFF);
        }

        public void writeByte(int v) {
            bos.write(v & 0xFF);
        }

        public void writeBytes(byte[] b) {
            try {
                bos.write(b);
            } catch (IOException ignored) {}
        }

        public int size() {
            return bos.size();
        }

        public byte[] toByteArray() {
            return bos.toByteArray();
        }
    }

    private static class NamespaceDecl {
        public final String prefix;
        public final String uri;
        public NamespaceDecl(String prefix, String uri) {
            this.prefix = prefix;
            this.uri = uri;
        }
    }

    private static class AttributeEntry {
        public int nsUriIdx;
        public int nameIdx;
        public int rawValueIdx;
        public byte type;
        public int data;
    }
}
