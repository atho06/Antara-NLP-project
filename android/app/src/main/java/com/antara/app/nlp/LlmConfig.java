package com.antara.app.nlp;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Configuration for the conversational LLM provider (Groq, Gemini, or self-hosted Ollama).
 */
public class LlmConfig {

    public static final String PROVIDER_GROQ = "groq";
    public static final String PROVIDER_GEMINI = "gemini";
    public static final String PROVIDER_OLLAMA = "ollama";

    // Optional build-time defaults (if you want an APK pre-configured for testers)
    public static final String DEFAULT_PROVIDER = PROVIDER_GEMINI;
    public static final String DEFAULT_API_KEY = "";
    public static final String DEFAULT_ENDPOINT = "";

    private static final String PREFS = "antara_llm_config";
    private static final String KEY_PROVIDER = "llm_provider";
    private static final String KEY_API_KEY = "llm_api_key";
    private static final String KEY_ENDPOINT = "llm_endpoint";

    public static String getProvider(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_PROVIDER, DEFAULT_PROVIDER);
    }

    public static String getApiKey(Context context) {
        if (!DEFAULT_API_KEY.trim().isEmpty()) {
            return DEFAULT_API_KEY.trim();
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_API_KEY, "").trim();
    }

    public static String getEndpoint(Context context) {
        if (!DEFAULT_ENDPOINT.trim().isEmpty()) {
            return DEFAULT_ENDPOINT.trim();
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_ENDPOINT, "").trim();
    }

    public static void saveConfig(Context context, String provider, String apiKey, String endpoint) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(KEY_PROVIDER, provider != null ? provider : PROVIDER_GROQ)
                .putString(KEY_API_KEY, apiKey != null ? apiKey.trim() : "")
                .putString(KEY_ENDPOINT, endpoint != null ? endpoint.trim() : "")
                .apply();
    }

    public static boolean isConfigured(Context context) {
        String provider = getProvider(context);
        if (PROVIDER_OLLAMA.equals(provider)) {
            return !getEndpoint(context).isEmpty();
        }
        return !getApiKey(context).isEmpty();
    }
}
