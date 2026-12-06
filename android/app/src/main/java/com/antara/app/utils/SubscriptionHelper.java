package com.antara.app.utils;

import com.antara.app.data.AntaraDatabaseHelper;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Defines Antara's 3 subscription tiers (5 free trials, ₹100/month, ₹800/year)
 * and evaluates live session entitlements against real time.
 */
public final class SubscriptionHelper {

    public static final int FREE_TRIAL_LIMIT = 5;

    public static final String PLAN_FREE_TRIAL = "free_trial";
    public static final String PLAN_MONTHLY = "monthly";
    public static final String PLAN_YEARLY = "yearly";

    private static final long ONE_DAY_MS = 24L * 60L * 60L * 1000L;
    private static final long MONTHLY_DURATION_MS = 30L * ONE_DAY_MS;
    private static final long YEARLY_DURATION_MS = 365L * ONE_DAY_MS;

    public static class PlanOption {
        public final String key;
        public final String title;
        public final String priceLabel;
        public final String badge;
        public final String description;
        public final int amountInr;

        public PlanOption(String key, String title, String priceLabel, String badge, String description, int amountInr) {
            this.key = key;
            this.title = title;
            this.priceLabel = priceLabel;
            this.badge = badge;
            this.description = description;
            this.amountInr = amountInr;
        }
    }

    private static final List<PlanOption> ALL_PLANS = Collections.unmodifiableList(Arrays.asList(
            new PlanOption(
                    PLAN_FREE_TRIAL,
                    "Free Trial",
                    "₹0",
                    "First 5 trials",
                    "Includes your first 5 AI reflection sessions free across all 4 companion personas.",
                    0
            ),
            new PlanOption(
                    PLAN_MONTHLY,
                    "Monthly Care",
                    "₹100 / month",
                    "30 days",
                    "Unlimited AI reflection sessions for 30 days, full Journal & Insights archive, and cloud sync.",
                    100
            ),
            new PlanOption(
                    PLAN_YEARLY,
                    "Yearly Care",
                    "₹800 / year",
                    "Save ₹400/yr",
                    "Unlimited AI reflection sessions for 1 full year (365 days), all companions, and priority cloud sync.",
                    800
            )
    ));

    private SubscriptionHelper() {}

    public static List<PlanOption> getAllPlans() {
        return ALL_PLANS;
    }

    public static PlanOption findPlan(String key) {
        if (key == null) return ALL_PLANS.get(0);
        String clean = key.trim().toLowerCase(Locale.ROOT);
        for (PlanOption opt : ALL_PLANS) {
            if (opt.key.equals(clean)) return opt;
        }
        return ALL_PLANS.get(0);
    }

    public static boolean hasActivePaidPlan(AntaraDatabaseHelper.UserProfile profile) {
        if (profile == null) return false;
        String plan = profile.subscriptionPlan != null ? profile.subscriptionPlan : PLAN_FREE_TRIAL;
        return (PLAN_MONTHLY.equals(plan) || PLAN_YEARLY.equals(plan))
                && profile.subscriptionExpiresAt > System.currentTimeMillis();
    }

    public static boolean canStartReflection(AntaraDatabaseHelper.UserProfile profile) {
        if (profile == null) return true;
        if (hasActivePaidPlan(profile)) return true;
        String plan = profile.subscriptionPlan != null ? profile.subscriptionPlan : PLAN_FREE_TRIAL;
        if (PLAN_FREE_TRIAL.equals(plan)) {
            return profile.freeTrialsUsed < FREE_TRIAL_LIMIT;
        }
        // Expired paid plan falls back only if trials remain (normally already used or can check)
        return profile.freeTrialsUsed < FREE_TRIAL_LIMIT;
    }

    public static int getRemainingTrials(AntaraDatabaseHelper.UserProfile profile) {
        int used = (profile != null) ? Math.max(0, profile.freeTrialsUsed) : 0;
        return Math.max(0, FREE_TRIAL_LIMIT - used);
    }

    public static long computeExpiryTimestamp(String planKey) {
        long now = System.currentTimeMillis();
        if (PLAN_MONTHLY.equals(planKey)) {
            return now + MONTHLY_DURATION_MS;
        } else if (PLAN_YEARLY.equals(planKey)) {
            return now + YEARLY_DURATION_MS;
        }
        return 0L;
    }

    public static String getPlanStatusSummary(AntaraDatabaseHelper.UserProfile profile) {
        if (profile == null) {
            return "Free Trial • 5 of 5 free trials left";
        }
        if (hasActivePaidPlan(profile)) {
            PlanOption plan = findPlan(profile.subscriptionPlan);
            long remainingMs = Math.max(0L, profile.subscriptionExpiresAt - System.currentTimeMillis());
            long daysLeft = Math.max(1L, (long) Math.ceil(remainingMs / (double) ONE_DAY_MS));
            String until = new SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                    .format(new Date(profile.subscriptionExpiresAt));
            return plan.title + " • Active (" + daysLeft + (daysLeft == 1 ? " day" : " days") + " left, until " + until + ")";
        }

        String plan = profile.subscriptionPlan != null ? profile.subscriptionPlan : PLAN_FREE_TRIAL;
        if ((PLAN_MONTHLY.equals(plan) || PLAN_YEARLY.equals(plan)) && profile.subscriptionExpiresAt > 0L) {
            return findPlan(plan).title + " expired — Upgrade to continue AI reflections";
        }

        int left = getRemainingTrials(profile);
        if (left > 0) {
            return "Free Trial • " + left + " of " + FREE_TRIAL_LIMIT + " free trials left";
        }
        return "Free Trial completed (5/5 used) — Upgrade to continue";
    }
}
