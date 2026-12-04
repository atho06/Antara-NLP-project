package com.antara.app.adapters;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.antara.app.R;
import com.antara.app.models.ChatMessage;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_BOT = 1;
    private static final int TYPE_USER = 2;
    private static final int TYPE_TYPING = 3;

    private final List<ChatMessage> messages;
    private boolean isTyping = false;
    private int lastAnimatedPos = 0;

    public ChatAdapter(List<ChatMessage> messages) {
        this.messages = messages;
    }

    public void setTyping(boolean typing) {
        if (this.isTyping == typing) return;
        int typingPos = messages.size() + 1;
        this.isTyping = typing;
        if (typing) {
            notifyItemInserted(typingPos);
        } else {
            notifyItemRemoved(typingPos);
        }
    }

    public boolean isTyping() {
        return isTyping;
    }

    @Override
    public int getItemViewType(int position) {
        if (position == 0) return TYPE_HEADER;
        if (isTyping && position == messages.size() + 1) return TYPE_TYPING;
        return messages.get(position - 1).isUser() ? TYPE_USER : TYPE_BOT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View view = inflater.inflate(R.layout.item_chat_header, parent, false);
            return new HeaderViewHolder(view);
        } else if (viewType == TYPE_USER) {
            View view = inflater.inflate(R.layout.item_chat_user, parent, false);
            return new UserViewHolder(view);
        } else if (viewType == TYPE_TYPING) {
            View view = inflater.inflate(R.layout.item_chat_typing, parent, false);
            return new TypingViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_chat_bot, parent, false);
            return new BotViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof HeaderViewHolder) {
            return;
        }
        if (holder instanceof TypingViewHolder) {
            ((TypingViewHolder) holder).startAnimation();
            playEntranceAnimation(holder.itemView);
            return;
        }

        ChatMessage message = messages.get(position - 1);
        Context ctx = holder.itemView.getContext();

        if (holder instanceof UserViewHolder) {
            ((UserViewHolder) holder).tvMessage.setText(message.getText());
        } else if (holder instanceof BotViewHolder) {
            BotViewHolder bvh = (BotViewHolder) holder;
            String text = message.getText() != null ? message.getText() : "";
            bvh.tvMessage.setText(text);

            Typeface regular = ResourcesCompat.getFont(ctx, R.font.nunito_regular);
            Typeface bold = ResourcesCompat.getFont(ctx, R.font.nunito_bold);

            if (message.isCrisis()) {
                bvh.tvMessage.setTextColor(ContextCompat.getColor(ctx, R.color.crisis_text));
                bvh.tvMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                bvh.tvMessage.setTypeface(regular);
                bvh.tvMessage.setBackgroundResource(R.drawable.bg_crisis_card);
                bvh.tvMessage.setLineSpacing(6f, 1.0f);
                Linkify.addLinks(bvh.tvMessage, Linkify.PHONE_NUMBERS);
                bvh.tvMessage.setMovementMethod(LinkMovementMethod.getInstance());
            } else if (isStandaloneQuestion(text)) {
                bvh.tvMessage.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary));
                bvh.tvMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                bvh.tvMessage.setTypeface(bold);
                bvh.tvMessage.setBackgroundResource(R.drawable.bg_bot_question);
                bvh.tvMessage.setLineSpacing(4f, 1.0f);
                bvh.tvMessage.setMovementMethod(null);
            } else {
                bvh.tvMessage.setTextColor(ContextCompat.getColor(ctx, R.color.bot_bubble_text));
                bvh.tvMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
                bvh.tvMessage.setTypeface(regular);
                bvh.tvMessage.setBackgroundResource(R.drawable.bg_bot_bubble);
                bvh.tvMessage.setLineSpacing(4f, 1.0f);
                bvh.tvMessage.setMovementMethod(null);
            }
        }

        animateEntranceIfNew(holder.itemView, position);
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof TypingViewHolder) {
            ((TypingViewHolder) holder).stopAnimation();
        }
    }

    private void animateEntranceIfNew(View view, int position) {
        if (position > lastAnimatedPos) {
            lastAnimatedPos = position;
            playEntranceAnimation(view);
        } else {
            view.setAlpha(1f);
            view.setTranslationY(0f);
        }
    }

    private void playEntranceAnimation(View view) {
        view.setAlpha(0f);
        view.setTranslationY(22f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private boolean isStandaloneQuestion(String text) {
        String trimmed = text.trim();
        return trimmed.endsWith("?") && trimmed.length() <= 140 && !trimmed.contains("\n");
    }

    @Override
    public int getItemCount() {
        return messages.size() + 1 + (isTyping ? 1 : 0);
    }

    public int getLastAdapterPosition() {
        return Math.max(0, getItemCount() - 1);
    }

    public void notifyLastMessageInserted() {
        notifyItemInserted(messages.size());
    }

    public void notifyMessagesAppended(int count) {
        if (count <= 0) return;
        int startPos = (messages.size() - count) + 1;
        notifyItemRangeInserted(startPos, count);
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }

    static class UserViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tv_user_message);
        }
    }

    static class BotViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        BotViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tv_bot_message);
        }
    }

    static class TypingViewHolder extends RecyclerView.ViewHolder {
        private final View dot1, dot2, dot3;
        private AnimatorSet animSet;

        TypingViewHolder(@NonNull View itemView) {
            super(itemView);
            dot1 = itemView.findViewById(R.id.typing_dot_1);
            dot2 = itemView.findViewById(R.id.typing_dot_2);
            dot3 = itemView.findViewById(R.id.typing_dot_3);
        }

        void startAnimation() {
            stopAnimation();
            if (dot1 == null || dot2 == null || dot3 == null) return;

            AnimatorSet s1 = createDotAnimator(dot1, 0);
            AnimatorSet s2 = createDotAnimator(dot2, 150);
            AnimatorSet s3 = createDotAnimator(dot3, 300);

            animSet = new AnimatorSet();
            animSet.playTogether(s1, s2, s3);
            animSet.start();
        }

        private AnimatorSet createDotAnimator(View dot, long delayMs) {
            ObjectAnimator jump = ObjectAnimator.ofFloat(dot, View.TRANSLATION_Y, 0f, -10f, 0f);
            jump.setDuration(750);
            jump.setRepeatCount(ValueAnimator.INFINITE);
            jump.setRepeatMode(ValueAnimator.RESTART);
            jump.setStartDelay(delayMs);

            ObjectAnimator fade = ObjectAnimator.ofFloat(dot, View.ALPHA, 0.35f, 1.0f, 0.35f);
            fade.setDuration(750);
            fade.setRepeatCount(ValueAnimator.INFINITE);
            fade.setRepeatMode(ValueAnimator.RESTART);
            fade.setStartDelay(delayMs);

            AnimatorSet set = new AnimatorSet();
            set.setInterpolator(new AccelerateDecelerateInterpolator());
            set.playTogether(jump, fade);
            return set;
        }

        void stopAnimation() {
            if (animSet != null) {
                animSet.cancel();
                animSet = null;
            }
            if (dot1 != null) { dot1.setTranslationY(0f); dot1.setAlpha(1f); }
            if (dot2 != null) { dot2.setTranslationY(0f); dot2.setAlpha(1f); }
            if (dot3 != null) { dot3.setTranslationY(0f); dot3.setAlpha(1f); }
        }
    }
}
