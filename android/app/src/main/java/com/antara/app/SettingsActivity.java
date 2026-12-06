package com.antara.app;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.BuildConfig;
import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.DraftSessionManager;
import com.antara.app.data.SessionManager;
import com.antara.app.utils.CycleTrackerHelper;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.PasswordToggleHelper;
import com.antara.app.utils.PersonaHelper;
import com.antara.app.utils.SubscriptionHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.Random;

public class SettingsActivity extends AppCompatActivity {

    private TextView tvAvatar, tvName, tvEmail, tvPhone;
    private TextView tvContactName, tvContactPhone, tvContactEmail;
    private Button btnEditProfile, btnChangePassword, btnEditContact;
    private TextView tvCurrentCycle;
    private TextView tvCurrentPersona, tvCurrentPersonaDesc;
    private Button btnChangePersona;
    private TextView tvCurrentSubscription;
    private Button btnManageSubscription;
    private TextView btnLogout;
    private TextView btnDeleteAccount;

    private TextView badgeLight, badgeDark;
    private View circleLight, circleDark;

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
        btnChangePassword = findViewById(R.id.btn_change_password);
        btnEditContact = findViewById(R.id.btn_edit_contact);
        tvCurrentCycle = findViewById(R.id.tv_current_cycle);
        tvCurrentPersona = findViewById(R.id.tv_current_persona);
        tvCurrentPersonaDesc = findViewById(R.id.tv_current_persona_desc);
        btnChangePersona = findViewById(R.id.btn_change_persona);
        tvCurrentSubscription = findViewById(R.id.tv_current_subscription);
        btnManageSubscription = findViewById(R.id.btn_manage_subscription);
        btnLogout = findViewById(R.id.btn_settings_logout);
        btnDeleteAccount = findViewById(R.id.btn_settings_delete_account);

        badgeLight = findViewById(R.id.badge_theme_light);
        badgeDark = findViewById(R.id.badge_theme_dark);
        circleLight = findViewById(R.id.circle_theme_light);
        circleDark = findViewById(R.id.circle_theme_dark);

        setupAtmosphereSelector();
        setupBottomNav();

        View rowCycle = findViewById(R.id.row_settings_cycle);
        if (rowCycle != null) {
            rowCycle.setOnClickListener(v -> showCycleSelectionDialog());
        }

        View.OnClickListener openPersonaPicker = v -> {
            Intent intent = new Intent(SettingsActivity.this, PersonaSelectionActivity.class);
            intent.putExtra(PersonaSelectionActivity.EXTRA_IS_ONBOARDING, false);
            startActivity(intent);
        };
        View rowPersona = findViewById(R.id.row_settings_persona);
        if (rowPersona != null) rowPersona.setOnClickListener(openPersonaPicker);
        if (btnChangePersona != null) btnChangePersona.setOnClickListener(openPersonaPicker);

        View.OnClickListener openSubscription = v ->
                startActivity(new Intent(SettingsActivity.this, SubscriptionActivity.class));
        View rowSub = findViewById(R.id.row_settings_subscription);
        if (rowSub != null) rowSub.setOnClickListener(openSubscription);
        if (btnManageSubscription != null) btnManageSubscription.setOnClickListener(openSubscription);

        TextView tvSettingsVersion = findViewById(R.id.tv_settings_version);
        if (tvSettingsVersion != null) {
            tvSettingsVersion.setText("Version " + BuildConfig.VERSION_NAME);
        }

        loadProfileData();

        btnEditProfile.setOnClickListener(v -> promptVerificationForAction("updating personal details", this::showEditProfileDialog));
        if (btnChangePassword != null) {
            btnChangePassword.setOnClickListener(v -> promptVerificationForAction("changing your password", this::showChangePasswordDialog));
        }
        btnEditContact.setOnClickListener(v -> promptVerificationForAction("updating support contact", this::showEditEmergencyContactDialog));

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
            btnDeleteAccount.setOnClickListener(v ->
                    promptVerificationForAction("permanently deleting your account", this::showDeleteAccountDialog));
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

        if (rowLight != null) rowLight.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_LIGHT));
        if (rowDark != null) rowDark.setOnClickListener(v -> selectAtmosphere(ThemeHelper.THEME_DARK));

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
        boolean isLight = (current == ThemeHelper.THEME_LIGHT);
        boolean isDark = (current == ThemeHelper.THEME_DARK);

        if (badgeLight != null) badgeLight.setVisibility(isLight ? View.VISIBLE : View.GONE);
        if (badgeDark != null) badgeDark.setVisibility(isDark ? View.VISIBLE : View.GONE);
        if (circleLight != null) {
            circleLight.setBackgroundResource(isLight
                    ? R.drawable.bg_theme_radio_selected
                    : R.drawable.bg_theme_radio_unselected);
        }
        if (circleDark != null) {
            circleDark.setBackgroundResource(isDark
                    ? R.drawable.bg_theme_radio_selected
                    : R.drawable.bg_theme_radio_unselected);
        }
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

    @Override
    protected void onResume() {
        super.onResume();
        loadProfileData();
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
                CycleTrackerHelper.CycleInfo cycleInfo = CycleTrackerHelper.computeCycleInfo(profile);
                tvCurrentCycle.setText(cycleInfo.phaseDisplay);
            }

            PersonaHelper.Persona persona = PersonaHelper.getOrDefault(profile.companionPersona);
            if (tvCurrentPersona != null) {
                tvCurrentPersona.setText(persona.getDisplayLabel());
            }
            if (tvCurrentPersonaDesc != null) {
                tvCurrentPersonaDesc.setText(persona.description);
            }
            if (tvCurrentSubscription != null) {
                tvCurrentSubscription.setText(SubscriptionHelper.getPlanStatusSummary(profile));
            }
        }
    }

    private void promptVerificationForAction(final String actionTarget, final Runnable onVerifiedSuccess) {
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(sessionManager.getUserId());
        String email = (profile != null && !profile.email.isEmpty()) ? profile.email : sessionManager.getUserEmail();
        EmergencyContactHelper.verifyUserEmailBeforeAction(
                this,
                email,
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

    private void showChangePasswordDialog() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        final String email = (profile != null && !profile.email.isEmpty())
                ? profile.email.trim()
                : sessionManager.getUserEmail().trim();
        if (email.isEmpty()) {
            Toast.makeText(this, "No email found for this account.", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        final EditText etNewPass = new EditText(this);
        etNewPass.setHint("New password (at least 6 characters)");
        etNewPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etNewPass.setSingleLine(true);
        FrameLayout newPassWrap = PasswordToggleHelper.wrapWithToggle(this, etNewPass);
        layout.addView(newPassWrap);

        final EditText etConfirmPass = new EditText(this);
        etConfirmPass.setHint("Confirm new password");
        etConfirmPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etConfirmPass.setSingleLine(true);
        FrameLayout confirmPassWrap = PasswordToggleHelper.wrapWithToggle(this, etConfirmPass);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(10);
        confirmPassWrap.setLayoutParams(lp);
        layout.addView(confirmPassWrap);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Set new password")
                .setMessage("Your email is verified. Enter your new password below.")
                .setView(layout)
                .setCancelable(false)
                .setPositiveButton("Update password", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnUpdate = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnUpdate.setOnClickListener(v -> {
                String newPass = etNewPass.getText().toString().trim();
                String confirmPass = etConfirmPass.getText().toString().trim();

                if (newPass.length() < 6) {
                    Toast.makeText(SettingsActivity.this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPass.equals(confirmPass)) {
                    Toast.makeText(SettingsActivity.this, "Passwords do not match.", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnUpdate.setEnabled(false);
                boolean localUpdated = dbHelper.updatePasswordByEmail(email, newPass);
                String newHash = AntaraDatabaseHelper.hashPassword(newPass);

                CloudSyncManager.updatePasswordInCloudAsync(SettingsActivity.this, email, newHash, (ok, msg) -> {
                    btnUpdate.setEnabled(true);
                    if (localUpdated || ok) {
                        dialog.dismiss();
                        Toast.makeText(SettingsActivity.this, "Password updated successfully.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(SettingsActivity.this, "Could not update password. Please try again.", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });

        dialog.show();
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
        CycleTrackerHelper.showCycleSetupDialog(
                this,
                sessionManager.getUserId(),
                dbHelper,
                this::loadProfileData
        );
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
