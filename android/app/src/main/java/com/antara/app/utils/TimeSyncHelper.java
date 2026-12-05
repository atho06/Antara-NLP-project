package com.antara.app.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Keeps UI greetings, date/time headers, relative draft timestamps, and journal dates
 * aligned with the device's real-time clock, date, and timezone.
 */
public final class TimeSyncHelper {

    private TimeSyncHelper() {}

    public static String formatHomeDateAndTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, d MMMM • h:mm a", Locale.getDefault());
        return sdf.format(new Date()).toUpperCase(Locale.getDefault());
    }

    public static String formatTimeOfDayGreeting(String rawName) {
        String firstName = "friend";
        if (rawName != null && !rawName.trim().isEmpty() && !"Friend".equalsIgnoreCase(rawName.trim())) {
            firstName = rawName.trim().split("\\s+")[0];
        }

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 12) {
            return "Good morning, " + firstName + ".";
        } else if (hour >= 12 && hour < 17) {
            return "Good afternoon, " + firstName + ".";
        } else if (hour >= 17 && hour < 22) {
            return "Good evening, " + firstName + ".";
        } else {
            return "Quiet night, " + firstName + ".";
        }
    }

    public static String formatRelativePausedAgo(long leftTimestampMs) {
        if (leftTimestampMs <= 0) return "Paused earlier";
        long diffMs = Math.max(0L, System.currentTimeMillis() - leftTimestampMs);
        long minutesAgo = diffMs / (60L * 1000L);
        if (minutesAgo < 1) {
            return "Paused just now";
        } else if (minutesAgo < 60) {
            return "Paused " + minutesAgo + "m ago";
        } else if (minutesAgo < 24 * 60) {
            long hoursAgo = minutesAgo / 60;
            return "Paused " + hoursAgo + "h ago";
        } else {
            long daysAgo = minutesAgo / (24 * 60);
            return "Paused " + daysAgo + (daysAgo == 1 ? " day ago" : " days ago");
        }
    }

    public static String formatSessionDateHeader(String rawCompletedAt) {
        if (rawCompletedAt == null || rawCompletedAt.trim().isEmpty()) return "";
        String trimmed = rawCompletedAt.trim();
        try {
            SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            Date parsed = parser.parse(trimmed);
            if (parsed != null) {
                SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                String today = dayFmt.format(new Date());
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR, -1);
                String yesterday = dayFmt.format(cal.getTime());

                String targetDay = dayFmt.format(parsed);
                String timePart = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(parsed);

                if (today.equals(targetDay)) {
                    return ("Today • " + timePart).toUpperCase(Locale.getDefault());
                } else if (yesterday.equals(targetDay)) {
                    return ("Yesterday • " + timePart).toUpperCase(Locale.getDefault());
                } else {
                    SimpleDateFormat niceDate = new SimpleDateFormat("d MMM • h:mm a", Locale.getDefault());
                    return niceDate.format(parsed).toUpperCase(Locale.getDefault());
                }
            }
        } catch (Exception ignored) {}
        return trimmed.toUpperCase(Locale.getDefault());
    }

    public static String buildLlmRealTimeContext() {
        SimpleDateFormat fmt = new SimpleDateFormat("EEEE, MMMM d, yyyy 'at' h:mm a", Locale.US);
        return "Current local date and time: " + fmt.format(new Date()) + ".";
    }

    public static class Ticker {
        private final Context context;
        private final Runnable onTick;
        private BroadcastReceiver receiver;
        private boolean registered = false;

        public Ticker(Context context, Runnable onTick) {
            this.context = context;
            this.onTick = onTick;
        }

        public void start() {
            if (registered || context == null) return;
            receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (onTick != null) {
                        onTick.run();
                    }
                }
            };
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_TIME_TICK);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            filter.addAction(Intent.ACTION_DATE_CHANGED);
            filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            try {
                context.registerReceiver(receiver, filter);
                registered = true;
            } catch (Exception ignored) {
                registered = false;
            }
        }

        public void stop() {
            if (registered && context != null && receiver != null) {
                try {
                    context.unregisterReceiver(receiver);
                } catch (Exception ignored) {}
            }
            registered = false;
            receiver = null;
        }
    }
}
