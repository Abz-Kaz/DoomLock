package com.example.madproject.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.ui.views.CircularLimitDialView;

import java.util.List;

/**
 * DoomLock Set Time Limits screen: weekly schedule circles, draggable circular allowance dial,
 * and per-app limit controls with custom BottomSheet editors.
 */
public class LimitsFragment extends Fragment {

    private static final String[] DAY_LETTERS = {"M", "T", "W", "T", "F", "S", "S"};

    private DoomLockStore store;
    private AppLimitAdapter adapter;
    private CircularLimitDialView dialView;
    private LinearLayout dayCirclesRow;
    private TextView tvScheduleLabel;
    private boolean[] activeDaysMask;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_limits, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        store = new DoomLockStore(requireContext());
        activeDaysMask = store.getActiveDaysMask();

        dialView = view.findViewById(R.id.circularLimitDial);
        dayCirclesRow = view.findViewById(R.id.dayCirclesRow);
        tvScheduleLabel = view.findViewById(R.id.tvScheduleLabel);
        RecyclerView rv = view.findViewById(R.id.rvAppLimits);

        tvScheduleLabel.setText(store.getScheduleLabel());
        renderDayCircles();

        adapter = new AppLimitAdapter(new AppLimitAdapter.OnLimitInteractionListener() {
            @Override
            public void onEditLimitClicked(AppLimitItem item, int position) {
                DoomLockSheets.showAppLimitSheet(requireContext(), item, () -> {
                    adapter.notifyItemChanged(position);
                    store.saveAppLimits(adapter.getItems());
                    syncDialFromApps();
                });
            }

            @Override
            public void onLimitToggled(AppLimitItem item, boolean enabled) {
                store.saveAppLimits(adapter.getItems());
                syncDialFromApps();
            }
        });
        rv.setAdapter(adapter);
        adapter.submitList(store.getAppLimits());
        syncDialFromApps();

        dialView.setOnLimitChangedListener((totalMinutes, fromUser) -> {
            if (fromUser) {
                store.setDailyGoalMinutes(totalMinutes);
            }
        });

        view.findViewById(R.id.btnLimitsBack).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToTab(MainActivity.TAB_HOME);
            }
        });

        view.findViewById(R.id.btnLimitsMood).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MoodCheckInActivity.class)));

        view.findViewById(R.id.btnScheduleDropdown).setOnClickListener(v ->
                DoomLockSheets.showScheduleSheet(requireContext(), (label, mask) -> {
                    activeDaysMask = mask;
                    store.setActiveDaysMask(mask);
                    store.setScheduleLabel(label);
                    tvScheduleLabel.setText(label);
                    renderDayCircles();
                }));

        view.findViewById(R.id.btnAddAppLimit).setOnClickListener(v ->
                DoomLockSheets.showAddAppSheet(requireContext(), newItem -> {
                    List<AppLimitItem> list = adapter.getItems();
                    list.add(newItem);
                    adapter.notifyItemInserted(list.size() - 1);
                    store.saveAppLimits(list);
                    syncDialFromApps();
                }));

        view.findViewById(R.id.btnSaveLimits).setOnClickListener(v -> {
            store.saveAppLimits(adapter.getItems());
            store.setDailyGoalMinutes(dialView.getMinutes());
            com.example.madproject.data.DoomLockApiClient.syncAppLimits(
                    requireContext(), adapter.getItems());
            Toast.makeText(requireContext(), R.string.limits_saved_toast, Toast.LENGTH_SHORT).show();
        });
    }

    private void syncDialFromApps() {
        int total = 0;
        for (AppLimitItem item : adapter.getItems()) {
            if (item.isLimitEnabled()) {
                total += item.getDailyLimitMinutes();
            }
        }
        dialView.setMinutes(total > 0 ? total : store.getDailyGoalMinutes());
    }

    private void renderDayCircles() {
        dayCirclesRow.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int size = (int) (38 * d);

        for (int i = 0; i < DAY_LETTERS.length; i++) {
            final int idx = i;
            boolean active = activeDaysMask[i];

            TextView circle = new TextView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(i < DAY_LETTERS.length - 1 ? (int) (8 * d) : 0);
            circle.setLayoutParams(lp);
            circle.setGravity(Gravity.CENTER);
            circle.setText(DAY_LETTERS[i]);
            circle.setTextSize(13f);
            circle.setTypeface(null, android.graphics.Typeface.BOLD);
            circle.setBackgroundResource(active
                    ? R.drawable.bg_circle_day_active
                    : R.drawable.bg_circle_day_inactive);
            circle.setTextColor(ContextCompat.getColor(requireContext(),
                    active ? R.color.dl_text_on_dark : R.color.dl_text_secondary));
            circle.setOnClickListener(v -> {
                activeDaysMask[idx] = !activeDaysMask[idx];
                store.setActiveDaysMask(activeDaysMask);
                renderDayCircles();
            });
            dayCirclesRow.addView(circle);
        }
    }
}
