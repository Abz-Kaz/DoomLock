package com.example.madproject.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.util.UsageHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/**
 * Custom-styled Material BottomSheetDialogs replacing plain AlertDialog list popups.
 */
public final class DoomLockSheets {

    public interface OnAppUpdatedListener {
        void onAppUpdated();
    }

    public interface OnAppAddedListener {
        void onAppAdded(AppLimitItem newItem);
    }

    public interface OnSchedulePickedListener {
        void onSchedulePicked(String label, boolean[] daysMask);
    }

    public interface OnGoalChangedListener {
        void onGoalChanged();
    }

    private DoomLockSheets() {}

    public static void showAppLimitSheet(
            Context context,
            AppLimitItem item,
            OnAppUpdatedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_app_limit, null);
        dialog.setContentView(view);

        TextView tvCode = view.findViewById(R.id.tvSheetAppCode);
        FrameLayout badgeBg = view.findViewById(R.id.sheetAppBadgeBg);
        TextView tvName = view.findViewById(R.id.tvSheetAppName);
        TextView tvMeta = view.findViewById(R.id.tvSheetAppMeta);
        TextView tvLimit = view.findViewById(R.id.tvSheetCurrentLimit);
        Slider slider = view.findViewById(R.id.sliderAppLimit);
        LinearLayout presetRow = view.findViewById(R.id.sheetPresetRow);

        tvCode.setText(item.getShortCode());
        int c = item.getBadgeColor();
        badgeBg.setBackgroundTintList(ColorStateList.valueOf(Color.argb(38, Color.red(c), Color.green(c), Color.blue(c))));
        tvCode.setTextColor(c);

        tvName.setText(item.getAppName());
        tvMeta.setText(item.getCategory() + " · Used " + UsageHelper.formatMinutes(item.getUsedMinutesToday()) + " today");

        int initial = Math.max(10, Math.min(180, ((item.getDailyLimitMinutes() + 2) / 5) * 5));
        slider.setValue(initial);
        tvLimit.setText(initial + " min");

        slider.addOnChangeListener((s, value, fromUser) -> {
            int mins = Math.round(value);
            tvLimit.setText(mins + " min");
            refreshPresetHighlight(context, presetRow, mins);
        });

        int[] presets = {15, 30, 45, 60, 90};
        float d = context.getResources().getDisplayMetrics().density;
        for (int p : presets) {
            TextView pill = new TextView(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, (int) (36 * d), 1f);
            lp.setMarginEnd((int) (6 * d));
            pill.setLayoutParams(lp);
            pill.setGravity(Gravity.CENTER);
            pill.setText(p + "m");
            pill.setTag(p);
            pill.setTextSize(12f);
            pill.setTypeface(null, android.graphics.Typeface.BOLD);
            pill.setOnClickListener(v -> slider.setValue(p));
            presetRow.addView(pill);
        }
        refreshPresetHighlight(context, presetRow, initial);

        view.findViewById(R.id.btnSheetSaveLimit).setOnClickListener(v -> {
            item.setDailyLimitMinutes(Math.round(slider.getValue()));
            item.setLimitEnabled(true);
            dialog.dismiss();
            if (listener != null) listener.onAppUpdated();
        });

        view.findViewById(R.id.btnSheetDisableLimit).setOnClickListener(v -> {
            item.setLimitEnabled(false);
            dialog.dismiss();
            if (listener != null) listener.onAppUpdated();
        });

        dialog.show();
    }

    private static void refreshPresetHighlight(Context context, LinearLayout row, int activeMins) {
        for (int i = 0; i < row.getChildCount(); i++) {
            TextView pill = (TextView) row.getChildAt(i);
            boolean active = Integer.valueOf(activeMins).equals(pill.getTag());
            pill.setBackgroundResource(active ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_pill);
            pill.setTextColor(ContextCompat.getColor(context,
                    active ? R.color.dl_text_on_dark : R.color.dl_text_secondary));
        }
    }

    public static void showAddAppSheet(Context context, OnAppAddedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_add_app, null);
        dialog.setContentView(view);

        TextInputEditText etName = view.findViewById(R.id.etAddAppName);
        LinearLayout categoryRow = view.findViewById(R.id.addCategoryRow);
        TextView tvMinutes = view.findViewById(R.id.tvAddAppMinutes);
        Slider slider = view.findViewById(R.id.sliderAddAppLimit);

        final String[] categories = {"Social", "Video", "Games", "News"};
        final int[] selectedCat = {0};

        float d = context.getResources().getDisplayMetrics().density;
        Runnable renderCats = () -> {
            categoryRow.removeAllViews();
            for (int i = 0; i < categories.length; i++) {
                final int idx = i;
                boolean active = i == selectedCat[0];
                TextView chip = new TextView(context);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, (int) (36 * d), 1f);
                lp.setMarginEnd(i < categories.length - 1 ? (int) (6 * d) : 0);
                chip.setLayoutParams(lp);
                chip.setGravity(Gravity.CENTER);
                chip.setText(categories[i]);
                chip.setTextSize(12f);
                chip.setTypeface(null, android.graphics.Typeface.BOLD);
                chip.setBackgroundResource(active ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_pill);
                chip.setTextColor(ContextCompat.getColor(context,
                        active ? R.color.dl_text_on_dark : R.color.dl_text_secondary));
                chip.setOnClickListener(v -> {
                    selectedCat[0] = idx;
                    // Re-style chips inline
                    for (int j = 0; j < categoryRow.getChildCount(); j++) {
                        TextView c = (TextView) categoryRow.getChildAt(j);
                        boolean act = j == selectedCat[0];
                        c.setBackgroundResource(act ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_pill);
                        c.setTextColor(ContextCompat.getColor(context,
                                act ? R.color.dl_text_on_dark : R.color.dl_text_secondary));
                    }
                });
                categoryRow.addView(chip);
            }
        };
        renderCats.run();

        slider.addOnChangeListener((s, value, fromUser) ->
                tvMinutes.setText(Math.round(value) + " min"));

        view.findViewById(R.id.btnConfirmAddApp).setOnClickListener(v -> {
            String name = etName.getText() == null ? "" : etName.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(context, "Enter an app name", Toast.LENGTH_SHORT).show();
                return;
            }
            int limit = Math.round(slider.getValue());
            String code = String.valueOf(Character.toUpperCase(name.charAt(0)));
            String pkg = "custom." + name.toLowerCase().replaceAll("[^a-z0-9]", "");
            AppLimitItem newItem = new AppLimitItem(
                    pkg, name, categories[selectedCat[0]], code,
                    Color.parseColor("#8679F5"), 0, limit, true, true);
            dialog.dismiss();
            if (listener != null) listener.onAppAdded(newItem);
        });

        dialog.show();
    }

    public static void showBlockedAppsSheet(
            Context context,
            DoomLockStore store,
            List<AppLimitItem> apps,
            Runnable onSaved) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_blocked_apps, null);
        dialog.setContentView(view);

        LinearLayout container = view.findViewById(R.id.sheetRowsContainer);
        TextView btnSelectAll = view.findViewById(R.id.btnSheetActionLink);
        float d = context.getResources().getDisplayMetrics().density;

        Runnable buildRows = () -> {
            container.removeAllViews();
            for (AppLimitItem item : apps) {
                LinearLayout row = new LinearLayout(context);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = (int) (10 * d);
                row.setLayoutParams(rlp);
                row.setBackgroundResource(R.drawable.bg_glass_card);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));

                TextView badge = new TextView(context);
                int bSize = (int) (36 * d);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bSize, bSize);
                badge.setLayoutParams(blp);
                badge.setGravity(Gravity.CENTER);
                badge.setText(item.getShortCode());
                badge.setTypeface(null, android.graphics.Typeface.BOLD);
                int c = item.getBadgeColor();
                badge.setBackgroundResource(R.drawable.bg_glass_tile);
                badge.setBackgroundTintList(ColorStateList.valueOf(Color.argb(38, Color.red(c), Color.green(c), Color.blue(c))));
                badge.setTextColor(c);

                TextView name = new TextView(context);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                nlp.setMarginStart((int) (12 * d));
                name.setLayoutParams(nlp);
                name.setText(item.getAppName());
                name.setTextColor(ContextCompat.getColor(context, R.color.dl_text_primary));
                name.setTextSize(15f);
                name.setTypeface(null, android.graphics.Typeface.BOLD);

                MaterialSwitch sw = new MaterialSwitch(context);
                sw.setChecked(item.isBlockedInFocus());
                sw.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
                sw.setTrackTintList(ColorStateList.valueOf(ContextCompat.getColor(context,
                        item.isBlockedInFocus() ? R.color.dl_bg_charcoal : R.color.dl_surface_subtle)));
                sw.setOnCheckedChangeListener((b, checked) -> {
                    item.setBlockedInFocus(checked);
                    sw.setTrackTintList(ColorStateList.valueOf(ContextCompat.getColor(context,
                            checked ? R.color.dl_bg_charcoal : R.color.dl_surface_subtle)));
                });

                row.addView(badge);
                row.addView(name);
                row.addView(sw);
                container.addView(row);
            }
        };
        buildRows.run();

        btnSelectAll.setOnClickListener(v -> {
            for (AppLimitItem item : apps) item.setBlockedInFocus(true);
            buildRows.run();
        });

        view.findViewById(R.id.btnSheetDone).setOnClickListener(v -> {
            store.saveAppLimits(apps);
            dialog.dismiss();
            if (onSaved != null) onSaved.run();
        });

        dialog.show();
    }

    public static void showScheduleSheet(Context context, OnSchedulePickedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_blocked_apps, null);
        dialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvSheetListTitle);
        TextView actionLink = view.findViewById(R.id.btnSheetActionLink);
        View btnDone = view.findViewById(R.id.btnSheetDone);
        LinearLayout container = view.findViewById(R.id.sheetRowsContainer);

        title.setText("Limit schedule");
        actionLink.setVisibility(View.GONE);
        btnDone.setVisibility(View.GONE);

        String[] names = {"Weekdays", "Every day", "Weekends", "Exam crunch"};
        String[] subs = {
                "Monday to Friday",
                "All 7 days active",
                "Saturday and Sunday",
                "Monday to Saturday"
        };
        boolean[][] masks = {
                {true, true, true, true, true, false, false},
                {true, true, true, true, true, true, true},
                {false, false, false, false, false, true, true},
                {true, true, true, true, true, true, false}
        };

        float d = context.getResources().getDisplayMetrics().density;
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout card = new LinearLayout(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (10 * d);
            card.setLayoutParams(lp);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_glass_card);
            card.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
            card.setClickable(true);
            card.setFocusable(true);

            TextView t = new TextView(context);
            t.setText(names[i]);
            t.setTextColor(ContextCompat.getColor(context, R.color.dl_text_primary));
            t.setTextSize(15f);
            t.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView s = new TextView(context);
            s.setText(subs[i]);
            s.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
            s.setTextSize(12f);

            card.addView(t);
            card.addView(s);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                if (listener != null) listener.onSchedulePicked(names[idx], masks[idx]);
            });
            container.addView(card);
        }

        dialog.show();
    }

    public static void showRemindersSheet(Context context, List<AppLimitItem> apps) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_blocked_apps, null);
        dialog.setContentView(view);

        TextView title = view.findViewById(R.id.tvSheetListTitle);
        TextView actionLink = view.findViewById(R.id.btnSheetActionLink);
        com.google.android.material.button.MaterialButton btnDone = view.findViewById(R.id.btnSheetDone);
        LinearLayout container = view.findViewById(R.id.sheetRowsContainer);

        title.setText("Focus & Limit Alerts");
        actionLink.setText("Check in");
        actionLink.setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, MoodCheckInActivity.class));
        });

        float d = context.getResources().getDisplayMetrics().density;
        for (AppLimitItem item : apps) {
            if (!item.isLimitEnabled()) continue;
            int pct = (item.getUsedMinutesToday() * 100) / Math.max(1, item.getDailyLimitMinutes());
            if (pct < 75) continue;

            LinearLayout card = new LinearLayout(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (10 * d);
            card.setLayoutParams(lp);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_glass_card);
            card.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));

            TextView t = new TextView(context);
            t.setText(item.getAppName() + (pct >= 100 ? " limit reached" : " nearing limit"));
            t.setTextColor(ContextCompat.getColor(context,
                    pct >= 100 ? R.color.dl_coral : R.color.dl_text_primary));
            t.setTextSize(14f);
            t.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView s = new TextView(context);
            s.setText("Used " + UsageHelper.formatMinutes(item.getUsedMinutesToday())
                    + " of " + item.getDailyLimitMinutes() + " min");
            s.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
            s.setTextSize(12f);

            card.addView(t);
            card.addView(s);
            container.addView(card);
        }

        if (container.getChildCount() == 0) {
            TextView empty = new TextView(context);
            empty.setText("All tracked apps are safely within your daily limits.");
            empty.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
            empty.setPadding(0, (int) (12 * d), 0, (int) (12 * d));
            container.addView(empty);
        }

        btnDone.setText("Got it");
        btnDone.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    public static void showSettingsSheet(
            Context context,
            DoomLockStore store,
            OnGoalChangedListener onGoalChanged,
            Runnable onSignOut) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.sheet_settings, null);
        dialog.setContentView(view);

        ((TextView) view.findViewById(R.id.tvSettingsInitial)).setText(store.getUserInitial());
        ((TextView) view.findViewById(R.id.tvSettingsName)).setText(store.getUserName());
        TextView tvEmail = view.findViewById(R.id.tvSettingsEmail);
        tvEmail.setText(store.getUserEmail() + " · Checking PostgreSQL...");
        com.example.madproject.data.DoomLockApiClient.checkHealth(context, (connected, engine) -> {
            int uid = store.getBackendUserId();
            String suffix = connected
                    ? (uid > 0 ? " · PostgreSQL synced (#" + uid + ")" : " · PostgreSQL online")
                    : " · Offline mode";
            tvEmail.setText(store.getUserEmail() + suffix);
        });

        boolean hasAccess = UsageHelper.hasUsageAccess(context);
        ((TextView) view.findViewById(R.id.tvSettingsPermState)).setText(
                hasAccess ? "Granted · Real app stats active" : "Not granted · Tap to allow");

        boolean shieldEnabled = com.example.madproject.service.DoomLockAccessibilityService
                .isServiceEnabled(context);
        ((TextView) view.findViewById(R.id.tvSettingsAccessibilityState)).setText(
                shieldEnabled ? "Active · Redirecting blocked apps" : "Disabled · Tap to enable in Accessibility");

        LinearLayout goalRow = view.findViewById(R.id.goalPillsRow);
        int[] goals = {120, 180, 240, 300};
        String[] labels = {"2h", "3h", "4h", "5h"};
        float d = context.getResources().getDisplayMetrics().density;

        Runnable renderGoals = () -> {
            goalRow.removeAllViews();
            int current = store.getDailyGoalMinutes();
            for (int i = 0; i < goals.length; i++) {
                final int g = goals[i];
                boolean active = (g == current);
                TextView pill = new TextView(context);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, (int) (40 * d), 1f);
                lp.setMarginEnd(i < goals.length - 1 ? (int) (8 * d) : 0);
                pill.setLayoutParams(lp);
                pill.setGravity(Gravity.CENTER);
                pill.setText(labels[i]);
                pill.setTextSize(13f);
                pill.setTypeface(null, android.graphics.Typeface.BOLD);
                pill.setBackgroundResource(active ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_pill);
                pill.setTextColor(ContextCompat.getColor(context,
                        active ? R.color.dl_text_on_dark : R.color.dl_text_primary));
                pill.setOnClickListener(v -> {
                    store.setDailyGoalMinutes(g);
                    dialog.dismiss();
                    if (onGoalChanged != null) onGoalChanged.onGoalChanged();
                });
                goalRow.addView(pill);
            }
        };
        renderGoals.run();

        view.findViewById(R.id.rowSettingsUsageAccess).setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        });

        view.findViewById(R.id.rowSettingsAccessibility).setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });

        view.findViewById(R.id.rowSettingsMoodCheckIn).setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, MoodCheckInActivity.class));
        });

        List<Course> cachedCourses = store.getClassroomCourses();
        ((TextView) view.findViewById(R.id.tvSettingsClassroomState)).setText(
                cachedCourses.isEmpty()
                        ? "Tap to sync subjects and marks from GCR"
                        : cachedCourses.size() + " courses synced · Tap to view or refresh");

        view.findViewById(R.id.rowSettingsClassroom).setOnClickListener(v -> {
            dialog.dismiss();
            showClassroomSheet(context);
        });

        List<Course> portalCourses = store.getPortalMarksSortedHighToLow();
        ((TextView) view.findViewById(R.id.tvSettingsPortalState)).setText(
                portalCourses.isEmpty()
                        ? "Tap to sync Marks Report from AU Portal"
                        : portalCourses.size() + " subjects synced (100% → 0%) · Tap to view");

        view.findViewById(R.id.rowSettingsPortal).setOnClickListener(v -> {
            dialog.dismiss();
            showPortalMarksSheet(context);
        });

        view.findViewById(R.id.rowSettingsBlocker).setOnClickListener(v -> {
            dialog.dismiss();
            context.startActivity(new Intent(context, BlockerActivity.class));
        });

        view.findViewById(R.id.btnSettingsSignOut).setOnClickListener(v -> {
            dialog.dismiss();
            if (onSignOut != null) onSignOut.run();
        });

        dialog.show();
    }

    public static void showClassroomSheet(Context context) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float d = context.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("Google Classroom");
        title.setTextSize(18f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(context, R.color.dl_text_primary));
        root.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Weakest subjects first · marks, materials & deadlines");
        subtitle.setTextSize(13f);
        subtitle.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
        subtitle.setPadding(0, (int) (4 * d), 0, (int) (14 * d));
        root.addView(subtitle);

        androidx.recyclerview.widget.RecyclerView rv = new androidx.recyclerview.widget.RecyclerView(context);
        rv.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(context));
        LinearLayout.LayoutParams rvLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (260 * d));
        rv.setLayoutParams(rvLp);
        CourseAdapter adapter = new CourseAdapter(course -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(course.getAlternateLink()));
            context.startActivity(intent);
        });
        rv.setAdapter(adapter);
        root.addView(rv);

        TextView empty = new TextView(context);
        empty.setText("No Google Classroom courses synced yet.\nSign in with Google and tap Sync below.");
        empty.setTextSize(13f);
        empty.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, (int) (18 * d), 0, (int) (18 * d));
        root.addView(empty);

        DoomLockStore store = new DoomLockStore(context);
        List<Course> initial = store.getClassroomCourses();
        adapter.submitList(initial);
        rv.setVisibility(initial.isEmpty() ? View.GONE : View.VISIBLE);
        empty.setVisibility(initial.isEmpty() ? View.VISIBLE : View.GONE);

        com.google.android.material.button.MaterialButton btnSync =
                new com.google.android.material.button.MaterialButton(context);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = (int) (14 * d);
        btnSync.setLayoutParams(btnLp);
        boolean linked = com.example.madproject.data.DoomLockApiClient.hasClassroomPermissions(context);
        String defaultBtnText = linked ? "Sync Google Classroom" : "Link & Sync Google Classroom";
        btnSync.setText(defaultBtnText);
        btnSync.setOnClickListener(v -> {
            btnSync.setEnabled(false);
            btnSync.setText("Syncing...");
            com.example.madproject.data.DoomLockApiClient.ClassroomCallback cb =
                    new com.example.madproject.data.DoomLockApiClient.ClassroomCallback() {
                        @Override
                        public void onSuccess(List<Course> courses) {
                            btnSync.setEnabled(true);
                            btnSync.setText("Sync Google Classroom");
                            adapter.submitList(courses);
                            boolean hasCourses = courses != null && !courses.isEmpty();
                            rv.setVisibility(hasCourses ? View.VISIBLE : View.GONE);
                            empty.setVisibility(hasCourses ? View.GONE : View.VISIBLE);
                            Toast.makeText(context,
                                    hasCourses ? "Synced " + courses.size() + " courses" : "No active courses found",
                                    Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            btnSync.setEnabled(true);
                            btnSync.setText(defaultBtnText);
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show();
                        }
                    };
            if (context instanceof MainActivity) {
                ((MainActivity) context).linkAndSyncClassroom(cb);
            } else {
                btnSync.setEnabled(true);
                btnSync.setText(defaultBtnText);
                context.startActivity(new Intent(context, ClassroomConnectActivity.class));
            }
        });
        root.addView(btnSync);

        dialog.setContentView(root);
        dialog.show();
    }

    public static void showPortalMarksSheet(Context context) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        float d = context.getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(context);
        title.setText("University Portal Marks");
        title.setTextSize(18f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(context, R.color.dl_text_primary));
        root.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Subject averages across all exam types (100% down to 0%)");
        subtitle.setTextSize(13f);
        subtitle.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
        subtitle.setPadding(0, (int) (4 * d), 0, (int) (14 * d));
        root.addView(subtitle);

        androidx.recyclerview.widget.RecyclerView rv = new androidx.recyclerview.widget.RecyclerView(context);
        rv.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(context));
        rv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (260 * d)));
        CourseAdapter adapter = new CourseAdapter(course -> {
            dialog.dismiss();
            Intent intent = new Intent(context, PortalConnectActivity.class);
            intent.putExtra(PortalConnectActivity.EXTRA_LAUNCH_MAIN, false);
            context.startActivity(intent);
        });
        rv.setAdapter(adapter);
        root.addView(rv);

        TextView empty = new TextView(context);
        empty.setText("No portal marks synced yet.\nTap Sync Portal below to open AU Portal and scan Marks Report.");
        empty.setTextSize(13f);
        empty.setTextColor(ContextCompat.getColor(context, R.color.dl_text_secondary));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, (int) (18 * d), 0, (int) (18 * d));
        root.addView(empty);

        DoomLockStore store = new DoomLockStore(context);
        List<Course> initial = store.getPortalMarksSortedHighToLow();
        adapter.submitList(initial);
        rv.setVisibility(initial.isEmpty() ? View.GONE : View.VISIBLE);
        empty.setVisibility(initial.isEmpty() ? View.VISIBLE : View.GONE);

        com.google.android.material.button.MaterialButton btnSync =
                new com.google.android.material.button.MaterialButton(context);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = (int) (14 * d);
        btnSync.setLayoutParams(btnLp);
        btnSync.setText("Sync Portal");
        btnSync.setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(context, PortalConnectActivity.class);
            intent.putExtra(PortalConnectActivity.EXTRA_LAUNCH_MAIN, false);
            context.startActivity(intent);
        });
        root.addView(btnSync);

        dialog.setContentView(root);
        dialog.show();
    }
}
