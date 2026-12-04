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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Privacy-preserving Gemini chat client for Antara.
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
        final String apiKey = LlmConfig.getApiKey(appCtx);
        if (apiKey.isEmpty()) {
            MAIN_HANDLER.post(() -> {
                if (callback != null) {
                    callback.onError("Antara's reflection assistant is temporarily unavailable. Please try again later.");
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

        EXECUTOR.execute(() -> {
            try {
                String rawContent = callGemini(apiKey, systemPrompt, recentScrubbed);
                if (rawContent == null || rawContent.trim().isEmpty()) {
                    postError(callback, "Couldn't reach Antara's reflection assistant right now. Please try again.");
                    return;
                }

                final LlmReply parsed = parseLlmJson(rawContent);
                MAIN_HANDLER.post(() -> {
                    if (callback != null) callback.onSuccess(parsed);
                });
            } catch (Exception e) {
                String detail = (e.getMessage() != null && !e.getMessage().isEmpty())
                        ? e.getMessage()
                        : "Connection interrupted. Please check your internet and tap Retry.";
                postError(callback, detail);
            }
        });
    }

    private static void postError(final Callback callback, final String msg) {
        MAIN_HANDLER.post(() -> {
            if (callback != null) callback.onError(msg);
        });
    }

    private static String buildSystemPrompt(String category, String cycleContext) {
        String topic = (category != null) ? category.replace('_', ' ') : "daily routine";
        StringBuilder sb = new StringBuilder();
        sb.append("You are Antara, a warm, perceptive, caring reflection companion for women. ");
        sb.append("STRICT ROLE RULES:\n");
        sb.append("1. YOU (Antara) are the supportive listener guiding the reflection. NEVER talk about your own feelings or ask the user to comfort/advise you.\n");
        sb.append("2. In \"reply\": write 2-3 natural, empathetic sentences directly responding to what the user shared, and ALWAYS end \"reply\" with ONE caring, clear open question about the user's experience or feelings.\n");
        sb.append("3. In \"options\": write 3 SHORT FIRST-PERSON USER REPLIES (2 to 6 words each) from the USER's point of view (using \"I\", \"my\", \"me\", or direct personal answers) that directly answer the EXACT question at the end of \"reply\".\n");
        sb.append("   - NEVER put questions or '?' in \"options\". NEVER put advice or listener prompts like 'Tell me more' or 'How do you feel?' in \"options\".\n");
        sb.append("   - Example: if \"reply\" asks \"What part of today felt heaviest for you?\", good \"options\" are [\"Work felt nonstop\", \"I feel drained inside\", \"Someone upset me\"].\n");
        sb.append("Focus topic: ").append(topic).append(". ");
        if (cycleContext != null && !cycleContext.trim().isEmpty() && !"not_tracking".equals(cycleContext.trim())) {
            if (cycleContext.contains("User cycle context:")) {
                sb.append(cycleContext.trim()).append(" ");
            } else {
                sb.append("Cycle context (validate emotions gently around hormonal shifts, never dismiss them, never give medical diagnoses): ")
                  .append(cycleContext.replace('_', ' ')).append(". ");
            }
        }
        sb.append("Return ONLY valid JSON: {\"reply\": \"...\", \"options\": [\"...\", \"...\", \"...\"]}");
        return sb.toString();
    }

    private static final String[] GEMINI_MODELS = {
            "gemini-3.5-flash-lite",
            "gemini-2.5-flash-lite"
    };

    private static String callGemini(String apiKey,
                                     String systemPrompt,
                                     List<ChatMessage> messages) throws Exception {
        // Normalize conversation turns:
        // 1. Merge consecutive messages of the same role.
        // 2. Move any leading model turns into systemPrompt so contents starts with "user".
        // 3. Ensure contents ends with a "user" turn (never prefilled model output).
        List<String> normRoles = new ArrayList<>();
        List<String> normTexts = new ArrayList<>();
        for (ChatMessage m : messages) {
            if (m == null || m.getText() == null) continue;
            String text = m.getText().trim();
            if (text.isEmpty()) continue;
            String role = m.isUser() ? "user" : "model";
            int lastIdx = normRoles.size() - 1;
            if (lastIdx >= 0 && normRoles.get(lastIdx).equals(role)) {
                normTexts.set(lastIdx, normTexts.get(lastIdx) + "\n\n" + text);
            } else {
                normRoles.add(role);
                normTexts.add(text);
            }
        }

        String effectiveSystemPrompt = systemPrompt;
        while (!normRoles.isEmpty() && "model".equals(normRoles.get(0))) {
            String opening = normTexts.remove(0);
            normRoles.remove(0);
            effectiveSystemPrompt += "\nContext (opening message already shown to user): " + opening;
        }
        while (!normRoles.isEmpty() && "model".equals(normRoles.get(normRoles.size() - 1))) {
            normRoles.remove(normRoles.size() - 1);
            normTexts.remove(normTexts.size() - 1);
        }
        if (normRoles.isEmpty()) {
            throw new Exception("Please type a message to start reflecting.");
        }

        JSONObject body = new JSONObject();
        JSONObject sysInstr = new JSONObject();
        JSONArray sysParts = new JSONArray();
        sysParts.put(new JSONObject().put("text", effectiveSystemPrompt));
        sysInstr.put("parts", sysParts);
        body.put("system_instruction", sysInstr);

        JSONArray contents = new JSONArray();
        for (int i = 0; i < normRoles.size(); i++) {
            JSONObject item = new JSONObject();
            item.put("role", normRoles.get(i));
            JSONArray parts = new JSONArray();
            parts.put(new JSONObject().put("text", normTexts.get(i)));
            item.put("parts", parts);
            contents.put(item);
        }
        body.put("contents", contents);

        Exception lastError = null;
        for (int i = 0; i < GEMINI_MODELS.length; i++) {
            try {
                return callGeminiModel(apiKey, GEMINI_MODELS[i], body);
            } catch (GeminiHttpException e) {
                lastError = e;
                boolean canRetryModel = (e.code == 404 || e.code == 503 || e.code == 429);
                if (!canRetryModel || i == GEMINI_MODELS.length - 1) {
                    throw e;
                }
            }
        }
        throw (lastError != null) ? lastError : new Exception("Unable to reach Gemini right now.");
    }

    private static class GeminiHttpException extends Exception {
        final int code;

        GeminiHttpException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    private static String callGeminiModel(String apiKey, String model, JSONObject body) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";

        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("x-goog-api-key", apiKey);
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String errBody = readStreamSafe(conn.getErrorStream());
                String errMsg = errBody;
                try {
                    JSONObject errJson = new JSONObject(errBody);
                    if (errJson.has("error")) {
                        errMsg = errJson.getJSONObject("error").optString("message", errBody);
                    }
                } catch (Exception ignored) {}
                throw new GeminiHttpException(code, "Gemini (" + code + ", " + model + "): " + errMsg);
            }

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

    private static String readStreamSafe(InputStream is) {
        if (is == null) return "";
        try {
            return readStream(is).trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static LlmReply parseLlmJson(String raw) {
        String trimmed = raw.trim();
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
                    for (int i = 0; i < optArr.length() && options.size() < 3; i++) {
                        String opt = optArr.optString(i, "").trim();
                        if (!opt.isEmpty() && !looksLikeTherapistPrompt(opt)) {
                            options.add(opt);
                        }
                    }
                }
                List<String> defaults = Arrays.asList("Yeah, that feels true", "It's been building up", "I need a quiet moment");
                for (String def : defaults) {
                    if (options.size() >= 3) break;
                    if (!options.contains(def)) options.add(def);
                }
                if (!reply.isEmpty()) {
                    return new LlmReply(reply, options);
                }
            }
        } catch (Exception ignored) {}

        return new LlmReply(trimmed, Arrays.asList("Yeah, that feels true", "It's been building up", "I'm still processing it"));
    }

    private static boolean looksLikeTherapistPrompt(String opt) {
        String lower = opt.toLowerCase(Locale.ROOT).trim();
        if (lower.contains("?")) return true;
        return lower.startsWith("how ")
                || lower.startsWith("what ")
                || lower.startsWith("why ")
                || lower.startsWith("tell me")
                || lower.startsWith("have you")
                || lower.startsWith("can you")
                || lower.startsWith("would you")
                || lower.startsWith("try ");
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
