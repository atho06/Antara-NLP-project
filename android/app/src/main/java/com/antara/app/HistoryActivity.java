package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.antara.app.adapters.HistoryAdapter;
import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.SessionManager;
import com.antara.app.models.ChatMessage;
import com.antara.app.models.SessionRecord;
import com.antara.app.utils.NetworkHelper;
import com.antara.app.utils.ThemeHelper;
import com.antara.app.utils.TimeSyncHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView rvHistory;
    private LinearLayout layoutEmpty;
    private ImageButton btnBack;
    private TextView btnAll, btnCalm, btnReflective;
    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private List<SessionRecord> allRecords = new ArrayList<>();
    private int currentFilterMode = 0;
    private TimeSyncHelper.Ticker timeTicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        btnBack = findViewById(R.id.btn_history_back);
        rvHistory = findViewById(R.id.rv_history);
        layoutEmpty = findViewById(R.id.layout_history_empty);
        btnAll = findViewById(R.id.btn_journal_all);
        btnCalm = findViewById(R.id.btn_journal_calm);
        btnReflective = findViewById(R.id.btn_journal_reflective);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        rvHistory.setLayoutManager(new LinearLayoutManager(this));

        long userId = sessionManager.getUserId();
        allRecords = dbHelper.getUserSessions(userId);

        if (btnAll != null) btnAll.setOnClickListener(v -> applyFilter(0));
        if (btnCalm != null) btnCalm.setOnClickListener(v -> applyFilter(1));
        if (btnReflective != null) btnReflective.setOnClickListener(v -> applyFilter(2));

        setupBottomNav();
        applyFilter(0);

        timeTicker = new TimeSyncHelper.Ticker(this, () -> {
            if (!isFinishing() && !isDestroyed()) {
                applyFilter(currentFilterMode);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (timeTicker != null) timeTicker.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (timeTicker != null) timeTicker.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        long userId = sessionManager.getUserId();
        allRecords = dbHelper.getUserSessions(userId);
        applyFilter(currentFilterMode);
        if (userId > 0 && NetworkHelper.isOnline(this)) {
            CloudSyncManager.syncBidirectionalAsync(this, userId, (ok, msg) -> {
                if (ok && !isFinishing() && !isDestroyed()) {
                    allRecords = dbHelper.getUserSessions(userId);
                    applyFilter(currentFilterMode);
                }
            });
        }
    }

    private void setupBottomNav() {
        View navHome = findViewById(R.id.nav_home);
        View navAnalytics = findViewById(R.id.nav_analytics);
        View navSettings = findViewById(R.id.nav_settings);

        if (navHome != null) {
            navHome.setOnClickListener(v -> {
                Intent i = new Intent(HistoryActivity.this, MainActivity.class);
                i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            });
        }
        if (navAnalytics != null) {
            navAnalytics.setOnClickListener(v -> {
                startActivity(new Intent(HistoryActivity.this, AnalyticsActivity.class));
                finish();
            });
        }
        if (navSettings != null) {
            navSettings.setOnClickListener(v -> {
                startActivity(new Intent(HistoryActivity.this, SettingsActivity.class));
                finish();
            });
        }
    }

    private void applyFilter(int mode) {
        currentFilterMode = mode;
        styleChip(btnAll, mode == 0);
        styleChip(btnCalm, mode == 1);
        styleChip(btnReflective, mode == 2);

        List<SessionRecord> filtered = new ArrayList<>();
        for (SessionRecord r : allRecords) {
            if (mode == 0) {
                filtered.add(r);
            } else {
                String combined = ((r.getDominantEmotion() != null ? r.getDominantEmotion() : "")
                        + " " + (r.getEmotionsLog() != null ? r.getEmotionsLog() : "")).toLowerCase(Locale.ROOT);
                if (mode == 1 && (combined.contains("calm") || combined.contains("joy"))) {
                    filtered.add(r);
                } else if (mode == 2 && !combined.contains("calm") && !combined.contains("joy")) {
                    filtered.add(r);
                }
            }
        }

        if (filtered.isEmpty()) {
            layoutEmpty.setVisibility(View.VISIBLE);
            rvHistory.setVisibility(View.GONE);
        } else {
            layoutEmpty.setVisibility(View.GONE);
            rvHistory.setVisibility(View.VISIBLE);
            HistoryAdapter adapter = new HistoryAdapter(filtered, this::showSessionTranscriptDialog);
            rvHistory.setAdapter(adapter);
        }
    }

    private void styleChip(TextView chip, boolean selected) {
        if (chip == null) return;
        chip.setBackgroundResource(selected ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
        chip.setTextColor(ContextCompat.getColor(this, selected ? R.color.primary : R.color.text_secondary));
    }

    private void showSessionTranscriptDialog(SessionRecord session) {
        List<ChatMessage> messages = dbHelper.getSessionMessages(session.getId());
        StringBuilder sb = new StringBuilder();
        sb.append(session.getCompletedAt()).append(" • ").append(session.getDurationMinutes()).append(" min\n\n");
        if (messages.isEmpty()) {
            sb.append(session.getSummary());
        } else {
            for (ChatMessage m : messages) {
                sb.append(m.isUser() ? "You: " : "Antara: ");
                sb.append(m.getText()).append("\n\n");
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Saved reflection")
                .setMessage(sb.toString().trim())
                .setPositiveButton("Close", null)
                .show();
    }
}
