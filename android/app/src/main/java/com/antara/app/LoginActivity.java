package com.antara.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.util.TypedValue;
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
import com.antara.app.utils.PasswordToggleHelper;
import com.antara.app.utils.ThemeHelper;

import java.util.Random;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnSubmit;
    private Button btnForgot;
    private Button tvRegister;
    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        etEmail = findViewById(R.id.et_login_email);
        etPassword = findViewById(R.id.et_login_password);
        PasswordToggleHelper.attach(etPassword, findViewById(R.id.btn_login_toggle_password));
        btnSubmit = findViewById(R.id.btn_login_submit);
        btnForgot = findViewById(R.id.btn_login_forgot);
        tvRegister = findViewById(R.id.tv_login_register);

        btnSubmit.setOnClickListener(v -> handleLogin());
        tvRegister.setOnClickListener(v -> startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));
        if (btnForgot != null) {
            btnForgot.setOnClickListener(v -> showForgotPasswordEmailDialog());
        }
    }

    private void handleLogin() {
        final String email = etEmail.getText().toString().trim();
        final String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter your email and password.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSubmit.setEnabled(false);
        btnSubmit.setText("Signing in...");

        CloudSyncManager.loginAndSyncAsync(this, email, password, (userId, syncedFromCloud, message) -> {
            btnSubmit.setEnabled(true);
            btnSubmit.setText("Sign in");

            if (userId != -1) {
                AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
                String userName = (profile != null && profile.fullName != null && !profile.fullName.trim().isEmpty())
                        ? profile.fullName.trim()
                        : "Friend";
                sessionManager.setLogin(userId, userName, email);
                String greeting = syncedFromCloud
                        ? "Welcome back, " + userName + ". History synced."
                        : "Welcome back, " + userName + ".";
                Toast.makeText(LoginActivity.this, greeting, Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(LoginActivity.this, "Email or password did not match.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showForgotPasswordEmailDialog() {
        if (!CloudConfig.isEmailJsConfigured(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Password reset unavailable")
                    .setMessage("Email service is temporarily unavailable to send password reset codes.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText etResetEmail = new EditText(this);
        etResetEmail.setHint("you@example.com");
        etResetEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etResetEmail.setSingleLine(true);
        etResetEmail.setText(etEmail.getText().toString().trim());
        container.addView(etResetEmail);

        AlertDialog emailDialog = new AlertDialog.Builder(this)
                .setTitle("Reset password")
                .setMessage("Enter the email address for your Antara account. We'll send a 6-digit verification code to reset your password.")
                .setView(container)
                .setPositiveButton("Send code", null)
                .setNegativeButton("Cancel", null)
                .create();

        emailDialog.setOnShowListener(d -> {
            Button btnSendCode = emailDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSendCode.setOnClickListener(v -> {
                final String targetEmail = etResetEmail.getText().toString().trim();
                if (!Patterns.EMAIL_ADDRESS.matcher(targetEmail).matches()) {
                    Toast.makeText(LoginActivity.this, "Please enter a valid email address.", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnSendCode.setEnabled(false);
                btnSendCode.setText("Checking...");

                CloudSyncManager.checkUserContactAsync(LoginActivity.this, targetEmail, (exists, fullName, phone) -> {
                    if (!exists) {
                        btnSendCode.setEnabled(true);
                        btnSendCode.setText("Send code");
                        Toast.makeText(LoginActivity.this, "No account found for that email.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    boolean hasPhone = phone != null && phone.replaceAll("[^0-9]", "").length() >= 7;
                    if (hasPhone) {
                        btnSendCode.setEnabled(true);
                        btnSendCode.setText("Send code");
                        new AlertDialog.Builder(LoginActivity.this)
                                .setTitle("Choose reset method")
                                .setMessage("Where should we send your 6-digit password reset code?")
                                .setPositiveButton("Email (" + targetEmail + ")", (d, w) ->
                                        sendResetEmailOtp(emailDialog, targetEmail, fullName))
                                .setNeutralButton("SMS (" + phone + ")", (d, w) -> {
                                    final String otp = generateOtp();
                                    SmsService.sendSmsWithPermission(
                                            LoginActivity.this,
                                            phone,
                                            "Your Antara password reset code is: " + otp,
                                            (sent, detail) -> {
                                                if (sent) {
                                                    emailDialog.dismiss();
                                                    showResetCodeAndNewPasswordDialog(targetEmail, fullName, otp);
                                                } else {
                                                    new AlertDialog.Builder(LoginActivity.this)
                                                            .setTitle("Couldn't send SMS")
                                                            .setMessage(detail)
                                                            .setPositiveButton("OK", null)
                                                            .show();
                                                }
                                            });
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        final String otp = generateOtp();
                        btnSendCode.setText("Sending...");
                        EmailService.sendPasswordResetOtpEmailAsync(LoginActivity.this, targetEmail, fullName, otp, (sent, msg) -> {
                            btnSendCode.setEnabled(true);
                            btnSendCode.setText("Send code");
                            if (sent) {
                                emailDialog.dismiss();
                                showResetCodeAndNewPasswordDialog(targetEmail, fullName, otp);
                            } else {
                                EmailService.showEmailErrorDialog(LoginActivity.this, msg);
                            }
                        });
                    }
                });
            });
        });

        emailDialog.show();
    }

    private void sendResetEmailOtp(final AlertDialog emailDialog, final String targetEmail, final String fullName) {
        final String otp = generateOtp();
        Toast.makeText(this, "Sending reset code to " + targetEmail + "...", Toast.LENGTH_SHORT).show();
        EmailService.sendPasswordResetOtpEmailAsync(this, targetEmail, fullName, otp, (sent, msg) -> {
            if (sent) {
                if (emailDialog.isShowing()) emailDialog.dismiss();
                showResetCodeAndNewPasswordDialog(targetEmail, fullName, otp);
            } else {
                EmailService.showEmailErrorDialog(LoginActivity.this, msg);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        SmsService.onRequestPermissionsResult(requestCode, grantResults);
    }

    private void showResetCodeAndNewPasswordDialog(final String targetEmail, final String fullName, final String expectedOtp) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText etCode = new EditText(this);
        etCode.setHint("6-digit code from email");
        etCode.setInputType(InputType.TYPE_CLASS_NUMBER);
        etCode.setSingleLine(true);
        container.addView(etCode);

        final EditText etNewPass = new EditText(this);
        etNewPass.setHint("New password (at least 6 characters)");
        etNewPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etNewPass.setSingleLine(true);
        android.widget.FrameLayout newPassWrap = PasswordToggleHelper.wrapWithToggle(this, etNewPass);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp1.topMargin = dpToPx(10);
        newPassWrap.setLayoutParams(lp1);
        container.addView(newPassWrap);

        final EditText etConfirmPass = new EditText(this);
        etConfirmPass.setHint("Confirm new password");
        etConfirmPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etConfirmPass.setSingleLine(true);
        android.widget.FrameLayout confirmPassWrap = PasswordToggleHelper.wrapWithToggle(this, etConfirmPass);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dpToPx(10);
        confirmPassWrap.setLayoutParams(lp2);
        container.addView(confirmPassWrap);

        AlertDialog resetDialog = new AlertDialog.Builder(this)
                .setTitle("Verify & set new password")
                .setMessage("Enter the 6-digit code sent to " + targetEmail + " along with your new password.")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Update password", null)
                .setNeutralButton("Resend email", null)
                .setNegativeButton("Cancel", null)
                .create();

        resetDialog.setOnShowListener(d -> {
            Button btnUpdate = resetDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnResend = resetDialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            btnUpdate.setOnClickListener(v -> {
                String code = etCode.getText().toString().trim();
                String newPass = etNewPass.getText().toString().trim();
                String confirmPass = etConfirmPass.getText().toString().trim();

                if (!code.equals(expectedOtp)) {
                    Toast.makeText(LoginActivity.this, "That code didn't match. Please check your email.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (newPass.length() < 6) {
                    Toast.makeText(LoginActivity.this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPass.equals(confirmPass)) {
                    Toast.makeText(LoginActivity.this, "Passwords do not match.", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnUpdate.setEnabled(false);
                boolean localUpdated = dbHelper.updatePasswordByEmail(targetEmail, newPass);
                String newHash = AntaraDatabaseHelper.hashPassword(newPass);

                CloudSyncManager.updatePasswordInCloudAsync(LoginActivity.this, targetEmail, newHash, (ok, msg) -> {
                    btnUpdate.setEnabled(true);
                    if (localUpdated || ok) {
                        resetDialog.dismiss();
                        etEmail.setText(targetEmail);
                        etPassword.setText("");
                        etPassword.requestFocus();
                        Toast.makeText(LoginActivity.this, "Password updated. You can sign in now.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(LoginActivity.this, "Could not update password. Please try again.", Toast.LENGTH_SHORT).show();
                    }
                });
            });

            btnResend.setOnClickListener(v -> {
                String newOtp = generateOtp();
                EmailService.sendPasswordResetOtpEmailAsync(LoginActivity.this, targetEmail, fullName, newOtp, (sent, msg) -> {
                    if (sent) {
                        Toast.makeText(LoginActivity.this, "New reset code sent to " + targetEmail, Toast.LENGTH_SHORT).show();
                        resetDialog.dismiss();
                        showResetCodeAndNewPasswordDialog(targetEmail, fullName, newOtp);
                    } else {
                        EmailService.showEmailErrorDialog(LoginActivity.this, msg);
                    }
                });
            });
        });

        resetDialog.show();
    }

    private String generateOtp() {
        return String.valueOf(100000 + new Random().nextInt(900000));
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
