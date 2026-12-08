package com.liskovsoft.smartyoutubetv2.mobile.widget;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Setările doar pentru telefon: gesturi, redare în fundal, fereastra plutitoare, sfaturi văzute.<br/>
 * Phone-only settings: gestures, background playback, floating window, seen tips.<br/>
 * SmartTube Hunys Mobile — Hunys with Claude AI (MIT).
 */
public final class MobilePrefs {
    public static final String TIP_DOUBLE_TAP = "tip_double_tap";
    public static final String TIP_SWIPE_UP = "tip_swipe_up";
    public static final String TIP_FULLSCREEN = "tip_fullscreen";
    public static final String TIP_SHORTS = "tip_shorts";
    public static final String TIP_MINI = "tip_mini";

    private static final String NAME = "hunys_mobile";
    private static final String K_DOUBLE_TAP = "double_tap_seek";
    private static final String K_VOLUME_SWIPE = "volume_swipe";
    private static final String K_BACKGROUND = "background_play";
    private static final String K_PIP = "auto_pip";
    private static final String K_NOTIFY_ASKED = "notify_asked";

    private MobilePrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isDoubleTapSeek(Context context) {
        return prefs(context).getBoolean(K_DOUBLE_TAP, true);
    }

    public static void setDoubleTapSeek(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(K_DOUBLE_TAP, enabled).apply();
    }

    public static boolean isVolumeSwipe(Context context) {
        return prefs(context).getBoolean(K_VOLUME_SWIPE, true);
    }

    public static void setVolumeSwipe(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(K_VOLUME_SWIPE, enabled).apply();
    }

    public static boolean isBackgroundPlay(Context context) {
        return prefs(context).getBoolean(K_BACKGROUND, true);
    }

    public static void setBackgroundPlay(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(K_BACKGROUND, enabled).apply();
    }

    public static boolean isAutoPip(Context context) {
        return prefs(context).getBoolean(K_PIP, true);
    }

    public static void setAutoPip(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(K_PIP, enabled).apply();
    }

    /**
     * Sfatul pentru un gest se arată până faci gestul o dată / a gesture tip shows until you do the gesture once
     */
    public static boolean isTipDone(Context context, String tip) {
        return prefs(context).getBoolean(tip, false);
    }

    public static void setTipDone(Context context, String tip) {
        if (!isTipDone(context, tip)) {
            prefs(context).edit().putBoolean(tip, true).apply();
        }
    }

    public static boolean isNotifyAsked(Context context) {
        return prefs(context).getBoolean(K_NOTIFY_ASKED, false);
    }

    public static void setNotifyAsked(Context context) {
        prefs(context).edit().putBoolean(K_NOTIFY_ASKED, true).apply();
    }
}
