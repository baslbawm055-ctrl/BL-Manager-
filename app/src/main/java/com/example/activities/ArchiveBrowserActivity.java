package com.example.activities;

import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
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
import com.example.adapters.ArchiveAdapter;
import com.example.core.FileOperationManager;
import com.example.core.archive.ArchiveExtractor;
import com.example.core.archive.ArchiveManager;
import com.example.core.archive.ArchiveWriter;
import com.example.data.archive.ArchiveEntryModel;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArchiveBrowserActivity extends AppCompatActivity implements ArchiveAdapter.OnArchiveItemClickListener {

    private static final int REQUEST_PICK_FILES_ADD = 2001;
    private static final int REQUEST_PICK_FILE_REPLACE = 2002;

    private ArchiveManager archiveManager;
    private RecyclerView recyclerView;
    private ArchiveAdapter adapter;
    private TextView txtCurrentPath;

    // Selection Mode UI
    private View layoutSelectionActions;
    private TextView txtSelectionCount;
    private View btnSelectionClose;
    private View btnSelectionExtract;
    private View btnSelectionDelete;
    private View btnSelectionRename;
    private Button btnSelectAll;
    private Button btnDeselectAll;

    // FABs
    private FloatingActionButton fabAdd;
    private FloatingActionButton fabPaste;

    // Background Execution
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    // State
    private String sortBy = "NAME"; // NAME, SIZE, DATE
    private boolean isAscending = true;
    private String currentSearchQuery = "";
    private ArchiveEntryModel itemToReplace = null;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_archive_browser);

        String archivePath = getIntent().getStringExtra("archive_path");
        if (archivePath == null) {
            Toast.makeText(this, "مسار الأرشيف غير محدد.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        File archiveFile = new File(archivePath);
        if (!archiveFile.exists() || !archiveFile.isFile()) {
            Toast.makeText(this, "الملف غير موجود.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Setup Toolbar
        Toolbar toolbar = findViewById(R.id.archive_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(archiveFile.getName());
        }

        // Initialize Views
        recyclerView = findViewById(R.id.archive_recycler_view);
        txtCurrentPath = findViewById(R.id.txt_archive_current_path);

        layoutSelectionActions = findViewById(R.id.archive_layout_selection_actions);
        txtSelectionCount = findViewById(R.id.archive_txt_selection_count);
        btnSelectionClose = findViewById(R.id.archive_btn_selection_close);
        btnSelectionExtract = findViewById(R.id.archive_btn_selection_extract);
        btnSelectionDelete = findViewById(R.id.archive_btn_selection_delete);
        btnSelectionRename = findViewById(R.id.archive_btn_selection_rename);
        btnSelectAll = findViewById(R.id.archive_btn_select_all);
        btnDeselectAll = findViewById(R.id.archive_btn_deselect_all);

        fabAdd = findViewById(R.id.fab_archive_add);
        fabPaste = findViewById(R.id.fab_archive_paste);

        // RecyclerView Setup
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Load Archive State
        final ProgressDialog loadingProgress = ProgressDialog.show(this, "", "جاري قراءة محتويات الأرشيف...", true);
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    archiveManager = new ArchiveManager(archiveFile);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            setupAdapter();
                            refreshUI();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingProgress.dismiss();
                            Toast.makeText(ArchiveBrowserActivity.this, "فشل فتح الأرشيف: " + e.getMessage(), Toast.LENGTH_LONG).show();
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
                List<ArchiveEntryModel> selected = adapter.getSelectedItems();
                if (!selected.isEmpty()) {
                    showExtractDialog(selected);
                }
            }
        });

        btnSelectionDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<ArchiveEntryModel> selected = adapter.getSelectedItems();
                if (!selected.isEmpty()) {
                    showDeleteDialog(selected);
                }
            }
        });

        btnSelectionRename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<ArchiveEntryModel> selected = adapter.getSelectedItems();
                if (selected.size() == 1) {
                    showRenameDialog(selected.get(0));
                }
            }
        });

        fabAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(intent, REQUEST_PICK_FILES_ADD);
            }
        });

        fabPaste.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pasteFilesFromClipboard();
            }
        });
    }

    private void setupAdapter() {
        adapter = new ArchiveAdapter(new ArrayList<>(), archiveManager.isEditable(), this);
        recyclerView.setAdapter(adapter);

        // Editability check for FAB
        if (archiveManager.isEditable()) {
            fabAdd.setVisibility(View.VISIBLE);
            updatePasteFabVisibility();
        } else {
            fabAdd.setVisibility(View.GONE);
            fabPaste.setVisibility(View.GONE);
        }
    }

    private void updatePasteFabVisibility() {
        if (archiveManager.isEditable() && FileOperationManager.getInstance().hasClipboardItems()) {
            fabPaste.setVisibility(View.VISIBLE);
        } else {
            fabPaste.setVisibility(View.GONE);
        }
    }

    private void refreshUI() {
        if (archiveManager == null) return;

        // Current Path Display
        String path = archiveManager.getCurrentPath();
        if (path.isEmpty()) {
            txtCurrentPath.setText("البداية /");
        } else {
            txtCurrentPath.setText("الأرشيف / " + path);
        }

        // Get visible children
        List<ArchiveEntryModel> visible = archiveManager.getVisibleEntries(currentSearchQuery, sortBy, isAscending);
        adapter.updateData(visible);

        updatePasteFabVisibility();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_archive, menu);

        MenuItem searchItem = menu.findItem(R.id.action_archive_search);
        if (searchItem != null) {
            SearchView searchView = (SearchView) searchItem.getActionView();
            if (searchView != null) {
                searchView.setQueryHint("بحث داخل الأرشيف...");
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

        if (archiveManager != null && !archiveManager.getCurrentPath().isEmpty()) {
            archiveManager.navigateUp();
            refreshUI();
            return;
        }

        super.onBackPressed();
    }

    // Callbacks from ArchiveAdapter
    @Override
    public void onFolderClick(ArchiveEntryModel folderEntry) {
        archiveManager.setCurrentPath(folderEntry.getFullName());
        refreshUI();
    }

    @Override
    public void onFileClick(ArchiveEntryModel fileEntry) {
        // Option to extract on clicking a file
        List<ArchiveEntryModel> list = new ArrayList<>();
        list.add(fileEntry);
        showExtractDialog(list);
    }

    @Override
    public void onSelectionChanged(int selectedCount) {
        if (adapter.isSelectionMode()) {
            layoutSelectionActions.setVisibility(View.VISIBLE);
            txtSelectionCount.setText("تم تحديد: " + selectedCount);
            btnSelectionRename.setVisibility(selectedCount == 1 ? View.VISIBLE : View.GONE);
            
            // Only ZIP is editable
            if (archiveManager.isEditable()) {
                btnSelectionDelete.setVisibility(View.VISIBLE);
            } else {
                btnSelectionDelete.setVisibility(View.GONE);
            }
        } else {
            layoutSelectionActions.setVisibility(View.GONE);
        }
    }

    @Override
    public void onMenuExtractClick(ArchiveEntryModel entry) {
        List<ArchiveEntryModel> list = new ArrayList<>();
        list.add(entry);
        showExtractDialog(list);
    }

    @Override
    public void onMenuDeleteClick(ArchiveEntryModel entry) {
        List<ArchiveEntryModel> list = new ArrayList<>();
        list.add(entry);
        showDeleteDialog(list);
    }

    @Override
    public void onMenuRenameClick(ArchiveEntryModel entry) {
        showRenameDialog(entry);
    }

    @Override
    public void onMenuReplaceClick(ArchiveEntryModel entry) {
        itemToReplace = entry;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_PICK_FILE_REPLACE);
    }

    // Dialogs & Actions
    private void showSortDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_sort, null);
        builder.setView(view);

        final RadioGroup rgSortBy = view.findViewById(R.id.rg_sort_by);
        final RadioGroup rgSortOrder = view.findViewById(R.id.rg_sort_order);

        // Preselect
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

    private void showExtractDialog(final List<ArchiveEntryModel> selectedItems) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_extract, null);
        builder.setView(view);

        final TextView txtDest = view.findViewById(R.id.txt_extract_dest);
        
        // Default extraction folder: "BL Manager" root folder in internal storage
        final File defaultDest = new File(android.os.Environment.getExternalStorageDirectory(), "BL Manager/Backup");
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

    private void performExtract(final List<ArchiveEntryModel> items, final File destDir) {
        final ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage("جاري استخراج الملفات...");
        progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        progress.setCancelable(false);
        progress.setMax(100);
        progress.show();

        List<String> paths = new ArrayList<>();
        for (ArchiveEntryModel item : items) {
            paths.add(item.getFullName());
        }

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveExtractor.extract(archiveManager.getArchiveFile(), paths, destDir, new ArchiveExtractor.ProgressCallback() {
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
                                Toast.makeText(ArchiveBrowserActivity.this, "تم استخراج الملفات بنجاح إلى: " + destDir.getAbsolutePath(), Toast.LENGTH_LONG).show();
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
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل الاستخراج: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private void showDeleteDialog(final List<ArchiveEntryModel> selectedItems) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("حذف العناصر");
        builder.setMessage("هل أنت متأكد من حذف " + selectedItems.size() + " عناصر من الأرشيف؟");
        builder.setPositiveButton("حذف", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                performDelete(selectedItems);
            }
        });
        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void performDelete(final List<ArchiveEntryModel> items) {
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري حذف الملفات من الأرشيف...", true);

        List<String> toDelete = new ArrayList<>();
        for (ArchiveEntryModel item : items) {
            toDelete.add(item.getFullName());
        }

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveWriter.deleteEntriesFromZip(archiveManager.getArchiveFile(), toDelete, new ArchiveWriter.ProgressCallback() {
                    @Override
                    public void onProgress(String message, int percentage) {
                        // Silent progress
                    }

                    @Override
                    public void onComplete() {
                        try {
                            archiveManager.reload();
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.dismiss();
                                    Toast.makeText(ArchiveBrowserActivity.this, "تم الحذف بنجاح.", Toast.LENGTH_SHORT).show();
                                    adapter.setSelectionMode(false);
                                    refreshUI();
                                }
                            });
                        } catch (IOException e) {
                            onFailure(e.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل الحذف: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private void showRenameDialog(final ArchiveEntryModel item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إعادة تسمية");

        final EditText input = new EditText(this);
        input.setText(item.getName());
        input.setSelectAllOnFocus(true);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);

        FrameLayout container = new FrameLayout(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = padding;
        params.rightMargin = padding;
        params.topMargin = padding;
        params.bottomMargin = padding;
        input.setLayoutParams(params);
        container.addView(input);
        builder.setView(container);

        builder.setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String newName = input.getText().toString().trim();
                if (newName.isEmpty()) {
                    Toast.makeText(ArchiveBrowserActivity.this, "لا يمكن أن يكون الاسم فارغاً.", Toast.LENGTH_SHORT).show();
                    return;
                }

                performRename(item, newName);
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void performRename(final ArchiveEntryModel item, final String newName) {
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري تغيير الاسم...", true);

        String oldPath = item.getFullName();
        String parent = item.getParentPath();
        final String newPath = parent + newName;

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveWriter.renameEntryInZip(archiveManager.getArchiveFile(), oldPath, newPath, new ArchiveWriter.ProgressCallback() {
                    @Override
                    public void onProgress(String message, int percentage) {}

                    @Override
                    public void onComplete() {
                        try {
                            archiveManager.reload();
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.dismiss();
                                    Toast.makeText(ArchiveBrowserActivity.this, "تم تغيير الاسم بنجاح.", Toast.LENGTH_SHORT).show();
                                    adapter.setSelectionMode(false);
                                    refreshUI();
                                }
                            });
                        } catch (IOException e) {
                            onFailure(e.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل تغيير الاسم: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private void pasteFilesFromClipboard() {
        List<File> clipboardFiles = FileOperationManager.getInstance().getClipboardFiles();
        if (clipboardFiles == null || clipboardFiles.isEmpty()) {
            Toast.makeText(this, "حافظة الملفات فارغة.", Toast.LENGTH_SHORT).show();
            return;
        }

        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري إضافة الملفات إلى الأرشيف...", true);

        String currentFolderInZip = archiveManager.getCurrentPath();

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveWriter.addFilesToZip(archiveManager.getArchiveFile(), clipboardFiles, currentFolderInZip, new ArchiveWriter.ProgressCallback() {
                    @Override
                    public void onProgress(String message, int percentage) {}

                    @Override
                    public void onComplete() {
                        try {
                            archiveManager.reload();
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.dismiss();
                                    Toast.makeText(ArchiveBrowserActivity.this, "تم لصق الملفات داخل الأرشيف بنجاح.", Toast.LENGTH_SHORT).show();
                                    refreshUI();
                                }
                            });
                        } catch (IOException e) {
                            onFailure(e.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل لصق الملفات: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private File copyUriToTempFile(Uri uri) throws IOException {
        String displayName = "temp_file";
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (nameIndex != -1) {
                    displayName = cursor.getString(nameIndex);
                }
            }
        }
        File tempFile = new File(getCacheDir(), displayName);
        try (InputStream is = getContentResolver().openInputStream(uri);
             OutputStream os = new FileOutputStream(tempFile)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) != -1) {
                os.write(buf, 0, len);
            }
        }
        return tempFile;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQUEST_PICK_FILES_ADD) {
            final List<File> pickedFiles = new ArrayList<>();
            final ProgressDialog copyProgress = ProgressDialog.show(this, "", "جاري تحضير الملفات المحددة...", true);

            executorService.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (data.getClipData() != null) {
                            int count = data.getClipData().getItemCount();
                            for (int i = 0; i < count; i++) {
                                Uri uri = data.getClipData().getItemAt(i).getUri();
                                pickedFiles.add(copyUriToTempFile(uri));
                            }
                        } else if (data.getData() != null) {
                            pickedFiles.add(copyUriToTempFile(data.getData()));
                        }

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                copyProgress.dismiss();
                                if (!pickedFiles.isEmpty()) {
                                    addPreparedFilesToZip(pickedFiles);
                                }
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                copyProgress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "خطأ أثناء تحضير الملفات: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            });
        } else if (requestCode == REQUEST_PICK_FILE_REPLACE) {
            if (itemToReplace == null) return;
            final Uri fileUri = data.getData();
            if (fileUri == null) return;

            final ProgressDialog copyProgress = ProgressDialog.show(this, "", "جاري تحضير الملف المختار للبديل...", true);
            executorService.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final File preparedFile = copyUriToTempFile(fileUri);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                copyProgress.dismiss();
                                performReplace(itemToReplace, preparedFile);
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                copyProgress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل تحضير الملف البديل: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            });
        }
    }

    private void addPreparedFilesToZip(final List<File> files) {
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري إضافة الملفات إلى الأرشيف...", true);
        String currentFolderInZip = archiveManager.getCurrentPath();

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveWriter.addFilesToZip(archiveManager.getArchiveFile(), files, currentFolderInZip, new ArchiveWriter.ProgressCallback() {
                    @Override
                    public void onProgress(String message, int percentage) {}

                    @Override
                    public void onComplete() {
                        // Clear temp cache files
                        for (File f : files) {
                            f.delete();
                        }
                        try {
                            archiveManager.reload();
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.dismiss();
                                    Toast.makeText(ArchiveBrowserActivity.this, "تمت إضافة الملفات بنجاح.", Toast.LENGTH_SHORT).show();
                                    refreshUI();
                                }
                            });
                        } catch (IOException e) {
                            onFailure(e.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        // Clear temp cache files
                        for (File f : files) {
                            f.delete();
                        }
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل إضافة الملفات: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    private void performReplace(final ArchiveEntryModel targetEntry, final File localFile) {
        final ProgressDialog progress = ProgressDialog.show(this, "", "جاري استبدال الملف...", true);

        executorService.execute(new Runnable() {
            @Override
            public void run() {
                ArchiveWriter.replaceFileInZip(archiveManager.getArchiveFile(), targetEntry.getFullName(), localFile, new ArchiveWriter.ProgressCallback() {
                    @Override
                    public void onProgress(String message, int percentage) {}

                    @Override
                    public void onComplete() {
                        localFile.delete(); // Clear temp copy
                        try {
                            archiveManager.reload();
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.dismiss();
                                    Toast.makeText(ArchiveBrowserActivity.this, "تم استبدال الملف بنجاح.", Toast.LENGTH_SHORT).show();
                                    refreshUI();
                                }
                            });
                        } catch (IOException e) {
                            onFailure(e.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        localFile.delete(); // Clear temp copy
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(ArchiveBrowserActivity.this, "فشل الاستبدال: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
