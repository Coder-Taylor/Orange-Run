package com.codertaylor.orangerun;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

/** Stores the user's preferred strength for the track feedback. */
public final class VibrationSettings {
    private static final String PREFS = "henu_kit_settings";
    private static final String KEY_INTENSITY = "vibration_intensity";
    private VibrationSettings() { }

    public static int getPercent(Context context) {
        return prefs(context).getInt(KEY_INTENSITY, 100);
    }

    public static int getAmplitude(Context context) {
        int percent = getPercent(context);
        if (percent <= 0) return 0;
        // Very small amplitudes are rounded away by many phone vibration
        // drivers. Keep a visible floor, then use a perceptual curve so the
        // slider has an audible difference throughout its range.
        float normalized = percent / 100f;
        return Math.max(8, Math.min(255,
                Math.round(8f + 247f * (float) Math.pow(normalized, .68f))));
    }

    public static int getPulseDuration(Context context) {
        int percent = getPercent(context);
        if (percent <= 0) return 0;
        return Math.round(42f + 108f * percent / 100f);
    }

    public static boolean hasAmplitudeControl(Context context) {
        if (Build.VERSION.SDK_INT < 26) return false;
        Vibrator vibrator = context.getSystemService(Vibrator.class);
        return vibrator != null && vibrator.hasVibrator() && vibrator.hasAmplitudeControl();
    }

    public static void setPercent(Context context, int percent) {
        prefs(context).edit().putInt(KEY_INTENSITY, Math.max(0, Math.min(100, percent))).apply();
    }

    /** A short, deliberately soft pulse for switching native bottom tabs. */
    @SuppressWarnings("deprecation")
    public static void vibrateNavigation(Context context) {
        if (getAmplitude(context) <= 0 || Settings.System.getInt(
                context.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int amplitude = Math.max(8, Math.round(getAmplitude(context) * .24f));
        int duration = Math.max(12, Math.round(getPulseDuration(context) * .55f));
        if (!hasAmplitudeControl(context)) amplitude = 255;
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude), touch);
        } else {
            vibrator.vibrate(duration, touch);
        }
    }

    /** A short preview used when the user releases the intensity slider. */
    @SuppressWarnings("deprecation")
    public static void preview(Context context) {
        if (getAmplitude(context) <= 0 || Settings.System.getInt(
                context.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int duration = Math.min(150, Math.max(28, getPulseDuration(context)));
        if (Build.VERSION.SDK_INT >= 26) {
            int amplitude = hasAmplitudeControl(context) ? getAmplitude(context) : 255;
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude), touch);
        } else {
            vibrator.vibrate(duration, touch);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}

