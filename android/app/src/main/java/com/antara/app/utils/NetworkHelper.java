package com.antara.app.utils;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

/**
 * Checks device internet connectivity and monitors mid-session connection drops.
 */
public final class NetworkHelper {

    public interface Listener {
        void onConnectionLost();
        void onConnectionRestored();
    }

    private NetworkHelper() {}

    @SuppressWarnings("deprecation")
    public static boolean isOnline(Context context) {
        if (context == null) return false;
        ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network active = cm.getActiveNetwork();
            if (active == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            if (caps == null) return false;
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } else {
            NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        }
    }

    public static AlertDialog showCheckInternetDialog(Activity activity, String message, Runnable onRetry) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;
        String safeMessage = (message != null && !message.trim().isEmpty())
                ? message
                : "Connection lost. Please check your internet connection and try again.";

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle("Check your internet connection")
                .setMessage(safeMessage)
                .setCancelable(true);

        if (onRetry != null) {
            builder.setPositiveButton("Retry", (d, w) -> onRetry.run());
            builder.setNegativeButton("OK", null);
        } else {
            builder.setPositiveButton("OK", null);
        }

        AlertDialog dialog = builder.create();
        dialog.show();
        return dialog;
    }

    public static class Monitor {
        private final Context appContext;
        private final ConnectivityManager connectivityManager;
        private final Handler mainHandler = new Handler(Looper.getMainLooper());
        private final Listener listener;
        private ConnectivityManager.NetworkCallback networkCallback;
        private boolean registered = false;
        private boolean currentlyOffline = false;

        public Monitor(Context context, Listener listener) {
            this.appContext = context.getApplicationContext();
            this.connectivityManager = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
            this.listener = listener;
        }

        public void start() {
            if (registered || connectivityManager == null) return;
            currentlyOffline = !isOnline(appContext);

            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    mainHandler.post(() -> evaluateState());
                }

                @Override
                public void onLost(@NonNull Network network) {
                    // Slight delay avoids false alarms during Wi-Fi <-> cellular handoff
                    mainHandler.postDelayed(() -> evaluateState(), 600);
                }

                @Override
                public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities caps) {
                    mainHandler.post(() -> evaluateState());
                }
            };

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    connectivityManager.registerDefaultNetworkCallback(networkCallback);
                } else {
                    NetworkRequest request = new NetworkRequest.Builder()
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .build();
                    connectivityManager.registerNetworkCallback(request, networkCallback);
                }
                registered = true;
            } catch (Exception ignored) {
                registered = false;
            }
        }

        private void evaluateState() {
            if (!registered || listener == null) return;
            boolean offlineNow = !isOnline(appContext);
            if (offlineNow && !currentlyOffline) {
                currentlyOffline = true;
                listener.onConnectionLost();
            } else if (!offlineNow && currentlyOffline) {
                currentlyOffline = false;
                listener.onConnectionRestored();
            }
        }

        public void stop() {
            mainHandler.removeCallbacksAndMessages(null);
            if (registered && connectivityManager != null && networkCallback != null) {
                try {
                    connectivityManager.unregisterNetworkCallback(networkCallback);
                } catch (Exception ignored) {}
            }
            registered = false;
            networkCallback = null;
        }
    }
}
