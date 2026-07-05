package com.example.core.xml;

import java.io.StringReader;
import java.io.StringWriter;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

/**
 * AXmlFormatter: مسؤول عن تنسيق نصوص الـ XML تلقائياً لتبسيط القراءة (Indentation)
 * وضبط المسافات البادئة والأسطر الفارغة بشكل احترافي.
 */
public class AXmlFormatter {

    public static String format(String xmlText) {
        if (xmlText == null || xmlText.trim().isEmpty()) {
            return "";
        }

        try {
            // تهيئة مصنع التحويل وتحديد خصائص التنسيق
            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            try {
                // محاولة ضبط المسافة البادئة بـ 4 مسافات
                transformerFactory.setAttribute("indent-number", 4);
            } catch (Exception ignored) {
                // قد لا تدعم بعض المفسرات ضبط الخاصية بشكل مباشر
            }

            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            transformer.setOutputProperty(OutputKeys.ENCODING, "utf-8");

            StreamSource xmlInput = new StreamSource(new StringReader(xmlText.trim()));
            StringWriter stringWriter = new StringWriter();
            StreamResult xmlOutput = new StreamResult(stringWriter);

            transformer.transform(xmlInput, xmlOutput);
            String formatted = stringWriter.toString();

            // تنظيف الأسطر الفارغة الزائدة الناتجة عن عملية التحويل لتظهر بشكل متناسق
            return formatted.replaceAll("(?m)^\\s*$[\n\r]+", "").trim();

        } catch (Exception e) {
            // عند وجود أي خطأ (مثلاً إذا كان النص غير مكتمل وقت الكتابة)، يتم إرجاع النص كما هو دون تعديل
            return xmlText;
        }
    }
}
