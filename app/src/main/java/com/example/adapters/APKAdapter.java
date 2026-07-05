package com.example.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.data.apk.APKEntryModel;
import com.example.utils.FileUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class APKAdapter extends RecyclerView.Adapter<APKAdapter.ViewHolder> {

    public interface OnAPKItemClickListener {
        void onFolderClick(APKEntryModel folderEntry);
        void onFileClick(APKEntryModel fileEntry);
        void onSelectionChanged(int selectedCount);
        void onMenuExtractClick(APKEntryModel entry);
    }

    private List<APKEntryModel> entryList;
    private final OnAPKItemClickListener clickListener;
    private boolean isSelectionMode = false;
    private final Set<String> selectedFullNames = new HashSet<>();

    public APKAdapter(List<APKEntryModel> entryList, OnAPKItemClickListener clickListener) {
        this.entryList = entryList;
        this.clickListener = clickListener;
    }

    public void updateData(List<APKEntryModel> newList) {
        this.entryList = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_apk_entry, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        APKEntryModel item = entryList.get(position);
        holder.bind(item, isSelectionMode, selectedFullNames.contains(item.getFullName()), clickListener);
    }

    @Override
    public int getItemCount() {
        return entryList.size();
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public void setSelectionMode(boolean selectionMode) {
        this.isSelectionMode = selectionMode;
        if (!selectionMode) {
            selectedFullNames.clear();
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void selectAll() {
        for (APKEntryModel item : entryList) {
            selectedFullNames.add(item.getFullName());
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void deselectAll() {
        selectedFullNames.clear();
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void toggleSelection() {
        for (APKEntryModel item : entryList) {
            if (selectedFullNames.contains(item.getFullName())) {
                selectedFullNames.remove(item.getFullName());
            } else {
                selectedFullNames.add(item.getFullName());
            }
        }
        notifyDataSetChanged();
        if (clickListener != null) {
            clickListener.onSelectionChanged(getSelectedCount());
        }
    }

    public int getSelectedCount() {
        return selectedFullNames.size();
    }

    public List<APKEntryModel> getSelectedItems() {
        List<APKEntryModel> selected = new ArrayList<>();
        for (APKEntryModel item : entryList) {
            if (selectedFullNames.contains(item.getFullName())) {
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
            imgIcon = itemView.findViewById(R.id.img_apk_item_icon);
            txtName = itemView.findViewById(R.id.txt_apk_item_name);
            txtDetails = itemView.findViewById(R.id.txt_apk_item_details);
            imgSelected = itemView.findViewById(R.id.img_apk_item_selected);
            imgMoreOptions = itemView.findViewById(R.id.img_apk_item_more);
        }

        public void bind(final APKEntryModel item, final boolean selectionMode, final boolean isSelected, final OnAPKItemClickListener listener) {
            txtName.setText(item.getName());

            if (item.isDirectory()) {
                imgIcon.setImageResource(R.drawable.ic_folder);
                txtDetails.setText("مجلد داخل التطبيق");
            } else {
                imgIcon.setImageResource(getFileIconResource(item.getName()));
                String sizeStr = FileUtil.formatSize(item.getSize());
                String dateStr = FileUtil.formatDate(item.getLastModified() > 0 ? item.getLastModified() : System.currentTimeMillis());
                txtDetails.setText(String.format("%s • %s", sizeStr, dateStr));
            }

            if (selectionMode) {
                imgSelected.setVisibility(View.VISIBLE);
                imgMoreOptions.setVisibility(View.GONE);
                if (isSelected) {
                    imgSelected.setImageResource(R.drawable.ic_check_circle);
                } else {
                    imgSelected.setImageResource(R.drawable.ic_radio_button_unchecked);
                }
            } else {
                imgSelected.setVisibility(View.GONE);
                imgMoreOptions.setVisibility(View.VISIBLE);
            }

            imgMoreOptions.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(v.getContext(), v);
                    popup.getMenu().add("استخراج");

                    popup.setOnMenuItemClickListener(new androidx.appcompat.widget.PopupMenu.OnMenuItemClickListener() {
                        @Override
                        public boolean onMenuItemClick(android.view.MenuItem menuItem) {
                            if (listener == null) return false;
                            String title = menuItem.getTitle().toString();
                            if ("استخراج".equals(title)) {
                                listener.onMenuExtractClick(item);
                            }
                            return true;
                        }
                    });
                    popup.show();
                }
            });

            itemView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectionMode) {
                        if (isSelected) {
                            selectedFullNames.remove(item.getFullName());
                            imgSelected.setImageResource(R.drawable.ic_radio_button_unchecked);
                        } else {
                            selectedFullNames.add(item.getFullName());
                            imgSelected.setImageResource(R.drawable.ic_check_circle);
                        }
                        if (listener != null) {
                            listener.onSelectionChanged(getSelectedCount());
                        }
                    } else {
                        if (listener != null) {
                            if (item.isDirectory()) {
                                listener.onFolderClick(item);
                            } else {
                                listener.onFileClick(item);
                            }
                        }
                    }
                }
            });

            itemView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    if (!selectionMode) {
                        selectedFullNames.add(item.getFullName());
                        setSelectionMode(true);
                        return true;
                    }
                    return false;
                }
            });
        }

        private int getFileIconResource(String filename) {
            if (filename == null) return R.drawable.ic_file_unknown;
            int lastDot = filename.lastIndexOf('.');
            if (lastDot == -1) return R.drawable.ic_file_unknown;
            String extension = filename.substring(lastDot + 1).toLowerCase();

            switch (extension) {
                case "apk":
                    return R.drawable.ic_apk;
                case "zip":
                case "rar":
                case "7z":
                case "tar":
                case "gz":
                case "bz2":
                case "xz":
                    return R.drawable.ic_archive;
                case "dex":
                    return R.drawable.ic_dex;
                case "jar":
                case "java":
                case "class":
                    return R.drawable.ic_code;
                case "xml":
                    return R.drawable.ic_xml;
                case "txt":
                case "pdf":
                case "doc":
                case "docx":
                    return R.drawable.ic_document;
                case "png":
                case "jpg":
                case "jpeg":
                case "webp":
                    return R.drawable.ic_image;
                case "mp3":
                    return R.drawable.ic_music;
                case "mp4":
                    return R.drawable.ic_video;
                default:
                    return R.drawable.ic_file_unknown;
            }
        }
    }
}
