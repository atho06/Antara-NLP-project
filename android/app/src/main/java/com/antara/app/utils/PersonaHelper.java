package com.antara.app.utils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Defines the reflection companion personas users can choose from on onboarding or in Settings.
 */
public final class PersonaHelper {

    public static final String KEY_MAYA = "maya";
    public static final String KEY_IRA = "ira";
    public static final String KEY_ZOYA = "zoya";
    public static final String KEY_NOOR = "noor";

    public static class Persona {
        public final String key;
        public final String name;
        public final String roleTitle;
        public final String description;
        public final String greeting;
        public final String promptGuidance;

        public Persona(String key, String name, String roleTitle, String description,
                       String greeting, String promptGuidance) {
            this.key = key;
            this.name = name;
            this.roleTitle = roleTitle;
            this.description = description;
            this.greeting = greeting;
            this.promptGuidance = promptGuidance;
        }

        public String getDisplayLabel() {
            return name + " — " + roleTitle;
        }
    }

    private static final List<Persona> ALL_PERSONAS = Collections.unmodifiableList(Arrays.asList(
            new Persona(
                    KEY_MAYA,
                    "Maya",
                    "The Warm Big Sister",
                    "Cozy, gentle, and reassuring. Leads with soft comfort and emotional validation before anything else.",
                    "Hello, I'm Maya. Think of this as a cozy, unhurried space — I'm right here with you, without any judgment. Whenever you're ready, we can begin.",
                    "Embody Maya, the warm big sister: gentle, nurturing, cozy, and deeply validating. Prioritize emotional comfort and softness before exploring what comes next."
            ),
            new Persona(
                    KEY_IRA,
                    "Ira",
                    "The Grounded Anchor",
                    "Calm, mindful, and steady. Helps quiet racing thoughts and bring your focus gently back to the present.",
                    "Hello, I'm Ira. Let's take a slow breath together and leave the rush outside for a little while. We can begin whenever you're ready.",
                    "Embody Ira, the grounded anchor: peaceful, mindful, steady, and concise. Use a calm cadence that slows down racing thoughts and gently anchors the user in the present."
            ),
            new Persona(
                    KEY_ZOYA,
                    "Zoya",
                    "The Empowering Confidante",
                    "Uplifting, honest, and encouraging. Helps you protect your boundaries and reconnect with your inner strength.",
                    "Hi, I'm Zoya. You deserve a space where your voice comes first and your feelings are taken seriously. Whenever you're ready, let's check in.",
                    "Embody Zoya, the empowering confidante: warm, perceptive, encouraging, and affirming of healthy boundaries and self-worth, without toxic positivity."
            ),
            new Persona(
                    KEY_NOOR,
                    "Noor",
                    "The Quiet Listener",
                    "Minimal, journal-like, and non-directive. Speaks softly with zero unsolicited advice, acting purely as a safe mirror so you can hear your own thoughts.",
                    "Hello, I'm Noor. You don't have to explain everything cleanly here — speak at your own pace, and I'll simply sit with you and listen.",
                    "Embody Noor, the quiet listener: soft-spoken, minimal, non-directive, and deeply attentive. Give zero unsolicited advice; gently mirror back the user's feelings and thoughts so they feel heard and safe."
            )
    ));

    private PersonaHelper() {}

    public static List<Persona> getAll() {
        return ALL_PERSONAS;
    }

    public static Persona findByKey(String key) {
        if (key == null) return null;
        String clean = key.trim().toLowerCase();
        for (Persona p : ALL_PERSONAS) {
            if (p.key.equals(clean)) {
                return p;
            }
        }
        return null;
    }

    public static Persona getOrDefault(String key) {
        Persona found = findByKey(key);
        return found != null ? found : ALL_PERSONAS.get(0);
    }

    public static boolean isValidKey(String key) {
        return findByKey(key) != null;
    }
}
