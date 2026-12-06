package com.antara.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.antara.app.BuildConfig;
import com.antara.app.models.ChatMessage;
import com.antara.app.models.SessionRecord;
import com.antara.app.utils.NetworkHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure Java HTTP sync manager for Supabase REST API.
 * Works alongside local SQLite (AntaraDatabaseHelper) so the app always works offline
 * and automatically syncs user profiles, streaks, sessions, and full chat transcripts
 * to the cloud when configured and online.
 */
public class CloudSyncManager {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface AuthCallback {
        void onComplete(long localUserId, boolean syncedFromCloud, String message);
    }

    public interface SyncCallback {
        void onComplete(boolean success, String message);
    }

    public interface UserExistsCallback {
        void onResult(boolean exists, String fullName);
    }

    public interface UserContactCallback {
        void onResult(boolean exists, String fullName, String phone);
    }

    public interface MetricsCallback {
        void onLoaded(DeveloperMetrics metrics);
    }

    public static class FeedbackItem {
        public final String userName;
        public final String category;
        public final int rating;
        public final String text;
        public final String createdAt;

        public FeedbackItem(String userName, String category, int rating, String text, String createdAt) {
            this.userName = userName;
            this.category = category;
            this.rating = rating;
            this.text = text;
            this.createdAt = createdAt;
        }
    }

    public static class DeveloperMetrics {
        public final boolean cloudAvailable;
        public final boolean cloudConfigured;
        public final String cloudStatusMessage;
        public final int cloudInstalls;
        public final int cloudUsers;
        public final int cloudActiveUsers;
        public final int cloudSessions;
        public final int cloudFeedbackCount;
        public final int localUsers;
        public final int localSessions;
        public final int localFeedbackCount;
        public final List<FeedbackItem> recentFeedback;

        public DeveloperMetrics(boolean cloudAvailable, boolean cloudConfigured, String cloudStatusMessage,
                                int cloudInstalls, int cloudUsers, int cloudActiveUsers,
                                int cloudSessions, int cloudFeedbackCount,
                                int localUsers, int localSessions, int localFeedbackCount,
                                List<FeedbackItem> recentFeedback) {
            this.cloudAvailable = cloudAvailable;
            this.cloudConfigured = cloudConfigured;
            this.cloudStatusMessage = cloudStatusMessage != null ? cloudStatusMessage : "";
            this.cloudInstalls = cloudInstalls;
            this.cloudUsers = cloudUsers;
            this.cloudActiveUsers = cloudActiveUsers;
            this.cloudSessions = cloudSessions;
            this.cloudFeedbackCount = cloudFeedbackCount;
            this.localUsers = localUsers;
            this.localSessions = localSessions;
            this.localFeedbackCount = localFeedbackCount;
            this.recentFeedback = recentFeedback != null ? recentFeedback : new ArrayList<>();
        }
    }

    public static void checkUserExistsAsync(final Context context,
                                            final String email,
                                            final UserExistsCallback callback) {
        checkUserContactAsync(context, email, (exists, fullName, phone) -> {
            if (callback != null) callback.onResult(exists, fullName);
        });
    }

    public static void checkUserContactAsync(final Context context,
                                             final String email,
                                             final UserContactCallback callback) {
        final Context appCtx = context.getApplicationContext();
        final String normEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        EXECUTOR.execute(() -> {
            AntaraDatabaseHelper dbHelper = new AntaraDatabaseHelper(appCtx);
            String[] localInfo = dbHelper.getNameAndPhoneByEmail(normEmail);
            boolean exists = (localInfo != null);
            String foundName = exists ? localInfo[0] : "";
            String foundPhone = exists ? localInfo[1] : "";

            if ((!exists || foundPhone.isEmpty()) && CloudConfig.isConfigured(appCtx) && !normEmail.isEmpty()) {
                try {
                    String query = "/rest/v1/antara_users?email=eq."
                            + URLEncoder.encode(normEmail, "UTF-8")
                            + "&select=email,full_name,phone";
                    String resp = httpRequest(appCtx, "GET", query, null, null);
                    if (resp != null && resp.startsWith("[")) {
                        JSONArray arr = new JSONArray(resp);
                        if (arr.length() > 0) {
                            exists = true;
                            JSONObject u = arr.getJSONObject(0);
                            if (foundName.isEmpty()) foundName = u.optString("full_name", "");
                            if (foundPhone.isEmpty()) foundPhone = u.optString("phone", "");
                        }
                    }
                } catch (Exception ignored) {}
            }

            final boolean finalExists = exists;
            final String finalName = foundName;
            final String finalPhone = foundPhone;
            MAIN_HANDLER.post(() -> {
                if (callback != null) callback.onResult(finalExists, finalName, finalPhone);
            });
        });
    }

    public static void updatePasswordInCloudAsync(final Context context,
                                                  final String email,
                                                  final String newPasswordHash,
                                                  final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        if (!CloudConfig.isConfigured(appCtx) || email == null || email.trim().isEmpty()) {
            MAIN_HANDLER.post(() -> {
                if (callback != null) callback.onComplete(false, "Local only");
            });
            return;
        }
        final String normEmail = email.trim().toLowerCase(Locale.ROOT);
        EXECUTOR.execute(() -> {
            boolean ok = false;
            try {
                JSONObject body = new JSONObject();
                body.put("password_hash", newPasswordHash);
                String path = "/rest/v1/antara_users?email=eq." + URLEncoder.encode(normEmail, "UTF-8");
                String resp = httpRequest(appCtx, "PATCH", path, body.toString(), "return=minimal");
                ok = (resp != null);
            } catch (Exception ignored) {}
            final boolean finalOk = ok;
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onComplete(finalOk, finalOk ? "Password synced" : "Updated locally");
                }
            });
        });
    }

    public static void sendSignupVerificationEmailAsync(final Context context,
                                                        final String email,
                                                        final String password,
                                                        final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                boolean sent = false;
                if (CloudConfig.isConfigured(appCtx)) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("email", email.trim().toLowerCase(Locale.ROOT));
                        body.put("password", password);
                        String resp = httpRequest(appCtx, "POST", "/auth/v1/signup", body.toString(), null);
                        sent = (resp != null);
                    } catch (Exception ignored) {}
                }
                final boolean finalSent = sent;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onComplete(finalSent, finalSent
                                    ? "Verification email sent"
                                    : (NetworkHelper.isOnline(appCtx)
                                        ? "Could not send verification email right now"
                                        : "Connection lost. Please check your internet connection."));
                        }
                    }
                });
            }
        });
    }

    public static void verifySignupOtpAsync(final Context context,
                                            final String email,
                                            final String code,
                                            final SyncCallback callback) {
        verifyOtpInternalAsync(context, "signup", email, code, callback);
    }

    public static void sendExistingUserEmailOtpAsync(final Context context,
                                                     final String email,
                                                     final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                boolean sent = false;
                if (CloudConfig.isConfigured(appCtx)) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("email", email.trim().toLowerCase(Locale.ROOT));
                        body.put("create_user", false);
                        String resp = httpRequest(appCtx, "POST", "/auth/v1/otp", body.toString(), null);
                        sent = (resp != null);
                    } catch (Exception ignored) {}
                }
                final boolean finalSent = sent;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onComplete(finalSent, finalSent
                                    ? "Verification email sent"
                                    : (NetworkHelper.isOnline(appCtx)
                                        ? "Could not send verification email right now"
                                        : "Connection lost. Please check your internet connection."));
                        }
                    }
                });
            }
        });
    }

    public static void verifyExistingUserEmailOtpAsync(final Context context,
                                                       final String email,
                                                       final String code,
                                                       final SyncCallback callback) {
        verifyOtpInternalAsync(context, "email", email, code, callback);
    }

    private static void verifyOtpInternalAsync(final Context context,
                                               final String type,
                                               final String email,
                                               final String code,
                                               final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                if (CloudConfig.isConfigured(appCtx)) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("type", type);
                        body.put("email", email.trim().toLowerCase(Locale.ROOT));
                        body.put("token", code.trim());
                        String resp = httpRequest(appCtx, "POST", "/auth/v1/verify", body.toString(), null);
                        ok = (resp != null);
                    } catch (Exception ignored) {}
                }
                final boolean finalOk = ok;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onComplete(finalOk, finalOk ? "Email verified" : "Invalid or expired code");
                        }
                    }
                });
            }
        });
    }

    public static void registerUserAsync(final Context context,
                                         final long localUserId,
                                         final String name,
                                         final String email,
                                         final String passwordHash,
                                         final String phone,
                                         final String contactName,
                                         final String contactPhone,
                                         final String contactEmail) {
        if (!CloudConfig.isConfigured(context)) return;

        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("email", email.trim().toLowerCase(Locale.ROOT));
                    body.put("password_hash", passwordHash);
                    body.put("full_name", name != null ? name : "Friend");
                    body.put("phone", phone != null ? phone : "");
                    body.put("trusted_contact_name", contactName != null ? contactName : "");
                    body.put("trusted_contact_phone", contactPhone != null ? contactPhone : "");
                    body.put("trusted_contact_email", contactEmail != null ? contactEmail : "");
                    body.put("menstrual_phase", "not_tracking");
                    body.put("streak_count", 0);
                    body.put("last_streak_date", "");

                    httpRequest(appCtx, "POST", "/rest/v1/antara_users?on_conflict=email", body.toString(), "resolution=merge-duplicates");
                } catch (Exception ignored) {
                }
            }
        });
    }

    public static void loginAndSyncAsync(final Context context,
                                         final String email,
                                         final String password,
                                         final AuthCallback callback) {
        final Context appCtx = context.getApplicationContext();
        final AntaraDatabaseHelper dbHelper = new AntaraDatabaseHelper(appCtx);
        final String normEmail = email.trim().toLowerCase(Locale.ROOT);
        final String passwordHash = AntaraDatabaseHelper.hashPassword(password);

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                long localId = dbHelper.authenticateUser(normEmail, password);
                boolean syncedFromCloud = false;

                if (CloudConfig.isConfigured(appCtx)) {
                    try {
                        String query = "/rest/v1/antara_users?email=eq."
                                + URLEncoder.encode(normEmail, "UTF-8")
                                + "&password_hash=eq."
                                + URLEncoder.encode(passwordHash, "UTF-8")
                                + "&select=*";
                        String resp = httpRequest(appCtx, "GET", query, null, null);
                        if (resp != null && resp.startsWith("[")) {
                            JSONArray arr = new JSONArray(resp);
                            if (arr.length() > 0) {
                                JSONObject u = arr.getJSONObject(0);
                                localId = dbHelper.upsertCloudUser(
                                        u.optString("full_name", "Friend"),
                                        normEmail,
                                        passwordHash,
                                        u.optString("phone", ""),
                                        u.optString("trusted_contact_name", ""),
                                        u.optString("trusted_contact_phone", ""),
                                        u.optString("trusted_contact_email", ""),
                                        u.optString("menstrual_phase", "not_tracking"),
                                        u.optInt("streak_count", 0),
                                        u.optString("last_streak_date", "")
                                );
                                if (localId != -1) {
                                    pullSessionsFromCloud(appCtx, dbHelper, localId, normEmail);
                                    pushPendingSessionsInternal(appCtx, dbHelper, localId, normEmail);
                                    syncedFromCloud = true;
                                }
                            } else if (localId != -1) {
                                // User exists locally on this phone but not yet in cloud -> push them up
                                pushUserAndSessionsInternal(appCtx, dbHelper, localId);
                                syncedFromCloud = true;
                            }
                        }
                    } catch (Exception ignored) {
                        // Offline or network error: localId still works offline
                    }
                }

                final long finalId = localId;
                final boolean finalSynced = syncedFromCloud;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onComplete(finalId, finalSynced, finalSynced ? "Synced with cloud" : "Local");
                        }
                    }
                });
            }
        });
    }

    public static void syncUserNowAsync(final Context context, final long userId, final SyncCallback callback) {
        syncBidirectionalAsync(context, userId, callback);
    }

    public static void syncBidirectionalAsync(final Context context, final long userId, final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                String msg = "Cloud sync not configured";
                if (CloudConfig.isConfigured(appCtx) && userId > 0) {
                    if (!NetworkHelper.isOnline(appCtx)) {
                        msg = "Offline (saved locally)";
                    } else {
                        AntaraDatabaseHelper dbHelper = new AntaraDatabaseHelper(appCtx);
                        ok = pushUserAndSessionsInternal(appCtx, dbHelper, userId);
                        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
                        if (ok && profile != null && !profile.email.isEmpty()) {
                            pullSessionsFromCloud(appCtx, dbHelper, userId, profile.email.trim().toLowerCase(Locale.ROOT));
                        }
                        msg = ok ? "All reflections synced in real time" : "Could not reach cloud (saved locally)";
                    }
                }
                final boolean finalOk = ok;
                final String finalMsg = msg;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onComplete(finalOk, finalMsg);
                    }
                });
            }
        });
    }

    public static void deleteUserFromCloudAsync(final Context context, final String email) {
        if (email == null || email.trim().isEmpty()) return;
        final Context appCtx = context.getApplicationContext();
        if (!CloudConfig.isConfigured(appCtx)) return;
        final String normEmail = email.trim().toLowerCase(Locale.ROOT);
        EXECUTOR.execute(() -> {
            try {
                String encoded = URLEncoder.encode(normEmail, "UTF-8");
                httpRequest(appCtx, "DELETE", "/rest/v1/antara_session_messages?user_email=eq." + encoded, null, null);
                httpRequest(appCtx, "DELETE", "/rest/v1/antara_sessions?user_email=eq." + encoded, null, null);
                httpRequest(appCtx, "DELETE", "/rest/v1/antara_users?email=eq." + encoded, null, null);
            } catch (Exception ignored) {
            }
        });
    }

    private static boolean pushUserAndSessionsInternal(Context ctx, AntaraDatabaseHelper dbHelper, long userId) {
        try {
            AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
            if (profile == null || profile.email.isEmpty()) return false;

            JSONObject userBody = new JSONObject();
            userBody.put("email", profile.email.trim().toLowerCase(Locale.ROOT));
            userBody.put("password_hash", dbHelper.getPasswordHashByUserId(userId));
            userBody.put("full_name", profile.fullName);
            userBody.put("phone", profile.phone);
            userBody.put("trusted_contact_name", profile.trustedContactName);
            userBody.put("trusted_contact_phone", profile.trustedContactPhone);
            userBody.put("trusted_contact_email", profile.trustedContactEmail);
            userBody.put("menstrual_phase", profile.menstrualPhase);
            userBody.put("streak_count", profile.streakCount);
            userBody.put("last_streak_date", dbHelper.getLastStreakDate(userId));

            String uResp = httpRequest(ctx, "POST", "/rest/v1/antara_users?on_conflict=email",
                    userBody.toString(), "resolution=merge-duplicates");
            if (uResp == null) return false;

            pushPendingSessionsInternal(ctx, dbHelper, userId, profile.email.trim().toLowerCase(Locale.ROOT));
            pushPendingFeedbackInternal(ctx, dbHelper, userId, profile.email.trim().toLowerCase(Locale.ROOT), profile.fullName);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void pushPendingFeedbackInternal(Context ctx, AntaraDatabaseHelper dbHelper,
                                                    long userId, String email, String fullName) {
        List<AntaraDatabaseHelper.FeedbackRecord> pending = dbHelper.getUnsyncedFeedback(userId);
        for (AntaraDatabaseHelper.FeedbackRecord f : pending) {
            try {
                JSONObject body = new JSONObject();
                body.put("user_email", email != null ? email.trim().toLowerCase(Locale.ROOT) : "");
                body.put("user_name", (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : "Anonymous");
                body.put("category", f.category != null ? f.category : "General experience");
                body.put("rating", f.rating);
                body.put("feedback_text", f.text != null ? f.text.trim() : "");
                body.put("app_version", BuildConfig.VERSION_NAME);

                String resp = httpRequest(ctx, "POST", "/rest/v1/antara_feedback", body.toString(), "return=minimal");
                if (resp != null) {
                    dbHelper.markFeedbackSynced(f.id);
                }
            } catch (Exception ignored) {}
        }
    }

    private static void pushPendingSessionsInternal(Context ctx, AntaraDatabaseHelper dbHelper, long userId, String email) {
        List<SessionRecord> unsynced = dbHelper.getUnsyncedSessions(userId);
        for (SessionRecord s : unsynced) {
            try {
                String remoteId = UUID.randomUUID().toString();
                JSONObject sBody = new JSONObject();
                sBody.put("remote_id", remoteId);
                sBody.put("user_email", email);
                sBody.put("duration_minutes", s.getDurationMinutes());
                sBody.put("category", s.getCategory());
                sBody.put("dominant_emotion", s.getDominantEmotion());
                sBody.put("emotions_log", s.getEmotionsLog());
                sBody.put("summary", s.getSummary());
                sBody.put("exchanges_count", s.getExchangesCount());
                sBody.put("completed_at", s.getCompletedAt());

                String res = httpRequest(ctx, "POST", "/rest/v1/antara_sessions", sBody.toString(), "return=minimal");
                if (res != null) {
                    List<ChatMessage> msgs = dbHelper.getSessionMessages(s.getId());
                    if (!msgs.isEmpty()) {
                        JSONArray msgArr = new JSONArray();
                        for (int i = 0; i < msgs.size(); i++) {
                            ChatMessage m = msgs.get(i);
                            JSONObject mObj = new JSONObject();
                            mObj.put("session_remote_id", remoteId);
                            mObj.put("user_email", email);
                            mObj.put("message_order", i);
                            mObj.put("sender", m.isUser() ? "user" : "bot");
                            mObj.put("message_text", m.getText());
                            mObj.put("emotion", m.getEmotion() != null ? m.getEmotion() : "");
                            mObj.put("is_crisis", m.isCrisis());
                            msgArr.put(mObj);
                        }
                        httpRequest(ctx, "POST", "/rest/v1/antara_session_messages", msgArr.toString(), "return=minimal");
                    }
                    dbHelper.markSessionSynced(s.getId(), remoteId);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void pullSessionsFromCloud(Context ctx, AntaraDatabaseHelper dbHelper, long localUserId, String email) {
        try {
            String query = "/rest/v1/antara_sessions?user_email=eq."
                    + URLEncoder.encode(email, "UTF-8")
                    + "&order=completed_at.asc&select=*";
            String resp = httpRequest(ctx, "GET", query, null, null);
            if (resp == null || !resp.startsWith("[")) return;

            JSONArray arr = new JSONArray(resp);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject s = arr.getJSONObject(i);
                String remoteId = s.optString("remote_id", "");
                String completedAt = s.optString("completed_at", "");
                if (dbHelper.hasSessionByRemoteIdOrTimestamp(localUserId, remoteId, completedAt)) {
                    continue;
                }

                long newLocalSessId = dbHelper.insertCloudSession(
                        localUserId,
                        remoteId,
                        s.optInt("duration_minutes", 5),
                        s.optString("category", "daily_routine"),
                        s.optString("dominant_emotion", "calm_grounded"),
                        s.optString("summary", ""),
                        s.optInt("exchanges_count", 0),
                        completedAt,
                        s.optString("emotions_log", "")
                );

                if (newLocalSessId != -1 && !remoteId.isEmpty()) {
                    String msgQuery = "/rest/v1/antara_session_messages?session_remote_id=eq."
                            + URLEncoder.encode(remoteId, "UTF-8")
                            + "&order=message_order.asc&select=*";
                    String msgResp = httpRequest(ctx, "GET", msgQuery, null, null);
                    if (msgResp != null && msgResp.startsWith("[")) {
                        JSONArray msgArr = new JSONArray(msgResp);
                        List<ChatMessage> msgs = new ArrayList<>();
                        for (int j = 0; j < msgArr.length(); j++) {
                            JSONObject m = msgArr.getJSONObject(j);
                            boolean isUser = "user".equalsIgnoreCase(m.optString("sender", "bot"));
                            String text = m.optString("message_text", "");
                            String em = m.optString("emotion", "");
                            boolean isCrisis = m.optBoolean("is_crisis", false);
                            msgs.add(new ChatMessage(text, isUser, em.isEmpty() ? null : em, isCrisis));
                        }
                        dbHelper.saveSessionMessages(newLocalSessId, localUserId, msgs);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String httpRequest(Context ctx, String method, String pathAndQuery, String jsonBody, String preferHeader) {
        HttpURLConnection conn = null;
        try {
            String baseUrl = CloudConfig.getSupabaseUrl(ctx);
            String apiKey = CloudConfig.getSupabaseKey(ctx);
            if (baseUrl.isEmpty() || apiKey.isEmpty()) return null;

            URL url = new URL(baseUrl + pathAndQuery);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            applySupabaseHeaders(conn, apiKey);
            if (preferHeader != null) {
                conn.setRequestProperty("Prefer", preferHeader);
            }

            if (jsonBody != null) {
                conn.setDoOutput(true);
                byte[] out = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(out);
                }
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) return (code >= 200 && code < 300) ? "" : null;

            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();

            return (code >= 200 && code < 300) ? sb.toString() : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void registerInstallAsync(final Context context) {
        final Context appCtx = context.getApplicationContext();
        if (!CloudConfig.isConfigured(appCtx)) return;

        EXECUTOR.execute(() -> {
            try {
                SharedPreferences prefs = appCtx.getSharedPreferences("antara_telemetry", Context.MODE_PRIVATE);
                String installId = prefs.getString("install_id", "");
                if (installId.isEmpty()) {
                    installId = UUID.randomUUID().toString();
                    prefs.edit().putString("install_id", installId).apply();
                }

                java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));

                JSONObject body = new JSONObject();
                body.put("install_id", installId);
                body.put("device_model", Build.MANUFACTURER + " " + Build.MODEL);
                body.put("android_version", "Android " + Build.VERSION.RELEASE);
                body.put("app_version", BuildConfig.VERSION_NAME);
                body.put("last_seen_at", iso.format(new java.util.Date()));
                httpRequest(appCtx, "POST", "/rest/v1/antara_app_installs?on_conflict=install_id",
                        body.toString(), "resolution=merge-duplicates");
            } catch (Exception ignored) {}
        });
    }

    public static void submitFeedbackAsync(final Context context,
                                           final String userEmail,
                                           final String userName,
                                           final String category,
                                           final int rating,
                                           final String feedbackText,
                                           final SyncCallback callback) {
        submitFeedbackAsync(context, -1L, userEmail, userName, category, rating, feedbackText, callback);
    }

    public static void submitFeedbackAsync(final Context context,
                                           final long localFeedbackId,
                                           final String userEmail,
                                           final String userName,
                                           final String category,
                                           final int rating,
                                           final String feedbackText,
                                           final SyncCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            boolean ok = false;
            String msg;
            if (!CloudConfig.isConfigured(appCtx)) {
                msg = "Not built with SUPABASE_URL / SUPABASE_ANON_KEY GitHub Secrets";
            } else if (!NetworkHelper.isOnline(appCtx)) {
                msg = "Offline";
            } else {
                String[] errHolder = new String[1];
                try {
                    JSONObject body = new JSONObject();
                    body.put("user_email", userEmail != null ? userEmail.trim().toLowerCase(Locale.ROOT) : "");
                    body.put("user_name", (userName != null && !userName.trim().isEmpty()) ? userName.trim() : "Anonymous");
                    body.put("category", category != null ? category : "General experience");
                    body.put("rating", rating);
                    body.put("feedback_text", feedbackText != null ? feedbackText.trim() : "");
                    body.put("app_version", BuildConfig.VERSION_NAME);

                    String resp = httpRequestWithError(appCtx, "POST", "/rest/v1/antara_feedback",
                            body.toString(), "return=minimal", errHolder);
                    ok = (resp != null);
                    if (ok && localFeedbackId > 0) {
                        new AntaraDatabaseHelper(appCtx).markFeedbackSynced(localFeedbackId);
                    }
                } catch (Exception e) {
                    errHolder[0] = e.getMessage();
                }
                msg = ok ? "Feedback sent to Antara team"
                        : (errHolder[0] != null && !errHolder[0].isEmpty() ? errHolder[0] : "Could not reach Supabase");
            }
            final boolean finalOk = ok;
            final String finalMsg = msg;
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onComplete(finalOk, finalMsg);
                }
            });
        });
    }

    private static String httpRequestWithError(Context ctx, String method, String pathAndQuery,
                                               String jsonBody, String preferHeader, String[] errOut) {
        HttpURLConnection conn = null;
        try {
            String baseUrl = CloudConfig.getSupabaseUrl(ctx);
            String apiKey = CloudConfig.getSupabaseKey(ctx);
            if (baseUrl.isEmpty() || apiKey.isEmpty()) return null;

            URL url = new URL(baseUrl + pathAndQuery);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            applySupabaseHeaders(conn, apiKey);
            if (preferHeader != null) {
                conn.setRequestProperty("Prefer", preferHeader);
            }
            if (jsonBody != null) {
                conn.setDoOutput(true);
                byte[] out = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(out);
                }
            }
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                return "";
            }
            if (errOut != null) {
                errOut[0] = code == 404
                        ? "Table missing (HTTP 404) on " + url.getHost() + " — run supabase_schema.sql"
                        : ("HTTP " + code + " on " + url.getHost());
            }
            return null;
        } catch (Exception e) {
            if (errOut != null) {
                errOut[0] = e.getMessage() != null ? e.getMessage() : "network error";
            }
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void fetchDeveloperMetricsAsync(final Context context, final MetricsCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            AntaraDatabaseHelper dbHelper = new AntaraDatabaseHelper(appCtx);
            int localUsers = dbHelper.getLocalTableCount(AntaraDatabaseHelper.TABLE_USERS);
            int localSessions = dbHelper.getLocalTableCount(AntaraDatabaseHelper.TABLE_SESSIONS);
            int localFeedback = dbHelper.getLocalTableCount(AntaraDatabaseHelper.TABLE_FEEDBACK);

            boolean cloudConfigured = CloudConfig.isConfigured(appCtx);
            int cloudInstalls = -1;
            int cloudUsers = -1;
            int cloudActiveUsers = -1;
            int cloudSessions = -1;
            int cloudFeedback = -1;
            List<FeedbackItem> feedbackItems = new ArrayList<>();
            StringBuilder statusMsg = new StringBuilder();

            if (!cloudConfigured) {
                statusMsg.append("Not built with SUPABASE_URL / SUPABASE_ANON_KEY GitHub Secrets");
            } else if (!NetworkHelper.isOnline(appCtx)) {
                statusMsg.append("Device is offline — check internet connection");
            } else {
                String[] errHolder = new String[1];
                cloudInstalls = fetchExactRowCount(appCtx, "antara_app_installs", errHolder);
                cloudUsers = fetchExactRowCount(appCtx, "antara_users", errHolder);
                cloudSessions = fetchExactRowCount(appCtx, "antara_sessions", errHolder);
                cloudFeedback = fetchExactRowCount(appCtx, "antara_feedback", errHolder);
                cloudActiveUsers = fetchDistinctSessionUserCount(appCtx);

                if (cloudUsers >= 0 || cloudSessions >= 0 || cloudInstalls >= 0) {
                    statusMsg.append("Connected to Supabase cloud");
                } else if (errHolder[0] != null && !errHolder[0].isEmpty()) {
                    statusMsg.append(errHolder[0]);
                } else {
                    statusMsg.append("Could not reach Supabase");
                }

                try {
                    String fbResp = httpRequest(appCtx, "GET",
                            "/rest/v1/antara_feedback?select=user_name,category,rating,feedback_text,created_at&order=created_at.desc&limit=20",
                            null, null);
                    if (fbResp != null && fbResp.startsWith("[")) {
                        JSONArray arr = new JSONArray(fbResp);
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            feedbackItems.add(new FeedbackItem(
                                    o.optString("user_name", "Anonymous"),
                                    o.optString("category", "General"),
                                    o.optInt("rating", 5),
                                    o.optString("feedback_text", ""),
                                    o.optString("created_at", "")
                            ));
                        }
                    }
                } catch (Exception ignored) {}
            }

            final DeveloperMetrics result = new DeveloperMetrics(
                    cloudConfigured && (cloudUsers >= 0 || cloudSessions >= 0 || cloudInstalls >= 0),
                    cloudConfigured,
                    statusMsg.toString(),
                    cloudInstalls, cloudUsers, cloudActiveUsers, cloudSessions, cloudFeedback,
                    localUsers, localSessions, localFeedback, feedbackItems
            );
            MAIN_HANDLER.post(() -> {
                if (callback != null) callback.onLoaded(result);
            });
        });
    }

    private static int fetchDistinctSessionUserCount(Context ctx) {
        try {
            String resp = httpRequest(ctx, "GET", "/rest/v1/antara_sessions?select=user_email", null, null);
            if (resp != null && resp.startsWith("[")) {
                JSONArray arr = new JSONArray(resp);
                java.util.HashSet<String> uniqueEmails = new java.util.HashSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    String em = arr.getJSONObject(i).optString("user_email", "").trim().toLowerCase(Locale.ROOT);
                    if (!em.isEmpty()) uniqueEmails.add(em);
                }
                return uniqueEmails.size();
            }
        } catch (Exception ignored) {}
        return -1;
    }

    private static int fetchExactRowCount(Context ctx, String tableName, String[] errOut) {
        HttpURLConnection conn = null;
        try {
            String baseUrl = CloudConfig.getSupabaseUrl(ctx);
            String apiKey = CloudConfig.getSupabaseKey(ctx);
            if (baseUrl.isEmpty() || apiKey.isEmpty()) return -1;

            URL url = new URL(baseUrl + "/rest/v1/" + tableName + "?select=id&limit=1");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            applySupabaseHeaders(conn, apiKey);
            conn.setRequestProperty("Prefer", "count=exact");

            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String range = conn.getHeaderField("Content-Range");
                if (range != null && range.contains("/")) {
                    String totalStr = range.substring(range.indexOf('/') + 1).trim();
                    if (!"*".equals(totalStr)) {
                        return Integer.parseInt(totalStr);
                    }
                }
                return 0;
            } else if (errOut != null) {
                if (code == 404) {
                    errOut[0] = "Table missing (HTTP 404) on " + url.getHost() + " — run supabase_schema.sql";
                } else if (code == 401 || code == 403) {
                    errOut[0] = "Permission denied (HTTP " + code + ") on " + url.getHost() + " — check SUPABASE_ANON_KEY & RLS";
                } else {
                    errOut[0] = "Supabase HTTP " + code + " on " + url.getHost();
                }
            }
            return -1;
        } catch (Exception e) {
            if (errOut != null && (errOut[0] == null || errOut[0].isEmpty())) {
                errOut[0] = "Network error: " + (e.getMessage() != null ? e.getMessage() : "unreachable");
            }
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void applySupabaseHeaders(HttpURLConnection conn, String apiKey) {
        conn.setRequestProperty("apikey", apiKey);
        if (apiKey != null && apiKey.startsWith("eyJ")) {
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        }
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
    }
}
