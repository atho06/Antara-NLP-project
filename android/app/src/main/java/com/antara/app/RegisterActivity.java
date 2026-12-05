package com.antara.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudConfig;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.EmailService;
import com.antara.app.data.SessionManager;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.PasswordToggleHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.Random;

public class RegisterActivity extends AppCompatActivity {

    private static final int STEP_WELCOME = 0;
    private static final int STEP_EMAIL = 1;
    private static final int STEP_NAME = 2;
    private static final int STEP_CONTACT = 3;

    private View layoutWelcome;
    private ScrollView scrollFlow;
    private View layoutStepEmail, layoutStepName, layoutStepContact;

    private EditText etEmail, etPassword, etName, etContactName, etContactPhone, etContactEmail;
    private Button btnSubmitEmail, btnLogin, btnNameNext, btnContactSave, btnContactSkip;

    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable welcomeTransitionRunnable;

    private int currentStep = STEP_WELCOME;
    private String verifiedEmail = "";
    private String verifiedPassword = "";
    private String enteredName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        layoutWelcome = findViewById(R.id.layout_reg_welcome);
        scrollFlow = findViewById(R.id.scroll_reg_flow);
        layoutStepEmail = findViewById(R.id.layout_step_email);
        layoutStepName = findViewById(R.id.layout_step_name);
        layoutStepContact = findViewById(R.id.layout_step_contact);

        etEmail = findViewById(R.id.et_reg_email);
        etPassword = findViewById(R.id.et_reg_password);
        PasswordToggleHelper.attach(etPassword, findViewById(R.id.btn_reg_toggle_password));
        etName = findViewById(R.id.et_reg_name);
        etContactName = findViewById(R.id.et_reg_contact_name);
        etContactPhone = findViewById(R.id.et_reg_contact_phone);
        etContactEmail = findViewById(R.id.et_reg_contact_email);

        btnSubmitEmail = findViewById(R.id.btn_reg_submit);
        btnLogin = findViewById(R.id.tv_reg_login);
        btnNameNext = findViewById(R.id.btn_reg_name_next);
        btnContactSave = findViewById(R.id.btn_reg_contact_save);
        btnContactSkip = findViewById(R.id.btn_reg_contact_skip);

        btnSubmitEmail.setOnClickListener(v -> handleEmailStep());
        btnLogin.setOnClickListener(v -> finish());
        btnNameNext.setOnClickListener(v -> handleNameStep());
        btnContactSave.setOnClickListener(v -> handleContactSaveStep());
        btnContactSkip.setOnClickListener(v -> completeRegistration(enteredName, verifiedEmail, verifiedPassword, "", "", ""));

        playWelcomeAnimation();
    }

    private void playWelcomeAnimation() {
        currentStep = STEP_WELCOME;
        layoutWelcome.setVisibility(View.VISIBLE);
        layoutWelcome.setAlpha(0f);
        layoutWelcome.animate()
                .alpha(1f)
                .setDuration(650)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .start();

        welcomeTransitionRunnable = this::transitionWelcomeToEmailStep;
        handler.postDelayed(welcomeTransitionRunnable, 1750);
    }

    private void transitionWelcomeToEmailStep() {
        if (isFinishing() || isDestroyed() || currentStep != STEP_WELCOME) return;
        currentStep = STEP_EMAIL;

        scrollFlow.setVisibility(View.VISIBLE);
        scrollFlow.setAlpha(0f);
        scrollFlow.setTranslationY(dpToPx(24));

        layoutWelcome.animate()
                .alpha(0f)
                .translationY(-dpToPx(18))
                .setDuration(850)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        layoutWelcome.setVisibility(View.GONE);
                    }
                })
                .start();

        scrollFlow.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(900)
                .setStartDelay(220)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .start();
    }

    private void animateStepTransition(final View outgoing, final View incoming, final int nextStep) {
        currentStep = nextStep;
        outgoing.animate()
                .alpha(0f)
                .translationY(-dpToPx(12))
                .setDuration(320)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        outgoing.setVisibility(View.GONE);
                        outgoing.setTranslationY(0f);
                        outgoing.setAlpha(1f);

                        incoming.setVisibility(View.VISIBLE);
                        incoming.setAlpha(0f);
                        incoming.setTranslationY(dpToPx(18));
                        scrollFlow.smoothScrollTo(0, 0);
                        incoming.animate()
                                .alpha(1f)
                                .translationY(0f)
                                .setDuration(480)
                                .setInterpolator(new AccelerateDecelerateInterpolator())
                                .setListener(null)
                                .start();
                    }
                })
                .start();
    }

    private void handleEmailStep() {
        final String email = etEmail.getText().toString().trim();
        final String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter your email and password.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Please enter a valid email address.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (dbHelper.isEmailExists(email)) {
            Toast.makeText(this, "An account with this email already exists on this device.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (CloudConfig.isEmailJsConfigured(this) || CloudConfig.isConfigured(this)) {
            startEmailSignupVerification(email, password);
        } else {
            EmergencyContactHelper.showEmailServiceNotConfiguredDialog(this, this::handleEmailStep);
        }
    }

    private void startEmailSignupVerification(final String email, final String password) {
        if (CloudConfig.isEmailJsConfigured(this)) {
            final String otp = generateOtp();
            btnSubmitEmail.setEnabled(false);
            btnSubmitEmail.setText("Sending verification email...");
            EmailService.sendVerificationOtpEmailAsync(this, email, "", otp, (sent, msg) -> {
                btnSubmitEmail.setEnabled(true);
                btnSubmitEmail.setText("Verify email & continue");
                if (sent) {
                    showEmailVerificationDialog(false, otp, email, password);
                } else {
                    EmailService.showEmailErrorDialog(RegisterActivity.this, msg);
                }
            });
        } else if (CloudConfig.isConfigured(this)) {
            btnSubmitEmail.setEnabled(false);
            btnSubmitEmail.setText("Sending verification email...");
            CloudSyncManager.sendSignupVerificationEmailAsync(this, email, password, (sent, msg) -> {
                btnSubmitEmail.setEnabled(true);
                btnSubmitEmail.setText("Verify email & continue");
                if (sent) {
                    showEmailVerificationDialog(true, null, email, password);
                } else {
                    Toast.makeText(RegisterActivity.this, "Could not send verification email. Check your internet and Supabase Auth settings.", Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private String generateOtp() {
        return String.valueOf(100000 + new Random().nextInt(900000));
    }

    private void showEmailVerificationDialog(final boolean isSupabaseOtp,
                                             final String expectedOtp,
                                             final String email,
                                             final String password) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText etCode = new EditText(this);
        etCode.setHint("Enter 6-digit code from your email");
        etCode.setInputType(InputType.TYPE_CLASS_NUMBER);
        etCode.setSingleLine(true);
        container.addView(etCode);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Verify your email")
                .setMessage("We sent a 6-digit verification code to " + email + ". Please check your inbox (and spam folder) and enter it below.")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Confirm email", null)
                .setNeutralButton("Resend email", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnVerify = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnResend = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            btnVerify.setOnClickListener(v -> {
                String entered = etCode.getText().toString().trim();
                if (entered.isEmpty()) {
                    Toast.makeText(RegisterActivity.this, "Please enter the code sent to your email.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (isSupabaseOtp) {
                    btnVerify.setEnabled(false);
                    CloudSyncManager.verifySignupOtpAsync(RegisterActivity.this, email, entered, (ok, msg) -> {
                        btnVerify.setEnabled(true);
                        if (ok) {
                            dialog.dismiss();
                            onEmailConfirmed(email, password);
                        } else {
                            Toast.makeText(RegisterActivity.this, "That code didn't match or expired.", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    if (entered.equals(expectedOtp)) {
                        dialog.dismiss();
                        onEmailConfirmed(email, password);
                    } else {
                        Toast.makeText(RegisterActivity.this, "That code didn't match. Please check your email.", Toast.LENGTH_SHORT).show();
                    }
                }
            });

            btnResend.setOnClickListener(v -> {
                if (isSupabaseOtp) {
                    CloudSyncManager.sendSignupVerificationEmailAsync(RegisterActivity.this, email, password, (sent, msg) ->
                            Toast.makeText(RegisterActivity.this, sent ? "Verification email resent." : "Could not resend right now.", Toast.LENGTH_SHORT).show());
                } else {
                    String newOtp = generateOtp();
                    EmailService.sendVerificationOtpEmailAsync(RegisterActivity.this, email, "", newOtp, (sent, msg) -> {
                        if (sent) {
                            Toast.makeText(RegisterActivity.this, "New verification code sent to " + email, Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            showEmailVerificationDialog(false, newOtp, email, password);
                        } else {
                            EmailService.showEmailErrorDialog(RegisterActivity.this, msg);
                        }
                    });
                }
            });
        });

        dialog.show();
    }

    private void onEmailConfirmed(String email, String password) {
        verifiedEmail = email;
        verifiedPassword = password;
        Toast.makeText(this, "Email confirmed.", Toast.LENGTH_SHORT).show();
        animateStepTransition(layoutStepEmail, layoutStepName, STEP_NAME);
        etName.requestFocus();
    }

    private void handleNameStep() {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "Please enter your name so Antara knows how to greet you.", Toast.LENGTH_SHORT).show();
            return;
        }
        enteredName = name;
        animateStepTransition(layoutStepName, layoutStepContact, STEP_CONTACT);
    }

    private void handleContactSaveStep() {
        String contactName = etContactName.getText().toString().trim();
        String contactPhone = etContactPhone.getText().toString().trim();
        String contactEmail = etContactEmail.getText().toString().trim();

        if (contactPhone.isEmpty() && contactEmail.isEmpty()) {
            Toast.makeText(this, "Enter a phone number or email, or tap \"Skip for now\" below.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!contactEmail.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(contactEmail).matches()) {
            Toast.makeText(this, "Please enter a valid contact email address.", Toast.LENGTH_SHORT).show();
            return;
        }
        completeRegistration(enteredName, verifiedEmail, verifiedPassword, contactName, contactPhone, contactEmail);
    }

    private void completeRegistration(String name, String email, String password,
                                      String contactName, String contactPhone, String contactEmail) {
        long userId = dbHelper.registerUser(name, email, password, "", contactName, contactPhone, contactEmail);
        if (userId != -1) {
            dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_EMAIL_VERIFIED, true);
            boolean hasEmergencyContact = !contactPhone.isEmpty() || !contactEmail.isEmpty();
            if (hasEmergencyContact) {
                dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_CONTACT_VERIFIED, true);
            }
            String passwordHash = AntaraDatabaseHelper.hashPassword(password);
            CloudSyncManager.registerUserAsync(this, userId, name, email, passwordHash,
                    "", contactName, contactPhone, contactEmail);

            sessionManager.setLogin(userId, name, email, "");

            Runnable goToPersonas = () -> {
                Intent intent = new Intent(RegisterActivity.this, PersonaSelectionActivity.class);
                intent.putExtra(PersonaSelectionActivity.EXTRA_IS_ONBOARDING, true);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft);
                finish();
            };

            if (hasEmergencyContact) {
                EmergencyContactHelper.notifyEmergencyContact(
                        this,
                        name,
                        contactName.isEmpty() ? "Trusted contact" : contactName,
                        contactPhone,
                        contactEmail,
                        goToPersonas
                );
            } else {
                goToPersonas.run();
            }
        } else {
            Toast.makeText(this, "An account with this email already exists on this device.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (currentStep == STEP_CONTACT) {
            animateStepTransition(layoutStepContact, layoutStepName, STEP_NAME);
        } else if (currentStep == STEP_NAME) {
            new AlertDialog.Builder(this)
                    .setTitle("Cancel account setup?")
                    .setMessage("Your account isn't saved until you finish this short setup. Leave registration?")
                    .setPositiveButton("Leave", (d, w) -> super.onBackPressed())
                    .setNegativeButton("Stay", null)
                    .show();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (welcomeTransitionRunnable != null) {
            handler.removeCallbacks(welcomeTransitionRunnable);
        }
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
