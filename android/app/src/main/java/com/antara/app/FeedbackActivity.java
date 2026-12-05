package com.antara.app;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudConfig;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.SessionManager;
import com.antara.app.utils.NetworkHelper;
import com.antara.app.utils.ThemeHelper;

public class FeedbackActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private TextView tvRatingDescription;
    private Spinner spnCategory;
    private RatingBar rbRating;
    private EditText etContent;
    private Button btnSubmit;

    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feedback);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        btnBack = findViewById(R.id.btn_feedback_back);
        tvRatingDescription = findViewById(R.id.tv_rating_description);
        spnCategory = findViewById(R.id.spn_feedback_category);
        rbRating = findViewById(R.id.rb_feedback_rating);
        etContent = findViewById(R.id.et_feedback_content);
        btnSubmit = findViewById(R.id.btn_feedback_submit);

        // Back button
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Category dropdown
        String[] categories = new String[]{
                "General experience",
                "Reflection prompts and flow",
                "Feature suggestion",
                "Safety and support options",
                "Bug or technical issue"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_spinner_selected, categories);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spnCategory.setAdapter(adapter);

        // Rating change updates description
        rbRating.setOnRatingBarChangeListener(new RatingBar.OnRatingBarChangeListener() {
            @Override
            public void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser) {
                int r = (int) rating;
                switch (r) {
                    case 1:
                        tvRatingDescription.setText("1 of 5 • Needs improvement");
                        break;
                    case 2:
                        tvRatingDescription.setText("2 of 5 • Somewhat helpful");
                        break;
                    case 3:
                        tvRatingDescription.setText("3 of 5 • Steady and helpful");
                        break;
                    case 4:
                        tvRatingDescription.setText("4 of 5 • Very helpful");
                        break;
                    case 5:
                    default:
                        tvRatingDescription.setText("5 of 5 • Very supportive");
                        break;
                }
            }
        });

        // Save button
        btnSubmit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String feedbackText = etContent.getText().toString().trim();
                if (feedbackText.isEmpty()) {
                    Toast.makeText(FeedbackActivity.this, "Please add a short note before saving.", Toast.LENGTH_SHORT).show();
                    return;
                }

                String category = spnCategory.getSelectedItem().toString();
                int rating = (int) rbRating.getRating();
                long userId = sessionManager.getUserId();

                final long feedbackId = dbHelper.saveFeedback(userId, category, rating, feedbackText);
                submitToCloud(feedbackId, category, rating, feedbackText);
            }
        });
    }

    private void submitToCloud(final long feedbackId, final String category, final int rating, final String feedbackText) {
        btnSubmit.setEnabled(false);
        btnSubmit.setText("Sending...");
        CloudSyncManager.submitFeedbackAsync(
                FeedbackActivity.this,
                feedbackId,
                sessionManager.getUserEmail(),
                sessionManager.getUserName(),
                category,
                rating,
                feedbackText,
                (sent, msg) -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("Send feedback");

                    if (sent) {
                        new AlertDialog.Builder(FeedbackActivity.this)
                                .setTitle("Feedback sent")
                                .setMessage("Thank you! Your feedback has been sent to the Antara team.")
                                .setPositiveButton("Done", (dialog, which) -> finish())
                                .setCancelable(false)
                                .show();
                        return;
                    }

                    boolean online = NetworkHelper.isOnline(FeedbackActivity.this);
                    String title = "Feedback saved locally";
                    String dialogMsg;
                    if (!online) {
                        dialogMsg = "You're currently offline. Your feedback is saved on this device and will automatically sync to the team once you're back online.";
                    } else if (!CloudConfig.isConfigured(FeedbackActivity.this)) {
                        dialogMsg = "Your feedback was saved on this device, but cloud sync isn't configured in this APK build yet (missing SUPABASE_URL / SUPABASE_ANON_KEY).";
                    } else {
                        dialogMsg = "Your feedback is saved on this device and queued to sync automatically.\n\nReason: " + msg;
                    }

                    AlertDialog.Builder builder = new AlertDialog.Builder(FeedbackActivity.this)
                            .setTitle(title)
                            .setMessage(dialogMsg)
                            .setPositiveButton("Done", (dialog, which) -> finish())
                            .setCancelable(false);
                    if (online && CloudConfig.isConfigured(FeedbackActivity.this)) {
                        builder.setNeutralButton("Retry", (dialog, which) ->
                                submitToCloud(feedbackId, category, rating, feedbackText));
                    }
                    builder.show();
                }
        );
    }
}
