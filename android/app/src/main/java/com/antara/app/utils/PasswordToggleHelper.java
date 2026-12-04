package com.antara.app.utils;

import android.content.Context;
import android.graphics.Color;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;

import androidx.core.content.ContextCompat;

import com.antara.app.R;

/**
 * Attaches an eye-icon password visibility toggle to password EditText fields
 * while preserving cursor position and font styling.
 */
public class PasswordToggleHelper {

    public static void attach(final EditText editText, final ImageButton toggleButton) {
        if (editText == null || toggleButton == null) return;

        final Context ctx = editText.getContext();
        int tintColor = resolveThemeColor(ctx, R.attr.antaraTextSecondary, R.color.text_secondary);
        toggleButton.setColorFilter(tintColor);
        updateIcon(editText, toggleButton);

        toggleButton.setOnClickListener(v -> {
            int selStart = editText.getSelectionStart();
            int selEnd = editText.getSelectionEnd();

            boolean currentlyHidden = editText.getTransformationMethod() instanceof PasswordTransformationMethod;
            if (currentlyHidden) {
                editText.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            } else {
                editText.setTransformationMethod(PasswordTransformationMethod.getInstance());
            }

            if (selStart >= 0 && selEnd >= selStart) {
                editText.setSelection(selStart, selEnd);
            }
            updateIcon(editText, toggleButton);
        });
    }

    /**
     * Wraps a programmatically created password EditText in a FrameLayout with a built-in toggle button.
     */
    public static FrameLayout wrapWithToggle(final Context context, final EditText editText) {
        FrameLayout wrapper = new FrameLayout(context);
        int padRight = dpToPx(context, 48);
        editText.setPadding(
                editText.getPaddingLeft(),
                editText.getPaddingTop(),
                padRight,
                editText.getPaddingBottom()
        );
        FrameLayout.LayoutParams editLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        wrapper.addView(editText, editLp);

        ImageButton toggleBtn = new ImageButton(context);
        int btnSize = dpToPx(context, 48);
        FrameLayout.LayoutParams btnLp = new FrameLayout.LayoutParams(btnSize, btnSize);
        btnLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;

        TypedValue outValue = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)) {
            toggleBtn.setBackgroundResource(outValue.resourceId);
        } else {
            toggleBtn.setBackgroundColor(Color.TRANSPARENT);
        }

        wrapper.addView(toggleBtn, btnLp);
        attach(editText, toggleBtn);
        return wrapper;
    }

    private static void updateIcon(EditText editText, ImageButton toggleButton) {
        boolean hidden = editText.getTransformationMethod() instanceof PasswordTransformationMethod;
        if (hidden) {
            toggleButton.setImageResource(R.drawable.ic_visibility);
            toggleButton.setContentDescription("Show password");
        } else {
            toggleButton.setImageResource(R.drawable.ic_visibility_off);
            toggleButton.setContentDescription("Hide password");
        }
    }

    private static int resolveThemeColor(Context ctx, int attrRes, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (ctx.getTheme().resolveAttribute(attrRes, tv, true)) {
            if (tv.resourceId != 0) {
                return ContextCompat.getColor(ctx, tv.resourceId);
            }
            return tv.data;
        }
        return ContextCompat.getColor(ctx, fallbackColorRes);
    }

    private static int dpToPx(Context ctx, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics());
    }
}
