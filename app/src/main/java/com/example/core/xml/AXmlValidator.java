package com.example.core.xml;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;

/**
 * AXmlValidator: مسؤول عن التحقق من صحة نصوص XML وهيكليتها قبل محاولة بنائها وتجميعها،
 * وعرض أرقام الأسطر ونوع الخطأ بالتفصيل عند وجود مشاكل.
 */
public class AXmlValidator {

    public static class ValidationResult {
        public final boolean isValid;
        public final int lineNumber;
        public final int columnNumber;
        public final String errorMessage;
        public final String errorType;

        public ValidationResult(boolean isValid, int lineNumber, int columnNumber, String errorMessage, String errorType) {
            this.isValid = isValid;
            this.lineNumber = lineNumber;
            this.columnNumber = columnNumber;
            this.errorMessage = errorMessage;
            this.errorType = errorType;
        }
    }

    public static ValidationResult validate(String xmlText) {
        if (xmlText == null || xmlText.trim().isEmpty()) {
            return new ValidationResult(false, 1, 1, "ملف الـ XML فارغ.", "ملف فارغ (Empty File)");
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setValidating(false);
            DocumentBuilder builder = factory.newDocumentBuilder();

            // تعيين معالج أخطاء مخصص لالتقاط استثناءات التفسير بالتفصيل
            builder.setErrorHandler(new ErrorHandler() {
                @Override
                public void warning(SAXParseException exception) {
                    // تجاهل التحذيرات البسيطة
                }

                @Override
                public void error(SAXParseException exception) throws SAXParseException {
                    throw exception; // رمي الاستثناء ليتم معالجته بالخارج
                }

                @Override
                public void fatalError(SAXParseException exception) throws SAXParseException {
                    throw exception;
                }
            });

            ByteArrayInputStream input = new ByteArrayInputStream(xmlText.getBytes(StandardCharsets.UTF_8));
            builder.parse(input);

            // النتيجة سليمة
            return new ValidationResult(true, -1, -1, null, null);
        } catch (SAXParseException e) {
            String rawMessage = e.getLocalizedMessage();
            String errorType = "خطأ في بناء الجملة والتركيب (Syntax Error)";
            String cleanMessage = rawMessage;

            if (rawMessage != null) {
                if (rawMessage.contains("attribute") || rawMessage.contains("Attribute")) {
                    errorType = "خطأ في الخصائص والقيم (Attribute Error)";
                } else if (rawMessage.contains("end tag") || rawMessage.contains("must be terminated")) {
                    errorType = "وسم إغلاق مفقود أو غير متطابق (Missing End Tag)";
                } else if (rawMessage.contains("xmlns") || rawMessage.contains("namespace")) {
                    errorType = "خطأ في نطاق التسمية (Namespace Error)";
                }
            }

            return new ValidationResult(false, e.getLineNumber(), e.getColumnNumber(), cleanMessage, errorType);
        } catch (Exception e) {
            return new ValidationResult(false, 1, 1, e.getLocalizedMessage(), "خطأ هيكلي غير معروف (General Structural Error)");
        }
    }
}
