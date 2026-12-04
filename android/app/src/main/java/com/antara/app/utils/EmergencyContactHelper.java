package com.antara.app.utils;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.util.Patterns;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.antara.app.data.CloudConfig;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.EmailService;
import com.antara.app.data.SmsService;

import java.util.Random;

/**
 * Shared helper for verifying user identity via Email OTP or SMS OTP before sensitive actions
 * (profile edits, emergency contact updates, account deletion), and for notifying an emergency contact
 * directly via SMS (and optional Email).
 */
public class EmergencyContactHelper {

    public static void verifyUserEmailBeforeAction(final Activity activity,
                                                   final String userEmail,
                                                   final String actionTarget,
                                                   final Runnable onVerified) {
        verifyUserBeforeAction(activity, userEmail, "", actionTarget, onVerified);
    }

    public static void verifyUserBeforeAction(final Activity activity,
                                              final String userEmail,
                                              final String userPhone,
                                              final String actionTarget,
                                              final Runnable onVerified) {
        if (activity == null || activity.isFinishing()) return;

        final String safeEmail = (userEmail != null) ? userEmail.trim() : "";
        final String safePhone = (userPhone != null) ? userPhone.trim() : "";
        boolean hasEmail = Patterns.EMAIL_ADDRESS.matcher(safeEmail).matches()
                && (CloudConfig.isEmailJsConfigured(activity) || CloudConfig.isConfigured(activity));
        boolean hasPhone = safePhone.replaceAll("[^0-9]", "").length() >= 7;

        if (hasEmail && hasPhone) {
            new AlertDialog.Builder(activity)
                    .setTitle("Verify it's you")
                    .setMessage("Choose how to receive a 6-digit verification code before " + actionTarget + ":")
                    .setPositiveButton("Email (" + safeEmail + ")", (d, w) ->
                            startEmailVerification(activity, safeEmail, actionTarget, onVerified))
                    .setNeutralButton("SMS (" + safePhone + ")", (d, w) ->
                            startSmsVerification(activity, safePhone, actionTarget, onVerified))
                    .setNegativeButton("Cancel", null)
                    .show();
        } else if (hasEmail) {
            startEmailVerification(activity, safeEmail, actionTarget, onVerified);
        } else if (hasPhone) {
            startSmsVerification(activity, safePhone, actionTarget, onVerified);
        } else {
            showEmailServiceNotConfiguredDialog(activity, () ->
                    verifyUserBeforeAction(activity, userEmail, userPhone, actionTarget, onVerified));
        }
    }

    public static void startEmailVerification(final Activity activity,
                                              final String safeEmail,
                                              final String actionTarget,
                                              final Runnable onVerified) {
        if (CloudConfig.isEmailJsConfigured(activity)) {
            final String otp = generateOtp();
            Toast.makeText(activity, "Sending verification code to " + safeEmail + "...", Toast.LENGTH_SHORT).show();
            EmailService.sendVerificationOtpEmailAsync(activity, safeEmail, "", otp, (sent, msg) -> {
                if (activity.isFinishing()) return;
                if (sent) {
                    showVerificationDialog(activity, false, otp, safeEmail, actionTarget, onVerified);
                } else {
                    EmailService.showEmailErrorDialog(activity, msg);
                }
            });
        } else if (CloudConfig.isConfigured(activity)) {
            Toast.makeText(activity, "Sending verification code to " + safeEmail + "...", Toast.LENGTH_SHORT).show();
            CloudSyncManager.sendExistingUserEmailOtpAsync(activity, safeEmail, (sent, msg) -> {
                if (activity.isFinishing()) return;
                if (sent) {
                    showVerificationDialog(activity, true, null, safeEmail, actionTarget, onVerified);
                } else {
                    Toast.makeText(activity, "Could not send verification email. Check your internet connection.", Toast.LENGTH_LONG).show();
                }
            });
        } else {
            showEmailServiceNotConfiguredDialog(activity, null);
        }
    }

    public static void startSmsVerification(final Activity activity,
                                            final String safePhone,
                                            final String actionTarget,
                                            final Runnable onVerified) {
        final String otp = generateOtp();
        Toast.makeText(activity, "Sending SMS code to " + safePhone + "...", Toast.LENGTH_SHORT).show();
        SmsService.sendSmsWithPermission(
                activity,
                safePhone,
                "Your Antara verification code for " + actionTarget + " is: " + otp,
                (sent, detail) -> {
                    if (activity.isFinishing()) return;
                    if (sent) {
                        showSmsOtpDialog(activity, safePhone, otp, actionTarget, onVerified);
                    } else {
                        new AlertDialog.Builder(activity)
                                .setTitle("Couldn't send SMS")
                                .setMessage(detail)
                                .setPositiveButton("OK", null)
                                .show();
                    }
                }
        );
    }

    public static void showSmsOtpDialog(final Activity activity,
                                        final String targetPhone,
                                        final String expectedOtp,
                                        final String actionTarget,
                                        final Runnable onVerified) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 20, activity.getResources().getDisplayMetrics());
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText input = new EditText(activity);
        input.setHint("Enter 6-digit SMS code");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        container.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Verify your phone")
                .setMessage("We sent a 6-digit verification code via SMS to " + targetPhone + " to confirm " + actionTarget + ".")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Verify & continue", null)
                .setNeutralButton("Resend SMS", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnVerify = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnResend = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            btnVerify.setOnClickListener(v -> {
                String entered = input.getText().toString().trim();
                if (entered.equals(expectedOtp)) {
                    dialog.dismiss();
                    if (onVerified != null) onVerified.run();
                } else {
                    Toast.makeText(activity, "That code didn't match. Please check your SMS.", Toast.LENGTH_SHORT).show();
                }
            });

            btnResend.setOnClickListener(v -> {
                dialog.dismiss();
                startSmsVerification(activity, targetPhone, actionTarget, onVerified);
            });
        });

        dialog.show();
    }

    private static void showVerificationDialog(final Activity activity,
                                               final boolean isSupabaseOtp,
                                               final String expectedOtp,
                                               final String userEmail,
                                               final String actionTarget,
                                               final Runnable onVerified) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 20, activity.getResources().getDisplayMetrics());
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText input = new EditText(activity);
        input.setHint("Enter 6-digit code from your email");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        container.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Verify your email")
                .setMessage("We sent a 6-digit verification code to " + userEmail + " to confirm " + actionTarget + ". Please check your inbox.")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Verify & continue", null)
                .setNeutralButton("Resend email", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnVerify = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnResend = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            btnVerify.setOnClickListener(v -> {
                String entered = input.getText().toString().trim();
                if (entered.isEmpty()) {
                    Toast.makeText(activity, "Please enter the code sent to your email.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (isSupabaseOtp) {
                    btnVerify.setEnabled(false);
                    CloudSyncManager.verifyExistingUserEmailOtpAsync(activity, userEmail, entered, (ok, msg) -> {
                        btnVerify.setEnabled(true);
                        if (ok) {
                            dialog.dismiss();
                            if (onVerified != null) onVerified.run();
                        } else {
                            Toast.makeText(activity, "That code didn't match or expired.", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    if (entered.equals(expectedOtp)) {
                        dialog.dismiss();
                        if (onVerified != null) onVerified.run();
                    } else {
                        Toast.makeText(activity, "That code didn't match. Please check your email.", Toast.LENGTH_SHORT).show();
                    }
                }
            });

            btnResend.setOnClickListener(v -> {
                if (isSupabaseOtp) {
                    CloudSyncManager.sendExistingUserEmailOtpAsync(activity, userEmail, (sent, msg) ->
                            Toast.makeText(activity, sent ? "Verification email resent." : "Could not resend right now.", Toast.LENGTH_SHORT).show());
                } else {
                    String newOtp = generateOtp();
                    EmailService.sendVerificationOtpEmailAsync(activity, userEmail, "", newOtp, (sent, msg) -> {
                        if (sent) {
                            Toast.makeText(activity, "New verification code sent to " + userEmail, Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                            showVerificationDialog(activity, false, newOtp, userEmail, actionTarget, onVerified);
                        } else {
                            EmailService.showEmailErrorDialog(activity, msg);
                        }
                    });
                }
            });
        });

        dialog.show();
    }

    public static void showEmailServiceNotConfiguredDialog(final Activity activity, final Runnable onSaved) {
        new AlertDialog.Builder(activity)
                .setTitle("Verification unavailable")
                .setMessage("Verification service is temporarily unavailable. Please try again later.")
                .setPositiveButton("OK", null)
                .show();
    }

    public static void notifyEmergencyContact(final Activity activity,
                                              final String userName,
                                              final String contactName,
                                              final String contactPhone,
                                              final String contactEmail) {
        notifyEmergencyContact(activity, userName, contactName, contactPhone, contactEmail, null);
    }

    /**
     * Notifies the emergency contact (NOT the user) via direct SMS to contactPhone (with SMS composer fallback)
     * and optional Email to contactEmail.
     */
    public static void notifyEmergencyContact(final Activity activity,
                                              final String userName,
                                              final String contactName,
                                              final String contactPhone,
                                              final String contactEmail,
                                              final Runnable onDone) {
        if (activity == null || activity.isFinishing()) {
            if (onDone != null) onDone.run();
            return;
        }

        final String safeUser = (userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Someone you know";
        final String safeContact = (contactName != null && !contactName.trim().isEmpty()) ? contactName.trim() : "there";
        final String phone = (contactPhone != null) ? contactPhone.trim() : "";
        final String email = (contactEmail != null) ? contactEmail.trim() : "";

        if (phone.isEmpty() && email.isEmpty()) {
            if (onDone != null) onDone.run();
            return;
        }

        final String body = "Hi " + safeContact + ", " + safeUser
                + " added you as their trusted emergency contact on Antara. "
                + "You may be reached out to if they need support from someone they trust.";

        // Send email to emergency contact if contactEmail is provided
        if (!email.isEmpty() && CloudConfig.isEmailJsConfigured(activity)) {
            EmailService.sendEmergencyContactNoticeAsync(activity, email, safeContact, safeUser, (sent, msg) -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    if (sent) {
                        Toast.makeText(activity, "Notification email sent to " + email, Toast.LENGTH_LONG).show();
                    } else {
                        EmailService.showEmailErrorDialog(activity, msg);
                    }
                }
            });
        }

        // Send SMS directly to the EMERGENCY CONTACT's phone number (never the user)
        if (!phone.isEmpty()) {
            SmsService.sendSmsWithPermission(activity, phone, body, (sent, detail) -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    if (onDone != null) onDone.run();
                    return;
                }
                if (sent) {
                    Toast.makeText(activity, "SMS sent to emergency contact (" + phone + ")", Toast.LENGTH_LONG).show();
                    if (onDone != null) onDone.run();
                } else {
                    new AlertDialog.Builder(activity)
                            .setTitle("Notify " + safeContact)
                            .setMessage("Could not auto-send SMS to " + safeContact + " (" + phone + "): " + detail
                                    + "\n\nWould you like to open your SMS app to send it?")
                            .setCancelable(false)
                            .setPositiveButton("Open SMS app", (dialog, which) -> {
                                openSmsComposer(activity, phone, body);
                                if (onDone != null) onDone.run();
                            })
                            .setNegativeButton("Skip", (dialog, which) -> {
                                if (onDone != null) onDone.run();
                            })
                            .show();
                }
            });
        } else {
            if (onDone != null) onDone.run();
        }
    }

    private static void openSmsComposer(Activity activity, String phone, String message) {
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("smsto:" + Uri.encode(phone)));
            intent.putExtra("sms_body", message);
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Could not open SMS app.", Toast.LENGTH_SHORT).show();
        }
    }

    private static String generateOtp() {
        return String.valueOf(100000 + new Random().nextInt(900000));
    }
}
