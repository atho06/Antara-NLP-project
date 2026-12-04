package com.antara.app.utils;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.antara.app.R;
import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Computes menstrual cycle day and phase from user-provided dates/durations,
 * offers an interactive setup dialog, and builds cycle-aware empathy context for Antara's chat.
 */
public class CycleTrackerHelper {

    public static final String DATE_PATTERN = "yyyy-MM-dd";

    public static class CycleInfo {
        public final boolean trackingEnabled;
        public final String lastPeriodDate;
        public final int periodDurationDays;
        public final int cycleLengthDays;
        public final int cycleDay;
        public final int daysUntilNextPeriod;
        public final boolean isPeriodPossiblyDue;
        public final String phaseKey;
        public final String phaseDisplay;
        public final String homeTip;
        public final String nextPeriodFormatted;

        public CycleInfo(boolean trackingEnabled, String lastPeriodDate, int periodDurationDays,
                         int cycleLengthDays, int cycleDay, int daysUntilNextPeriod,
                         boolean isPeriodPossiblyDue, String phaseKey, String phaseDisplay,
                         String homeTip, String nextPeriodFormatted) {
            this.trackingEnabled = trackingEnabled;
            this.lastPeriodDate = lastPeriodDate;
            this.periodDurationDays = periodDurationDays;
            this.cycleLengthDays = cycleLengthDays;
            this.cycleDay = cycleDay;
            this.daysUntilNextPeriod = daysUntilNextPeriod;
            this.isPeriodPossiblyDue = isPeriodPossiblyDue;
            this.phaseKey = phaseKey;
            this.phaseDisplay = phaseDisplay;
            this.homeTip = homeTip;
            this.nextPeriodFormatted = nextPeriodFormatted;
        }
    }

    public static CycleInfo computeCycleInfo(AntaraDatabaseHelper.UserProfile profile) {
        if (profile == null) {
            return notTrackingInfo();
        }
        int periodDays = clamp(profile.periodDurationDays > 0 ? profile.periodDurationDays : 5, 2, 10);
        int cycleDays = clamp(profile.cycleLengthDays > 0 ? profile.cycleLengthDays : 28, 21, 45);
        String lastDateStr = profile.lastPeriodDate != null ? profile.lastPeriodDate.trim() : "";

        boolean enabled = profile.cycleTracking || !lastDateStr.isEmpty();
        if (!enabled) {
            String legacy = profile.menstrualPhase != null ? profile.menstrualPhase : "not_tracking";
            if ("not_tracking".equals(legacy) || legacy.isEmpty()) {
                return notTrackingInfo();
            }
            return new CycleInfo(true, "", periodDays, cycleDays, 0, 0, false,
                    legacy, formatLegacyPhase(legacy), homeTipForPhase(legacy), "");
        }

        if (lastDateStr.isEmpty()) {
            return new CycleInfo(false, "", periodDays, cycleDays, 0, 0, false,
                    "not_tracking", "Not set yet • Tap to set last period date",
                    "Track your cycle in Settings or chat for gentler check-ins", "");
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat(DATE_PATTERN, Locale.US);
            sdf.setLenient(false);
            Date parsed = sdf.parse(lastDateStr);
            if (parsed == null) return notTrackingInfo();

            Calendar startCal = stripTime(parsed);
            Calendar todayCal = stripTime(new Date());

            long diffDays = TimeUnit.MILLISECONDS.toDays(todayCal.getTimeInMillis() - startCal.getTimeInMillis());
            if (diffDays < 0) diffDays = 0;

            boolean possiblyDue = diffDays >= cycleDays;
            int rawDay = (int) diffDays + 1;
            int cycleDay = possiblyDue ? ((rawDay - 1) % cycleDays) + 1 : rawDay;
            int daysUntilNext = cycleDays - cycleDay;

            Calendar nextCal = (Calendar) startCal.clone();
            int cyclesElapsed = (int) (diffDays / cycleDays) + 1;
            nextCal.add(Calendar.DAY_OF_YEAR, cyclesElapsed * cycleDays);
            String nextFormatted = new SimpleDateFormat("MMM d", Locale.US).format(nextCal.getTime());

            String phaseKey = computePhaseKey(cycleDay, periodDays, cycleDays);
            String phaseDisplay;
            if (possiblyDue) {
                int overdue = (int) diffDays - cycleDays + 1;
                phaseDisplay = "Day " + rawDay + " (" + overdue + (overdue == 1 ? " day" : " days")
                        + " past expected cycle) • Update if period started";
            } else {
                phaseDisplay = formatPhaseShort(phaseKey) + " • Day " + cycleDay + " of " + cycleDays
                        + (daysUntilNext > 0 ? " (next ~" + nextFormatted + ")" : "");
            }

            return new CycleInfo(true, lastDateStr, periodDays, cycleDays, cycleDay,
                    daysUntilNext, possiblyDue, phaseKey, phaseDisplay,
                    homeTipForPhase(phaseKey), nextFormatted);
        } catch (Exception e) {
            return notTrackingInfo();
        }
    }

    public static String computePhaseKey(int cycleDay, int periodDays, int cycleLength) {
        if (cycleDay <= 0) return "not_tracking";
        int p = clamp(periodDays, 2, 10);
        int l = clamp(cycleLength, 21, 45);
        int ovStart = Math.max(p + 2, l - 16);
        int ovEnd = Math.min(l - 1, Math.max(ovStart + 2, l - 12));

        if (cycleDay <= p) {
            return "menstrual_period";
        } else if (cycleDay < ovStart) {
            return "follicular";
        } else if (cycleDay <= ovEnd) {
            return "ovulation";
        } else {
            return "luteal_pms";
        }
    }

    public static String buildPromptContext(AntaraDatabaseHelper.UserProfile profile) {
        CycleInfo info = computeCycleInfo(profile);
        if (!info.trackingEnabled || "not_tracking".equals(info.phaseKey)) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("User cycle context: ");
        if (info.cycleDay > 0) {
            sb.append("Currently Day ").append(info.cycleDay).append(" of her ")
              .append(info.cycleLengthDays).append("-day cycle (period lasts ~")
              .append(info.periodDurationDays).append(" days). ");
        }

        switch (info.phaseKey) {
            case "menstrual_period":
                sb.append("Phase: Menstrual / period days. Cramps, fatigue, headaches, and heightened emotional vulnerability are very common right now. Validate physical discomfort and emotions gently, suggest rest/warmth/slowing down, never sound dismissive of her feelings, and never give medical diagnoses.");
                break;
            case "luteal_pms":
                sb.append("Phase: Luteal / premenstrual (PMS) phase");
                if (info.daysUntilNextPeriod > 0) {
                    sb.append(", next period expected in ~").append(info.daysUntilNextPeriod).append(" days");
                }
                sb.append(". Hormonal drops in the luteal phase often heighten overwhelm, tearfulness, anxiety, or irritability. Meet her with extra warmth, validation, zero pressure, and soothing pacing without blaming everything solely on hormones.");
                break;
            case "ovulation":
                sb.append("Phase: Mid-cycle / ovulation phase. Emotional bandwidth can still fluctuate, so stay warm, attuned, and grounded.");
                break;
            case "follicular":
                sb.append("Phase: Follicular phase (post-period). Energy often lifts gradually, though emotional ups and downs are still normal—stay gentle and supportive.");
                break;
        }
        return sb.toString();
    }

    public static boolean mentionsCycle(String text) {
        if (text == null) return false;
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("period")
                || lower.contains("menstru")
                || lower.contains("cramp")
                || lower.contains("pms")
                || lower.contains("bleed")
                || lower.contains("bloat")
                || lower.contains("cycle")
                || lower.contains("spotting")
                || lower.contains("mood swing");
    }

    public static String daysAgoDate(int daysAgo) {
        Calendar cal = stripTime(new Date());
        cal.add(Calendar.DAY_OF_YEAR, -Math.max(0, daysAgo));
        return new SimpleDateFormat(DATE_PATTERN, Locale.US).format(cal.getTime());
    }

    public static void showCycleSetupDialog(final Activity activity,
                                            final long userId,
                                            final AntaraDatabaseHelper dbHelper,
                                            final Runnable onSaved) {
        if (activity == null || activity.isFinishing() || dbHelper == null) return;

        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        int initPeriod = (profile != null && profile.periodDurationDays >= 2) ? profile.periodDurationDays : 5;
        int initCycle = (profile != null && profile.cycleLengthDays >= 21) ? profile.cycleLengthDays : 28;
        boolean initTrack = profile != null && (profile.cycleTracking || !TextUtils.isEmpty(profile.lastPeriodDate));
        final String[] chosenDate = new String[]{
                (profile != null && !TextUtils.isEmpty(profile.lastPeriodDate))
                        ? profile.lastPeriodDate
                        : daysAgoDate(0)
        };

        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(activity, 20);
        container.setPadding(pad, dpToPx(activity, 12), pad, dpToPx(activity, 8));
        scroll.addView(container);

        final CheckBox cbEnable = new CheckBox(activity);
        cbEnable.setText("Track cycle & adapt chat support");
        cbEnable.setChecked(initTrack || (profile != null && !"not_tracking".equals(profile.menstrualPhase)));
        container.addView(cbEnable);

        final LinearLayout fieldsGroup = new LinearLayout(activity);
        fieldsGroup.setOrientation(LinearLayout.VERTICAL);
        container.addView(fieldsGroup);

        TextView lblDate = new TextView(activity);
        lblDate.setText("When did your last period start?");
        lblDate.setPadding(0, dpToPx(activity, 12), 0, dpToPx(activity, 6));
        fieldsGroup.addView(lblDate);

        final Button btnDate = new Button(activity);
        btnDate.setText(formatPrettyDate(chosenDate[0]));
        fieldsGroup.addView(btnDate);

        TextView lblPeriod = new TextView(activity);
        lblPeriod.setText("How many days does your period usually last?");
        lblPeriod.setPadding(0, dpToPx(activity, 12), 0, dpToPx(activity, 4));
        fieldsGroup.addView(lblPeriod);

        final Spinner spPeriod = new Spinner(activity);
        List<String> periodChoices = new ArrayList<>();
        int periodSelIdx = 3; // 5 days default
        for (int d = 2; d <= 10; d++) {
            periodChoices.add(d + " days");
            if (d == initPeriod) periodSelIdx = d - 2;
        }
        ArrayAdapter<String> pAdapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, periodChoices);
        pAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spPeriod.setAdapter(pAdapter);
        spPeriod.setSelection(periodSelIdx);
        fieldsGroup.addView(spPeriod);

        TextView lblCycle = new TextView(activity);
        lblCycle.setText("Usual full cycle length (start to next start)");
        lblCycle.setPadding(0, dpToPx(activity, 12), 0, dpToPx(activity, 4));
        fieldsGroup.addView(lblCycle);

        final Spinner spCycle = new Spinner(activity);
        List<String> cycleChoices = new ArrayList<>();
        int cycleSelIdx = 7; // 28 days default
        for (int c = 21; c <= 45; c++) {
            cycleChoices.add(c + " days");
            if (c == initCycle) cycleSelIdx = c - 21;
        }
        ArrayAdapter<String> cAdapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, cycleChoices);
        cAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCycle.setAdapter(cAdapter);
        spCycle.setSelection(cycleSelIdx);
        fieldsGroup.addView(spCycle);

        final TextView tvPreview = new TextView(activity);
        tvPreview.setPadding(0, dpToPx(activity, 12), 0, 0);
        fieldsGroup.addView(tvPreview);

        Runnable refreshPreview = () -> {
            boolean enabled = cbEnable.isChecked();
            fieldsGroup.setVisibility(enabled ? View.VISIBLE : View.GONE);
            if (enabled) {
                int pDays = spPeriod.getSelectedItemPosition() + 2;
                int cDays = spCycle.getSelectedItemPosition() + 21;
                AntaraDatabaseHelper.UserProfile temp = new AntaraDatabaseHelper.UserProfile(
                        userId, "", "", "", "", "", "", "not_tracking", 0,
                        true, chosenDate[0], pDays, cDays);
                CycleInfo preview = computeCycleInfo(temp);
                tvPreview.setText("Preview: " + preview.phaseDisplay);
            }
        };

        cbEnable.setOnCheckedChangeListener((buttonView, isChecked) -> refreshPreview.run());
        android.widget.AdapterView.OnItemSelectedListener spinListener = new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                refreshPreview.run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        };
        spPeriod.setOnItemSelectedListener(spinListener);
        spCycle.setOnItemSelectedListener(spinListener);

        btnDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                Date d = new SimpleDateFormat(DATE_PATTERN, Locale.US).parse(chosenDate[0]);
                if (d != null) cal.setTime(d);
            } catch (Exception ignored) {}

            DatePickerDialog dpd = new DatePickerDialog(
                    activity,
                    ThemeHelper.getDatePickerThemeRes(activity),
                    (view, year, month, dayOfMonth) -> {
                        Calendar picked = Calendar.getInstance();
                        picked.set(year, month, dayOfMonth);
                        chosenDate[0] = new SimpleDateFormat(DATE_PATTERN, Locale.US).format(picked.getTime());
                        btnDate.setText(formatPrettyDate(chosenDate[0]));
                        refreshPreview.run();
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            dpd.getDatePicker().setMaxDate(System.currentTimeMillis());
            dpd.show();
        });

        refreshPreview.run();

        new AlertDialog.Builder(activity)
                .setTitle("Cycle tracking")
                .setView(scroll)
                .setPositiveButton("Save", (dialog, which) -> {
                    boolean enabled = cbEnable.isChecked();
                    int pDays = spPeriod.getSelectedItemPosition() + 2;
                    int cDays = spCycle.getSelectedItemPosition() + 21;
                    String phase = "not_tracking";
                    if (enabled) {
                        AntaraDatabaseHelper.UserProfile temp = new AntaraDatabaseHelper.UserProfile(
                                userId, "", "", "", "", "", "", "not_tracking", 0,
                                true, chosenDate[0], pDays, cDays);
                        phase = computeCycleInfo(temp).phaseKey;
                    }
                    dbHelper.updateCycleSettings(userId, enabled, enabled ? chosenDate[0] : "", pDays, cDays, phase);
                    CloudSyncManager.syncUserNowAsync(activity, userId, null);
                    Toast.makeText(activity, enabled ? "Cycle tracking saved." : "Cycle tracking turned off.", Toast.LENGTH_SHORT).show();
                    if (onSaved != null) onSaved.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static String formatPrettyDate(String yyyyMmDd) {
        if (yyyyMmDd == null || yyyyMmDd.trim().isEmpty()) return "Pick start date";
        try {
            Date d = new SimpleDateFormat(DATE_PATTERN, Locale.US).parse(yyyyMmDd.trim());
            if (d != null) {
                return new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(d);
            }
        } catch (Exception ignored) {}
        return yyyyMmDd;
    }

    private static CycleInfo notTrackingInfo() {
        return new CycleInfo(false, "", 5, 28, 0, 0, false,
                "not_tracking", "Not tracking • Tap to set up",
                "Gentle cycle-aware emotional check-ins", "");
    }

    private static String formatPhaseShort(String phaseKey) {
        if ("menstrual_period".equals(phaseKey)) return "Menstrual / period phase";
        if ("follicular".equals(phaseKey)) return "Follicular phase";
        if ("ovulation".equals(phaseKey)) return "Ovulation phase";
        if ("luteal_pms".equals(phaseKey)) return "Luteal / PMS phase";
        return "Not tracking";
    }

    private static String formatLegacyPhase(String phaseKey) {
        if ("menstrual_period".equals(phaseKey)) return "Menstrual phase • Rest and care";
        if ("follicular".equals(phaseKey)) return "Follicular phase • Rising energy";
        if ("ovulation".equals(phaseKey)) return "Ovulation phase • Steady energy";
        if ("luteal_pms".equals(phaseKey)) return "Luteal / PMS phase • Extra gentleness";
        return "Not tracking • Optional";
    }

    private static String homeTipForPhase(String phaseKey) {
        if ("menstrual_period".equals(phaseKey)) {
            return "Period days can feel heavy or tiring. Be extra gentle with yourself today.";
        } else if ("luteal_pms".equals(phaseKey)) {
            return "Emotions can feel amplified in your luteal / PMS phase. Take things slowly.";
        } else if ("ovulation".equals(phaseKey)) {
            return "Mid-cycle phase. Gentle reflection whenever you need.";
        } else if ("follicular".equals(phaseKey)) {
            return "Follicular phase. Check in at your own pace.";
        }
        return "Tap to set last period date & length";
    }

    private static Calendar stripTime(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static int dpToPx(Activity activity, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, activity.getResources().getDisplayMetrics());
    }
}
