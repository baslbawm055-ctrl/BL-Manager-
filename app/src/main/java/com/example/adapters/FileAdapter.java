package com.example.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.data.FileItem;
import com.example.utils.FileUtil;

import java.util.ArrayList;
import java.util.List;

public class FileAdapter extends RecyclerView.Adapter<FileAdapter.ViewHolder> {

    public interface OnFileClickListener {
        void onFolderClick(FileItem folderItem);
        void onFileClick(FileItem fileItem);
        void onSelectionChanged(int selectedCount);
        
        void onMenuOpenClick(FileItem fileItem);
        void onMenuCopyClick(FileItem fileItem);
        void onMenuCutClick(FileItem fileItem);
        void onMenuRenameClick(FileItem fileItem);
        void onMenuDeleteClick(FileItem fileItem);
        void onMenuPropertiesClick(FileItem fileItem);
    }

    private List<FileItem> fileList;
    private final OnFileClickListener clickListener;
    private boolean isSelectionMode = false;

    public FileAdapter(List<FileItem> fileList, OnFileClickListener clickListener) {
        this.fileList = fileList;
        this.clickListener = clickListener;
    }

    public void updateData(List<FileItem> newList) {
        this.fileList = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_file, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FileItem item = fileList.get(position);
        holder.bind(item, isSelectionMode, clickListener);
    }

    @Override
    public int getItemCount() {
        return fileList.size();
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public void setSelectionMode(boolean selectionMode) {
        this.isSelectionMode = selectionMode;
        if (!selectionMode) {
            for (FileItem item : fileList) {
                item.setSelected(false);
            }
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void selectAll() {
        for (FileItem item : fileList) {
            item.setSelected(true);
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void deselectAll() {
        for (FileItem item : fileList) {
            item.setSelected(false);
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public int getSelectedCount() {
        int count = 0;
        for (FileItem item : fileList) {
            if (item.isSelected()) {
                count++;
            }
        }
        return count;
    }

    public List<FileItem> getSelectedItems() {
        List<FileItem> selected = new ArrayList<>();
        for (FileItem item : fileList) {
            if (item.isSelected()) {
                selected.add(item);
            }
        }
        return selected;
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgIcon;
        private final TextView txtName;
        private final TextView txtDetails;
        private final ImageView imgSelected;
        private final ImageView imgMoreOptions;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgIcon = itemView.findViewById(R.id.img_file_icon);
            txtName = itemView.findViewById(R.id.txt_file_name);
            txtDetails = itemView.findViewById(R.id.txt_file_details);
            imgSelected = itemView.findViewById(R.id.img_selected);
            imgMoreOptions = itemView.findViewById(R.id.img_more_options);
        }

        public void bind(final FileItem item, final boolean isSelectionMode, final OnFileClickListener clickListener) {
            txtName.setText(item.getName());

            // Bind icon based on folder or extension
            if (item.isDirectory()) {
                imgIcon.setImageResource(R.drawable.ic_folder);
                txtDetails.setText(String.format("عناصر: %d • %s", item.getItemCount(), FileUtil.formatDate(item.getLastModified())));
            } else {
                imgIcon.setImageResource(getFileIconResource(item.getExtension()));
                txtDetails.setText(String.format("%s • %s", FileUtil.formatSize(item.getSize()), FileUtil.formatDate(item.getLastModified())));
            }

            // Bind selection state
            if (isSelectionMode) {
                imgSelected.setVisibility(View.VISIBLE);
                imgMoreOptions.setVisibility(View.GONE);
                if (item.isSelected()) {
                    imgSelected.setImageResource(R.drawable.ic_check_circle);
                } else {
                    imgSelected.setImageResource(R.drawable.ic_radio_button_unchecked);
                }
            } else {
                imgSelected.setVisibility(View.GONE);
                imgMoreOptions.setVisibility(View.VISIBLE);
            }

            // More Options Click
            imgMoreOptions.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(v.getContext(), v);
                    popup.getMenu().add("فتح");
                    popup.getMenu().add("نسخ");
                    popup.getMenu().add("قص");
                    popup.getMenu().add("إعادة تسمية");
                    popup.getMenu().add("حذف");
                    popup.getMenu().add("خصائص");

                    popup.setOnMenuItemClickListener(new androidx.appcompat.widget.PopupMenu.OnMenuItemClickListener() {
                        @Override
                        public boolean onMenuItemClick(android.view.MenuItem menuItem) {
                            if (clickListener == null) return false;
                            String title = menuItem.getTitle().toString();
                            switch (title) {
                                case "فتح":
                                    clickListener.onMenuOpenClick(item);
                                    break;
                                case "نسخ":
                                    clickListener.onMenuCopyClick(item);
                                    break;
                                case "قص":
                                    clickListener.onMenuCutClick(item);
                                    break;
                                case "إعادة تسمية":
                                    clickListener.onMenuRenameClick(item);
                                    break;
                                case "حذف":
                                    clickListener.onMenuDeleteClick(item);
                                    break;
                                case "خصائص":
                                    clickListener.onMenuPropertiesClick(item);
                                    break;
                            }
                            return true;
                        }
                    });
                    popup.show();
                }
            });

            // Click listener
            itemView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (isSelectionMode) {
                        item.setSelected(!item.isSelected());
                        if (item.isSelected()) {
                            imgSelected.setImageResource(R.drawable.ic_check_circle);
                        } else {
                            imgSelected.setImageResource(R.drawable.ic_radio_button_unchecked);
                        }
                        if (clickListener != null) {
                            clickListener.onSelectionChanged(getSelectedCount());
                        }
                    } else {
                        if (clickListener != null) {
                            if (item.isDirectory()) {
                                clickListener.onFolderClick(item);
                            } else {
                                clickListener.onFileClick(item);
                            }
                        }
                    }
                }
            });

            // Long click listener to trigger selection mode
            itemView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    if (!isSelectionMode) {
                        item.setSelected(true);
                        setSelectionMode(true);
                        if (clickListener != null) {
                            clickListener.onSelectionChanged(getSelectedCount());
                        }
                        return true;
                    }
                    return false;
                }
            });
        }

        private int getFileIconResource(String extension) {
            if (extension == null) return R.drawable.ic_file_unknown;
            switch (extension.toLowerCase()) {
                case "apk":
                    return R.drawable.ic_apk;
                case "zip":
                case "rar":
                case "7z":
                    return R.drawable.ic_archive;
                case "dex":
                    return R.drawable.ic_dex;
                case "jar":
                case "java":
                    return R.drawable.ic_code;
                case "xml":
                    return R.drawable.ic_xml;
                case "txt":
                case "pdf":
                    return R.drawable.ic_document;
                case "png":
                case "jpg":
                case "jpeg":
                case "webp":
                    return R.drawable.ic_image;
                case "mp3":
                case "wav":
                case "ogg":
                    return R.drawable.ic_music;
                case "mp4":
                case "mkv":
                case "avi":
                    return R.drawable.ic_video;
                default:
                    return R.drawable.ic_file_unknown;
            }
        }
    }
}
