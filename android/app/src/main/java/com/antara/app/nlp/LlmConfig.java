package com.antara.app.nlp;

import android.content.Context;

import com.antara.app.BuildConfig;

/**
 * Developer-configured Gemini API settings (injected at build time via BuildConfig).
 * End users never have to enter an API key.
 */
public class LlmConfig {

    public static String getApiKey(Context context) {
        return BuildConfig.GEMINI_API_KEY != null ? BuildConfig.GEMINI_API_KEY.trim() : "";
    }

    public static boolean isConfigured(Context context) {
        return !getApiKey(context).isEmpty();
    }
}
