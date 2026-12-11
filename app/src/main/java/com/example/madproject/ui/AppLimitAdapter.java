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
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for managing per-app daily time limits in the Set time limits screen.
 */
public class AppLimitAdapter extends RecyclerView.Adapter<AppLimitAdapter.ViewHolder> {

    public interface OnLimitInteractionListener {
        void onEditLimitClicked(AppLimitItem item, int position);
        void onLimitToggled(AppLimitItem item, boolean enabled);
    }

    private final List<AppLimitItem> items = new ArrayList<>();
    private final OnLimitInteractionListener listener;

    public AppLimitAdapter(OnLimitInteractionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<AppLimitItem> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public List<AppLimitItem> getItems() {
        return items;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_app_limit, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppLimitItem item = items.get(position);
        holder.tvName.setText(item.getAppName());
        holder.tvBadge.setText(item.getShortCode());
        holder.tvLimitPill.setText(item.isLimitEnabled()
                ? "Set time limit · " + item.getDailyLimitMinutes() + " min"
                : "Set time limit");

        int badgeTint = Color.argb(
                30,
                Color.red(item.getBadgeColor()),
                Color.green(item.getBadgeColor()),
                Color.blue(item.getBadgeColor()));
        holder.badgeContainer.setBackgroundTintList(ColorStateList.valueOf(badgeTint));
        holder.tvBadge.setTextColor(item.getBadgeColor());

        int subColor = ContextCompat.getColor(holder.itemView.getContext(),
                item.isLimitEnabled() ? R.color.dl_lavender_dark : R.color.dl_text_secondary);
        holder.tvLimitPill.setTextColor(subColor);

        holder.switchLimit.setOnCheckedChangeListener(null);
        holder.switchLimit.setChecked(item.isLimitEnabled());
        holder.switchLimit.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        holder.switchLimit.setTrackTintList(ColorStateList.valueOf(
                ContextCompat.getColor(holder.itemView.getContext(),
                        item.isLimitEnabled() ? R.color.dl_bg_charcoal : R.color.dl_surface_subtle)));

        holder.switchLimit.setOnCheckedChangeListener((btn, isChecked) -> {
            item.setLimitEnabled(isChecked);
            notifyItemChanged(holder.getAdapterPosition());
            if (listener != null) listener.onLimitToggled(item, isChecked);
        });

        holder.limitTapTarget.setOnClickListener(v -> {
            if (listener != null) listener.onEditLimitClicked(item, holder.getAdapterPosition());
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final FrameLayout badgeContainer;
        final View limitTapTarget;
        final TextView tvBadge, tvName, tvLimitPill;
        final MaterialSwitch switchLimit;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            badgeContainer = itemView.findViewById(R.id.badgeContainer);
            limitTapTarget = itemView.findViewById(R.id.limitTapTarget);
            tvBadge = itemView.findViewById(R.id.tvAppBadge);
            tvName = itemView.findViewById(R.id.tvAppName);
            tvLimitPill = itemView.findViewById(R.id.tvLimitPill);
            switchLimit = itemView.findViewById(R.id.switchLimit);
        }
    }
}
