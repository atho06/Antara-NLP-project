package com.antara.app.utils;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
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

    public static void applyNightModeSetting(Context context) {
        if (context == null) return;
        int mode = getSavedTheme(context);
        if (mode == THEME_DARK) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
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
        int resolvedMode = getSavedTheme(activity);

        if (resolvedMode == THEME_DARK) {
            activity.setTheme(R.style.Theme_Antara_Dark);
        } else {
            activity.setTheme(R.style.Theme_Antara_Light);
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
        int normalized = (mode == THEME_DARK) ? THEME_DARK : THEME_LIGHT;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_THEME_MODE, normalized).commit();
        applyNightModeSetting(context);
    }

    public static int getSavedTheme(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        int saved = prefs.getInt(KEY_THEME_MODE, THEME_LIGHT);
        return (saved == THEME_DARK) ? THEME_DARK : THEME_LIGHT;
    }

    public static String getThemeName(int mode) {
        return (mode == THEME_DARK) ? "Dark" : "Light";
    }

    public static int getDatePickerThemeRes(Context context) {
        return getSavedTheme(context) == THEME_DARK
                ? R.style.Theme_Antara_DatePicker_Dark
                : R.style.Theme_Antara_DatePicker_Light;
    }
}
