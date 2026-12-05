package com.antara.app.utils;

import android.app.Activity;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.antara.app.BuildConfig;
import com.antara.app.R;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.SessionManager;

import java.util.Locale;

/**
 * Hidden Developer Telemetry Easter Egg:
 * Tap "Antara • Version ..." 7 times in About Antara to view live cloud metrics
 * (device installs/downloads, registered users, active users, reflection sessions, and feedback).
 */
public class DeveloperStatsHelper {

    private static int tapCount = 0;
    private static long firstTapTime = 0;

    public static void onVersionTapped(final Activity activity) {
        long now = System.currentTimeMillis();
        if (now - firstTapTime > 3500) {
            tapCount = 0;
            firstTapTime = now;
        }
        tapCount++;

        if (tapCount == 5) {
            Toast.makeText(activity, "2 more taps for Developer Insights", Toast.LENGTH_SHORT).show();
        } else if (tapCount == 6) {
            Toast.makeText(activity, "1 more tap for Developer Insights", Toast.LENGTH_SHORT).show();
        } else if (tapCount >= 7) {
            tapCount = 0;
            firstTapTime = 0;
            showDeveloperDialog(activity);
        }
    }

    public static void showDeveloperDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(activity, 20);
        container.setPadding(pad, dpToPx(activity, 12), pad, dpToPx(activity, 12));
        scroll.addView(container);

        final TextView tvBody = new TextView(activity);
        tvBody.setText("Loading live Antara telemetry...");
        tvBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvBody.setLineSpacing(4f, 1.08f);
        tvBody.setTextColor(ContextCompat.getColor(activity, R.color.text_primary));
        container.addView(tvBody);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Developer Insights (Live)")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .setNeutralButton("Refresh", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                tvBody.setText("Refreshing live metrics...");
                loadMetricsIntoView(activity, tvBody);
            });
            loadMetricsIntoView(activity, tvBody);
        });

        dialog.show();
    }

    private static void loadMetricsIntoView(final Activity activity, final TextView tvBody) {
        CloudSyncManager.registerInstallAsync(activity);
        long uid = new SessionManager(activity).getUserId();
        if (uid > 0) {
            CloudSyncManager.syncUserNowAsync(activity, uid, null);
        }
        CloudSyncManager.fetchDeveloperMetricsAsync(activity, metrics -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;

            StringBuilder sb = new StringBuilder();
            sb.append("App Version: ").append(BuildConfig.VERSION_NAME)
              .append(" (build ").append(BuildConfig.VERSION_CODE).append(")\n\n");

            sb.append("CLOUD USAGE (ALL DEVICES)\n");
            if (!metrics.cloudStatusMessage.isEmpty()) {
                sb.append("• Status: ").append(metrics.cloudStatusMessage).append("\n");
            }
            sb.append("• App downloads (unique devices): ")
              .append(metrics.cloudInstalls >= 0 ? metrics.cloudInstalls : "Unavailable")
              .append("\n");
            sb.append("• People who used Antara (active): ")
              .append(metrics.cloudActiveUsers >= 0 ? metrics.cloudActiveUsers : "Unavailable")
              .append("\n");
            sb.append("• Registered accounts (all devices): ")
              .append(metrics.cloudUsers >= 0 ? metrics.cloudUsers : "Unavailable")
              .append("\n");
            sb.append("• Total reflection sessions: ")
              .append(metrics.cloudSessions >= 0 ? metrics.cloudSessions : "Unavailable")
              .append("\n");
            sb.append("• Cloud feedback submissions: ")
              .append(metrics.cloudFeedbackCount >= 0 ? metrics.cloudFeedbackCount : "Unavailable")
              .append("\n\n");

            sb.append("THIS DEVICE (LOCAL DB)\n");
            sb.append("• Local accounts: ").append(metrics.localUsers).append("\n");
            sb.append("• Local sessions: ").append(metrics.localSessions).append("\n");
            sb.append("• Local feedback notes: ").append(metrics.localFeedbackCount).append("\n\n");

            if (!metrics.recentFeedback.isEmpty()) {
                double sum = 0;
                for (CloudSyncManager.FeedbackItem item : metrics.recentFeedback) {
                    sum += item.rating;
                }
                double avg = sum / metrics.recentFeedback.size();
                sb.append(String.format(Locale.US, "RECENT USER FEEDBACK (Avg ★%.1f / 5)\n", avg));
                int shown = 0;
                for (CloudSyncManager.FeedbackItem item : metrics.recentFeedback) {
                    if (shown >= 8) break;
                    String dateShort = (item.createdAt != null && item.createdAt.length() >= 10)
                            ? item.createdAt.substring(0, 10) : "";
                    sb.append("\n★").append(item.rating).append(" · ").append(item.category);
                    if (!dateShort.isEmpty()) sb.append(" (").append(dateShort).append(")");
                    sb.append("\n\"").append(item.text).append("\" — ").append(item.userName).append("\n");
                    shown++;
                }
            } else {
                sb.append("RECENT USER FEEDBACK\nNo cloud feedback received yet.\n");
            }

            tvBody.setTypeface(Typeface.DEFAULT);
            tvBody.setText(sb.toString());
        });
    }

    private static int dpToPx(Activity activity, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, activity.getResources().getDisplayMetrics());
    }
}
