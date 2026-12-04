package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudConfig;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.EmailService;
import com.antara.app.data.SessionManager;
import com.antara.app.data.SmsService;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.PasswordToggleHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.Random;

public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etEmail, etPassword, etPhone, etContactName, etContactPhone, etContactEmail;
    private Button btnSubmit;
    private Button tvLogin;
    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        etName = findViewById(R.id.et_reg_name);
        etEmail = findViewById(R.id.et_reg_email);
        etPassword = findViewById(R.id.et_reg_password);
        PasswordToggleHelper.attach(etPassword, findViewById(R.id.btn_reg_toggle_password));
        etPhone = findViewById(R.id.et_reg_phone);
        etContactName = findViewById(R.id.et_reg_contact_name);
        etContactPhone = findViewById(R.id.et_reg_contact_phone);
        etContactEmail = findViewById(R.id.et_reg_contact_email);
        btnSubmit = findViewById(R.id.btn_reg_submit);
        tvLogin = findViewById(R.id.tv_reg_login);

        btnSubmit.setOnClickListener(v -> handleRegister());
        tvLogin.setOnClickListener(v -> finish());
    }

    private void handleRegister() {
        final String name = etName.getText().toString().trim();
        final String email = etEmail.getText().toString().trim();
        final String password = etPassword.getText().toString().trim();
        final String phone = etPhone.getText().toString().trim();
        final String contactName = etContactName.getText().toString().trim();
        final String contactPhone = etContactPhone.getText().toString().trim();
        final String contactEmail = etContactEmail.getText().toString().trim();

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in your name, email, and password.", Toast.LENGTH_SHORT).show();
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

        boolean hasValidPhone = phone.replaceAll("[^0-9]", "").length() >= 7;
        boolean hasEmailService = CloudConfig.isEmailJsConfigured(this) || CloudConfig.isConfigured(this);

        if (hasEmailService && hasValidPhone) {
            new AlertDialog.Builder(this)
                    .setTitle("Choose verification method")
                    .setMessage("How would you like to verify your account before registering?")
                    .setPositiveButton("Email (" + email + ")", (d, w) ->
                            startEmailSignupVerification(name, email, password, phone, contactName, contactPhone, contactEmail))
                    .setNeutralButton("SMS (" + phone + ")", (d, w) ->
                            EmergencyContactHelper.startSmsVerification(
                                    RegisterActivity.this,
                                    phone,
                                    "creating your account",
                                    () -> completeRegistration(name, email, password, phone, contactName, contactPhone, contactEmail, true)))
                    .setNegativeButton("Cancel", null)
                    .show();
        } else if (hasEmailService) {
            startEmailSignupVerification(name, email, password, phone, contactName, contactPhone, contactEmail);
        } else if (hasValidPhone) {
            EmergencyContactHelper.startSmsVerification(
                    RegisterActivity.this,
                    phone,
                    "creating your account",
                    () -> completeRegistration(name, email, password, phone, contactName, contactPhone, contactEmail, true));
        } else {
            EmergencyContactHelper.showEmailServiceNotConfiguredDialog(this, () -> handleRegister());
        }
    }

    private void startEmailSignupVerification(final String name, final String email, final String password,
                                              final String phone, final String contactName,
                                              final String contactPhone, final String contactEmail) {
        if (CloudConfig.isEmailJsConfigured(this)) {
            final String otp = generateOtp();
            btnSubmit.setEnabled(false);
            btnSubmit.setText("Sending verification email...");
            EmailService.sendVerificationOtpEmailAsync(this, email, name, otp, (sent, msg) -> {
                btnSubmit.setEnabled(true);
                btnSubmit.setText("Create account");
                if (sent) {
                    showEmailVerificationDialog(false, otp, name, email, password, phone, contactName, contactPhone, contactEmail);
                } else {
                    EmailService.showEmailErrorDialog(RegisterActivity.this, msg);
                }
            });
        } else if (CloudConfig.isConfigured(this)) {
            btnSubmit.setEnabled(false);
            btnSubmit.setText("Sending verification email...");
            CloudSyncManager.sendSignupVerificationEmailAsync(this, email, password, (sent, msg) -> {
                btnSubmit.setEnabled(true);
                btnSubmit.setText("Create account");
                if (sent) {
                    showEmailVerificationDialog(true, null, name, email, password, phone, contactName, contactPhone, contactEmail);
                } else {
                    Toast.makeText(RegisterActivity.this, "Could not send verification email. Check your internet and Supabase Auth settings.", Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        SmsService.onRequestPermissionsResult(requestCode, grantResults);
    }

    private String generateOtp() {
        return String.valueOf(100000 + new Random().nextInt(900000));
    }

    private void showEmailVerificationDialog(final boolean isSupabaseOtp,
                                             final String expectedOtp,
                                             final String name,
                                             final String email,
                                             final String password,
                                             final String phone,
                                             final String contactName,
                                             final String contactPhone,
                                             final String contactEmail) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20, getResources().getDisplayMetrics());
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
                .setPositiveButton("Verify & create", null)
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
                            completeRegistration(name, email, password, phone, contactName, contactPhone, contactEmail);
                        } else {
                            Toast.makeText(RegisterActivity.this, "That code didn't match or expired.", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    if (entered.equals(expectedOtp)) {
                        dialog.dismiss();
                        completeRegistration(name, email, password, phone, contactName, contactPhone, contactEmail);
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
                    EmailService.sendVerificationOtpEmailAsync(RegisterActivity.this, email, name, newOtp, (sent, msg) -> {
                        if (sent) {
                            Toast.makeText(RegisterActivity.this, "New verification code sent to " + email, Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            showEmailVerificationDialog(false, newOtp, name, email, password, phone, contactName, contactPhone, contactEmail);
                        } else {
                            EmailService.showEmailErrorDialog(RegisterActivity.this, msg);
                        }
                    });
                }
            });
        });

        dialog.show();
    }

    private void completeRegistration(String name, String email, String password, String phone,
                                      String contactName, String contactPhone, String contactEmail) {
        completeRegistration(name, email, password, phone, contactName, contactPhone, contactEmail, false);
    }

    private void completeRegistration(String name, String email, String password, String phone,
                                      String contactName, String contactPhone, String contactEmail,
                                      boolean verifiedViaSms) {
        long userId = dbHelper.registerUser(name, email, password, phone, contactName, contactPhone, contactEmail);
        if (userId != -1) {
            if (verifiedViaSms) {
                dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_PHONE_VERIFIED, true);
            } else {
                dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_EMAIL_VERIFIED, true);
            }
            boolean hasEmergencyContact = !contactPhone.isEmpty() || !contactEmail.isEmpty();
            if (hasEmergencyContact) {
                dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_CONTACT_VERIFIED, true);
            }
            String passwordHash = AntaraDatabaseHelper.hashPassword(password);
            CloudSyncManager.registerUserAsync(this, userId, name, email, passwordHash,
                    phone, contactName, contactPhone, contactEmail);

            sessionManager.setLogin(userId, name, email);
            Toast.makeText(this, verifiedViaSms ? "Phone verified. Welcome to Antara." : "Email verified. Welcome to Antara.", Toast.LENGTH_SHORT).show();

            if (hasEmergencyContact) {
                EmergencyContactHelper.notifyEmergencyContact(
                        this,
                        name,
                        contactName.isEmpty() ? "Trusted contact" : contactName,
                        contactPhone,
                        contactEmail,
                        () -> {
                            Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        }
                );
            } else {
                Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        } else {
            Toast.makeText(this, "An account with this email already exists on this device.", Toast.LENGTH_SHORT).show();
        }
    }
}
