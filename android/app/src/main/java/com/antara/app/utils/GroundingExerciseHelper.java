package com.antara.app.utils;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.antara.app.R;

import java.util.Locale;

/**
 * Generates calming / grounding exercises tailored to both the user's current emotional need
 * and physical surroundings, plus an animated guided breathing pacer dialog.
 */
public class GroundingExerciseHelper {

    public enum Problem {
        STRESS_ANXIETY,
        LOW_ENERGY_SADNESS,
        CYCLE_COMFORT,
        RELATIONSHIP_HURT,
        GENERAL_GROUNDING
    }

    public enum Place {
        HOME_PRIVATE,
        WORK_COLLEGE,
        PUBLIC_TRANSIT,
        BED_REST
    }

    public static class ExercisePlan {
        public final String title;
        public final String instructions;
        public final int durationSeconds;

        public ExercisePlan(String title, String instructions, int durationSeconds) {
            this.title = title;
            this.instructions = instructions;
            this.durationSeconds = durationSeconds;
        }
    }

    public static Problem detectProblem(String category, String dominantEmotion, String cyclePhaseKey) {
        String cat = category != null ? category.toLowerCase(Locale.ROOT) : "";
        String emo = dominantEmotion != null ? dominantEmotion.toLowerCase(Locale.ROOT) : "";
        String cyc = cyclePhaseKey != null ? cyclePhaseKey.toLowerCase(Locale.ROOT) : "";

        if ("cycle_mood".equals(cat) || "menstrual_period".equals(cyc)) {
            return Problem.CYCLE_COMFORT;
        }
        if (cat.contains("stress") || emo.contains("stress") || emo.contains("anx")
                || emo.contains("overwhelm") || emo.contains("worry") || emo.contains("anger")) {
            return Problem.STRESS_ANXIETY;
        }
        if (cat.contains("sad") || emo.contains("sad") || emo.contains("lonely")
                || emo.contains("low") || emo.contains("tired") || emo.contains("heavy")) {
            return Problem.LOW_ENERGY_SADNESS;
        }
        if (cat.contains("relationship") || emo.contains("hurt")) {
            return Problem.RELATIONSHIP_HURT;
        }
        if ("luteal_pms".equals(cyc)) {
            return Problem.CYCLE_COMFORT;
        }
        return Problem.GENERAL_GROUNDING;
    }

    public static Place parsePlace(String text) {
        String lower = text != null ? text.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("bed") || lower.contains("lying") || lower.contains("sleep")) {
            return Place.BED_REST;
        }
        if (lower.contains("work") || lower.contains("college") || lower.contains("class")
                || lower.contains("office") || lower.contains("desk") || lower.contains("library")) {
            return Place.WORK_COLLEGE;
        }
        if (lower.contains("public") || lower.contains("bus") || lower.contains("train")
                || lower.contains("commut") || lower.contains("outside") || lower.contains("crowd")) {
            return Place.PUBLIC_TRANSIT;
        }
        return Place.HOME_PRIVATE;
    }

    public static String describeProblemOffer(Problem problem) {
        switch (problem) {
            case STRESS_ANXIETY:
                return "Before we wrap up, since today felt stressful or overwhelming, would you like to try a short calming exercise to release some tension?";
            case CYCLE_COMFORT:
                return "Before we close, since hormonal shifts or physical fatigue can weigh heavily, would you like a gentle soothing exercise for your body and mood?";
            case LOW_ENERGY_SADNESS:
                return "Before we wrap up, since your energy has felt heavy or low, would you like a very gentle, low-effort grounding pause?";
            case RELATIONSHIP_HURT:
                return "Before we finish, carrying relationship hurt takes a lot out of you. Would you like a quiet grounding exercise to settle your chest and thoughts?";
            case GENERAL_GROUNDING:
            default:
                return "Before we finish today's reflection, would you like a brief grounding exercise tailored to how you're feeling?";
        }
    }

    public static ExercisePlan buildExercise(Problem problem, Place place) {
        if (problem == Problem.STRESS_ANXIETY) {
            if (place == Place.PUBLIC_TRANSIT || place == Place.WORK_COLLEGE) {
                return new ExercisePlan(
                        "Discreet Anchored Box Breathing",
                        "Since you're around others, this is completely invisible:\n"
                                + "1. Press both feet gently into the floor and rest your hands in your lap.\n"
                                + "2. Silently inhale for 4 seconds, hold softly for 4, and exhale slowly for 6.\n"
                                + "3. Unclench your jaw and let your shoulders drop away from your ears.",
                        40
                );
            } else if (place == Place.BED_REST) {
                return new ExercisePlan(
                        "Heavy Blanket Exhale",
                        "Stay comfortable right where you are:\n"
                                + "1. Rest one hand gently on your chest and one on your stomach.\n"
                                + "2. Inhale for 4 seconds, then let out a slow, soft 6-second exhale.\n"
                                + "3. Let the weight of your shoulders and head sink into the pillow.",
                        45
                );
            } else {
                return new ExercisePlan(
                        "Physiological Sigh & Shoulder Drop",
                        "In your private space:\n"
                                + "1. Take two quick inhales through your nose (one deep, one top-up sip of air).\n"
                                + "2. Let out one long, audible sigh through your mouth.\n"
                                + "3. Roll your shoulders slowly backward 3 times and shake tension off your hands.",
                        40
                );
            }
        }

        if (problem == Problem.CYCLE_COMFORT) {
            if (place == Place.WORK_COLLEGE || place == Place.PUBLIC_TRANSIT) {
                return new ExercisePlan(
                        "Seated Belly Softening",
                        "A gentle seated pause no one around you will notice:\n"
                                + "1. Notice if your stomach or lower back is tensing against discomfort.\n"
                                + "2. On each exhale, deliberately soften your belly, jaw, and thighs.\n"
                                + "3. Follow 4 slow breaths, sipping warm or cool water right after if you have any.",
                        40
                );
            } else {
                return new ExercisePlan(
                        "Warm Palm Belly Breath",
                        "Right where you can rest comfortably:\n"
                                + "1. Place warm palms gently over your lower belly.\n"
                                + "2. Breathe slowly down toward your hands for 4 seconds, then exhale gently for 6.\n"
                                + "3. Curl into whatever position puts the least pressure on your back.",
                        45
                );
            }
        }

        if (problem == Problem.LOW_ENERGY_SADNESS) {
            if (place == Place.WORK_COLLEGE || place == Place.PUBLIC_TRANSIT) {
                return new ExercisePlan(
                        "Quiet 3-2-1 Sensory Anchor",
                        "Zero extra energy needed:\n"
                                + "1. Keep your eyes soft and quietly notice 3 calm textures or colors near you.\n"
                                + "2. Feel 2 things supporting you right now (chair beneath you, clothes on skin).\n"
                                + "3. Take 1 slow, kind breath just for yourself.",
                        35
                );
            } else {
                return new ExercisePlan(
                        "Self-Compassion Heart Rest",
                        "Take all pressure off yourself right now:\n"
                                + "1. Rest a warm hand lightly over your heart or hug a pillow/blanket.\n"
                                + "2. Let your breath be slow without forcing deep inhales.\n"
                                + "3. Silently tell yourself: \"It makes sense that today feels heavy. I don't have to fix everything tonight.\"",
                        45
                );
            }
        }

        if (problem == Problem.RELATIONSHIP_HURT) {
            String extra = (place == Place.HOME_PRIVATE || place == Place.BED_REST)
                    ? "1. Place a steady hand on your chest where emotions feel tight.\n"
                    : "1. Sit tall with both feet grounded, hands resting gently in your lap.\n";
            return new ExercisePlan(
                    "Steady Space Exhale",
                    "Let's create a little breathing room inside:\n"
                            + extra
                            + "2. Breathe in steadiness for 4 seconds, and breathe out pressure for 6.\n"
                            + "3. Remind yourself you are allowed to protect your peace before responding to anyone.",
                    40
            );
        }

        // GENERAL_GROUNDING
        String posture = (place == Place.PUBLIC_TRANSIT || place == Place.WORK_COLLEGE)
                ? "1. Keep your feet flat on the floor and soften your shoulders.\n"
                : "1. Settle comfortably where you are and let your shoulders drop.\n";
        return new ExercisePlan(
                "4-6 Soft Grounding Breath",
                "Here is a calm reset for right now:\n"
                        + posture
                        + "2. Breathe in gently for 4 seconds and exhale slowly for 6 seconds.\n"
                        + "3. Notice one small neutral comfort around you.",
                35
        );
    }

    public static void showGuidedBreathingPacer(final Activity activity,
                                                final ExercisePlan plan,
                                                final Runnable onCompleted) {
        if (activity == null || activity.isFinishing() || plan == null) {
            if (onCompleted != null) onCompleted.run();
            return;
        }

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dpToPx(activity, 24);
        container.setPadding(pad, dpToPx(activity, 16), pad, dpToPx(activity, 12));

        final TextView tvCue = new TextView(activity);
        tvCue.setText("Breathe in gently...");
        tvCue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvCue.setTextColor(ContextCompat.getColor(activity, R.color.text_primary));
        tvCue.setGravity(Gravity.CENTER);
        container.addView(tvCue);

        final View ring = new View(activity);
        int ringSize = dpToPx(activity, 96);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(ringSize, ringSize);
        ringLp.topMargin = dpToPx(activity, 20);
        ringLp.bottomMargin = dpToPx(activity, 20);
        ring.setLayoutParams(ringLp);
        ring.setBackgroundResource(R.drawable.motif_ring);
        container.addView(ring);

        final TextView tvCountdown = new TextView(activity);
        tvCountdown.setText(plan.durationSeconds + "s");
        tvCountdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvCountdown.setTextColor(ContextCompat.getColor(activity, R.color.text_secondary));
        tvCountdown.setGravity(Gravity.CENTER);
        container.addView(tvCountdown);

        TextView tvHapticHint = new TextView(activity);
        tvHapticHint.setText("Gentle pulsing vibration synced with your breath");
        tvHapticHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvHapticHint.setTextColor(ContextCompat.getColor(activity, R.color.text_muted));
        tvHapticHint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dpToPx(activity, 6);
        tvHapticHint.setLayoutParams(hintLp);
        container.addView(tvHapticHint);

        ObjectAnimator sx = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.78f, 1.25f);
        sx.setDuration(4000);
        sx.setRepeatMode(ValueAnimator.REVERSE);
        sx.setRepeatCount(ValueAnimator.INFINITE);

        ObjectAnimator sy = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.78f, 1.25f);
        sy.setDuration(4000);
        sy.setRepeatMode(ValueAnimator.REVERSE);
        sy.setRepeatCount(ValueAnimator.INFINITE);

        final AnimatorSet animSet = new AnimatorSet();
        animSet.setInterpolator(new AccelerateDecelerateInterpolator());
        animSet.playTogether(sx, sy);

        final Vibrator vibrator = getVibrator(activity);

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(plan.title)
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("I'm done", null)
                .create();

        final CountDownTimer[] timerHolder = new CountDownTimer[1];

        dialog.setOnShowListener(d -> {
            animSet.start();
            startBreathingPulseVibration(vibrator);
            timerHolder[0] = new CountDownTimer(plan.durationSeconds * 1000L, 1000L) {
                @Override
                public void onTick(long millisUntilFinished) {
                    int secLeft = (int) Math.ceil(millisUntilFinished / 1000.0);
                    int elapsed = plan.durationSeconds - secLeft;
                    tvCountdown.setText(secLeft + "s left");
                    int phaseSec = elapsed % 8;
                    tvCue.setText(phaseSec < 4 ? "Breathe in gently..." : "Exhale slowly...");
                }

                @Override
                public void onFinish() {
                    stopBreathingVibration(vibrator);
                    animSet.cancel();
                    if (dialog.isShowing()) dialog.dismiss();
                    if (onCompleted != null) onCompleted.run();
                }
            }.start();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (timerHolder[0] != null) timerHolder[0].cancel();
                stopBreathingVibration(vibrator);
                animSet.cancel();
                dialog.dismiss();
                if (onCompleted != null) onCompleted.run();
            });
        });

        dialog.setOnDismissListener(d -> {
            if (timerHolder[0] != null) timerHolder[0].cancel();
            stopBreathingVibration(vibrator);
            animSet.cancel();
        });

        dialog.show();
    }

    @SuppressWarnings("deprecation")
    private static Vibrator getVibrator(Context context) {
        if (context == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) context.getApplicationContext()
                        .getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                return vm != null ? vm.getDefaultVibrator() : null;
            }
            return (Vibrator) context.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static void startBreathingPulseVibration(Vibrator vibrator) {
        if (vibrator == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
            // 8-second cycle (4s ascending inhale pulses every 500ms + 4s softening exhale pulses every 1000ms)
            long[] timings = new long[]{
                    60, 440, 70, 430, 80, 420, 90, 410,
                    100, 400, 110, 390, 120, 380, 130, 370,
                    110, 890, 90, 910, 70, 930, 55, 945
            };
            int[] amplitudes = new int[]{
                    65, 0, 85, 0, 105, 0, 125, 0,
                    145, 0, 165, 0, 180, 0, 195, 0,
                    145, 0, 110, 0, 80, 0, 50, 0
            };

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (vibrator.hasAmplitudeControl()) {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, 0));
                } else {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, 0));
                }
            } else {
                long[] legacyPattern = new long[]{
                        0,
                        60, 440, 70, 430, 80, 420, 90, 410,
                        100, 400, 110, 390, 120, 380, 130, 370,
                        110, 890, 90, 910, 70, 930, 55, 945
                };
                vibrator.vibrate(legacyPattern, 0);
            }
        } catch (Exception ignored) {}
    }

    private static void stopBreathingVibration(Vibrator vibrator) {
        if (vibrator == null) return;
        try {
            vibrator.cancel();
        } catch (Exception ignored) {}
    }

    private static int dpToPx(Activity activity, int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, activity.getResources().getDisplayMetrics());
    }
}
