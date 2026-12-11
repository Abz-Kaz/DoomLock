package com.example.madproject.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.madproject.R;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.util.UsageHelper;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying tracked applications with usage progress bars.
 */
public class TopAppAdapter extends RecyclerView.Adapter<TopAppAdapter.ViewHolder> {

    public interface OnAppClickListener {
        void onAppClick(AppLimitItem item);
    }

    private final List<AppLimitItem> items = new ArrayList<>();
    private final OnAppClickListener listener;

    public TopAppAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<AppLimitItem> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_top_app, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppLimitItem item = items.get(position);
        holder.tvName.setText(item.getAppName());
        holder.tvCategory.setText(item.getCategory());
        holder.tvUsage.setText(UsageHelper.formatMinutes(item.getUsedMinutesToday()));
        holder.tvBadge.setText(item.getShortCode());

        int badgeTint = Color.argb(
                30,
                Color.red(item.getBadgeColor()),
                Color.green(item.getBadgeColor()),
                Color.blue(item.getBadgeColor()));
        holder.badgeContainer.setBackgroundTintList(ColorStateList.valueOf(badgeTint));
        holder.tvBadge.setTextColor(item.getBadgeColor());

        int limit = Math.max(1, item.getDailyLimitMinutes());
        int pct = Math.min(100, (item.getUsedMinutesToday() * 100) / limit);
        holder.progress.setProgressCompat(pct, false);

        int indicatorColor;
        if (item.isLimitEnabled() && item.getUsedMinutesToday() >= item.getDailyLimitMinutes()) {
            indicatorColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.dl_coral);
            holder.tvLimitMeta.setText("Limit " + UsageHelper.formatMinutes(limit) + " reached");
            holder.tvLimitMeta.setTextColor(indicatorColor);
        } else if (pct >= 80) {
            indicatorColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.dl_mood_pink);
            holder.tvLimitMeta.setText("Limit " + UsageHelper.formatMinutes(limit));
            holder.tvLimitMeta.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.dl_text_secondary));
        } else {
            indicatorColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.dl_lavender);
            holder.tvLimitMeta.setText(item.isLimitEnabled()
                    ? "Limit " + UsageHelper.formatMinutes(limit)
                    : "No limit");
            holder.tvLimitMeta.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.dl_text_muted));
        }
        holder.progress.setIndicatorColor(indicatorColor);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onAppClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final FrameLayout badgeContainer;
        final TextView tvBadge, tvName, tvCategory, tvUsage, tvLimitMeta;
        final LinearProgressIndicator progress;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            badgeContainer = itemView.findViewById(R.id.badgeContainer);
            tvBadge = itemView.findViewById(R.id.tvAppBadge);
            tvName = itemView.findViewById(R.id.tvAppName);
            tvCategory = itemView.findViewById(R.id.tvAppCategory);
            tvUsage = itemView.findViewById(R.id.tvAppUsage);
            tvLimitMeta = itemView.findViewById(R.id.tvAppLimitMeta);
            progress = itemView.findViewById(R.id.progressAppUsage);
        }
    }
}
