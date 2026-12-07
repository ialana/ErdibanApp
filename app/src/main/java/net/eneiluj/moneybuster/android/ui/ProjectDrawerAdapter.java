package net.eneiluj.moneybuster.android.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import net.eneiluj.moneybuster.R;
import net.eneiluj.moneybuster.model.DBProject;
import net.eneiluj.moneybuster.model.ProjectType;

import java.util.ArrayList;
import java.util.List;


public class ProjectDrawerAdapter extends RecyclerView.Adapter<ProjectDrawerAdapter.ProjectViewHolder> {

    @NonNull
    private final ArrayList<ProjectItem> items = new ArrayList<>();

    private final IOnProjectMenuClick callback;

    public ProjectDrawerAdapter(IOnProjectMenuClick callback) {
        this.callback = callback;
    }

    @NonNull
    @Override
    public ProjectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        View itemView = inflater.inflate(R.layout.item_drawer_project, parent, false);
        return new ProjectViewHolder(itemView, callback);
    }

    @Override
    public void onBindViewHolder(@NonNull ProjectViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /**
     * Call this when the project list has changed (projects added/removed)
     */
    public void setItems(List<DBProject> dbProjects, long selectedProjectId) {
        items.clear();
        for (DBProject project : dbProjects) {
            boolean isSelected = project.getId() == selectedProjectId;
            items.add(new ProjectItem(project, isSelected));
        }
        notifyDataSetChanged();
    }

    /**
     * Call this to select a new project without changing the underlying project list
     */
    public void setSelected(long projectId) {
        for (ProjectItem item : items) {
            item.isSelected = item.project.getId() == projectId;
        }
        notifyDataSetChanged();
    }

    /* --- The items in the adapter --- */

    public static class ProjectItem {
        @NonNull
        public DBProject project;

        public boolean isSelected;

        public ProjectItem(@NonNull DBProject project, boolean isSelected) {
            this.project = project;
            this.isSelected = isSelected;
        }

        public Drawable getDrawable(Context context) {
            if (project.isLocal()) {
                return ContextCompat.getDrawable(context, R.drawable.ic_phone_android_grey_24dp);
            } else if (ProjectType.COSPEND.equals(project.getType())) {
                return ContextCompat.getDrawable(context, R.drawable.ic_cospend_grey_24dp);
            } else if (ProjectType.IHATEMONEY.equals(project.getType())) {
                return ContextCompat.getDrawable(context, R.drawable.ic_ihm_grey_24dp);
            }
            return null;
        }
    }

    /* --- The interface for callbacks --- */

    public interface IOnProjectMenuClick {
        void onProjectClick(long projectId);

        void onManageProjectClick(long projectId);

        void onManageMembersClick(long projectId);

        void onManageCurrenciesClick(long projectId);

        void onProjectStatisticsClick(long projectId);

        void onSettleProjectClick(long projectId);

        void onProjectRemindersClick(long projectId);

        void onShareProjectClick(long projectId);

        void onExportProjectClick(long projectId);
    }

    /* --- The ViewHolder --- */

    public static class ProjectViewHolder extends RecyclerView.ViewHolder {

        @NonNull
        private final View itemView;

        @NonNull
        private final IOnProjectMenuClick callback;

        private ProjectItem projectItem;

        public ProjectViewHolder(@NonNull View itemView, @NonNull IOnProjectMenuClick callback) {
            super(itemView);

            this.itemView = itemView;
            this.callback = callback;
        }

        public void bind(ProjectItem item) {
            projectItem = item;

            DBProject project = item.project;
            Context context = itemView.getContext();

            TextView title = itemView.findViewById(R.id.text_project_title);
            TextView subtitle = itemView.findViewById(R.id.text_project_url);
            ImageView icon = itemView.findViewById(R.id.project_icon);
            ImageView options = itemView.findViewById(R.id.project_options);

            itemView.setSelected(item.isSelected);
            itemView.setOnClickListener((view -> callback.onProjectClick(project.getId())));

            if (project.getName() == null || project.getServerUrl() == null || project.isLocal()) {
                title.setText(project.getRemoteId());
                subtitle.setVisibility(View.GONE);
            } else {
                String prettyUrl = project.getRemoteId() + "@"
                        + project.getServerUrl()
                        .replace("https://", "")
                        .replace("http://", "")
                        .replace("/index.php/apps/cospend", "");
                title.setText(project.getName());
                subtitle.setText(prettyUrl);
                subtitle.setVisibility(View.VISIBLE);
            }

            icon.setImageDrawable(item.getDrawable(context));

            options.setOnClickListener(this::onMenuClicked);
        }

        /** Project options in a Material 3 bottom sheet (previously a PopupMenu). */
        private void onMenuClicked(View view) {
            Context context = itemView.getContext();
            long projectId = projectItem.project.getId();

            // the options come from the same menu resource as before
            final PopupMenu menuSource = new PopupMenu(context, view);
            menuSource.getMenuInflater().inflate(R.menu.menu_drawer_project_options, menuSource.getMenu());
            android.view.Menu menu = menuSource.getMenu();

            final com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                    new com.google.android.material.bottomsheet.BottomSheetDialog(context);
            View content = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_project_options, null);

            int primary = net.eneiluj.moneybuster.util.ColorUtils.primaryColor(context);
            int primarySoft = android.graphics.Color.argb(36,
                    android.graphics.Color.red(primary), android.graphics.Color.green(primary), android.graphics.Color.blue(primary));

            // header
            ImageView headerIcon = content.findViewById(R.id.sheet_project_icon);
            headerIcon.setImageDrawable(projectItem.getDrawable(context));
            headerIcon.setColorFilter(primary);
            headerIcon.setBackground(circle(primarySoft));
            TextView headerTitle = content.findViewById(R.id.sheet_project_title);
            TextView headerSubtitle = content.findViewById(R.id.sheet_project_subtitle);
            TextView rowTitle = itemView.findViewById(R.id.text_project_title);
            TextView rowSubtitle = itemView.findViewById(R.id.text_project_url);
            headerTitle.setText(rowTitle.getText());
            if (rowSubtitle.getVisibility() == View.VISIBLE) {
                headerSubtitle.setText(rowSubtitle.getText());
            } else {
                headerSubtitle.setVisibility(View.GONE);
            }

            // options, with a separator after "currencies" and after "settle"
            LinearLayout options = content.findViewById(R.id.sheet_options);
            LayoutInflater inflater = LayoutInflater.from(context);
            for (int i = 0; i < menu.size(); i++) {
                MenuItem menuItem = menu.getItem(i);
                int itemId = menuItem.getItemId();
                View row = inflater.inflate(R.layout.item_sheet_option, options, false);
                ImageView icon = row.findViewById(R.id.sheet_option_icon);
                Drawable d = menuItem.getIcon();
                if (d != null) {
                    d = d.mutate();
                    d.setTint(primary);
                }
                icon.setImageDrawable(d);
                icon.setBackground(circle(primarySoft));
                ((TextView) row.findViewById(R.id.sheet_option_title)).setText(menuItem.getTitle());
                row.setOnClickListener(v -> {
                    sheet.dismiss();
                    handleOption(itemId, projectId);
                });
                options.addView(row);
                if (itemId == R.id.opt_manage_currencies || itemId == R.id.opt_project_reminders) {
                    View sep = new View(context);
                    float dp = context.getResources().getDisplayMetrics().density;
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, (int) Math.max(1, dp));
                    lp.setMargins((int) (84 * dp), (int) (6 * dp), (int) (24 * dp), (int) (6 * dp));
                    sep.setLayoutParams(lp);
                    sep.setBackgroundColor(ContextCompat.getColor(context, R.color.separator));
                    options.addView(sep);
                }
            }

            sheet.setContentView(content);
            sheet.show();
        }

        private static android.graphics.drawable.GradientDrawable circle(int color) {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(color);
            return g;
        }

        private void handleOption(int itemId, long projectId) {
            if (itemId == R.id.opt_manage_project) {
                callback.onManageProjectClick(projectId);
            } else if (itemId == R.id.opt_manage_members) {
                callback.onManageMembersClick(projectId);
            } else if (itemId == R.id.opt_manage_currencies) {
                callback.onManageCurrenciesClick(projectId);
            } else if (itemId == R.id.opt_project_statistics) {
                callback.onProjectStatisticsClick(projectId);
            } else if (itemId == R.id.opt_settle_project) {
                callback.onSettleProjectClick(projectId);
            } else if (itemId == R.id.opt_project_reminders) {
                callback.onProjectRemindersClick(projectId);
            } else if (itemId == R.id.opt_share_project) {
                callback.onShareProjectClick(projectId);
            } else if (itemId == R.id.opt_export_project) {
                callback.onExportProjectClick(projectId);
            }
        }
    }
}
