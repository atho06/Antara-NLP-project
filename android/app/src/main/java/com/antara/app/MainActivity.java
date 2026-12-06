package com.antara.app;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.DraftSessionManager;
import com.antara.app.data.SessionManager;
import com.antara.app.models.SessionRecord;
import com.antara.app.utils.CycleTrackerHelper;
import com.antara.app.utils.NetworkHelper;
import com.antara.app.utils.SubscriptionHelper;
import com.antara.app.utils.ThemeHelper;
import com.antara.app.utils.TimeSyncHelper;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int NOTIF_PERMISSION_REQ = 102;

    private TextView tvGreetingTime, tvUserName;
    private Button btnSos, btnStartSession;
    private Spinner spnDuration, spnCategory;
    private LinearLayout navHome, navAnalytics, navHistory, navSettings;
    private SessionManager sessionManager;
    private AntaraDatabaseHelper dbHelper;

    // Session duration pills
    private TextView btnPill2Min, btnPill5Min, btnPill10Min, btnPillCustom;
    private int selectedDurationMins = 5;
    private boolean isCustomDurationSelected = false;

    // Resume session panel views
    private View cardResumeSession;
    private TextView tvResumeTimeAgo, tvResumeDetails;
    private Button btnResumeSession;

    // Weekly check-in views
    private View cardStreakDashboard;
    private TextView tvStreakTitle, tvStreakLevel, tvStreakSub;
    private TextView dotMon, dotTue, dotWed, dotThu, dotFri, dotSat, dotSun;

    // Cycle rhythm support views
    private View cardCycleSupport;
    private TextView tvCycleHomeTitle, tvCycleHomeTip;

    // Small insight views
    private TextView tvFactTitle, tvFactText;

    // Peer perspective views
    private TextView tvTestimonialQuote, tvTestimonialAuthor;

    // Feedback / community card views
    private View cardSupporterPreview;
    private Button btnSupporterLearn;
    private TextView tvHomePlanStatus;

    private TimeSyncHelper.Ticker timeTicker;
    private NetworkHelper.Monitor networkMonitor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);
        dbHelper = new AntaraDatabaseHelper(this);

        tvGreetingTime = findViewById(R.id.tv_greeting_time);
        tvUserName = findViewById(R.id.tv_user_name);
        btnSos = findViewById(R.id.btn_sos_header);
        btnStartSession = findViewById(R.id.btn_start_session);
        spnDuration = findViewById(R.id.spn_duration);
        spnCategory = findViewById(R.id.spn_category);
        navHome = findViewById(R.id.nav_home);
        navAnalytics = findViewById(R.id.nav_analytics);
        navHistory = findViewById(R.id.nav_history);
        navSettings = findViewById(R.id.nav_settings);

        btnPill2Min = findViewById(R.id.btn_pill_2min);
        btnPill5Min = findViewById(R.id.btn_pill_5min);
        btnPill10Min = findViewById(R.id.btn_pill_10min);
        btnPillCustom = findViewById(R.id.btn_pill_custom);

        cardResumeSession = findViewById(R.id.card_resume_session);
        tvResumeTimeAgo = findViewById(R.id.tv_resume_time_ago);
        tvResumeDetails = findViewById(R.id.tv_resume_details);
        btnResumeSession = findViewById(R.id.btn_resume_session);

        cardStreakDashboard = findViewById(R.id.card_streak_dashboard);
        tvStreakTitle = findViewById(R.id.tv_streak_title);
        tvStreakLevel = findViewById(R.id.tv_streak_level);
        tvStreakSub = findViewById(R.id.tv_streak_sub);
        dotMon = findViewById(R.id.dot_mon);
        dotTue = findViewById(R.id.dot_tue);
        dotWed = findViewById(R.id.dot_wed);
        dotThu = findViewById(R.id.dot_thu);
        dotFri = findViewById(R.id.dot_fri);
        dotSat = findViewById(R.id.dot_sat);
        dotSun = findViewById(R.id.dot_sun);

        cardCycleSupport = findViewById(R.id.card_cycle_support);
        tvCycleHomeTitle = findViewById(R.id.tv_cycle_home_title);
        tvCycleHomeTip = findViewById(R.id.tv_cycle_home_tip);

        tvFactTitle = findViewById(R.id.tv_fact_title);
        tvFactText = findViewById(R.id.tv_fact_text);
        tvTestimonialQuote = findViewById(R.id.tv_testimonial_quote);
        tvTestimonialAuthor = findViewById(R.id.tv_testimonial_author);

        cardSupporterPreview = findViewById(R.id.card_supporter_preview);
        btnSupporterLearn = findViewById(R.id.btn_supporter_learn);
        tvHomePlanStatus = findViewById(R.id.tv_home_plan_status);
        if (tvHomePlanStatus != null) {
            tvHomePlanStatus.setOnClickListener(v ->
                    startActivity(new Intent(MainActivity.this, SubscriptionActivity.class)));
        }

        refreshRealTimeHeader();

        // Duration pill selection setup
        setupDurationPills();

        // Topic categories
        String[] categories = new String[]{
                "Daily routine",
                "Stress and overwhelm",
                "Low energy or sadness",
                "Cycle & hormonal mood",
                "Relationships",
                "General reflection"
        };
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, R.layout.item_spinner_selected, categories);
        catAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spnCategory.setAdapter(catAdapter);

        // Start Reflection Button
        btnStartSession.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int durationMins = selectedDurationMins;

                String categoryKey = "daily_routine";
                int catPos = spnCategory.getSelectedItemPosition();
                if (catPos == 0) categoryKey = "daily_routine";
                else if (catPos == 1) categoryKey = "stress";
                else if (catPos == 2) categoryKey = "sadness";
                else if (catPos == 3) categoryKey = "cycle_mood";
                else if (catPos == 4) categoryKey = "relationships";
                else if (catPos == 5) categoryKey = "general";

                AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(sessionManager.getUserId());
                if (!SubscriptionHelper.canStartReflection(profile)) {
                    Intent subIntent = new Intent(MainActivity.this, SubscriptionActivity.class);
                    subIntent.putExtra(SubscriptionActivity.EXTRA_FROM_LIMIT_GATE, true);
                    subIntent.putExtra(SubscriptionActivity.EXTRA_LAUNCH_CHAT_AFTER, true);
                    subIntent.putExtra(SubscriptionActivity.EXTRA_CHAT_DURATION, durationMins);
                    subIntent.putExtra(SubscriptionActivity.EXTRA_CHAT_CATEGORY, categoryKey);
                    startActivity(subIntent);
                    overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
                    return;
                }

                Intent intent = new Intent(MainActivity.this, ChatActivity.class);
                intent.putExtra("duration_minutes", durationMins);
                intent.putExtra("category", categoryKey);
                startActivity(intent);
                overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            }
        });

        // Resume Incomplete Session Button
        if (btnResumeSession != null) {
            btnResumeSession.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, ChatActivity.class);
                    intent.putExtra("is_resume", true);
                    startActivity(intent);
                    overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
                }
            });
        }

        // Support Pill -> launches HumanSupportActivity (Screen 07)
        btnSos.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, HumanSupportActivity.class));
            }
        });

        // Bottom Navigation
        if (navAnalytics != null) {
            navAnalytics.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, AnalyticsActivity.class));
                }
            });
        }

        if (navHistory != null) {
            navHistory.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, HistoryActivity.class));
                }
            });
        }

        if (navSettings != null) {
            navSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                }
            });
        }

        if (cardCycleSupport != null) {
            cardCycleSupport.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    CycleTrackerHelper.showCycleSetupDialog(
                            MainActivity.this,
                            sessionManager.getUserId(),
                            dbHelper,
                            () -> setupDashboardComponents()
                    );
                }
            });
        }

        if (btnSupporterLearn != null) {
            btnSupporterLearn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, FeedbackActivity.class));
                }
            });
        }

        setupDashboardComponents();
        startGentleAnimations();

        timeTicker = new TimeSyncHelper.Ticker(this, () -> {
            if (isFinishing() || isDestroyed()) return;
            refreshRealTimeHeader();
            checkActiveDraft();
            setupDashboardComponents();
        });
        networkMonitor = new NetworkHelper.Monitor(this, new NetworkHelper.Listener() {
            @Override
            public void onConnectionLost() {}

            @Override
            public void onConnectionRestored() {
                syncInRealTime();
            }
        });

        // Request POST_NOTIFICATIONS permission on Android 13+ if needed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIF_PERMISSION_REQ);
            }
        }
    }

    private void setupDurationPills() {
        if (btnPill2Min == null || btnPill5Min == null || btnPill10Min == null) return;

        View.OnClickListener pillListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (v.getId() == R.id.btn_pill_2min) {
                    isCustomDurationSelected = false;
                    selectedDurationMins = 2;
                    if (btnPillCustom != null) btnPillCustom.setText("Custom");
                    updatePillStates();
                } else if (v.getId() == R.id.btn_pill_5min) {
                    isCustomDurationSelected = false;
                    selectedDurationMins = 5;
                    if (btnPillCustom != null) btnPillCustom.setText("Custom");
                    updatePillStates();
                } else if (v.getId() == R.id.btn_pill_10min) {
                    isCustomDurationSelected = false;
                    selectedDurationMins = 10;
                    if (btnPillCustom != null) btnPillCustom.setText("Custom");
                    updatePillStates();
                } else if (v.getId() == R.id.btn_pill_custom) {
                    showCustomDurationDialog();
                }
            }
        };

        btnPill2Min.setOnClickListener(pillListener);
        btnPill5Min.setOnClickListener(pillListener);
        btnPill10Min.setOnClickListener(pillListener);
        if (btnPillCustom != null) btnPillCustom.setOnClickListener(pillListener);

        updatePillStates();
    }

    private void showCustomDurationDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP, 20, getResources().getDisplayMetrics());
        layout.setPadding(pad, pad / 2, pad, 0);

        final android.widget.EditText etMinutes = new android.widget.EditText(this);
        etMinutes.setHint("Minutes (1 to 120)");
        etMinutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMinutes.setSingleLine(true);
        if (isCustomDurationSelected && selectedDurationMins > 0) {
            etMinutes.setText(String.valueOf(selectedDurationMins));
        } else {
            etMinutes.setText("15");
        }
        etMinutes.setSelection(etMinutes.getText().length());
        layout.addView(etMinutes);

        new AlertDialog.Builder(this)
                .setTitle("Custom session length")
                .setMessage("Choose how many minutes you'd like for this reflection (1–120 min), or choose Open for no timer.")
                .setView(layout)
                .setPositiveButton("Set length", (dialog, which) -> {
                    String raw = etMinutes.getText().toString().trim();
                    try {
                        int mins = Integer.parseInt(raw);
                        if (mins < 1 || mins > 120) {
                            Toast.makeText(MainActivity.this, "Please enter between 1 and 120 minutes.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        selectedDurationMins = mins;
                        isCustomDurationSelected = true;
                        if (btnPillCustom != null) btnPillCustom.setText(mins + " min");
                        updatePillStates();
                    } catch (NumberFormatException e) {
                        Toast.makeText(MainActivity.this, "Please enter a valid number of minutes.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Open (no timer)", (dialog, which) -> {
                    selectedDurationMins = 0;
                    isCustomDurationSelected = true;
                    if (btnPillCustom != null) btnPillCustom.setText("Open");
                    updatePillStates();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updatePillStates() {
        if (btnPill2Min == null) return;
        btnPill2Min.setBackgroundResource(!isCustomDurationSelected && selectedDurationMins == 2 ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
        btnPill5Min.setBackgroundResource(!isCustomDurationSelected && selectedDurationMins == 5 ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
        btnPill10Min.setBackgroundResource(!isCustomDurationSelected && selectedDurationMins == 10 ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
        if (btnPillCustom != null) {
            btnPillCustom.setBackgroundResource(isCustomDurationSelected ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (timeTicker != null) timeTicker.start();
        if (networkMonitor != null) networkMonitor.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (timeTicker != null) timeTicker.stop();
        if (networkMonitor != null) networkMonitor.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshRealTimeHeader();
        checkActiveDraft();
        setupDashboardComponents();
        startGentleAnimations();
        syncInRealTime();
    }

    private void refreshRealTimeHeader() {
        if (tvGreetingTime != null) {
            tvGreetingTime.setText(TimeSyncHelper.formatHomeDateAndTime());
        }
        if (tvUserName != null) {
            tvUserName.setText(TimeSyncHelper.formatTimeOfDayGreeting(sessionManager.getUserName()));
        }
    }

    private void syncInRealTime() {
        long userId = sessionManager.getUserId();
        if (!NetworkHelper.isOnline(this)) return;
        CloudSyncManager.registerInstallAsync(this);
        if (userId <= 0) return;
        CloudSyncManager.syncBidirectionalAsync(this, userId, (ok, msg) -> {
            if (ok && !isFinishing() && !isDestroyed()) {
                setupDashboardComponents();
            }
        });
    }

    private void setupDashboardComponents() {
        long userId = sessionManager.getUserId();

        // Gentle check-in streak
        int streak = dbHelper.getUserStreak(userId);
        if (tvStreakTitle != null) {
            if (streak == 0) {
                tvStreakTitle.setText("Start your streak today");
            } else if (streak == 1) {
                tvStreakTitle.setText("1 day of showing up");
            } else {
                tvStreakTitle.setText(streak + " days of showing up");
            }
        }
        if (tvStreakSub != null) {
            tvStreakSub.setText("Your pace is the right pace.");
        }

        // Highlight today's weekday circle
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        highlightDot(dotSun, dayOfWeek == Calendar.SUNDAY);
        highlightDot(dotMon, dayOfWeek == Calendar.MONDAY);
        highlightDot(dotTue, dayOfWeek == Calendar.TUESDAY);
        highlightDot(dotWed, dayOfWeek == Calendar.WEDNESDAY);
        highlightDot(dotThu, dayOfWeek == Calendar.THURSDAY);
        highlightDot(dotFri, dayOfWeek == Calendar.FRIDAY);
        highlightDot(dotSat, dayOfWeek == Calendar.SATURDAY);

        // Cycle rhythm and music
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        if (tvHomePlanStatus != null) {
            tvHomePlanStatus.setText(SubscriptionHelper.getPlanStatusSummary(profile) + " • View plans");
        }
        CycleTrackerHelper.CycleInfo cycleInfo = CycleTrackerHelper.computeCycleInfo(profile);
        if (cycleInfo.trackingEnabled && !"not_tracking".equals(cycleInfo.phaseKey)) {
            if (tvCycleHomeTitle != null) {
                tvCycleHomeTitle.setText(cycleInfo.cycleDay > 0
                        ? "Cycle Day " + cycleInfo.cycleDay + " of " + cycleInfo.cycleLengthDays
                        : "Moving with your cycle");
            }
            if (tvCycleHomeTip != null) {
                tvCycleHomeTip.setText(cycleInfo.homeTip + " (Tap to update cycle)");
            }
        } else {
            if (tvCycleHomeTitle != null) {
                tvCycleHomeTitle.setText("Track your cycle softly");
            }
            if (tvCycleHomeTip != null) {
                tvCycleHomeTip.setText("Tap to set last period date & length for cycle-aware support");
            }
        }
    }

    private void highlightDot(TextView dot, boolean isToday) {
        if (dot == null) return;
        if (isToday) {
            dot.setBackgroundResource(R.drawable.bg_day_circle_today);
            dot.setTextColor(ContextCompat.getColor(this, R.color.on_primary));
        } else {
            dot.setBackgroundResource(R.drawable.bg_day_circle);
            dot.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void startGentleAnimations() {
        View focusMotif = findViewById(R.id.main_focus_motif);
        if (focusMotif != null) {
            android.animation.ObjectAnimator sx = android.animation.ObjectAnimator.ofFloat(focusMotif, View.SCALE_X, 0.94f, 1.06f);
            sx.setDuration(1800);
            sx.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            sx.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            android.animation.ObjectAnimator sy = android.animation.ObjectAnimator.ofFloat(focusMotif, View.SCALE_Y, 0.94f, 1.06f);
            sy.setDuration(1800);
            sy.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            sy.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            android.animation.AnimatorSet set = new android.animation.AnimatorSet();
            set.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            set.playTogether(sx, sy);
            set.start();
        }
        View[] cards = new View[]{cardStreakDashboard, cardCycleSupport};
        for (int i = 0; i < cards.length; i++) {
            View c = cards[i];
            if (c != null) {
                c.setAlpha(0f);
                c.setTranslationY(24f);
                c.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(i * 80L)
                        .setDuration(320)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator())
                        .start();
            }
        }
    }

    private void checkActiveDraft() {
        long userId = sessionManager.getUserId();
        if (DraftSessionManager.hasActiveDraft(this, userId)) {
            long leftTimestamp = DraftSessionManager.getDraftLeftTimestamp(this, userId);
            DraftSessionManager.DraftSession draft = DraftSessionManager.getDraft(this, userId);
            if (draft != null && cardResumeSession != null) {
                cardResumeSession.setVisibility(View.VISIBLE);
                if (tvResumeTimeAgo != null) {
                    tvResumeTimeAgo.setText(TimeSyncHelper.formatRelativePausedAgo(leftTimestamp));
                }
                if (tvResumeDetails != null) {
                    tvResumeDetails.setText("You stepped away from your " + draft.category.replace('_', ' ')
                            + " reflection. You can pick up where you left off whenever you're ready.");
                }
                return;
            }
        }
        if (cardResumeSession != null) {
            cardResumeSession.setVisibility(View.GONE);
        }
    }
}
