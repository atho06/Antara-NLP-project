package com.antara.app.data;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SmsManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Sends transactional SMS messages (verification OTP codes and emergency contact notifications)
 * via Android SmsManager with runtime permission handling and API 34+ safe broadcast callbacks.
 */
public class SmsService {

    public static final int REQ_SEND_SMS = 408;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static Runnable pendingOnGranted;
    private static Runnable pendingOnDenied;

    public interface SmsCallback {
        void onResult(boolean sent, String detail);
    }

    public static boolean hasPermission(Context context) {
        return context != null && ContextCompat.checkSelfPermission(
                context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void sendSmsWithPermission(final Activity activity,
                                             final String phoneNumber,
                                             final String messageBody,
                                             final SmsCallback callback) {
        if (activity == null || activity.isFinishing()) {
            postResult(callback, false, "Screen closed before sending SMS.");
            return;
        }
        final String cleanPhone = (phoneNumber != null) ? phoneNumber.trim() : "";
        if (cleanPhone.isEmpty()) {
            postResult(callback, false, "Phone number is empty.");
            return;
        }

        if (hasPermission(activity)) {
            sendSmsDirect(activity, cleanPhone, messageBody, callback);
        } else {
            pendingOnGranted = () -> sendSmsDirect(activity, cleanPhone, messageBody, callback);
            pendingOnDenied = () -> postResult(callback, false,
                    "SMS permission was not granted. You can grant SMS permission or use Email verification / open your SMS app.");
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{Manifest.permission.SEND_SMS},
                    REQ_SEND_SMS
            );
        }
    }

    public static boolean onRequestPermissionsResult(int requestCode, int[] grantResults) {
        if (requestCode != REQ_SEND_SMS) return false;

        Runnable granted = pendingOnGranted;
        Runnable denied = pendingOnDenied;
        pendingOnGranted = null;
        pendingOnDenied = null;

        if (grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (granted != null) granted.run();
        } else {
            if (denied != null) denied.run();
        }
        return true;
    }

    private static void sendSmsDirect(final Context context,
                                      final String phoneNumber,
                                      final String messageBody,
                                      final SmsCallback callback) {
        final Context appCtx = context.getApplicationContext();
        try {
            SmsManager smsManager = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                smsManager = appCtx.getSystemService(SmsManager.class);
            }
            if (smsManager == null) {
                smsManager = SmsManager.getDefault();
            }
            if (smsManager == null) {
                postResult(callback, false, "SMS service is unavailable on this device.");
                return;
            }

            final String action = "com.antara.app.SMS_SENT_" + System.nanoTime();
            final AtomicBoolean completed = new AtomicBoolean(false);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);

            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (!completed.compareAndSet(false, true)) return;
                    try {
                        appCtx.unregisterReceiver(this);
                    } catch (Exception ignored) {}

                    int code = getResultCode();
                    if (code == Activity.RESULT_OK) {
                        postResult(callback, true, "SMS sent to " + phoneNumber);
                    } else if (code == SmsManager.RESULT_ERROR_NO_SERVICE) {
                        postResult(callback, false, "No mobile network signal to send SMS.");
                    } else if (code == SmsManager.RESULT_ERROR_RADIO_OFF) {
                        postResult(callback, false, "Airplane mode is on or mobile radio is off.");
                    } else {
                        postResult(callback, false, "Carrier could not send SMS (check SIM / SMS balance).");
                    }
                }
            };

            ContextCompat.registerReceiver(appCtx, receiver, new IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED);

            PendingIntent sentPi = PendingIntent.getBroadcast(appCtx, 0, new Intent(action), flags);
            ArrayList<String> parts = smsManager.divideMessage(messageBody);
            if (parts != null && parts.size() > 1) {
                ArrayList<PendingIntent> sentIntents = new ArrayList<>();
                sentIntents.add(sentPi);
                for (int i = 1; i < parts.size(); i++) {
                    sentIntents.add(null);
                }
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, sentIntents, null);
            } else {
                smsManager.sendTextMessage(phoneNumber, null, messageBody, sentPi, null);
            }

            MAIN_HANDLER.postDelayed(() -> {
                if (completed.compareAndSet(false, true)) {
                    try {
                        appCtx.unregisterReceiver(receiver);
                    } catch (Exception ignored) {}
                    postResult(callback, true, "SMS dispatched to " + phoneNumber);
                }
            }, 8000);
        } catch (Exception e) {
            postResult(callback, false, "SMS failed: " + (e.getMessage() != null ? e.getMessage() : "unavailable"));
        }
    }

    private static void postResult(final SmsCallback callback, final boolean sent, final String detail) {
        MAIN_HANDLER.post(() -> {
            if (callback != null) {
                callback.onResult(sent, detail);
            }
        });
    }
}
