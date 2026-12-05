package com.antara.app.data;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;

import com.antara.app.utils.NetworkHelper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends real transactional emails (verification OTP codes and emergency contact notifications)
 * via EmailJS REST API without displaying verification codes on screen.
 */
public class EmailService {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface EmailCallback {
        void onResult(boolean sent, String message);
    }

    public static void sendVerificationOtpEmailAsync(final Context context,
                                                     final String toEmail,
                                                     final String toName,
                                                     final String otpCode,
                                                     final EmailCallback callback) {
        final String subject = "Your Antara verification code: " + otpCode;
        final String message = "Hi " + (toName != null && !toName.trim().isEmpty() ? toName.trim() : "there")
                + ",\n\nYour Antara email verification code is: " + otpCode
                + "\n\nEnter this 6-digit code in the app to verify your email address.";

        sendEmailAsync(context, toEmail, toName, subject, message, otpCode, callback);
    }

    public static void sendPasswordResetOtpEmailAsync(final Context context,
                                                       final String toEmail,
                                                       final String toName,
                                                       final String otpCode,
                                                       final EmailCallback callback) {
        final String subject = "Reset your Antara password: " + otpCode;
        final String message = "Hi " + (toName != null && !toName.trim().isEmpty() ? toName.trim() : "there")
                + ",\n\nWe received a request to reset your Antara password."
                + "\n\nYour 6-digit reset code is: " + otpCode
                + "\n\nIf you didn't ask for this, you can safely ignore this email.";

        sendEmailAsync(context, toEmail, toName, subject, message, otpCode, callback);
    }

    public static void sendEmergencyContactNoticeAsync(final Context context,
                                                       final String contactEmail,
                                                       final String contactName,
                                                       final String userName,
                                                       final EmailCallback callback) {
        final String safeUser = (userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Someone you know";
        final String safeContact = (contactName != null && !contactName.trim().isEmpty()) ? contactName.trim() : "there";
        final String subject = "You've been added as an emergency contact on Antara";
        final String message = "Hi " + safeContact + ",\n\n"
                + safeUser + " has added you as their trusted emergency contact in Antara, "
                + "a personal reflection app. You may be reached out to if they ever need support from someone they trust.\n\n"
                + "Thank you for being a safe person in their life.";

        sendEmailAsync(context, contactEmail, safeContact, subject, message, "", callback);
    }

    private static void sendEmailAsync(final Context context,
                                       final String toEmail,
                                       final String toName,
                                       final String subject,
                                       final String messageBody,
                                       final String otpCode,
                                       final EmailCallback callback) {
        final Context appCtx = context.getApplicationContext();
        if (!CloudConfig.isEmailJsConfigured(appCtx)) {
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onResult(false, "Email service is not configured yet.");
                }
            });
            return;
        }
        if (!NetworkHelper.isOnline(appCtx)) {
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onResult(false, "Connection lost. Please check your internet connection and try again.");
                }
            });
            return;
        }

        EXECUTOR.execute(() -> {
            boolean sent = false;
            String errorDetail = null;
            try {
                String safeName = (toName != null && !toName.trim().isEmpty()) ? toName.trim() : "Friend";
                JSONObject params = new JSONObject();
                params.put("to_email", toEmail.trim());
                params.put("email", toEmail.trim());
                params.put("to_name", safeName);
                params.put("name", safeName);
                params.put("subject", subject);
                params.put("title", subject);
                params.put("message", messageBody);
                params.put("otp_code", otpCode);

                JSONObject payload = new JSONObject();
                payload.put("service_id", CloudConfig.getEmailJsServiceId(appCtx));
                payload.put("template_id", CloudConfig.getEmailJsTemplateId(appCtx));
                payload.put("user_id", CloudConfig.getEmailJsPublicKey(appCtx));
                String privateKey = CloudConfig.getEmailJsPrivateKey(appCtx);
                if (!privateKey.isEmpty()) {
                    payload.put("accessToken", privateKey);
                }
                payload.put("template_params", params);

                HttpURLConnection conn = (HttpURLConnection) new URL("https://api.emailjs.com/api/v1.0/email/send").openConnection();
                try {
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(12000);
                    conn.setReadTimeout(12000);
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    conn.setRequestProperty("Origin", "https://antara.app");
                    conn.setRequestProperty("Referer", "https://antara.app/");
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36");
                    conn.setDoOutput(true);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    int code = conn.getResponseCode();
                    sent = (code >= 200 && code < 300);
                    if (!sent) {
                        String body = readStreamSafe(conn.getErrorStream());
                        errorDetail = "EmailJS (" + code + ")" + (body.isEmpty() ? "" : ": " + body);
                    }
                } finally {
                    conn.disconnect();
                }
            } catch (Exception e) {
                sent = false;
                if (!NetworkHelper.isOnline(appCtx)) {
                    errorDetail = "Connection lost. Please check your internet connection.";
                } else {
                    errorDetail = "Please check your internet connection. ("
                            + (e.getMessage() != null ? e.getMessage() : "network error") + ")";
                }
            }

            final boolean finalSent = sent;
            final String finalMsg = finalSent
                    ? "Email sent to " + toEmail
                    : (errorDetail != null ? errorDetail : "Could not send email.");
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onResult(finalSent, finalMsg);
                }
            });
        });
    }

    /**
     * Displays a readable dialog when EmailJS delivery fails so exact HTTP error details are visible.
     */
    public static void showEmailErrorDialog(final Activity activity, final String detail) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String safeDetail = (detail != null && !detail.trim().isEmpty())
                ? detail.trim()
                : "Could not send email right now. Please check your internet connection.";
        new AlertDialog.Builder(activity)
                .setTitle("Couldn't send email")
                .setMessage("We couldn't deliver the email right now.\n\nDetails: " + safeDetail)
                .setPositiveButton("OK", null)
                .show();
    }

    private static String readStreamSafe(InputStream is) {
        if (is == null) return "";
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }
}
