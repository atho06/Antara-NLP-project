package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.utils.ThemeHelper;

import java.util.Locale;

public class SessionSummaryActivity extends AppCompatActivity {

    private TextView tvDuration, tvAnswers, tvEmotion, tvSummaryText;
    private Button btnHome, btnJournal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_summary);

        tvDuration = findViewById(R.id.tv_sum_duration);
        tvAnswers = findViewById(R.id.tv_sum_answers);
        tvEmotion = findViewById(R.id.tv_sum_emotion);
        tvSummaryText = findViewById(R.id.tv_sum_text);
        btnHome = findViewById(R.id.btn_sum_home);
        btnJournal = findViewById(R.id.btn_sum_journal);

        int duration = getIntent().getIntExtra("duration_minutes", 5);
        int answers = getIntent().getIntExtra("reflections_count", 1);
        String emotion = getIntent().getStringExtra("dominant_emotion");
        if (emotion == null) emotion = "calm_grounded";
        String summary = getIntent().getStringExtra("summary_text");
        if (summary == null || summary.trim().isEmpty()) {
            summary = "Today, you took a quiet moment to check in. Your words felt calm and grounded. Thank you for showing up, just as you are.";
        }

        tvDuration.setText(duration + " min");
        tvAnswers.setText(String.valueOf(Math.max(1, answers)));

        String rawEmotion = emotion.toLowerCase(Locale.ROOT);
        String displayEmotion;
        if (rawEmotion.contains("joy") || rawEmotion.contains("humor") || rawEmotion.contains("laugh")) {
            displayEmotion = "Joy and lightness";
        } else if (rawEmotion.contains("sad") || rawEmotion.contains("low") || rawEmotion.contains("tender")) {
            displayEmotion = "Tender or low";
        } else if (rawEmotion.contains("stress") || rawEmotion.contains("anxi") || rawEmotion.contains("overwhelm")) {
            displayEmotion = "Stress & overwhelm";
        } else if (rawEmotion.contains("anger") || rawEmotion.contains("frustrat")) {
            displayEmotion = "Releasing tension";
        } else {
            displayEmotion = "Calm and grounded";
        }
        tvEmotion.setText(displayEmotion);
        tvSummaryText.setText(summary);

        btnHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SessionSummaryActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });

        if (btnJournal != null) {
            btnJournal.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(SessionSummaryActivity.this, HistoryActivity.class);
                    startActivity(intent);
                    finish();
                }
            });
        }
    }
}
