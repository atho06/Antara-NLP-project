package com.antara.app.utils;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;

import androidx.appcompat.app.AppCompatDelegate;

import com.antara.app.R;

public class ThemeHelper {

    private static final String PREF_NAME = "antara_theme_pref";
    private static final String KEY_THEME_MODE = "theme_mode";

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;
    public static final int THEME_SOFT_PASTEL = 2;
    public static final int THEME_SYSTEM = 3;

    public static void applyNightModeSetting(Context context) {
        if (context == null) return;
        int mode = getSavedTheme(context);
        switch (mode) {
            case THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case THEME_LIGHT:
            case THEME_SOFT_PASTEL:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_SYSTEM:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }

    public static void applyTheme(Context context) {
        if (context == null) return;
        applyNightModeSetting(context);
        if (context instanceof Activity) {
            applyTheme((Activity) context);
        }
    }

    public static void applyTheme(Activity activity) {
        if (activity == null) return;
        int mode = getSavedTheme(activity);
        int resolvedMode = mode;
        if (mode == THEME_SYSTEM) {
            int nightModeFlags = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            resolvedMode = (nightModeFlags == Configuration.UI_MODE_NIGHT_YES) ? THEME_DARK : THEME_LIGHT;
        }

        switch (resolvedMode) {
            case THEME_DARK:
                activity.setTheme(R.style.Theme_Antara_Dark);
                break;
            case THEME_SOFT_PASTEL:
                activity.setTheme(R.style.Theme_Antara_SoftPastel);
                break;
            case THEME_LIGHT:
            default:
                activity.setTheme(R.style.Theme_Antara_Light);
                break;
        }

        Window window = activity.getWindow();
        if (window != null) {
            TypedValue tv = new TypedValue();
            if (activity.getTheme().resolveAttribute(R.attr.antaraBackground, tv, true)) {
                window.setStatusBarColor(tv.data);
                window.setNavigationBarColor(tv.data);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (resolvedMode == THEME_DARK) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (resolvedMode == THEME_DARK) {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                decor.setSystemUiVisibility(flags);
            }
        }
    }

    public static void setTheme(Context context, int mode) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_THEME_MODE, mode).commit();
        applyNightModeSetting(context);
    }

    public static int getSavedTheme(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_THEME_MODE, THEME_LIGHT);
    }

    public static String getThemeName(int mode) {
        switch (mode) {
            case THEME_LIGHT:
                return "Light";
            case THEME_DARK:
                return "Dark";
            case THEME_SOFT_PASTEL:
                return "Soft pastel";
            case THEME_SYSTEM:
            default:
                return "Follow device";
        }
    }
}
