package com.example.activities;

import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.adapters.APKAdapter;
import com.example.core.apk.APKInfoReader;
import com.example.core.apk.APKManager;
import com.example.core.apk.APKParser;
import com.example.core.apk.ManifestReader;
import com.example.data.apk.APKEntryModel;
import com.example.data.apk.APKInfo;
import com.example.utils.FileUtil;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class APKBrowserActivity extends AppCompatActivity implements APKAdapter.OnAPKItemClickListener {

    private File apkFile;
    private APKManager apkManager;
    private APKInfo apkInfo;

    private RecyclerView recyclerView;
    private APKAdapter adapter;
    private TextView txtCurrentPath;

    // Header Info Views
    private ImageView imgHeaderIcon;
    private TextView txtHeaderName;
    private TextView txtHeaderPackage;
    private TextView txtHeaderVersion;
    private TextView txtHeaderVersionCode;
    private TextView txtHeaderSize;
    private TextView txtHeaderMinSdk;
    private TextView txtHeaderTargetSdk;
    private TextView txtHeaderModified;

    // Selection Mode UI
    private View layoutSelectionActions;
    private TextView txtSelectionCount;
    private View btnSelectionClose;
    private View btnSelectionExtract;
    private Button btnSelectAll;
    private Button btnDeselectAll;

    // Background Thread
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    // State Variables
    private String sortBy = "NAME"; // NAME, SIZE, TYPE, DATE
    private boolean isAscending = true;
    private String currentSearchQuery = "";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apk_browser);

        String apkPath = getIntent().getStringExtra("apk_path");
        if (apkPath == null) {
            Toast.makeText(this, "مسار الـ APK غير محدد.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        apkFile = new File(apkPath);
        if (!apkFile.exists() || !apkFile.isFile()) {
            Toast.makeText(this, "ملف الـ APK غير موجود.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Toolbar setup
        Toolbar toolbar = findViewById(R.id.apk_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(apkFile.getName());
        }

        // Initialize Views
        recyclerView = findViewById(R.id.apk_recycler_view);
        txtCurrentPath = findViewById(R.id.txt_apk_current_path);

        // Header Views
        imgHeaderIcon = findViewById(R.id.img_apk_header_icon);
        txtHeaderName = findViewById(R.id.txt_apk_header_name);
        txtHeaderPackage = findViewById(R.id.txt_apk_header_package);
        txtHeaderVersion = findViewById(R.id.txt_apk_header_version);
        txtHeaderVersionCode = findViewById(R.id.txt_apk_header_version_code);
        txtHeaderSize = findViewById(R.id.txt_apk_header_size);
        txtHeaderMinSdk = findViewById(R.id.txt_apk_header_min_sdk);
        txtHeaderTargetSdk = findViewById(R.id.txt_apk_header_target_sdk);
        txtHeaderModified = findViewById(R.id.txt_apk_header_modified);

        // Selection Layout
        layoutSelectionActions = findViewById(R.id.apk_layout_selection_actions);
        txtSelectionCount = findViewById(R.id.apk_txt_selection_count);
        btnSelectionClose = findViewById(R.id.apk_btn_selection_close);
        btnSelectionExtract = findViewById(R.id.apk_btn_selection_extract);
        btnSelectAll = findViewById(R.id.apk_btn_select_all);
        btnDeselectAll = findViewById(R.id.apk_btn_deselect_all);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Load APK Data in Background
        final ProgressDialog loadingProgress = ProgressDialog.show(this, "", "جاري تحليل ملف الـ APK...", true);
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    apkManager = new APKManager(apkFile);
                    apkInfo = APKInfoReader.readAPKInfo(APKBrowserActivity.this, apkFile);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            if (apkInfo != null) {
                                populateHeaderUI();
                            } else {
                                Toast.makeText(APKBrowserActivity.this, "فشل استخراج معلومات التطبيق.", Toast.LENGTH_SHORT).show();
                            }
                            setupAdapter();
                            refreshUI();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            Toast.makeText(APKBrowserActivity.this, "فشل فتح APK: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            finish();
                        }
                    });
                }
            }
        });

        // Click Listeners
        btnSelectionClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adapter.setSelectionMode(false);
            }
        });

        btnSelectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adapter.selectAll();
            }
        });

        btnDeselectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adapter.deselectAll();
            }
        });

        btnSelectionExtract.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<APKEntryModel> selected = adapter.getSelectedItems();
                if (!selected.isEmpty()) {
                    showExtractDialog(selected);
                }
            }
        });
    }

    private void populateHeaderUI() {
        txtHeaderName.setText(apkInfo.getAppName());
        txtHeaderPackage.setText(apkInfo.getPackageName());
        txtHeaderVersion.setText("الإصدار: " + apkInfo.getVersionName());
        txtHeaderVersionCode.setText(String.valueOf(apkInfo.getVersionCode()));
        txtHeaderSize.setText(FileUtil.formatSize(apkInfo.getFileSize()));
        txtHeaderMinSdk.setText("Android (API " + apkInfo.getMinSdkVersion() + ")");
        txtHeaderTargetSdk.setText("Android (API " + apkInfo.getTargetSdkVersion() + ")");
        txtHeaderModified.setText(FileUtil.formatDate(apkInfo.getLastModified()));

        Drawable icon = apkInfo.getAppIcon();
        if (icon != null) {
            imgHeaderIcon.setImageDrawable(icon);
        } else {
            imgHeaderIcon.setImageResource(R.drawable.ic_apk);
        }
    }

    private void setupAdapter() {
        adapter = new APKAdapter(new ArrayList<>(), this);
        recyclerView.setAdapter(adapter);
    }

    private void refreshUI() {
        if (apkManager == null) return;

        // Update Path Label
        String path = apkManager.getCurrentPath();
        if (path.isEmpty()) {
            txtCurrentPath.setText("البداية /");
        } else {
            txtCurrentPath.setText("الـ APK / " + path);
        }

        // Filter and update lists
        List<APKEntryModel> visible = apkManager.getVisibleEntries(currentSearchQuery, sortBy, isAscending);
        adapter.updateData(visible);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_archive, menu);

        // Rename menu options to sound natural
        MenuItem searchItem = menu.findItem(R.id.action_archive_search);
        if (searchItem != null) {
            SearchView searchView = (SearchView) searchItem.getActionView();
            if (searchView != null) {
                searchView.setQueryHint("بحث داخل التطبيق...");
                searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                    @Override
                    public boolean onQueryTextSubmit(String query) {
                        currentSearchQuery = query;
                        refreshUI();
                        return true;
                    }

                    @Override
                    public boolean onQueryTextChange(String newText) {
                        currentSearchQuery = newText;
                        refreshUI();
                        return true;
                    }
                });
                searchView.setOnCloseListener(new SearchView.OnCloseListener() {
                    @Override
                    public boolean onClose() {
                        currentSearchQuery = "";
                        refreshUI();
                        return false;
                    }
                });
            }
        }

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            onBackPressed();
            return true;
        } else if (id == R.id.action_archive_sort) {
            showSortDialog();
            return true;
        } else if (id == R.id.action_archive_select_all) {
            adapter.setSelectionMode(true);
            adapter.selectAll();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        if (adapter != null && adapter.isSelectionMode()) {
            adapter.setSelectionMode(false);
            return;
        }

        if (apkManager != null && !apkManager.getCurrentPath().isEmpty()) {
            apkManager.navigateUp();
            refreshUI();
            return;
        }

        super.onBackPressed();
    }

    // Callbacks from APKAdapter
    @Override
    public void onFolderClick(APKEntryModel folderEntry) {
        apkManager.setCurrentPath(folderEntry.getFullName());
        refreshUI();
    }

    @Override
    public void onFileClick(APKEntryModel fileEntry) {
        if ("AndroidManifest.xml".equals(fileEntry.getName())) {
            viewManifestFile(fileEntry);
        } else {
            // Suggest extracting other files
            List<APKEntryModel> list = new ArrayList<>();
            list.add(fileEntry);
            showExtractDialog(list);
        }
    }

    @Override
    public void onSelectionChanged(int selectedCount) {
        if (adapter.isSelectionMode()) {
            layoutSelectionActions.setVisibility(View.VISIBLE);
            txtSelectionCount.setText("تم تحديد: " + selectedCount);
        } else {
            layoutSelectionActions.setVisibility(View.GONE);
        }
    }

    @Override
    public void onMenuExtractClick(APKEntryModel entry) {
        List<APKEntryModel> list = new ArrayList<>();
        list.add(entry);
        showExtractDialog(list);
    }

    // Dialogs & Actions
    private void showSortDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_sort, null);
        builder.setView(view);

        final RadioGroup rgSortBy = view.findViewById(R.id.rg_sort_by);
        final RadioGroup rgSortOrder = view.findViewById(R.id.rg_sort_order);

        // Preselect values
        if ("SIZE".equals(sortBy)) {
            rgSortBy.check(R.id.rb_size);
        } else if ("DATE".equals(sortBy)) {
            rgSortBy.check(R.id.rb_date);
        } else {
            rgSortBy.check(R.id.rb_name);
        }

        if (isAscending) {
            rgSortOrder.check(R.id.rb_asc);
        } else {
            rgSortOrder.check(R.id.rb_desc);
        }

        builder.setPositiveButton("تطبيق", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                int checkedSortId = rgSortBy.getCheckedRadioButtonId();
                if (checkedSortId == R.id.rb_size) {
                    sortBy = "SIZE";
                } else if (checkedSortId == R.id.rb_date) {
                    sortBy = "DATE";
                } else {
                    sortBy = "NAME";
                }

                isAscending = rgSortOrder.getCheckedRadioButtonId() == R.id.rb_asc;
                refreshUI();
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void showExtractDialog(final List<APKEntryModel> selectedItems) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_extract, null);
        builder.setView(view);

        final TextView txtDest = view.findViewById(R.id.txt_extract_dest);
        
        // Target Extracted destination inside BL Manager
        final File defaultDest = new File(android.os.Environment.getExternalStorageDirectory(), "BL Manager/Extracted");
        if (!defaultDest.exists()) {
            defaultDest.mkdirs();
        }
        txtDest.setText(defaultDest.getAbsolutePath());

        builder.setPositiveButton("استخراج", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                performExtract(selectedItems, defaultDest);
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void performExtract(final List<APKEntryModel> items, final File destDir) {
        final ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage("جاري استخراج الملفات...");
        progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        progress.setCancelable(false);
        progress.setMax(100);
        progress.show();

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                APKManager.extractEntries(apkFile, items, destDir, new APKManager.ProgressCallback() {
                    @Override
                    public void onProgress(final String fileName, final int percentage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.setMessage("جاري استخراج: " + fileName);
                                progress.setProgress(percentage);
                            }
                        });
                    }

                    @Override
                    public void onComplete() {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(APKBrowserActivity.this, "تم الاستخراج بنجاح إلى: " + destDir.getAbsolutePath(), Toast.LENGTH_LONG).show();
                                if (adapter != null) {
                                    adapter.setSelectionMode(false);
                                }
                            }
                        });
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(APKBrowserActivity.this, "فشل الاستخراج: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private void viewManifestFile(final APKEntryModel entry) {
        Intent intent = new Intent(this, com.example.activities.ManifestEditor.class);
        intent.putExtra("apk_path", apkFile.getAbsolutePath());
        intent.putExtra("entry_path", entry.getFullName());
        startActivityForResult(intent, 1002);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1002 && resultCode == RESULT_OK) {
            reloadAPK();
        }
    }

    private void reloadAPK() {
        final ProgressDialog loadingProgress = ProgressDialog.show(this, "", "جاري تحديث معلومات الـ APK...", true);
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    apkManager = new APKManager(apkFile);
                    apkInfo = APKInfoReader.readAPKInfo(APKBrowserActivity.this, apkFile);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            if (apkInfo != null) {
                                populateHeaderUI();
                            }
                            refreshUI();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            Toast.makeText(APKBrowserActivity.this, "فشل تحديث معلومات الـ APK: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
