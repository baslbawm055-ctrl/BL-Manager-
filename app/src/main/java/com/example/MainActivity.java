package com.example;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.adapters.FileAdapter;
import com.example.data.FileItem;
import com.example.utils.FileUtil;
import com.example.core.FileOperationManager;
import com.example.core.FilePropertyManager;
import com.example.core.FileCreateManager;
import com.example.core.RenameManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements FileAdapter.OnFileClickListener {

    private static final int PERMISSION_REQUEST_CODE = 1001;

    private DrawerLayout drawerLayout;
    private RecyclerView recyclerView;
    private FileAdapter fileAdapter;
    private TextView txtCurrentPath;
    private View layoutSelectionActions;
    private TextView txtSelectionCount;
    private Button btnSelectAllFlat;
    private Button btnDeselectAllFlat;

    // Status bar & FABs
    private TextView txtStatusFolders;
    private TextView txtStatusFiles;
    private TextView txtStatusSize;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabAdd;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabPaste;

    // Selection mode buttons
    private View btnSelectionClose;
    private View btnSelectionCopy;
    private View btnSelectionCut;
    private View btnSelectionDelete;
    private View btnSelectionRename;

    private File rootDirectory;
    private File currentDirectory;
    private List<FileItem> fullFileList = new ArrayList<>();
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    // Sorting settings
    private String sortBy = "NAME"; // NAME, SIZE, DATE, TYPE
    private boolean isAscending = true;

    // Search query
    private String currentSearchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize UI components
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.nav_view);
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottom_navigation);

        recyclerView = findViewById(R.id.recycler_view_files);
        txtCurrentPath = findViewById(R.id.txt_current_path);
        layoutSelectionActions = findViewById(R.id.layout_selection_actions);
        txtSelectionCount = findViewById(R.id.txt_selection_count);
        btnSelectAllFlat = findViewById(R.id.btn_select_all_flat);
        btnDeselectAllFlat = findViewById(R.id.btn_deselect_all_flat);

        // Status bar & FABs
        txtStatusFolders = findViewById(R.id.txt_status_folders);
        txtStatusFiles = findViewById(R.id.txt_status_files);
        txtStatusSize = findViewById(R.id.txt_status_size);
        fabAdd = findViewById(R.id.fab_add);
        fabPaste = findViewById(R.id.fab_paste);

        // Selection buttons
        btnSelectionClose = findViewById(R.id.btn_selection_close);
        btnSelectionCopy = findViewById(R.id.btn_selection_copy);
        btnSelectionCut = findViewById(R.id.btn_selection_cut);
        btnSelectionDelete = findViewById(R.id.btn_selection_delete);
        btnSelectionRename = findViewById(R.id.btn_selection_rename);

        // Drawer toggle
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar, R.string.app_name, R.string.app_name);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        // Setup empty recyclerview
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        fileAdapter = new FileAdapter(new ArrayList<>(), this);
        recyclerView.setAdapter(fileAdapter);

        btnSelectAllFlat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fileAdapter.selectAll();
            }
        });

        btnDeselectAllFlat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fileAdapter.deselectAll();
            }
        });

        btnSelectionClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fileAdapter.setSelectionMode(false);
            }
        });

        btnSelectionCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<FileItem> selected = fileAdapter.getSelectedItems();
                if (selected.isEmpty()) return;
                List<File> files = new ArrayList<>();
                for (FileItem item : selected) {
                    files.add(new File(item.getPath()));
                }
                FileOperationManager.getInstance().setClipboard(files, false);
                Toast.makeText(MainActivity.this, "تم نسخ " + selected.size() + " عناصر إلى الحافظة.", Toast.LENGTH_SHORT).show();
                fileAdapter.setSelectionMode(false);
                updateFabVisibility();
            }
        });

        btnSelectionCut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<FileItem> selected = fileAdapter.getSelectedItems();
                if (selected.isEmpty()) return;
                List<File> files = new ArrayList<>();
                for (FileItem item : selected) {
                    files.add(new File(item.getPath()));
                }
                FileOperationManager.getInstance().setClipboard(files, true);
                Toast.makeText(MainActivity.this, "تم قص " + selected.size() + " عناصر إلى الحافظة.", Toast.LENGTH_SHORT).show();
                fileAdapter.setSelectionMode(false);
                updateFabVisibility();
            }
        });

        btnSelectionDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<FileItem> selected = fileAdapter.getSelectedItems();
                if (selected.isEmpty()) return;
                showDeleteDialog(selected);
            }
        });

        btnSelectionRename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<FileItem> selected = fileAdapter.getSelectedItems();
                if (selected.size() == 1) {
                    showRenameDialog(selected.get(0));
                }
            }
        });

        fabAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog();
            }
        });

        fabPaste.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performPaste();
            }
        });

        // Set drawer navigation items click behavior (Close drawer as requested without actions)
        navigationView.setNavigationItemSelectedListener(new NavigationView.OnNavigationItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                drawerLayout.closeDrawer(GravityCompat.START);
                return true;
            }
        });

        // Bottom Nav Listeners (Inactive as requested, but keep item selection feedback)
        bottomNavigationView.setOnItemSelectedListener(new BottomNavigationView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                return true;
            }
        });

        // Create default application folder structure
        FileUtil.createAppDirectories(this);

        // Set Initial Storage Directories
        setupRootDirectory();

        // Request Permissions & Load File list
        checkStoragePermissions();
    }

    private void setupRootDirectory() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                rootDirectory = Environment.getExternalStorageDirectory();
            } else {
                rootDirectory = Environment.getExternalStorageDirectory();
            }
        } else {
            rootDirectory = Environment.getExternalStorageDirectory();
        }

        // Safe Fallback if Environment directory is inaccessible or empty
        if (rootDirectory == null || !rootDirectory.exists() || !rootDirectory.canRead()) {
            rootDirectory = FileUtil.getAppRootFolder(this);
        }
        currentDirectory = rootDirectory;
    }

    private void checkStoragePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        PERMISSION_REQUEST_CODE);
            } else {
                loadDirectory(currentDirectory);
            }
        } else {
            loadDirectory(currentDirectory);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadDirectory(currentDirectory);
            } else {
                Toast.makeText(this, "تم رفض صلاحية الوصول للملفات. سيتم استخدام مجلد التطبيق الخاص.", Toast.LENGTH_LONG).show();
                currentDirectory = FileUtil.getAppRootFolder(this);
                rootDirectory = currentDirectory;
                loadDirectory(currentDirectory);
            }
        }
    }

    private void loadDirectory(final File directory) {
        if (directory == null || !directory.exists() || !directory.isDirectory()) return;

        currentDirectory = directory;
        txtCurrentPath.setText(getFormattedPath(directory));

        // Background loading to prevent UI freeze
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                File[] files = directory.listFiles();
                final List<FileItem> list = new ArrayList<>();
                if (files != null) {
                    for (File f : files) {
                        list.add(new FileItem(f));
                    }
                }

                // Apply sorting
                FileUtil.sortFiles(list, sortBy, isAscending);

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        fullFileList = list;
                        applySearchAndFilter(currentSearchQuery);
                    }
                });
            }
        });
    }

    private String getFormattedPath(File directory) {
        String absolutePath = directory.getAbsolutePath();
        String rootPath = rootDirectory.getAbsolutePath();

        if (absolutePath.equals(rootPath)) {
            return "التخزين الداخلي";
        }

        if (absolutePath.startsWith(rootPath)) {
            String subPath = absolutePath.substring(rootPath.length());
            if (subPath.startsWith("/")) {
                subPath = subPath.substring(1);
            }
            return "التخزين الداخلي > " + subPath.replace("/", " > ");
        }

        return "مجلد التطبيق > " + directory.getName();
    }

    private void applySearchAndFilter(String query) {
        currentSearchQuery = query;
        List<FileItem> visibleList = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            visibleList = fullFileList;
        } else {
            for (FileItem item : fullFileList) {
                if (item.getName().toLowerCase().contains(query.toLowerCase())) {
                    visibleList.add(item);
                }
            }
        }
        fileAdapter.updateData(visibleList);
        updateStatusBar(visibleList);
        updateFabVisibility();
    }

    private void updateStatusBar(List<FileItem> visibleItems) {
        int folders = 0;
        int files = 0;
        long totalSize = 0;

        for (FileItem item : visibleItems) {
            if (item.isDirectory()) {
                folders++;
            } else {
                files++;
                totalSize += item.getSize();
            }
        }

        txtStatusFolders.setText("مجلدات: " + folders);
        txtStatusFiles.setText("ملفات: " + files);
        txtStatusSize.setText("الحجم الإجمالي: " + FileUtil.formatSize(totalSize));
    }

    private void updateFabVisibility() {
        if (fileAdapter != null && fileAdapter.isSelectionMode()) {
            fabAdd.setVisibility(View.GONE);
            fabPaste.setVisibility(View.GONE);
        } else {
            fabAdd.setVisibility(View.VISIBLE);
            if (FileOperationManager.getInstance().hasClipboardItems()) {
                fabPaste.setVisibility(View.VISIBLE);
            } else {
                fabPaste.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_toolbar_menu, menu);

        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        if (searchView != null) {
            searchView.setQueryHint("البحث في هذا المجلد...");
            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    applySearchAndFilter(query);
                    return true;
                }

                @Override
                public boolean onQueryTextChange(String newText) {
                    applySearchAndFilter(newText);
                    return true;
                }
            });

            searchView.setOnCloseListener(new SearchView.OnCloseListener() {
                @Override
                public boolean onClose() {
                    applySearchAndFilter("");
                    return false;
                }
            });
        }

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_sort) {
            showSortDialog();
            return true;
        } else if (id == R.id.action_select_all) {
            fileAdapter.setSelectionMode(true);
            fileAdapter.selectAll();
            return true;
        } else if (id == R.id.action_deselect_all) {
            fileAdapter.deselectAll();
            fileAdapter.setSelectionMode(false);
            layoutSelectionActions.setVisibility(View.GONE);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSortDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_sort, null);
        builder.setView(view);

        final RadioGroup rgSortBy = view.findViewById(R.id.rg_sort_by);
        final RadioGroup rgSortOrder = view.findViewById(R.id.rg_sort_order);

        // Pre-select current values
        if ("SIZE".equals(sortBy)) {
            rgSortBy.check(R.id.rb_size);
        } else if ("DATE".equals(sortBy)) {
            rgSortBy.check(R.id.rb_date);
        } else if ("TYPE".equals(sortBy)) {
            rgSortBy.check(R.id.rb_type);
        } else {
            rgSortBy.check(R.id.rb_name);
        }

        if (isAscending) {
            rgSortOrder.check(R.id.rb_asc);
        } else {
            rgSortOrder.check(R.id.rb_desc);
        }

        builder.setPositiveButton("تطبيق", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface dialog, int which) {
                int checkedSortId = rgSortBy.getCheckedRadioButtonId();
                if (checkedSortId == R.id.rb_size) {
                    sortBy = "SIZE";
                } else if (checkedSortId == R.id.rb_date) {
                    sortBy = "DATE";
                } else if (checkedSortId == R.id.rb_type) {
                    sortBy = "TYPE";
                } else {
                    sortBy = "NAME";
                }

                isAscending = rgSortOrder.getCheckedRadioButtonId() == R.id.rb_asc;

                loadDirectory(currentDirectory);
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    // Callbacks from FileAdapter
    @Override
    public void onFolderClick(FileItem folderItem) {
        loadDirectory(new File(folderItem.getPath()));
    }

    @Override
    public void onFileClick(FileItem fileItem) {
        File file = new File(fileItem.getPath());
        com.example.data.archive.ArchiveType type = com.example.core.archive.ArchiveTypeDetector.detect(file);
        if (type == com.example.data.archive.ArchiveType.APK) {
            Intent intent = new Intent(this, com.example.activities.APKBrowserActivity.class);
            intent.putExtra("apk_path", file.getAbsolutePath());
            startActivity(intent);
        } else if (type != com.example.data.archive.ArchiveType.UNKNOWN) {
            Intent intent = new Intent(this, com.example.activities.ArchiveBrowserActivity.class);
            intent.putExtra("archive_path", file.getAbsolutePath());
            startActivity(intent);
        } else {
            Toast.makeText(this, "ملف: " + fileItem.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onSelectionChanged(int selectedCount) {
        if (fileAdapter.isSelectionMode()) {
            layoutSelectionActions.setVisibility(View.VISIBLE);
            txtSelectionCount.setText("تم تحديد: " + selectedCount);
            btnSelectionRename.setVisibility(selectedCount == 1 ? View.VISIBLE : View.GONE);
        } else {
            layoutSelectionActions.setVisibility(View.GONE);
        }
        updateFabVisibility();
    }

    @Override
    public void onMenuOpenClick(FileItem fileItem) {
        if (fileItem.isDirectory()) {
            onFolderClick(fileItem);
        } else {
            onFileClick(fileItem);
        }
    }

    @Override
    public void onMenuCopyClick(FileItem fileItem) {
        List<File> files = new ArrayList<>();
        files.add(new File(fileItem.getPath()));
        FileOperationManager.getInstance().setClipboard(files, false);
        Toast.makeText(this, "تم نسخ " + fileItem.getName() + " إلى الحافظة.", Toast.LENGTH_SHORT).show();
        updateFabVisibility();
    }

    @Override
    public void onMenuCutClick(FileItem fileItem) {
        List<File> files = new ArrayList<>();
        files.add(new File(fileItem.getPath()));
        FileOperationManager.getInstance().setClipboard(files, true);
        Toast.makeText(this, "تم قص " + fileItem.getName() + " إلى الحافظة.", Toast.LENGTH_SHORT).show();
        updateFabVisibility();
    }

    @Override
    public void onMenuRenameClick(FileItem fileItem) {
        showRenameDialog(fileItem);
    }

    @Override
    public void onMenuDeleteClick(FileItem fileItem) {
        List<FileItem> items = new ArrayList<>();
        items.add(fileItem);
        showDeleteDialog(items);
    }

    @Override
    public void onMenuPropertiesClick(FileItem fileItem) {
        showPropertiesDialog(fileItem);
    }

    private void showPropertiesDialog(FileItem item) {
        final android.app.ProgressDialog progress = android.app.ProgressDialog.show(this, "", "جاري جمع خصائص الملف...", true);
        FilePropertyManager.gatherProperties(new File(item.getPath()), new FilePropertyManager.PropertyCallback() {
            @Override
            public void onPropertiesGathered(final FilePropertyManager.FileProperties props) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        if (props == null) {
                            Toast.makeText(MainActivity.this, "فشل جمع الخصائص.", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                        builder.setTitle("خصائص: " + props.name);
                        
                        StringBuilder sb = new StringBuilder();
                        sb.append("الاسم: ").append(props.name).append("\n\n");
                        sb.append("المسار الكامل:\n").append(props.absolutePath).append("\n\n");
                        sb.append("النوع: ").append(props.fileType).append("\n\n");
                        sb.append("الحجم: ").append(FileUtil.formatSize(props.size)).append("\n\n");
                        sb.append("تاريخ آخر تعديل: ").append(FileUtil.formatDate(props.lastModified)).append("\n\n");
                        sb.append("الصلاحيات: ")
                          .append(props.canRead ? "قراءة" : "")
                          .append(props.canWrite ? " • كتابة" : "")
                          .append(props.canExecute ? " • تشغيل" : "")
                          .append("\n\n");

                        if (props.isDirectory) {
                            sb.append("يحتوي على:\n");
                            sb.append("عدد المجلدات الفرعية: ").append(props.totalFolders).append("\n");
                            sb.append("عدد الملفات الفرعية: ").append(props.totalFiles).append("\n");
                        }

                        builder.setMessage(sb.toString());
                        builder.setPositiveButton("إغلاق", null);
                        builder.create().show();
                    }
                });
            }
        });
    }

    private void showRenameDialog(final FileItem item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إعادة تسمية");

        final android.widget.EditText input = new android.widget.EditText(this);
        input.setText(item.getName());
        input.setSelectAllOnFocus(true);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = padding;
        params.rightMargin = padding;
        params.topMargin = padding;
        params.bottomMargin = padding;
        input.setLayoutParams(params);
        container.addView(input);
        builder.setView(container);

        builder.setPositiveButton("حفظ", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(final android.content.DialogInterface dialog, int which) {
                final String newName = input.getText().toString().trim();
                if (newName.isEmpty()) {
                    Toast.makeText(MainActivity.this, "اسم الملف لا يمكن أن يكون فارغاً.", Toast.LENGTH_SHORT).show();
                    return;
                }

                final android.app.ProgressDialog progress = android.app.ProgressDialog.show(MainActivity.this, "", "جاري تعديل الاسم...", true);
                RenameManager.rename(new File(item.getPath()), newName, new RenameManager.RenameCallback() {
                    @Override
                    public void onSuccess(File renamedFile) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(MainActivity.this, "تم تغيير الاسم بنجاح.", Toast.LENGTH_SHORT).show();
                                fileAdapter.setSelectionMode(false);
                                loadDirectory(currentDirectory);
                            }
                        });
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void showDeleteDialog(final List<FileItem> selectedItems) {
        if (selectedItems == null || selectedItems.isEmpty()) return;

        final android.app.ProgressDialog loadingDialog = android.app.ProgressDialog.show(this, "", "جاري حساب حجم الملفات...", true);
        
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                int totalDirs = 0;
                int totalFiles = 0;
                
                for (FileItem item : selectedItems) {
                    if (item.isDirectory()) {
                        totalDirs++;
                        long[] counts = countElementsRecursively(new File(item.getPath()));
                        totalDirs += counts[0];
                        totalFiles += counts[1];
                    } else {
                        totalFiles++;
                    }
                }

                final int finalDirs = totalDirs;
                final int finalFiles = totalFiles;

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loadingDialog.dismiss();
                        
                        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                        builder.setTitle("تأكيد الحذف");
                        
                        String message;
                        if (selectedItems.size() == 1) {
                            FileItem singleItem = selectedItems.get(0);
                            if (singleItem.isDirectory()) {
                                message = "هل أنت متأكد من حذف المجلد \"" + singleItem.getName() + "\"؟\nيحتوي على: " + finalFiles + " ملفات و " + (finalDirs - 1) + " مجلدات.";
                            } else {
                                message = "هل أنت متأكد من حذف الملف \"" + singleItem.getName() + "\"؟";
                            }
                        } else {
                            message = "هل أنت متأكد من حذف العناصر المحددة (" + selectedItems.size() + " عناصر)؟\nإجمالي المحتويات: " + finalFiles + " ملفات و " + finalDirs + " مجلدات.";
                        }

                        builder.setMessage(message);
                        builder.setPositiveButton("حذف", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                final android.app.ProgressDialog progress = new android.app.ProgressDialog(MainActivity.this);
                                progress.setMessage("جاري الحذف...");
                                progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
                                progress.setCancelable(false);
                                progress.show();

                                List<File> filesToDelete = new ArrayList<>();
                                for (FileItem item : selectedItems) {
                                    filesToDelete.add(new File(item.getPath()));
                                }

                                FileOperationManager.getInstance().delete(filesToDelete, new FileOperationManager.DeleteCallback() {
                                    @Override
                                    public void onProgress(final int deletedCount, final int totalCount) {
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                progress.setMax(totalCount);
                                                progress.setProgress(deletedCount);
                                            }
                                        });
                                    }

                                    @Override
                                    public void onComplete() {
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                progress.dismiss();
                                                Toast.makeText(MainActivity.this, "تم الحذف بنجاح.", Toast.LENGTH_SHORT).show();
                                                fileAdapter.setSelectionMode(false);
                                                loadDirectory(currentDirectory);
                                            }
                                        });
                                    }

                                    @Override
                                    public void onFailure(final String errorMessage) {
                                        runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                progress.dismiss();
                                                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                                                loadDirectory(currentDirectory);
                                            }
                                        });
                                    }
                                });
                            }
                        });

                        builder.setNegativeButton("إلغاء", null);
                        builder.create().show();
                    }
                });
            }
        });
    }

    private static long[] countElementsRecursively(File dir) {
        long folders = 0;
        long files = 0;
        File[] innerFiles = dir.listFiles();
        if (innerFiles != null) {
            for (File f : innerFiles) {
                if (f.isDirectory()) {
                    folders++;
                    long[] subCounts = countElementsRecursively(f);
                    folders += subCounts[0];
                    files += subCounts[1];
                } else {
                    files++;
                }
            }
        }
        return new long[]{folders, files};
    }

    private void showAddDialog() {
        String[] options = {"إنشاء مجلد جديد", "إنشاء ملف جديد"};
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إضافة عنصر جديد");
        builder.setItems(options, new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface dialog, int which) {
                if (which == 0) {
                    showCreateFolderDialog();
                } else {
                    showCreateFileDialog();
                }
            }
        });
        builder.show();
    }

    private void showCreateFolderDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إنشاء مجلد جديد");

        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("اسم المجلد");
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = padding;
        params.rightMargin = padding;
        params.topMargin = padding;
        params.bottomMargin = padding;
        input.setLayoutParams(params);
        container.addView(input);
        builder.setView(container);

        builder.setPositiveButton("إنشاء", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface dialog, int which) {
                String folderName = input.getText().toString().trim();
                if (folderName.isEmpty()) {
                    Toast.makeText(MainActivity.this, "الرجاء إدخال اسم المجلد.", Toast.LENGTH_SHORT).show();
                    return;
                }

                FileCreateManager.createFolder(currentDirectory, folderName, new FileCreateManager.CreateCallback() {
                    @Override
                    public void onSuccess(File createdFile) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "تم إنشاء المجلد بنجاح.", Toast.LENGTH_SHORT).show();
                                loadDirectory(currentDirectory);
                            }
                        });
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void showCreateFileDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إنشاء ملف جديد");

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);

        final android.widget.EditText edtName = new android.widget.EditText(this);
        edtName.setHint("اسم الملف (مثال: test)");
        layout.addView(edtName);

        final android.widget.EditText edtExt = new android.widget.EditText(this);
        edtExt.setHint("الامتداد (مثال: txt أو xml)");
        layout.addView(edtExt);

        builder.setView(layout);

        builder.setPositiveButton("إنشاء", new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface dialog, int which) {
                String name = edtName.getText().toString().trim();
                String ext = edtExt.getText().toString().trim();

                if (name.isEmpty()) {
                    Toast.makeText(MainActivity.this, "الرجاء إدخال اسم الملف.", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                if (ext.isEmpty()) {
                    Toast.makeText(MainActivity.this, "الرجاء إدخال امتداد الملف.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (ext.startsWith(".")) {
                    ext = ext.substring(1);
                }

                String fullFileName = name + "." + ext;

                FileCreateManager.createFile(currentDirectory, fullFileName, new FileCreateManager.CreateCallback() {
                    @Override
                    public void onSuccess(File createdFile) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "تم إنشاء الملف بنجاح.", Toast.LENGTH_SHORT).show();
                                loadDirectory(currentDirectory);
                            }
                        });
                    }

                    @Override
                    public void onFailure(final String errorMessage) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });

        builder.setNegativeButton("إلغاء", null);
        builder.create().show();
    }

    private void performPaste() {
        if (!FileOperationManager.getInstance().hasClipboardItems()) {
            Toast.makeText(this, "حافظة الملفات فارغة.", Toast.LENGTH_SHORT).show();
            return;
        }

        final android.app.ProgressDialog progress = new android.app.ProgressDialog(this);
        progress.setMessage("جاري اللصق...");
        progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setCancelable(false);
        progress.show();

        FileOperationManager.getInstance().paste(currentDirectory, new FileOperationManager.OperationProgressCallback() {
            @Override
            public void onProgress(final String currentFileName, final int progressPercent) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.setProgress(progressPercent);
                        progress.setMessage("جاري نقل: " + currentFileName);
                    }
                });
            }

            @Override
            public void onComplete() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        Toast.makeText(MainActivity.this, "تمت العملية بنجاح.", Toast.LENGTH_SHORT).show();
                        updateFabVisibility();
                        loadDirectory(currentDirectory);
                    }
                });
            }

            @Override
            public void onFailure(final String errorMessage) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        loadDirectory(currentDirectory);
                    }
                });
            }

            @Override
            public void onConflictDetected(final File conflictFile, final FileOperationManager.ConflictDecisionCallback decisionCallback) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                        builder.setTitle("تعارض أسماء الملفات");
                        builder.setMessage("يوجد ملف بنفس الاسم بالفعل:\n" + conflictFile.getName() + "\nماذا تريد أن تفعل؟");
                        
                        android.widget.LinearLayout container = new android.widget.LinearLayout(MainActivity.this);
                        container.setOrientation(android.widget.LinearLayout.VERTICAL);
                        int p = (int) (16 * getResources().getDisplayMetrics().density);
                        container.setPadding(p, p, p, p);

                        final android.widget.CheckBox cbApplyAll = new android.widget.CheckBox(MainActivity.this);
                        cbApplyAll.setText("تطبيق القرار على جميع الملفات المتعارضة");
                        container.addView(cbApplyAll);
                        builder.setView(container);

                        builder.setPositiveButton("استبدال", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                decisionCallback.onDecision(FileOperationManager.ConflictResolution.REPLACE, cbApplyAll.isChecked());
                            }
                        });

                        builder.setNeutralButton("إعادة تسمية", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                decisionCallback.onDecision(FileOperationManager.ConflictResolution.RENAME, cbApplyAll.isChecked());
                            }
                        });

                        builder.setNegativeButton("تخطي", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                decisionCallback.onDecision(FileOperationManager.ConflictResolution.SKIP, cbApplyAll.isChecked());
                            }
                        });

                        builder.setCancelable(false);
                        builder.create().show();
                    }
                });
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else if (fileAdapter.isSelectionMode()) {
            fileAdapter.setSelectionMode(false);
        } else if (currentDirectory != null && !currentDirectory.equals(rootDirectory)) {
            loadDirectory(currentDirectory.getParentFile());
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
