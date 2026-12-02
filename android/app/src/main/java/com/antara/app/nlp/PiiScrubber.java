package com.antara.app.nlp;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * On-device PII scrubber that removes personal identifiers (emails, phone numbers,
 * URLs, handles, and known user/contact names) BEFORE sending text to an external LLM.
 */
public class PiiScrubber {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}");

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?:\\+?\\d{1,3}[\\s\\-]?)?(?:\\(?\\d{3,5}\\)?[\\s\\-]?)?\\d{3,5}[\\s\\-]?\\d{4,5}");

    private static final Pattern URL_PATTERN = Pattern.compile(
            "https?://\\S+|www\\.\\S+", Pattern.CASE_INSENSITIVE);

    private static final Pattern HANDLE_PATTERN = Pattern.compile(
            "(?<!\\w)@[a-zA-Z0-9_\\.]{2,}");

    // Matches "my name is Priya", "I met Rahul", "with Ananya", etc. (capitalized proper nouns)
    private static final Pattern INTRO_NAME_PATTERN = Pattern.compile(
            "\\b(my name is|call me|named)\\s+([A-Z][a-z]{1,20})\\b");

    public static String scrub(String text, String userName, String trustedContactName) {
        if (text == null || text.trim().isEmpty()) return "";
        String cleaned = text;

        cleaned = EMAIL_PATTERN.matcher(cleaned).replaceAll("[EMAIL]");
        cleaned = URL_PATTERN.matcher(cleaned).replaceAll("[LINK]");
        cleaned = HANDLE_PATTERN.matcher(cleaned).replaceAll("[HANDLE]");
        cleaned = PHONE_PATTERN.matcher(cleaned).replaceAll("[PHONE]");

        Matcher m = INTRO_NAME_PATTERN.matcher(cleaned);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + " [NAME]"));
        }
        m.appendTail(sb);
        cleaned = sb.toString();

        if (userName != null && userName.trim().length() >= 2) {
            String first = userName.trim().split("\\s+")[0];
            if (first.length() >= 2) {
                cleaned = cleaned.replaceAll("(?i)\\b" + Pattern.quote(first) + "\\b", "[USER]");
            }
        }

        if (trustedContactName != null && trustedContactName.trim().length() >= 2
                && !"Trusted contact".equalsIgnoreCase(trustedContactName.trim())) {
            String first = trustedContactName.trim().split("\\s+")[0];
            if (first.length() >= 2) {
                cleaned = cleaned.replaceAll("(?i)\\b" + Pattern.quote(first) + "\\b", "[TRUSTED_PERSON]");
            }
        }

        return cleaned;
    }
}
