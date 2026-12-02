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

import java.util.Random;

/**
 * Shared helper for verifying a user's email before adding/updating an emergency contact
 * and notifying the emergency contact via SMS or Email.
 */
public class EmergencyContactHelper {

    public static void verifyUserEmailBeforeAction(final Activity activity,
                                                   final String userEmail,
                                                   final String actionTarget,
                                                   final Runnable onVerified) {
        final String safeEmail = (userEmail != null) ? userEmail.trim() : "";

        if (CloudConfig.isConfigured(activity) && Patterns.EMAIL_ADDRESS.matcher(safeEmail).matches()) {
            Toast.makeText(activity, "Sending verification code to " + safeEmail + "...", Toast.LENGTH_SHORT).show();
            CloudSyncManager.sendExistingUserEmailOtpAsync(activity, safeEmail, (sent, msg) -> {
                if (activity.isFinishing()) return;
                if (sent) {
                    showVerificationDialog(activity, true, null, safeEmail, actionTarget, onVerified);
                } else {
                    showVerificationDialog(activity, false, generateOtp(), safeEmail, actionTarget, onVerified);
                }
            });
        } else {
            showVerificationDialog(activity, false, generateOtp(), safeEmail, actionTarget, onVerified);
        }
    }

    private static void showVerificationDialog(final Activity activity,
                                               final boolean isCloudEmail,
                                               final String localCode,
                                               final String userEmail,
                                               final String actionTarget,
                                               final Runnable onVerified) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 20, activity.getResources().getDisplayMetrics());
        container.setPadding(pad, pad / 2, pad, 0);

        final EditText input = new EditText(activity);
        input.setHint("Enter 6-digit verification code");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        container.addView(input);

        String targetEmailLabel = userEmail.isEmpty() ? "your account" : userEmail;
        String message = isCloudEmail
                ? "We sent a 6-digit verification code to " + targetEmailLabel + " to confirm updating your " + actionTarget + "."
                : "Offline verification: enter this 6-digit code to confirm updating your " + actionTarget
                  + " (" + targetEmailLabel + ").\n\nVerification code: " + localCode;

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Verify your email")
                .setMessage(message)
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Verify & continue", null)
                .setNeutralButton("Resend code", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnVerify = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button btnResend = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            btnVerify.setOnClickListener(v -> {
                String entered = input.getText().toString().trim();
                if (entered.isEmpty()) {
                    Toast.makeText(activity, "Please enter the verification code.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (isCloudEmail) {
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
                    if (entered.equals(localCode)) {
                        dialog.dismiss();
                        if (onVerified != null) onVerified.run();
                    } else {
                        Toast.makeText(activity, "That code didn't match. Please try again.", Toast.LENGTH_SHORT).show();
                    }
                }
            });

            btnResend.setOnClickListener(v -> {
                if (isCloudEmail) {
                    CloudSyncManager.sendExistingUserEmailOtpAsync(activity, userEmail, (sent, msg) ->
                            Toast.makeText(activity, sent ? "Verification email resent." : "Could not resend right now.", Toast.LENGTH_SHORT).show());
                } else {
                    dialog.dismiss();
                    showVerificationDialog(activity, false, generateOtp(), userEmail, actionTarget, onVerified);
                }
            });
        });

        dialog.show();
    }

    public static void notifyEmergencyContact(final Activity activity,
                                              final String userName,
                                              final String contactName,
                                              final String contactPhone,
                                              final String contactEmail) {
        notifyEmergencyContact(activity, userName, contactName, contactPhone, contactEmail, null);
    }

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

        final String safeUser = (userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Your friend";
        final String safeContact = (contactName != null && !contactName.trim().isEmpty()) ? contactName.trim() : "there";
        final String phone = (contactPhone != null) ? contactPhone.trim() : "";
        final String email = (contactEmail != null) ? contactEmail.trim() : "";

        if (phone.isEmpty() && email.isEmpty()) {
            if (onDone != null) onDone.run();
            return;
        }

        final String body = "Hi " + safeContact + ", " + safeUser
                + " has added you as their trusted emergency contact in Antara. "
                + "You may be reached out to if they ever need support from someone they trust.";

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle("Let " + safeContact + " know")
                .setMessage(safeContact + " has been saved as your emergency contact.\n\n"
                        + "Send them a quick message to let them know you've listed them as your trusted contact?\n\n\""
                        + body + "\"")
                .setCancelable(false)
                .setNegativeButton("Not now", (dialog, which) -> {
                    if (onDone != null) onDone.run();
                });

        if (!phone.isEmpty()) {
            builder.setPositiveButton("Send SMS", (dialog, which) -> {
                openSmsComposer(activity, phone, body);
                if (onDone != null) onDone.run();
            });
        }

        if (!email.isEmpty()) {
            Runnable emailAction = () -> {
                openEmailComposer(activity, email, "You've been added as an emergency contact on Antara", body);
                if (onDone != null) onDone.run();
            };
            if (phone.isEmpty()) {
                builder.setPositiveButton("Send Email", (dialog, which) -> emailAction.run());
            } else {
                builder.setNeutralButton("Send Email", (dialog, which) -> emailAction.run());
            }
        }

        builder.show();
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

    private static void openEmailComposer(Activity activity, String email, String subject, String body) {
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("mailto:" + Uri.encode(email)));
            intent.putExtra(Intent.EXTRA_SUBJECT, subject);
            intent.putExtra(Intent.EXTRA_TEXT, body);
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Could not open Email app.", Toast.LENGTH_SHORT).show();
        }
    }

    private static String generateOtp() {
        return String.valueOf(100000 + new Random().nextInt(900000));
    }
}
