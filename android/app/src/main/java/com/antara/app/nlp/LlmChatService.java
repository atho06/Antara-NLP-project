package com.antara.app.nlp;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.antara.app.models.ChatMessage;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Privacy-preserving LLM chat client for Antara.
 * - Scrubs all PII on-device via PiiScrubber before sending.
 * - Sends only the last 6 anonymized turns + focus topic + optional cycle context.
 * - Never attaches user ID, email, or journal history.
 * - No random/hardcoded fallback: reports errors cleanly so the user can retry.
 */
public class LlmChatService {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static class LlmReply {
        public final String replyText;
        public final List<String> quickOptions;

        public LlmReply(String replyText, List<String> quickOptions) {
            this.replyText = replyText;
            this.quickOptions = quickOptions;
        }
    }

    public interface Callback {
        void onSuccess(LlmReply reply);
        void onError(String errorMessage);
    }

    public static void generateReplyAsync(final Context context,
                                          final List<ChatMessage> history,
                                          final String category,
                                          final String menstrualPhase,
                                          final String userName,
                                          final String trustedContactName,
                                          final Callback callback) {
        final Context appCtx = context.getApplicationContext();
        if (!LlmConfig.isConfigured(appCtx)) {
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onError("AI companion is not configured yet. Add a free Groq or Gemini API key in Settings → AI Companion.");
                }
            });
            return;
        }

        // Snapshot last 6 messages and scrub PII on-device
        final List<ChatMessage> recentScrubbed = new ArrayList<>();
        int start = Math.max(0, history.size() - 6);
        for (int i = start; i < history.size(); i++) {
            ChatMessage m = history.get(i);
            String scrubbed = PiiScrubber.scrub(m.getText(), userName, trustedContactName);
            recentScrubbed.add(new ChatMessage(scrubbed, m.isUser(), m.getEmotion(), m.isCrisis()));
        }

        final String systemPrompt = buildSystemPrompt(category, menstrualPhase);
        final String provider = LlmConfig.getProvider(appCtx);
        final String apiKey = LlmConfig.getApiKey(appCtx);
        final String customEndpoint = LlmConfig.getEndpoint(appCtx);

        EXECUTOR.execute(() -> {
            try {
                String rawContent;
                if (LlmConfig.PROVIDER_GEMINI.equals(provider)) {
                    rawContent = callGemini(apiKey, systemPrompt, recentScrubbed);
                } else if (LlmConfig.PROVIDER_OLLAMA.equals(provider)) {
                    rawContent = callOpenAiCompatible(customEndpoint, apiKey, "llama3.1", systemPrompt, recentScrubbed);
                } else {
                    String url = customEndpoint.isEmpty()
                            ? "https://api.groq.com/openai/v1/chat/completions"
                            : customEndpoint;
                    rawContent = callOpenAiCompatible(url, apiKey, "llama-3.3-70b-versatile", systemPrompt, recentScrubbed);
                }

                if (rawContent == null || rawContent.trim().isEmpty()) {
                    postError(callback, "Couldn't reach Antara's reflection assistant right now. Please check your internet and try again.");
                    return;
                }

                final LlmReply parsed = parseLlmJson(rawContent);
                MAIN_HANDLER.post(() -> {
                    if (callback != null) callback.onSuccess(parsed);
                });
            } catch (Exception e) {
                postError(callback, "Connection interrupted. Please check your internet and tap Retry.");
            }
        });
    }

    private static void postError(final Callback callback, final String msg) {
        MAIN_HANDLER.post(() -> {
            if (callback != null) callback.onError(msg);
        });
    }

    private static String buildSystemPrompt(String category, String menstrualPhase) {
        String topic = (category != null) ? category.replace('_', ' ') : "daily routine";
        StringBuilder sb = new StringBuilder();
        sb.append("You are Antara, a warm, gentle, grounded reflection companion for women. ");
        sb.append("You listen with empathy, never judge, never give medical diagnoses, and never sound robotic or clinical. ");
        sb.append("Focus topic: ").append(topic).append(". ");
        if (menstrualPhase != null && !menstrualPhase.isEmpty() && !"not_tracking".equals(menstrualPhase)) {
            sb.append("Optional cycle context (keep subtle and supportive, do not over-mention): ")
              .append(menstrualPhase.replace('_', ' ')).append(". ");
        }
        sb.append("Respond directly and thoughtfully to what the user just shared in 2-3 calm, natural sentences, ending with one gentle open question or reflection prompt. ");
        sb.append("Return ONLY valid JSON with this exact format: ");
        sb.append("{\"reply\": \"your empathetic response\", \"options\": [\"short option 1\", \"short option 2\", \"short option 3\"]}");
        return sb.toString();
    }

    private static String callOpenAiCompatible(String endpointUrl,
                                               String apiKey,
                                               String model,
                                               String systemPrompt,
                                               List<ChatMessage> messages) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("temperature", 0.7);
        body.put("max_tokens", 300);

        JSONArray msgArr = new JSONArray();
        JSONObject sysObj = new JSONObject();
        sysObj.put("role", "system");
        sysObj.put("content", systemPrompt);
        msgArr.put(sysObj);

        for (ChatMessage m : messages) {
            JSONObject obj = new JSONObject();
            obj.put("role", m.isUser() ? "user" : "assistant");
            obj.put("content", m.getText());
            msgArr.put(obj);
        }
        body.put("messages", msgArr);

        HttpURLConnection conn = (HttpURLConnection) new URL(endpointUrl).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            if (apiKey != null && !apiKey.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            }
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;

            String resp = readStream(conn.getInputStream());
            JSONObject root = new JSONObject(resp);
            return root.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");
        } finally {
            conn.disconnect();
        }
    }

    private static String callGemini(String apiKey,
                                     String systemPrompt,
                                     List<ChatMessage> messages) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;

        JSONObject body = new JSONObject();
        JSONObject sysInstr = new JSONObject();
        JSONArray sysParts = new JSONArray();
        sysParts.put(new JSONObject().put("text", systemPrompt));
        sysInstr.put("parts", sysParts);
        body.put("system_instruction", sysInstr);

        JSONArray contents = new JSONArray();
        for (ChatMessage m : messages) {
            JSONObject item = new JSONObject();
            item.put("role", m.isUser() ? "user" : "model");
            JSONArray parts = new JSONArray();
            parts.put(new JSONObject().put("text", m.getText()));
            item.put("parts", parts);
            contents.put(item);
        }
        body.put("contents", contents);

        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;

            String resp = readStream(conn.getInputStream());
            JSONObject root = new JSONObject(resp);
            return root.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text");
        } finally {
            conn.disconnect();
        }
    }

    private static LlmReply parseLlmJson(String raw) {
        String trimmed = raw.trim();
        // Strip markdown code fences if present
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
            }
        }

        try {
            int braceStart = trimmed.indexOf('{');
            int braceEnd = trimmed.lastIndexOf('}');
            if (braceStart != -1 && braceEnd > braceStart) {
                JSONObject obj = new JSONObject(trimmed.substring(braceStart, braceEnd + 1));
                String reply = obj.optString("reply", "").trim();
                List<String> options = new ArrayList<>();
                JSONArray optArr = obj.optJSONArray("options");
                if (optArr != null) {
                    for (int i = 0; i < Math.min(3, optArr.length()); i++) {
                        String opt = optArr.optString(i, "").trim();
                        if (!opt.isEmpty()) options.add(opt);
                    }
                }
                if (!reply.isEmpty()) {
                    return new LlmReply(reply, options);
                }
            }
        } catch (Exception ignored) {}

        return new LlmReply(trimmed, Arrays.asList("Tell me more", "That resonates", "Let's pause here"));
    }

    private static String readStream(InputStream is) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        return sb.toString();
    }
}
