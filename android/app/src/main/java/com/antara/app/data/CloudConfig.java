package com.antara.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.antara.app.BuildConfig;

/**
 * Cloud & Email configuration for optional Supabase sync and EmailJS email delivery.
 */
public class CloudConfig {

    // Optional build-time defaults injected via BuildConfig (from GitHub Secrets / local.properties)
    public static final String DEFAULT_SUPABASE_URL = BuildConfig.SUPABASE_URL;
    public static final String DEFAULT_SUPABASE_ANON_KEY = BuildConfig.SUPABASE_ANON_KEY;

    // Optional build-time defaults for EmailJS (free Gmail/Outlook email sending)
    public static final String DEFAULT_EMAILJS_SERVICE_ID = BuildConfig.EMAILJS_SERVICE_ID;
    public static final String DEFAULT_EMAILJS_TEMPLATE_ID = BuildConfig.EMAILJS_TEMPLATE_ID;
    public static final String DEFAULT_EMAILJS_PUBLIC_KEY = BuildConfig.EMAILJS_PUBLIC_KEY;
    public static final String DEFAULT_EMAILJS_PRIVATE_KEY = BuildConfig.EMAILJS_PRIVATE_KEY;

    private static final String PREFS = "antara_cloud_config";
    private static final String KEY_URL = "supabase_url";
    private static final String KEY_KEY = "supabase_anon_key";
    private static final String KEY_EJS_SERVICE = "emailjs_service_id";
    private static final String KEY_EJS_TEMPLATE = "emailjs_template_id";
    private static final String KEY_EJS_PUBLIC = "emailjs_public_key";
    private static final String KEY_EJS_PRIVATE = "emailjs_private_key";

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

    public static String getEmailJsServiceId(Context context) {
        if (!DEFAULT_EMAILJS_SERVICE_ID.trim().isEmpty()) return DEFAULT_EMAILJS_SERVICE_ID.trim();
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EJS_SERVICE, "").trim();
    }

    public static String getEmailJsTemplateId(Context context) {
        if (!DEFAULT_EMAILJS_TEMPLATE_ID.trim().isEmpty()) return DEFAULT_EMAILJS_TEMPLATE_ID.trim();
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EJS_TEMPLATE, "").trim();
    }

    public static String getEmailJsPublicKey(Context context) {
        if (!DEFAULT_EMAILJS_PUBLIC_KEY.trim().isEmpty()) return DEFAULT_EMAILJS_PUBLIC_KEY.trim();
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EJS_PUBLIC, "").trim();
    }

    public static String getEmailJsPrivateKey(Context context) {
        if (!DEFAULT_EMAILJS_PRIVATE_KEY.trim().isEmpty()) return DEFAULT_EMAILJS_PRIVATE_KEY.trim();
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EJS_PRIVATE, "").trim();
    }

    public static void saveEmailJsConfig(Context context, String serviceId, String templateId, String publicKey) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_EJS_SERVICE, serviceId != null ? serviceId.trim() : "")
                .putString(KEY_EJS_TEMPLATE, templateId != null ? templateId.trim() : "")
                .putString(KEY_EJS_PUBLIC, publicKey != null ? publicKey.trim() : "")
                .apply();
    }

    public static boolean isEmailJsConfigured(Context context) {
        return !getEmailJsServiceId(context).isEmpty()
                && !getEmailJsTemplateId(context).isEmpty()
                && !getEmailJsPublicKey(context).isEmpty();
    }

    private static String cleanUrl(String url) {
        if (url == null) return "";
        String trimmed = url.trim();
        if (!trimmed.isEmpty() && !trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "https://" + trimmed;
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/rest/v1")) {
            trimmed = trimmed.substring(0, trimmed.length() - "/rest/v1".length());
        } else if (trimmed.endsWith("/auth/v1")) {
            trimmed = trimmed.substring(0, trimmed.length() - "/auth/v1".length());
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
