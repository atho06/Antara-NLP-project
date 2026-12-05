package com.antara.app.nlp;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.antara.app.models.ChatMessage;
import com.antara.app.utils.NetworkHelper;
import com.antara.app.utils.PersonaHelper;
import com.antara.app.utils.TimeSyncHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Privacy-preserving Gemini chat client for Antara.
 * - Scrubs all PII on-device via PiiScrubber before sending.
 * - Sends only the last 6 anonymized turns + focus topic + optional cycle context.
 * - Uses current Gemini 3 models with JSON structured output & minimal thinking for fast, complete replies.
 * - Never leaks raw JSON, HTTP codes, or "timeout" errors into user chat bubbles.
 */
public class LlmChatService {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final String[] GEMINI_MODELS = {
            "gemini-3.5-flash-lite",
            "gemini-3.6-flash",
            "gemini-3.1-flash-lite"
    };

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
        generateReplyAsync(context, history, category, menstrualPhase, userName, trustedContactName, -1, callback);
    }

    public static void generateReplyAsync(final Context context,
                                          final List<ChatMessage> history,
                                          final String category,
                                          final String menstrualPhase,
                                          final String userName,
                                          final String trustedContactName,
                                          final int remainingSeconds,
                                          final Callback callback) {
        generateReplyAsync(context, history, category, menstrualPhase, userName, trustedContactName, remainingSeconds, "", callback);
    }

    public static void generateReplyAsync(final Context context,
                                          final List<ChatMessage> history,
                                          final String category,
                                          final String menstrualPhase,
                                          final String userName,
                                          final String trustedContactName,
                                          final int remainingSeconds,
                                          final String personaKey,
                                          final Callback callback) {
        final Context appCtx = context.getApplicationContext();
        if (!NetworkHelper.isOnline(appCtx)) {
            postError(callback, "Connection lost. Please check your internet connection and tap Retry.");
            return;
        }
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

        final String systemPrompt = buildSystemPrompt(category, menstrualPhase, remainingSeconds, personaKey);

        EXECUTOR.execute(() -> {
            try {
                String rawContent = callGemini(apiKey, systemPrompt, recentScrubbed);
                if (rawContent == null || rawContent.trim().isEmpty()) {
                    postError(callback, "Couldn't reach Antara right now. Please tap Retry in a moment.");
                    return;
                }

                final LlmReply parsed = parseLlmJson(rawContent);
                if (parsed.replyText.isEmpty()) {
                    postError(callback, "Antara had trouble phrasing that reply. Please tap Retry.");
                    return;
                }

                MAIN_HANDLER.post(() -> {
                    if (callback != null) callback.onSuccess(parsed);
                });
            } catch (SocketTimeoutException ste) {
                postError(callback, NetworkHelper.isOnline(appCtx)
                        ? "Antara is taking a little longer than usual to reply. Please check your internet connection or tap Retry."
                        : "Connection lost. Please check your internet connection and tap Retry.");
            } catch (IOException ioe) {
                postError(callback, NetworkHelper.isOnline(appCtx)
                        ? "Couldn't reach Antara right now. Please check your internet connection and tap Retry."
                        : "Connection lost. Please check your internet connection and tap Retry.");
            } catch (Exception e) {
                postError(callback, NetworkHelper.isOnline(appCtx)
                        ? "Antara couldn't respond just now. Please tap Retry in a moment."
                        : "Connection lost. Please check your internet connection and tap Retry.");
            }
        });
    }

    private static void postError(final Callback callback, final String msg) {
        MAIN_HANDLER.post(() -> {
            if (callback != null) callback.onError(msg);
        });
    }

    private static String buildSystemPrompt(String category, String cycleContext, int remainingSeconds, String personaKey) {
        String topic = (category != null) ? category.replace('_', ' ') : "daily routine";
        PersonaHelper.Persona persona = PersonaHelper.getOrDefault(personaKey);
        StringBuilder sb = new StringBuilder();
        sb.append("You are ").append(persona.name).append(" (").append(persona.roleTitle)
          .append("), a warm, perceptive, caring reflection companion for women inside Antara. ");
        sb.append("Persona voice guidance: ").append(persona.promptGuidance).append(" ");
        sb.append("STRICT ROLE RULES:\n");
        sb.append("1. YOU (").append(persona.name).append(") are the supportive listener guiding the reflection. NEVER talk about your own feelings or ask the user to comfort/advise you.\n");
        if (remainingSeconds >= 0 && remainingSeconds <= 75) {
            sb.append("2. SESSION WIND-DOWN (IMPORTANT — ONLY ~").append(remainingSeconds).append(" SECONDS REMAINING): ")
              .append("Gently let the user know this reflection session is nearing its close, acknowledge what they shared warmly, and help bring the conversation to a calm, grounded landing within the remaining moments. ")
              .append("Do NOT open heavy new topics or deep unresolved questions. Also kindly remind them they can extend the session duration if they wish to keep talking. ")
              .append("End \"reply\" with ONE gentle closing/check-in question (e.g., asking for a closing takeaway or whether they'd like to wrap up or extend time).\n");
            sb.append("3. In \"options\": write 3 SHORT FIRST-PERSON USER REPLIES (2 to 6 words each) from the USER's point of view that match wrapping up or extending, e.g. [\"Extend session (+5 min)\", \"One gentle takeaway\", \"I'm ready to wrap up\"].\n");
        } else {
            sb.append("2. In \"reply\": write 2-3 natural, empathetic sentences directly responding to what the user shared, and ALWAYS end \"reply\" with ONE caring, clear open question about the user's experience or feelings.\n");
            sb.append("3. In \"options\": write 3 SHORT FIRST-PERSON USER REPLIES (2 to 6 words each) from the USER's point of view (using \"I\", \"my\", \"me\", or direct personal answers) that directly answer the EXACT question at the end of \"reply\".\n");
        }
        sb.append("   - NEVER put questions or '?' in \"options\". NEVER put advice or listener prompts like 'Tell me more' or 'How do you feel?' in \"options\".\n");
        sb.append("   - Example: if \"reply\" asks \"What part of today felt heaviest for you?\", good \"options\" are [\"Work felt nonstop\", \"I feel drained inside\", \"Someone upset me\"].\n");
        sb.append("Focus topic: ").append(topic).append(". ");
        sb.append(TimeSyncHelper.buildLlmRealTimeContext()).append(" ");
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

    private static String callGemini(String apiKey,
                                     String systemPrompt,
                                     List<ChatMessage> messages) throws Exception {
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
            throw new IllegalStateException("No user prompt found");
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

        // Ensure complete structured JSON and minimal thinking latency
        JSONObject genConfig = new JSONObject();
        genConfig.put("responseMimeType", "application/json");
        genConfig.put("maxOutputTokens", 700);
        genConfig.put("temperature", 0.7);
        JSONObject thinkingConfig = new JSONObject();
        thinkingConfig.put("thinkingLevel", "MINIMAL");
        genConfig.put("thinkingConfig", thinkingConfig);

        JSONObject responseSchema = new JSONObject();
        responseSchema.put("type", "object");
        JSONObject props = new JSONObject();
        props.put("reply", new JSONObject().put("type", "string"));
        props.put("options", new JSONObject()
                .put("type", "array")
                .put("items", new JSONObject().put("type", "string")));
        responseSchema.put("properties", props);
        JSONArray reqFields = new JSONArray();
        reqFields.put("reply");
        reqFields.put("options");
        responseSchema.put("required", reqFields);
        genConfig.put("responseJsonSchema", responseSchema);

        body.put("generationConfig", genConfig);

        Exception lastError = null;
        for (int i = 0; i < GEMINI_MODELS.length; i++) {
            String model = GEMINI_MODELS[i];
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    return callGeminiModel(apiKey, model, body);
                } catch (SocketTimeoutException ste) {
                    lastError = ste;
                    if (attempt == 0) continue; // Retry once on transient timeout
                } catch (GeminiHttpException e) {
                    lastError = e;
                    boolean canTryNextModel = (e.code == 404 || e.code == 503 || e.code == 429 || e.code == 400);
                    if (!canTryNextModel) {
                        throw e;
                    }
                    break; // Move directly to next model
                }
            }
        }
        throw (lastError != null) ? lastError : new IOException("Unable to reach Gemini");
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
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("x-goog-api-key", apiKey);
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String errBody = readStreamSafe(conn.getErrorStream());
                throw new GeminiHttpException(code, errBody);
            }

            String resp = readStream(conn.getInputStream());
            JSONObject root = new JSONObject(resp);
            JSONArray parts = root.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts");

            StringBuilder textOut = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject part = parts.getJSONObject(i);
                if (part.optBoolean("thought", false)) continue;
                String t = part.optString("text", "");
                if (!t.isEmpty()) textOut.append(t);
            }
            return textOut.toString();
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
        String trimmed = raw != null ? raw.trim() : "";
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
            }
        }

        // 1. Clean complete JSON parse
        try {
            int braceStart = trimmed.indexOf('{');
            int braceEnd = trimmed.lastIndexOf('}');
            if (braceStart != -1 && braceEnd > braceStart) {
                JSONObject obj = new JSONObject(trimmed.substring(braceStart, braceEnd + 1));
                String reply = obj.optString("reply", "").trim();
                List<String> options = extractOptionsArray(obj.optJSONArray("options"));
                fillDefaultOptions(options);
                if (!reply.isEmpty()) {
                    return new LlmReply(reply, options);
                }
            }
        } catch (Exception ignored) {}

        // 2. Fallback extraction if JSON was truncated (never expose raw '{ "reply": ...' text!)
        String extractedReply = extractReplyFromPartialJson(trimmed);
        if (!extractedReply.isEmpty()) {
            List<String> opts = extractPartialOptions(trimmed);
            fillDefaultOptions(opts);
            return new LlmReply(extractedReply, opts);
        }

        // 3. Final safety scrub so raw JSON syntax never reaches a user bubble
        if (trimmed.startsWith("{") || trimmed.startsWith("[") || trimmed.contains("\"reply\"")) {
            return new LlmReply("", new ArrayList<>());
        }

        List<String> defaults = new ArrayList<>();
        fillDefaultOptions(defaults);
        return new LlmReply(trimmed, defaults);
    }

    private static String extractReplyFromPartialJson(String text) {
        Matcher complete = Pattern.compile("\"reply\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(text);
        if (complete.find()) {
            return unescapeJsonString(complete.group(1)).trim();
        }
        Matcher truncated = Pattern.compile("\"reply\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)$").matcher(text);
        if (truncated.find()) {
            String partial = unescapeJsonString(truncated.group(1)).trim();
            // Trim incomplete trailing word if cut mid-word
            int lastPunct = Math.max(partial.lastIndexOf('.'), Math.max(partial.lastIndexOf('?'), partial.lastIndexOf('!')));
            if (lastPunct > 20) {
                partial = partial.substring(0, lastPunct + 1);
            }
            return partial;
        }
        return "";
    }

    private static List<String> extractPartialOptions(String text) {
        List<String> options = new ArrayList<>();
        int optIdx = text.indexOf("\"options\"");
        if (optIdx != -1) {
            String tail = text.substring(optIdx);
            Matcher m = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"").matcher(tail);
            boolean firstIsKey = true;
            while (m.find() && options.size() < 3) {
                String val = unescapeJsonString(m.group(1)).trim();
                if (firstIsKey && "options".equalsIgnoreCase(val)) {
                    firstIsKey = false;
                    continue;
                }
                firstIsKey = false;
                if (!val.isEmpty() && !looksLikeTherapistPrompt(val)) {
                    options.add(val);
                }
            }
        }
        return options;
    }

    private static List<String> extractOptionsArray(JSONArray optArr) {
        List<String> options = new ArrayList<>();
        if (optArr != null) {
            for (int i = 0; i < optArr.length() && options.size() < 3; i++) {
                String opt = optArr.optString(i, "").trim();
                if (!opt.isEmpty() && !looksLikeTherapistPrompt(opt)) {
                    options.add(opt);
                }
            }
        }
        return options;
    }

    private static void fillDefaultOptions(List<String> options) {
        List<String> defaults = Arrays.asList("Yeah, that feels true", "It's been building up", "I need a quiet moment");
        for (String def : defaults) {
            if (options.size() >= 3) break;
            if (!options.contains(def)) options.add(def);
        }
    }

    private static String unescapeJsonString(String s) {
        return s.replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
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
