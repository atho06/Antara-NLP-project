package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.SessionManager;
import com.antara.app.utils.SubscriptionHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.ArrayList;
import java.util.List;

public class SubscriptionActivity extends AppCompatActivity {

    public static final String EXTRA_FROM_LIMIT_GATE = "from_limit_gate";
    public static final String EXTRA_LAUNCH_CHAT_AFTER = "launch_chat_after";
    public static final String EXTRA_CHAT_DURATION = "duration_minutes";
    public static final String EXTRA_CHAT_CATEGORY = "category";

    private static class PlanCardRefs {
        final String key;
        final LinearLayout card;
        final View radio;
        final TextView tvBadge;

        PlanCardRefs(String key, LinearLayout card, View radio, TextView tvBadge) {
            this.key = key;
            this.card = card;
            this.radio = radio;
            this.tvBadge = tvBadge;
        }
    }

    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private AntaraDatabaseHelper.UserProfile userProfile;

    private TextView tvTitle, tvSubtitle, tvCurrentStatus;
    private LinearLayout containerPlans;
    private Button btnContinue;

    private final List<PlanCardRefs> planCardRefs = new ArrayList<>();
    private String selectedPlanKey = SubscriptionHelper.PLAN_MONTHLY;
    private boolean fromLimitGate = false;
    private boolean launchChatAfter = false;
    private int pendingChatDuration = 5;
    private String pendingChatCategory = "daily_routine";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subscription);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        fromLimitGate = getIntent().getBooleanExtra(EXTRA_FROM_LIMIT_GATE, false);
        launchChatAfter = getIntent().getBooleanExtra(EXTRA_LAUNCH_CHAT_AFTER, false);
        pendingChatDuration = getIntent().getIntExtra(EXTRA_CHAT_DURATION, 5);
        pendingChatCategory = getIntent().getStringExtra(EXTRA_CHAT_CATEGORY);
        if (pendingChatCategory == null) pendingChatCategory = "daily_routine";

        ImageButton btnBack = findViewById(R.id.btn_sub_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        tvTitle = findViewById(R.id.tv_sub_title);
        tvSubtitle = findViewById(R.id.tv_sub_subtitle);
        tvCurrentStatus = findViewById(R.id.tv_sub_current_status);
        containerPlans = findViewById(R.id.container_sub_plans);
        btnContinue = findViewById(R.id.btn_sub_continue);

        if (fromLimitGate) {
            tvTitle.setText("Unlock more reflections");
            tvSubtitle.setText("You've completed your 5 free trial sessions. Upgrade to Monthly or Yearly Care to continue talking with Antara.");
        }

        refreshProfileAndCards();

        btnContinue.setOnClickListener(v -> handlePlanAction());
    }

    private void refreshProfileAndCards() {
        userProfile = dbHelper.getUserProfile(sessionManager.getUserId());
        if (tvCurrentStatus != null) {
            tvCurrentStatus.setText(SubscriptionHelper.getPlanStatusSummary(userProfile));
        }

        boolean hasActivePaid = SubscriptionHelper.hasActivePaidPlan(userProfile);
        boolean canTrial = SubscriptionHelper.canStartReflection(userProfile);
        if (hasActivePaid && userProfile != null) {
            selectedPlanKey = userProfile.subscriptionPlan;
        } else if (!fromLimitGate && canTrial) {
            selectedPlanKey = SubscriptionHelper.PLAN_FREE_TRIAL;
        } else {
            selectedPlanKey = SubscriptionHelper.PLAN_MONTHLY;
        }

        buildPlanCards();
        updateSelectionUi();
    }

    private void buildPlanCards() {
        containerPlans.removeAllViews();
        planCardRefs.clear();

        List<SubscriptionHelper.PlanOption> plans = SubscriptionHelper.getAllPlans();
        int remainingTrials = SubscriptionHelper.getRemainingTrials(userProfile);
        boolean hasActivePaid = SubscriptionHelper.hasActivePaidPlan(userProfile);

        for (int i = 0; i < plans.size(); i++) {
            final SubscriptionHelper.PlanOption plan = plans.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = dpToPx(18);
            card.setPadding(pad, pad, pad, pad);
            card.setClickable(true);
            card.setFocusable(true);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.topMargin = dpToPx(i == 0 ? 4 : 12);
            card.setLayoutParams(cardLp);

            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            View radio = new View(this);
            radio.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(22), dpToPx(22)));
            headerRow.addView(radio);

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            titleLp.setMarginStart(dpToPx(12));
            titleCol.setLayoutParams(titleLp);

            TextView tvName = new TextView(this);
            tvName.setText(plan.title);
            tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            tvName.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_bold));
            tvName.setTextColor(resolveAttrColor(R.attr.antaraTextPrimary));
            titleCol.addView(tvName);

            TextView tvPrice = new TextView(this);
            tvPrice.setText(plan.priceLabel);
            tvPrice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvPrice.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_extrabold));
            tvPrice.setTextColor(resolveAttrColor(R.attr.antaraPrimary));
            titleCol.addView(tvPrice);

            headerRow.addView(titleCol);

            TextView tvBadge = new TextView(this);
            String badgeText = plan.badge;
            if (SubscriptionHelper.PLAN_FREE_TRIAL.equals(plan.key)) {
                badgeText = remainingTrials > 0
                        ? (remainingTrials + " / " + SubscriptionHelper.FREE_TRIAL_LIMIT + " left")
                        : "5 / 5 used";
            } else if (hasActivePaid && userProfile != null && plan.key.equals(userProfile.subscriptionPlan)) {
                badgeText = "Active";
            }
            tvBadge.setText(badgeText);
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvBadge.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_bold));
            tvBadge.setTextColor(resolveAttrColor(R.attr.antaraPrimary));
            headerRow.addView(tvBadge);

            card.addView(headerRow);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(plan.description);
            tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvDesc.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_regular));
            tvDesc.setTextColor(resolveAttrColor(R.attr.antaraTextSecondary));
            LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            descLp.topMargin = dpToPx(8);
            tvDesc.setLayoutParams(descLp);
            card.addView(tvDesc);

            card.setOnClickListener(v -> {
                if (SubscriptionHelper.PLAN_FREE_TRIAL.equals(plan.key) && remainingTrials <= 0 && !hasActivePaid) {
                    Toast.makeText(SubscriptionActivity.this,
                            "All 5 free trials are used. Select Monthly (₹100/mo) or Yearly (₹800/yr) to continue.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                selectedPlanKey = plan.key;
                updateSelectionUi();
            });

            containerPlans.addView(card);
            planCardRefs.add(new PlanCardRefs(plan.key, card, radio, tvBadge));
        }
    }

    private void updateSelectionUi() {
        for (PlanCardRefs refs : planCardRefs) {
            boolean selected = refs.key.equals(selectedPlanKey);
            refs.card.setBackgroundResource(selected ? R.drawable.bg_panel_sage : R.drawable.bg_card);
            refs.radio.setBackgroundResource(selected
                    ? R.drawable.bg_theme_radio_selected
                    : R.drawable.bg_theme_radio_unselected);
        }

        if (SubscriptionHelper.PLAN_FREE_TRIAL.equals(selectedPlanKey)) {
            int left = SubscriptionHelper.getRemainingTrials(userProfile);
            if (SubscriptionHelper.hasActivePaidPlan(userProfile)) {
                btnContinue.setText("Keep current paid plan");
            } else if (left > 0) {
                btnContinue.setText("Continue with Free Trial (" + left + " left)");
            } else {
                btnContinue.setText("Select a plan to upgrade");
            }
        } else if (SubscriptionHelper.PLAN_MONTHLY.equals(selectedPlanKey)) {
            boolean alreadyActive = SubscriptionHelper.hasActivePaidPlan(userProfile)
                    && userProfile != null && SubscriptionHelper.PLAN_MONTHLY.equals(userProfile.subscriptionPlan);
            btnContinue.setText(alreadyActive ? "Extend Monthly Care (+30 days • ₹100)" : "Upgrade to Monthly Care — ₹100/mo");
        } else {
            boolean alreadyActive = SubscriptionHelper.hasActivePaidPlan(userProfile)
                    && userProfile != null && SubscriptionHelper.PLAN_YEARLY.equals(userProfile.subscriptionPlan);
            btnContinue.setText(alreadyActive ? "Extend Yearly Care (+1 year • ₹800)" : "Upgrade to Yearly Care — ₹800/yr");
        }
    }

    private void handlePlanAction() {
        if (SubscriptionHelper.PLAN_FREE_TRIAL.equals(selectedPlanKey)) {
            if (SubscriptionHelper.canStartReflection(userProfile)) {
                proceedAfterPlanReady();
            } else {
                selectedPlanKey = SubscriptionHelper.PLAN_MONTHLY;
                updateSelectionUi();
                Toast.makeText(this, "Choose Monthly Care or Yearly Care to unlock unlimited reflections.", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        showCheckoutPreviewDialog(SubscriptionHelper.findPlan(selectedPlanKey));
    }

    private void showCheckoutPreviewDialog(final SubscriptionHelper.PlanOption plan) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, dpToPx(12), pad, dpToPx(8));

        TextView tvSummary = new TextView(this);
        tvSummary.setText(plan.title + " • " + plan.priceLabel + "\n" + plan.description);
        tvSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvSummary.setTextColor(resolveAttrColor(R.attr.antaraTextPrimary));
        container.addView(tvSummary);

        TextView tvMethodLabel = new TextView(this);
        tvMethodLabel.setText("Payment method");
        tvMethodLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvMethodLabel.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_bold));
        tvMethodLabel.setTextColor(resolveAttrColor(R.attr.antaraTextSecondary));
        LinearLayout.LayoutParams mlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlLp.topMargin = dpToPx(14);
        tvMethodLabel.setLayoutParams(mlLp);
        container.addView(tvMethodLabel);

        final RadioGroup rgMethod = new RadioGroup(this);
        rgMethod.setOrientation(RadioGroup.VERTICAL);
        RadioButton rbUpi = new RadioButton(this);
        rbUpi.setText("UPI (GPay / PhonePe / Paytm)");
        rbUpi.setTextColor(resolveAttrColor(R.attr.antaraTextPrimary));
        rbUpi.setChecked(true);
        RadioButton rbCard = new RadioButton(this);
        rbCard.setText("Debit / Credit Card");
        rbCard.setTextColor(resolveAttrColor(R.attr.antaraTextPrimary));
        rgMethod.addView(rbUpi);
        rgMethod.addView(rbCard);
        container.addView(rgMethod);

        TextView tvNote = new TextView(this);
        tvNote.setText("In-app checkout preview: activates " + plan.title + " immediately with real "
                + (SubscriptionHelper.PLAN_YEARLY.equals(plan.key) ? "365-day" : "30-day")
                + " expiry tracking.");
        tvNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvNote.setTextColor(resolveAttrColor(R.attr.antaraTextMuted));
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dpToPx(10);
        tvNote.setLayoutParams(noteLp);
        container.addView(tvNote);

        new AlertDialog.Builder(this)
                .setTitle("Checkout Preview — ₹" + plan.amountInr)
                .setView(container)
                .setPositiveButton("Pay ₹" + plan.amountInr + " & Activate", (d, which) -> activatePlan(plan))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void activatePlan(SubscriptionHelper.PlanOption plan) {
        long userId = sessionManager.getUserId();
        long expiresAt = SubscriptionHelper.computeExpiryTimestamp(plan.key);
        if (userId > 0) {
            dbHelper.updateSubscription(userId, plan.key, expiresAt);
        }
        Toast.makeText(this, plan.title + " activated! Unlimited reflections unlocked.", Toast.LENGTH_LONG).show();
        refreshProfileAndCards();
        if (launchChatAfter) {
            proceedAfterPlanReady();
        } else {
            setResult(RESULT_OK);
        }
    }

    private void proceedAfterPlanReady() {
        setResult(RESULT_OK);
        if (launchChatAfter) {
            Intent intent = new Intent(SubscriptionActivity.this, ChatActivity.class);
            intent.putExtra("duration_minutes", pendingChatDuration);
            intent.putExtra("category", pendingChatCategory);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        }
        finish();
    }

    private int resolveAttrColor(int attr) {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
