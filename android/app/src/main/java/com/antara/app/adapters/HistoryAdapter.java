package com.antara.app.adapters;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.antara.app.R;
import com.antara.app.models.SessionRecord;
import com.antara.app.utils.TimeSyncHelper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnSessionClickListener {
        void onSessionClick(SessionRecord session);
    }

    private final List<SessionRecord> records;
    private final OnSessionClickListener clickListener;

    public HistoryAdapter(List<SessionRecord> records) {
        this(records, null);
    }

    public HistoryAdapter(List<SessionRecord> records, OnSessionClickListener clickListener) {
        this.records = records;
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final SessionRecord s = records.get(position);
        Context ctx = holder.itemView.getContext();

        String categoryLabel = formatCategoryLabel(s.getCategory());
        holder.tvDate.setText(TimeSyncHelper.formatSessionDateHeader(s.getCompletedAt()));
        holder.tvCategory.setText(buildReflectionTitle(s));
        holder.tvSummary.setText(s.getSummary());
        if (holder.tvMeta != null) {
            String meta = s.getDurationMinutes() + " min";
            if (!categoryLabel.isEmpty()) meta += " • " + categoryLabel;
            holder.tvMeta.setText(meta);
        }

        // Populate Emotion Tags
        holder.layoutBubbles.removeAllViews();
        Set<String> uniqueEmotions = new LinkedHashSet<>();

        if (s.getDominantEmotion() != null && !s.getDominantEmotion().trim().isEmpty()) {
            uniqueEmotions.add(s.getDominantEmotion().trim().toLowerCase(Locale.ROOT));
        }

        String log = s.getEmotionsLog();
        if (log != null && !log.trim().isEmpty()) {
            String[] parts = log.split(",");
            for (String p : parts) {
                String clean = p.trim().toLowerCase(Locale.ROOT);
                if (!clean.isEmpty()) uniqueEmotions.add(clean);
            }
        }

        if (uniqueEmotions.isEmpty()) {
            uniqueEmotions.add("calm_grounded");
        }

        int marginEnd = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 8, ctx.getResources().getDisplayMetrics());

        for (String em : uniqueEmotions) {
            TextView bubble = new TextView(ctx);
            bubble.setText(formatEmotionBubbleText(em));
            bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            bubble.setTypeface(ResourcesCompat.getFont(ctx, R.font.nunito_semibold));
            bubble.setTextColor(ContextCompat.getColor(ctx, R.color.primary));
            bubble.setBackgroundResource(R.drawable.bg_emotion_bubble);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(marginEnd);
            bubble.setLayoutParams(lp);

            holder.layoutBubbles.addView(bubble);
        }

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (clickListener != null) {
                    clickListener.onSessionClick(s);
                }
            }
        });
    }

    private String buildReflectionTitle(SessionRecord s) {
        String em = s.getDominantEmotion() != null ? s.getDominantEmotion().toLowerCase(Locale.ROOT) : "";
        if (em.contains("joy")) return "A lighter moment";
        if (em.contains("sad") || em.contains("low")) return "Holding space for yourself";
        if (em.contains("stress") || em.contains("anxi")) return "Untangling the weight";
        if (em.contains("reflective")) return "A moment to reset";
        return "Finding a little stillness";
    }

    private String formatCategoryLabel(String category) {
        if (category == null) return "";
        String cleaned = category.replace('_', ' ').trim();
        if (cleaned.isEmpty()) return "";
        return cleaned.substring(0, 1).toUpperCase(Locale.ROOT) + cleaned.substring(1).toLowerCase(Locale.ROOT);
    }

    private String formatEmotionBubbleText(String emotion) {
        if (emotion.contains("joy") || emotion.contains("humor") || emotion.contains("laugh")) {
            return "Joy & lightness";
        } else if (emotion.contains("sad") || emotion.contains("low") || emotion.contains("exhaust")) {
            return "Tender or low";
        } else if (emotion.contains("stress") || emotion.contains("anxi")) {
            return "Stress & overwhelm";
        } else if (emotion.contains("anger") || emotion.contains("frustrat")) {
            return "Releasing tension";
        } else if (emotion.contains("reflective")) {
            return "Reflective";
        } else {
            return "Calm & grounded";
        }
    }

    @Override
    public int getItemCount() {
        return records.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvCategory, tvDate, tvSummary, tvMeta;
        LinearLayout layoutBubbles;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tv_history_category);
            tvDate = itemView.findViewById(R.id.tv_history_date);
            tvSummary = itemView.findViewById(R.id.tv_history_summary);
            tvMeta = itemView.findViewById(R.id.tv_history_meta);
            layoutBubbles = itemView.findViewById(R.id.layout_history_bubbles);
        }
    }
}
