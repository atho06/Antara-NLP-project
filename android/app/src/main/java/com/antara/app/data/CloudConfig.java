package com.antara.app.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Cloud configuration for optional Supabase PostgreSQL sync.
 * Leave SUPABASE_URL and SUPABASE_ANON_KEY empty for 100% offline SQLite-only mode,
 * or fill in your Supabase project credentials to enable cross-device sync.
 */
public class CloudConfig {

    // Paste your Supabase Project URL and Anon Key here (or configure in Settings -> Cloud Sync)
    public static final String DEFAULT_SUPABASE_URL = "";
    public static final String DEFAULT_SUPABASE_ANON_KEY = "";

    private static final String PREFS = "antara_cloud_config";
    private static final String KEY_URL = "supabase_url";
    private static final String KEY_KEY = "supabase_anon_key";

    public static String getSupabaseUrl(Context context) {
        if (!DEFAULT_SUPABASE_URL.trim().isEmpty()) {
            return cleanUrl(DEFAULT_SUPABASE_URL);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return cleanUrl(prefs.getString(KEY_URL, ""));
    }

    public static String getSupabaseKey(Context context) {
        if (!DEFAULT_SUPABASE_ANON_KEY.trim().isEmpty()) {
            return DEFAULT_SUPABASE_ANON_KEY.trim();
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_KEY, "").trim();
    }

    public static void saveConfig(Context context, String url, String anonKey) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(KEY_URL, cleanUrl(url))
                .putString(KEY_KEY, anonKey != null ? anonKey.trim() : "")
                .apply();
    }

    public static boolean isConfigured(Context context) {
        return !getSupabaseUrl(context).isEmpty() && !getSupabaseKey(context).isEmpty();
    }

    private static String cleanUrl(String url) {
        if (url == null) return "";
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
