package com.example.activities;

import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.R;
import com.example.core.xml.AXmlFormatter;
import com.example.core.xml.AXmlManager;
import com.example.core.xml.AXmlValidator;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ManifestEditor: واجهة المستخدم ومتحكم محرر ملفات AndroidManifest.xml والملفات الثنائية الأخرى.
 * يوفر تحرير النصوص بالتكامل مع محرك فك الترميز، التنسيق، والتحقق، وإعادة التجميع.
 */
public class ManifestEditor extends AppCompatActivity {

    private File apkFile;
    private String entryPath;

    private EditText editXmlContent;
    private Button btnFormat;
    private Button btnValidate;
    private Button btnSave;

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manifest_editor);

        // 1. استقبال مسار الملف والـ APK المستهدف
        String apkPath = getIntent().getStringExtra("apk_path");
        entryPath = getIntent().getStringExtra("entry_path");

        if (apkPath == null || entryPath == null) {
            Toast.makeText(this, "حدث خطأ: المعاملات غير مكتملة.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        apkFile = new File(apkPath);
        if (!apkFile.exists() || !apkFile.isFile()) {
            Toast.makeText(this, "ملف APK غير موجود.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 2. تهيئة الـ Toolbar والعنوان
        Toolbar toolbar = findViewById(R.id.editor_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            String fileName = new File(entryPath).getName();
            getSupportActionBar().setTitle("محرر: " + fileName);
        }

        // 3. ربط العناصر البرمجية بالواجهة
        editXmlContent = findViewById(R.id.edit_xml_content);
        btnFormat = findViewById(R.id.btn_format);
        btnValidate = findViewById(R.id.btn_validate);
        btnSave = findViewById(R.id.btn_save);

        // 4. تحميل وفك تشفير الملف في الخلفية
        loadManifestData();

        // 5. تهيئة مستمعي النقرات للعمليات الأساسية
        btnFormat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performFormat();
            }
        });

        btnValidate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performValidate(false);
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performSave();
            }
        });
    }

    private void loadManifestData() {
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري قراءة وفك تشفير الملف الثنائي...", true);
        progress.setCancelable(false);

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final String xmlText = AXmlManager.readXmlFromApk(apkFile, entryPath);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progress.dismiss();
                            editXmlContent.setText(xmlText);
                            // وضع المؤشر في بداية النص
                            editXmlContent.setSelection(0);
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progress.dismiss();
                            Toast.makeText(ManifestEditor.this, "فشل فك التشفير: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            finish();
                        }
                    });
                }
            }
        });
    }

    private void performFormat() {
        String currentText = editXmlContent.getText().toString();
        if (currentText.trim().isEmpty()) return;

        String formatted = AXmlFormatter.format(currentText);
        editXmlContent.setText(formatted);
        Toast.makeText(this, "تم تنسيق الكود تلقائياً.", Toast.LENGTH_SHORT).show();
    }

    private void performValidate(final boolean isBeforeSave) {
        String currentText = editXmlContent.getText().toString();
        final AXmlValidator.ValidationResult result = AXmlValidator.validate(currentText);

        showValidationResultDialog(result, isBeforeSave);
    }

    private void showValidationResultDialog(final AXmlValidator.ValidationResult result, final boolean isBeforeSave) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_validation, null);
        builder.setView(dialogView);

        LinearLayout banner = dialogView.findViewById(R.id.validation_banner);
        ImageView statusImg = dialogView.findViewById(R.id.img_validation_status);
        TextView titleTxt = dialogView.findViewById(R.id.txt_validation_title);

        TextView resultTxt = dialogView.findViewById(R.id.txt_val_result);
        TextView errorsTxt = dialogView.findViewById(R.id.txt_val_errors);
        TextView warningsTxt = dialogView.findViewById(R.id.txt_val_warnings);

        View rowErrorType = dialogView.findViewById(R.id.row_error_type);
        View rowErrorLine = dialogView.findViewById(R.id.row_error_line);
        TextView errorTypeTxt = dialogView.findViewById(R.id.txt_val_error_type);
        TextView errorLineTxt = dialogView.findViewById(R.id.txt_val_error_line);

        View errorReasonLayout = dialogView.findViewById(R.id.layout_error_reason);
        TextView errorDescTxt = dialogView.findViewById(R.id.txt_val_error_desc);

        Button closeBtn = dialogView.findViewById(R.id.btn_dialog_close);
        Button saveAnywayBtn = dialogView.findViewById(R.id.btn_dialog_save);

        final AlertDialog dialog = builder.create();

        if (result.isValid) {
            // حالة النجاح
            banner.setBackgroundColor(0x154CAF50);
            titleTxt.setText("الـ XML سليم وجاهز للتجميع!");
            titleTxt.setTextColor(0xFF4CAF50);
            statusImg.setImageResource(android.R.drawable.presence_online);

            resultTxt.setText("سليم (Valid)");
            resultTxt.setTextColor(0xFF4CAF50);
            errorsTxt.setText("0");
            warningsTxt.setText("0");

            rowErrorType.setVisibility(View.GONE);
            rowErrorLine.setVisibility(View.GONE);
            errorReasonLayout.setVisibility(View.GONE);

            if (isBeforeSave) {
                // إذا تم طلب التحقق كخطوة قبل الحفظ وكان سليماً، نباشر الحفظ مباشرة دون حوار
                dialog.dismiss();
                executeSaveProcess();
                return;
            }
        } else {
            // حالة وجود خطأ
            banner.setBackgroundColor(0x15FF1744);
            titleTxt.setText("وجدت أخطاء في الـ XML!");
            titleTxt.setTextColor(0xFFFF1744);
            statusImg.setImageResource(android.R.drawable.presence_busy);

            resultTxt.setText("غير صالح (Invalid)");
            resultTxt.setTextColor(0xFFFF1744);
            errorsTxt.setText("1");
            warningsTxt.setText("0");

            rowErrorType.setVisibility(View.VISIBLE);
            rowErrorLine.setVisibility(View.VISIBLE);
            errorReasonLayout.setVisibility(View.VISIBLE);

            errorTypeTxt.setText(result.errorType);
            errorLineTxt.setText("السطر: " + result.lineNumber + "، العمود: " + result.columnNumber);
            errorDescTxt.setText(result.errorMessage);

            // يمنع الحفظ تماماً إذا وجد خطأ هيكلي
            saveAnywayBtn.setVisibility(View.GONE);
        }

        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    private void performSave() {
        // التحقق قبل الحفظ بشكل إلزامي
        performValidate(true);
    }

    private void executeSaveProcess() {
        final String textToSave = editXmlContent.getText().toString();
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري تجميع الكود وحفظه داخل APK بأمان...", true);
        progress.setCancelable(false);

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    AXmlManager.saveXmlToApk(apkFile, entryPath, textToSave);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progress.dismiss();
                            Toast.makeText(ManifestEditor.this, "تم حفظ وتحديث الملف داخل APK بنجاح!", Toast.LENGTH_LONG).show();
                            setResult(RESULT_OK);
                            finish();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progress.dismiss();
                            showErrorDialog("فشل تجميع وترميز الـ XML", e.getLocalizedMessage());
                        }
                    });
                }
            }
        });
    }

    private void showErrorDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("موافق", null)
                .create()
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
