package com.example.madproject.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.madproject.R;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

public class CourseAdapter extends RecyclerView.Adapter<com.example.madproject.ui.CourseAdapter.ViewHolder> {

    public interface OnCourseClickListener {
        void onCourseClick(Course course);
    }

    private final List<Course> items = new ArrayList<>();
    private final OnCourseClickListener listener;

    public CourseAdapter(OnCourseClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Course> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged(); // fine for 3 items; switch to DiffUtil later
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_course, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Course course = items.get(position);
        holder.tvName.setText(course.getName());
        holder.tvReason.setText(course.getReason());

        int colorRes;
        int labelRes;
        switch (course.getPriority()) {
            case HIGH:
                colorRes = R.color.priority_high;
                labelRes = R.string.priority_high;
                break;
            case MEDIUM:
                colorRes = R.color.priority_medium;
                labelRes = R.string.priority_medium;
                break;
            default:
                colorRes = R.color.priority_low;
                labelRes = R.string.priority_low;
                break;
        }
        int color = ContextCompat.getColor(holder.itemView.getContext(), colorRes);
        holder.chip.setText(labelRes);
        holder.chip.setTextColor(color);
        holder.chip.setChipStrokeColor(ColorStateList.valueOf(color));
        holder.chip.setChipStrokeWidth(2f);
        holder.chip.setChipBackgroundColor(ColorStateList.valueOf(android.graphics.Color.TRANSPARENT));

        holder.itemView.setOnClickListener(v -> listener.onCourseClick(course));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvReason;
        final Chip chip;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvCourseName);
            tvReason = itemView.findViewById(R.id.tvReason);
            chip = itemView.findViewById(R.id.chipPriority);
        }
    }
}