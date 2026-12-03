package com.antara.app;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudConfig;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.DraftSessionManager;
import com.antara.app.data.SessionManager;
import com.antara.app.nlp.LlmConfig;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.EvaluatorDashboardHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.Random;

public class SettingsActivity extends AppCompatActivity {

    private TextView tvAvatar, tvName, tvEmail, tvPhone;
    private TextView tvContactName, tvContactPhone, tvContactEmail;
    private Button btnEditProfile, btnEditContact;
    private TextView tvCurrentCycle;
    private TextView btnLogout;
    private TextView btnDeleteAccount;
    private TextView tvCloudSyncStatus;
    private TextView tvAiCompanionStatus;

    private TextView badgeLight, badgeDark, badgePastel, badgeSystem;

    private SessionManager sessionManager;
    private AntaraDatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        sessionManager = new SessionManager(this);
        dbHelper = new AntaraDatabaseHelper(this);

        ImageButton btnBack = findViewById(R.id.btn_settings_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        tvAvatar = findViewById(R.id.tv_settings_avatar);
        tvName = findViewById(R.id.tv_settings_name);
        tvEmail = findViewById(R.id.tv_settings_email);
        tvPhone = findViewById(R.id.tv_settings_phone);

        tvContactName = findViewById(R.id.tv_contact_name);
        tvContactPhone = findViewById(R.id.tv_contact_phone);
        tvContactEmail = findViewById(R.id.tv_contact_email);

        btnEditProfile = findViewById(R.id.btn_edit_profile);
        btnEditContact = findViewById(R.id.btn_edit_contact);
        tvCurrentCycle = findViewById(R.id.tv_current_cycle);
        btnLogout = findViewById(R.id.btn_settings_logout);
        btnDeleteAccount = findViewById(R.id.btn_settings_delete_account);
        tvCloudSyncStatus = findViewById(R.id.tv_cloud_sync_status);
        tvAiCompanionStatus = findViewById(R.id.tv_ai_companion_status);

        badgeLight = findViewById(R.id.badge_theme_light);
        badgeDark = findViewById(R.id.badge_theme_dark);
        badgePastel = findViewById(R.id.badge_theme_pastel);
        badgeSystem = findViewById(R.id.badge_theme_system);

        setupAtmosphereSelector();
        setupBottomNav();
        updateCloudSyncStatusLabel();
        updateAiCompanionStatusLabel();

        View rowCycle = findViewById(R.id.row_settings_cycle);
        if (rowCycle != null) {
            rowCycle.setOnClickListener(v -> showCycleSelectionDialog());
        }

        View rowAiCompanion = findViewById(R.id.row_ai_companion);
        if (rowAiCompanion != null) {
            rowAiCompanion.setOnClickListener(v -> showAiCompanionDialog());
        }

        View rowCloudSync = findViewById(R.id.row_cloud_sync);
        if (rowCloudSync != null) {
            rowCloudSync.setOnClickListener(v -> showCloudSyncDialog());
        }

        TextView tvSettingsVersion = findViewById(R.id.tv_settings_version);
        if (tvSettingsVersion != null) {
            tvSettingsVersion.setOnClickListener(v -> EvaluatorDashboardHelper.onVersionTapped(SettingsActivity.this, dbHelper));
        }

        loadProfileData();

        btnEditProfile.setOnClickListener(v -> promptEmailVerificationForAction("personal details", this::showEditProfileDialog));
        btnEditContact.setOnClickListener(v -> promptEmailVerificationForAction("support contact", this::showEditEmergencyContactDialog));

        View rowFeedback = findViewById(R.id.row_settings_feedback);
        View rowAbout = findViewById(R.id.row_settings_about);

        if (rowFeedback != null) {
            rowFeedback.setOnClickListener(v -> startActivity(new Intent(SettingsActivity.this, FeedbackActivity.class)));
        }
        if (rowAbout != null) {
            rowAbout.setOnClickListener(v -> startActivity(new Intent(SettingsActivity.this, AboutActivity.class)));
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                sessionManager.logout();
                Intent intent = new Intent(SettingsActivity.this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        }

        if (btnDeleteAccount != null) {
            btnDeleteAccount.setOnClickListener(v -> showDeleteAccountDialog());
        }
    }

    private void showDeleteAccountDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Delete your account?")
                .setMessage("This will permanently erase your profile, saved reflections, chat transcripts, streak, and emergency contact. If you sign in again later, you'll start completely fresh.\n\nThis cannot be undone.")
                .setPositiveButton("Delete permanently", (dialog, which) -> {
                    long userId = sessionManager.getUserId();
                    String email = sessionManager.getUserEmail();
                    CloudSyncManager.deleteUserFromCloudAsync(SettingsActivity.this, email);
                    DraftSessionManager.clearDraft(SettingsActivity.this, userId);
                    dbHelper.deleteUserAccount(userId);
                    sessionManager.logout();

                    Toast.makeText(SettingsActivity.this, "Account and all data deleted.", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(SettingsActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupAtmosphereSelector() {
        View rowLight = findViewById(R.id.row_theme_light);
        View rowDark = findViewById(R.id.row_theme_dark);
        View rowPastel = findViewById(R.id.row_theme_pastel);
        View rowSystem = findViewById(R.id.row_theme_system);

        if (rowLight != null) rowLight.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_LIGHT));
        if (rowDark != null) rowDark.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_DARK));
        if (rowPastel != null) rowPastel.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_SOFT_PASTEL));
        if (rowSystem != null) rowSystem.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_SYSTEM));

        updateThemeBadges();
    }

    private void selectAtmosphere(int mode) {
        if (ThemeHelper.getSavedTheme(this) == mode) return;
        ThemeHelper.setTheme(this, mode);
        updateThemeBadges();

        Intent refresh = new Intent(this, SettingsActivity.class);
        refresh.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(refresh);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void updateThemeBadges() {
        int current = ThemeHelper.getSavedTheme(this);
        if (badgeLight != null) badgeLight.setVisibility(current == ThemeHelper.THEME_LIGHT ? View.VISIBLE : View.GONE);
        if (badgeDark != null) badgeDark.setVisibility(current == ThemeHelper.THEME_DARK ? View.VISIBLE : View.GONE);
        if (badgePastel != null) badgePastel.setVisibility(current == ThemeHelper.THEME_SOFT_PASTEL ? View.VISIBLE : View.GONE);
        if (badgeSystem != null) badgeSystem.setVisibility(current == ThemeHelper.THEME_SYSTEM ? View.VISIBLE : View.GONE);
    }

    private void setupBottomNav() {
        View navHome = findViewById(R.id.nav_home);
        View navAnalytics = findViewById(R.id.nav_analytics);
        View navHistory = findViewById(R.id.nav_history);

        if (navHome != null) {
            navHome.setOnClickListener(v -> {
                Intent i = new Intent(SettingsActivity.this, MainActivity.class);
                i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            });
        }
        if (navAnalytics != null) {
            navAnalytics.setOnClickListener(v -> {
                startActivity(new Intent(SettingsActivity.this, AnalyticsActivity.class));
                finish();
            });
        }
        if (navHistory != null) {
            navHistory.setOnClickListener(v -> {
                startActivity(new Intent(SettingsActivity.this, HistoryActivity.class));
                finish();
            });
        }
    }

    private void updateAiCompanionStatusLabel() {
        if (tvAiCompanionStatus == null) return;
        if (LlmConfig.isConfigured(this)) {
            String p = LlmConfig.getProvider(this).toUpperCase();
            tvAiCompanionStatus.setText("Active: " + p + " (PII-scrubbed, no fallback)");
        } else {
            tvAiCompanionStatus.setText("Not configured · Tap to add free Groq or Gemini key");
        }
    }

    private void showAiCompanionDialog() {
        final String[] providers = new String[]{"Groq (Free API)", "Google Gemini (Free API)", "Self-hosted Ollama"};
        final String[] providerKeys = new String[]{LlmConfig.PROVIDER_GROQ, LlmConfig.PROVIDER_GEMINI, LlmConfig.PROVIDER_OLLAMA};

        String currentProv = LlmConfig.getProvider(this);
        int selectedIdx = 0;
        for (int i = 0; i < providerKeys.length; i++) {
            if (providerKeys[i].equals(currentProv)) {
                selectedIdx = i;
                break;
            }
        }
        final int[] chosen = new int[]{selectedIdx};

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, dpToPx(8), pad, 0);

        final android.widget.Spinner spnProvider = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, providers);
        spnProvider.setAdapter(adapter);
        spnProvider.setSelection(selectedIdx);
        layout.addView(spnProvider);

        final EditText etApiKey = new EditText(this);
        etApiKey.setHint("API Key (for Groq or Gemini)");
        etApiKey.setText(LlmConfig.getApiKey(this));
        etApiKey.setSingleLine(true);
        layout.addView(etApiKey);

        final EditText etEndpoint = new EditText(this);
        etEndpoint.setHint("Ollama URL (only if using Ollama, e.g. https://.../v1/chat/completions)");
        etEndpoint.setText(LlmConfig.getEndpoint(this));
        etEndpoint.setSingleLine(true);
        layout.addView(etEndpoint);

        new AlertDialog.Builder(this)
                .setTitle("AI companion setup")
                .setMessage("Names, emails, and phone numbers are scrubbed on-device before sending. Your account & journal stay on your phone.")
                .setView(layout)
                .setPositiveButton("Save", (dialog, which) -> {
                    String prov = providerKeys[spnProvider.getSelectedItemPosition()];
                    String key = etApiKey.getText().toString().trim();
                    String endpoint = etEndpoint.getText().toString().trim();
                    LlmConfig.saveConfig(SettingsActivity.this, prov, key, endpoint);
                    updateAiCompanionStatusLabel();
                    Toast.makeText(SettingsActivity.this, "AI companion settings saved.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateCloudSyncStatusLabel() {
        if (tvCloudSyncStatus == null) return;
        String status = CloudConfig.isConfigured(this)
                ? "Cloud sync connected"
                : "Local SQLite active";
        if (CloudConfig.isEmailJsConfigured(this)) {
            status += " · EmailJS active";
        } else {
            status += " · Tap to set up EmailJS / Cloud";
        }
        tvCloudSyncStatus.setText(status);
    }

    private void showCloudSyncDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, dpToPx(8), pad, 0);

        final EditText etUrl = new EditText(this);
        etUrl.setHint("Supabase Project URL (optional)");
        etUrl.setText(CloudConfig.getSupabaseUrl(this));
        etUrl.setSingleLine(true);
        layout.addView(etUrl);

        final EditText etKey = new EditText(this);
        etKey.setHint("Supabase Anon Key (optional)");
        etKey.setText(CloudConfig.getSupabaseKey(this));
        etKey.setSingleLine(true);
        layout.addView(etKey);

        final EditText etEjsService = new EditText(this);
        etEjsService.setHint("EmailJS Service ID (for real verification emails)");
        etEjsService.setText(CloudConfig.getEmailJsServiceId(this));
        etEjsService.setSingleLine(true);
        layout.addView(etEjsService);

        final EditText etEjsTemplate = new EditText(this);
        etEjsTemplate.setHint("EmailJS Template ID");
        etEjsTemplate.setText(CloudConfig.getEmailJsTemplateId(this));
        etEjsTemplate.setSingleLine(true);
        layout.addView(etEjsTemplate);

        final EditText etEjsPublic = new EditText(this);
        etEjsPublic.setHint("EmailJS Public Key");
        etEjsPublic.setText(CloudConfig.getEmailJsPublicKey(this));
        etEjsPublic.setSingleLine(true);
        layout.addView(etEjsPublic);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Email & cloud setup")
                .setMessage("Configure EmailJS (emailjs.com) to send real verification codes & emergency contact emails, and optionally Supabase for cloud backup.")
                .setView(layout)
                .setPositiveButton("Save", (dialog, which) -> {
                    CloudConfig.saveConfig(SettingsActivity.this,
                            etUrl.getText().toString().trim(),
                            etKey.getText().toString().trim());
                    CloudConfig.saveEmailJsConfig(SettingsActivity.this,
                            etEjsService.getText().toString().trim(),
                            etEjsTemplate.getText().toString().trim(),
                            etEjsPublic.getText().toString().trim());
                    updateCloudSyncStatusLabel();
                    if (CloudConfig.isConfigured(SettingsActivity.this)) {
                        CloudSyncManager.syncUserNowAsync(SettingsActivity.this, sessionManager.getUserId(), (ok, msg) ->
                                Toast.makeText(SettingsActivity.this, msg, Toast.LENGTH_SHORT).show());
                    } else {
                        Toast.makeText(SettingsActivity.this, "Settings saved.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null);
        builder.show();
    }

    private void loadProfileData() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);

        if (profile != null) {
            boolean emailVerified = dbHelper.isEmailVerified(userId);
            tvName.setText(profile.fullName);
            if (!profile.email.isEmpty()) {
                tvEmail.setText(profile.email + (emailVerified ? " • Verified" : " • Saved on this device"));
            } else {
                tvEmail.setText("Personal details stay on this device");
            }
            if (tvPhone != null) {
                tvPhone.setText(!profile.phone.isEmpty() ? profile.phone : "No phone number added");
            }

            if (!profile.fullName.isEmpty() && tvAvatar != null) {
                tvAvatar.setText(String.valueOf(profile.fullName.charAt(0)).toUpperCase());
            }

            if (!profile.trustedContactName.isEmpty()) {
                tvContactName.setText(profile.trustedContactName + (!profile.trustedContactPhone.isEmpty() ? " • " + profile.trustedContactPhone : ""));
                btnEditContact.setText("Edit support contact");
            } else {
                tvContactName.setText("No support contact added");
                btnEditContact.setText("Add support contact");
            }

            if (tvCurrentCycle != null) {
                tvCurrentCycle.setText(formatCyclePhase(profile.menstrualPhase));
            }
        }
    }

    private String formatCyclePhase(String phaseKey) {
        if (phaseKey == null || phaseKey.equals("not_tracking") || phaseKey.isEmpty()) {
            return "Not tracking • Optional";
        } else if (phaseKey.equals("menstrual_period")) {
            return "Menstrual phase • Rest and care";
        } else if (phaseKey.equals("follicular")) {
            return "Follicular phase • Rising energy";
        } else if (phaseKey.equals("ovulation")) {
            return "Ovulation phase • Steady energy";
        } else if (phaseKey.equals("luteal_pms")) {
            return "Luteal / PMS phase • Extra gentleness";
        }
        return phaseKey.replace('_', ' ');
    }

    private void promptEmailVerificationForAction(final String actionTarget, final Runnable onVerifiedSuccess) {
        EmergencyContactHelper.verifyUserEmailBeforeAction(
                this,
                sessionManager.getUserEmail(),
                actionTarget,
                onVerifiedSuccess
        );
    }

    private void showEditProfileDialog() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        if (profile == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit personal details");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        final EditText etName = new EditText(this);
        etName.setHint("Full name");
        etName.setText(profile.fullName);
        layout.addView(etName);

        final EditText etEmail = new EditText(this);
        etEmail.setHint("Email address");
        etEmail.setText(profile.email);
        etEmail.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        layout.addView(etEmail);

        final EditText etPhone = new EditText(this);
        etPhone.setHint("Phone number");
        etPhone.setText(profile.phone);
        etPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        layout.addView(etPhone);

        builder.setView(layout);
        builder.setPositiveButton("Save changes", (dialog, which) -> {
            String newName = etName.getText().toString().trim();
            String newEmail = etEmail.getText().toString().trim();
            String newPhone = etPhone.getText().toString().trim();

            if (newName.isEmpty() || newEmail.isEmpty()) {
                Toast.makeText(SettingsActivity.this, "Name and email are required.", Toast.LENGTH_SHORT).show();
                return;
            }

            dbHelper.updateUserProfile(userId, newName, newEmail, newPhone);
            sessionManager.updateUserInfo(newName, newEmail);
            CloudSyncManager.syncUserNowAsync(SettingsActivity.this, userId, null);
            loadProfileData();
            Toast.makeText(SettingsActivity.this, "Personal details updated.", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showEditEmergencyContactDialog() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit support contact");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        final EditText etName = new EditText(this);
        etName.setHint("Contact name (e.g. Mom, partner, friend)");
        etName.setText(profile != null ? profile.trustedContactName : "");
        layout.addView(etName);

        final EditText etPhone = new EditText(this);
        etPhone.setHint("Phone number (e.g. +91 9876543210)");
        etPhone.setText(profile != null ? profile.trustedContactPhone : "");
        etPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        layout.addView(etPhone);

        final EditText etEmail = new EditText(this);
        etEmail.setHint("Contact email (optional)");
        etEmail.setText(profile != null ? profile.trustedContactEmail : "");
        etEmail.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        layout.addView(etEmail);

        builder.setView(layout);
        builder.setPositiveButton("Save contact", (dialog, which) -> {
            String newName = etName.getText().toString().trim();
            String newPhone = etPhone.getText().toString().trim();
            String newEmail = etEmail.getText().toString().trim();

            if (newPhone.isEmpty() && newName.isEmpty()) {
                Toast.makeText(SettingsActivity.this, "Please enter at least a name or phone number.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newName.isEmpty()) newName = "Trusted contact";

            dbHelper.updateEmergencyContact(userId, newName, newPhone, newEmail);
            dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_CONTACT_VERIFIED, true);
            CloudSyncManager.syncUserNowAsync(SettingsActivity.this, userId, null);
            loadProfileData();
            Toast.makeText(SettingsActivity.this, "Support contact updated.", Toast.LENGTH_SHORT).show();
            EmergencyContactHelper.notifyEmergencyContact(
                    SettingsActivity.this,
                    sessionManager.getUserName(),
                    newName,
                    newPhone,
                    newEmail
            );
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showCycleSelectionDialog() {
        final String[] cycleLabels = new String[]{
                "Not tracking",
                "Menstrual phase (days 1-5: rest and care)",
                "Follicular phase (days 6-13: rising energy)",
                "Ovulation phase (days 14-17: steady energy)",
                "Luteal / PMS phase (days 18-28: extra gentleness)"
        };

        final String[] cycleKeys = new String[]{
                "not_tracking",
                "menstrual_period",
                "follicular",
                "ovulation",
                "luteal_pms"
        };

        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        int currentIdx = 0;
        if (profile != null && profile.menstrualPhase != null) {
            for (int i = 0; i < cycleKeys.length; i++) {
                if (cycleKeys[i].equalsIgnoreCase(profile.menstrualPhase)) {
                    currentIdx = i;
                    break;
                }
            }
        }

        final int[] selected = new int[]{currentIdx};

        new AlertDialog.Builder(this)
                .setTitle("Current cycle phase")
                .setSingleChoiceItems(cycleLabels, currentIdx, (dialog, which) -> selected[0] = which)
                .setPositiveButton("Save", (dialog, which) -> {
                    String chosenKey = cycleKeys[selected[0]];
                    dbHelper.updateMenstrualPhase(userId, chosenKey);
                    CloudSyncManager.syncUserNowAsync(SettingsActivity.this, userId, null);
                    if (tvCurrentCycle != null) {
                        tvCurrentCycle.setText(formatCyclePhase(chosenKey));
                    }
                    Toast.makeText(SettingsActivity.this, "Cycle phase updated.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
