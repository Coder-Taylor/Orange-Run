package com.codertaylor.orangerun;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.Random;

/** Interactive track above the navigation bar on native pages. */
public final class KitMotionView extends View {
    private final KitTrack track = new KitTrack(new Random());
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GestureDetector taps;
    private final KitEffects effects = new KitEffects();
    private final Drawable[] landmarks;
    private KitCelebration celebration;
    private View feedbackOverlay;
    private ViewGroup host;
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feedbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feedbackTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String hint;
    private static final int FEEDBACK_DOUBLE = 1;
    private static final int FEEDBACK_LONG = 2;
    private static final int DINO_FEEDBACK_TAP = 1;
    private static final int DINO_FEEDBACK_LONG = 2;
    private static final float DINO_GRAVITY = 1250f;
    // A tap clears the low columns, while the tallest randomized buildings
    // require charge. At 370 with 1250 gravity the uncharged apex is about
    // 54.8 dp, below the upper end of the 0.90–1.25 building scale range.
    private static final float DINO_JUMP_SPEED = 370f;
    private static final float DINO_START_SPEED = 112f;
    private static final long LONG_PRESS_DELAY_MS = 150L;
    private final ValueAnimator clock = ValueAnimator.ofFloat(0f, 60f);
    private final Path outline = new Path();
    private float previousTime;
    private float scale, ballX, baseline;
    private float feedbackX, feedbackY, feedbackAge, feedbackMaxRadius;
    private int feedbackType;
    private boolean longPressActive, chargeReady, chargeReadyVibrated;
    private boolean longPressVisualPending;
    private float pendingLongX, pendingLongY;
    private float chargeReadyAge, chargeVisualProgress;
    private float longHoldSeconds;
    private boolean orangeRainActive, orangeRainHolding, orangeRainFading;
    private float orangeRainSpawn;
    private int orangeRainMode;
    private boolean orangeRainVibrating;
    private final ArrayList<OrangeParticle> orangeRain = new ArrayList<>();
    private int bigCelebrationCount;
    private boolean dinoInviteVisible;
    private long dinoInviteLastActivity;
    private boolean dinoMode, dinoGameOver;
    private float dinoY, dinoVelocity, dinoObstacleX;
    private float dinoSpeed, dinoScore, dinoSpawnGap;
    private int dinoObstacleIndex;
    private KitTrack.Obstacle dinoObstacle;
    private boolean dinoAirborne;
    private float dinoImpactAge = 1f, dinoJumpAge;
    private boolean dinoLongTriggered;
    private boolean dinoPointerDown;
    private final Runnable longPressTrigger = () -> {
        if (longPressVisualPending && !longPressActive && !dinoMode) {
            beginLongPress(pendingLongX, pendingLongY);
        }
    };
    private float dinoFeedbackX, dinoFeedbackY, dinoFeedbackAge = 1f;
    private int dinoFeedbackType;
    private final Runnable dinoLongPress = () -> {
        if (dinoMode && !dinoGameOver && !dinoLongTriggered) {
            dinoLongTriggered = true;
            dinoFeedbackType = DINO_FEEDBACK_LONG;
            dinoFeedbackAge = 0;
        }
    };
    private final Random dinoRandom = new Random();

    private static final class OrangeParticle {
        float x, y, size, velocityX, velocityY, gravity, rotation, rotationSpeed, age;
        float popDelay, popAge, popDuration;
        boolean popping;
    }

    public KitMotionView(Context context) { this(context, null); }

    public KitMotionView(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    public KitMotionView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        landmarks = new Drawable[KitTrack.Landmark.values().length];
        landmarks[KitTrack.Landmark.SCHOOL.ordinal()] = context.getDrawable(R.drawable.campus_preparatory_school);
        landmarks[KitTrack.Landmark.GATE.ordinal()] = context.getDrawable(R.drawable.campus_south_gate);
        landmarks[KitTrack.Landmark.YOULAN.ordinal()] = context.getDrawable(R.drawable.campus_youlan_hall);
        landmarks[KitTrack.Landmark.HALL.ordinal()] = context.getDrawable(R.drawable.campus_auditorium);
        setClickable(true);
        setFocusable(true);
        setContentDescription(getResources().getString(R.string.track_jump));
        hint = getResources().getString(R.string.track_hint);
        hintPaint.setColor(0xffb2b0ab);
        hintPaint.setTextAlign(Paint.Align.RIGHT);
        hintPaint.setTextSize(UiKit.dp(context, 11));
        hintPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        feedbackTextPaint.setColor(UiKit.ACCENT_TEXT);
        feedbackTextPaint.setTextAlign(Paint.Align.CENTER);
        feedbackTextPaint.setTextSize(UiKit.dp(context, 10));
        feedbackTextPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        taps = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onDoubleTap(MotionEvent e) {
                track.cancelLongCharge();
                resetLongPressState(true);
                startFeedback(FEEDBACK_DOUBLE, e.getX(), e.getY());
                performClick();
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                beginLongPress(e.getX(), e.getY());
            }
        });
        taps.setIsLongpressEnabled(false);
        clock.setDuration(60000);
        clock.setRepeatCount(ValueAnimator.INFINITE);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(animation -> {
            float time = animation.getAnimatedFraction() * 60f;
            float elapsed = time - previousTime;
            previousTime = time;
            if (scale <= 0) return;
            elapsed = Math.min(.15f, elapsed < 0 ? elapsed + 60f : elapsed);
            if (dinoMode) {
                advanceDino(elapsed);
                invalidate();
                return;
            }
            track.advance(elapsed);
            updateTouchFeedback(elapsed);
            updateDinoInviteTimeout();
            if (celebration != null) {
                if (track.celebration > 0) updateCelebration();
                else clearCelebration();
            }
            // Keep the trailing edge available while the camera settles.
            track.trim(-ballX / scale - 2 * KitTrack.RADIUS);
            track.fill((getWidth() - ballX) / scale);
            invalidate();
        });
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (dinoMode) return onDinoTouch(event);
        if (dinoInviteVisible && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            dinoInviteLastActivity = SystemClock.elapsedRealtime();
        }
        if (dinoInviteVisible && event.getActionMasked() == MotionEvent.ACTION_DOWN
                && isDinoInviteHit(event.getX(), event.getY())) {
            startDinoGame();
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            track.cancelLongCharge();
            resetLongPressState(true);
            longPressVisualPending = true;
            pendingLongX = event.getX();
            pendingLongY = event.getY();
            postDelayed(longPressTrigger, LONG_PRESS_DELAY_MS);
            startFeedback(FEEDBACK_LONG, event.getX(), event.getY());
        }
        boolean handled = taps.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_UP) {
            if (longPressActive) {
                releaseLongPress();
                handled = true;
            } else if (longPressVisualPending) {
                resetLongPressState(true);
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            releaseOrangeRain();
            track.cancelLongCharge();
            resetLongPressState(true);
        }
        return handled;
    }

    @Override public boolean performClick() {
        if (!clock.isRunning()) return false;
        super.performClick();
        vibrateOnTap();
        track.boost(SystemClock.elapsedRealtime());
        showCelebrationIfNeeded();
        invalidate();
        return true;
    }

    private void resetLongPressState(boolean clearOverlay) {
        removeCallbacks(longPressTrigger);
        longPressVisualPending = false;
        longPressActive = false;
        chargeReady = false;
        chargeReadyVibrated = false;
        chargeReadyAge = 0;
        chargeVisualProgress = 0;
        longHoldSeconds = 0;
        feedbackAge = 0;
        if (clearOverlay) {
            feedbackType = 0;
            clearFeedbackOverlay();
        }
    }

    private void beginLongPress(float x, float y) {
        if (!clock.isRunning() || !track.beginLongCharge()) {
            track.cancelLongCharge();
            resetLongPressState(true);
            return;
        }
        // Every successful hold starts from a clean charge state.
        resetLongPressState(false);
        longPressActive = true;
        startFeedback(FEEDBACK_LONG, x, y);
        invalidate();
    }

    private void releaseLongPress() {
        releaseOrangeRain();
        boolean charging = track.isLongCharging();
        if (charging) track.releaseLongCharge(SystemClock.elapsedRealtime());
        feedbackType = 0;
        if (!orangeRainActive) clearFeedbackOverlay();
        if (charging) {
            vibrateOnLongRelease();
            showCelebrationIfNeeded();
        }
        resetLongPressState(false);
        invalidate();
    }

    private void showCelebrationIfNeeded() {
        if (track.celebration != KitTrack.CELEBRATION_SECONDS
                || !(getRootView() instanceof ViewGroup root)) return;
        // A rapid sequence of double taps can reach the next celebration
        // before the previous overlay has finished. Remove the old overlay
        // first so the root overlay never accumulates stale views.
        if (celebration != null) clearCelebration();
        bigCelebrationCount++;
        if (bigCelebrationCount >= 1) {
            dinoInviteVisible = true;
            dinoInviteLastActivity = SystemClock.elapsedRealtime();
        }
        host = root;
        celebration = new KitCelebration(getContext());
        celebration.style = track.celebrationStyle;
        updateCelebration();
        host.getOverlay().add(celebration);
        vibrateOnCelebration();
    }

    private void startFeedback(int type, float x, float y) {
        feedbackType = type;
        feedbackAge = 0;
        View root = getRootView();
        if (root != null) {
            int[] self = new int[2];
            int[] rootPosition = new int[2];
            getLocationOnScreen(self);
            root.getLocationOnScreen(rootPosition);
            feedbackX = self[0] + x - rootPosition[0];
            feedbackY = self[1] + y - rootPosition[1];
            float edge = Math.max(root.getWidth(), root.getHeight());
            // Double-tap remains a half-screen menu cue. Long press needs a
            // larger field so the ring reads clearly around a fingertip.
            float ordinary = edge * .52f;
            if (type == FEEDBACK_LONG) {
                // One compact long-press circle. The fill grows from its
                // transparent center to this outer boundary.
                feedbackMaxRadius = Math.max(dinoDp(48), ordinary * .25f);
            } else {
                feedbackMaxRadius = ordinary;
            }
            ensureFeedbackOverlay(root);
        }
    }

    private void updateDinoInviteTimeout() {
        if (dinoInviteVisible && dinoInviteLastActivity > 0
                && SystemClock.elapsedRealtime() - dinoInviteLastActivity >= 120_000L) {
            dinoInviteVisible = false;
            invalidate();
        }
    }

    private float ordinaryFeedbackRadius() {
        View root = getRootView();
        if (root != null && root.getWidth() > 0 && root.getHeight() > 0) {
            return Math.max(root.getWidth(), root.getHeight()) * .52f;
        }
        return Math.max(getWidth(), getHeight()) * .52f;
    }

    private void updateTouchFeedback(float elapsed) {
        if (feedbackType != 0) {
            feedbackAge += elapsed;
            if (longPressActive) {
                longHoldSeconds += elapsed;
                chargeVisualProgress = track.longChargeProgress();
                if (longHoldSeconds >= 4f) startOrangeRain();
                if (!chargeReady && track.longChargeProgress() >= 1) {
                    chargeReady = true;
                    chargeReadyAge = 0;
                }
                if (chargeReady) {
                    chargeReadyAge += elapsed;
                    if (!chargeReadyVibrated && chargeReadyAge >= .05f) {
                        chargeReadyVibrated = true;
                        vibrateOnChargeReady();
                    }
                }
            }
            float keep = feedbackType == FEEDBACK_DOUBLE ? .7f : (longPressActive ? 10f : 1f);
            if (feedbackAge > keep && !longPressActive) feedbackType = 0;
        }
        advanceOrangeRain(elapsed);
        if (feedbackOverlay != null) {
            feedbackOverlay.invalidate();
            getRootView().invalidate();
        }
        if (feedbackType == 0 && !orangeRainActive) clearFeedbackOverlay();
    }

    private void ensureFeedbackOverlay(View root) {
        if (!(root instanceof ViewGroup group)) return;
        if (feedbackOverlay == null) {
            feedbackOverlay = new TouchFeedbackOverlay(getContext());
            group.getOverlay().add(feedbackOverlay);
        }
        feedbackOverlay.layout(0, 0, root.getWidth(), root.getHeight());
        feedbackOverlay.invalidate();
    }

    private void clearFeedbackOverlay() {
        if (feedbackOverlay == null) return;
        View root = getRootView();
        if (root instanceof ViewGroup group) group.getOverlay().remove(feedbackOverlay);
        feedbackOverlay = null;
    }

    private void startOrangeRain() {
        if (orangeRainActive || dinoMode) return;
        orangeRainActive = true;
        orangeRainHolding = true;
        orangeRainFading = false;
        orangeRainMode = dinoRandom.nextInt(3);
        orangeRainSpawn = 0;
        orangeRain.clear();
        for (int i = 0; i < 90; i++) spawnOrangeParticle();
        startOrangeRainVibration();
        if (getRootView() != null) ensureFeedbackOverlay(getRootView());
    }

    private void releaseOrangeRain() {
        if (!orangeRainActive) return;
        orangeRainHolding = false;
        if (!orangeRainFading) {
            orangeRainFading = true;
            for (OrangeParticle particle : orangeRain) {
                // Each fruit gets its own delayed soap-bubble pop. The
                // uniform range has a mean of about 2.5 seconds and a wide spread.
                particle.popDelay = .25f + dinoRandom.nextFloat() * 4.5f;
                particle.popDuration = .22f + dinoRandom.nextFloat() * .33f;
                particle.popping = false;
            }
        }
        stopOrangeRainVibration();
    }

    private void clearOrangeRain() {
        orangeRainActive = false;
        orangeRainHolding = false;
        orangeRainFading = false;
        orangeRain.clear();
        stopOrangeRainVibration();
        if (feedbackType == 0) clearFeedbackOverlay();
    }

    @SuppressWarnings("deprecation")
    private void startOrangeRainVibration() {
        if (orangeRainVibrating || !isHapticFeedbackEnabled()
                || VibrationSettings.getAmplitude(getContext()) <= 0
                || Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int amplitude = VibrationSettings.hasAmplitudeControl(getContext())
                ? VibrationSettings.getAmplitude(getContext()) : 255;
        long[] pattern = {0, 34, 116};
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern,
                    new int[]{0, amplitude, 0}, 0), touch);
        } else {
            vibrator.vibrate(pattern, 0);
        }
        orangeRainVibrating = true;
    }

    private void stopOrangeRainVibration() {
        if (!orangeRainVibrating) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator != null) vibrator.cancel();
        orangeRainVibrating = false;
    }

    private void spawnOrangeParticle() {
        View root = getRootView();
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        OrangeParticle particle = new OrangeParticle();
        particle.size = (11 + dinoRandom.nextFloat() * 13) * density;
        particle.rotation = dinoRandom.nextFloat() * 360;
        particle.rotationSpeed = -70 + dinoRandom.nextFloat() * 140;
        float width = root.getWidth();
        float height = root.getHeight();
        float centerX = width * .5f;
        float centerY = height * .56f;
        float gravity = density * (orangeRainMode == 0 ? 330
                : (orangeRainMode == 1 ? 260 : 360));
        particle.gravity = gravity;
        if (orangeRainMode == 0) {
            // Pop from the bottom, then arc back down under gravity.
            particle.x = width * (.08f + dinoRandom.nextFloat() * .84f);
            particle.y = height + particle.size;
            particle.velocityX = (-80 + dinoRandom.nextFloat() * 160) * density;
            particle.velocityY = (-900 - dinoRandom.nextFloat() * 500) * density;
        } else if (orangeRainMode == 1) {
            // Fall from above with a small initial drift.
            particle.x = dinoRandom.nextFloat() * width;
            particle.y = -particle.size - dinoRandom.nextFloat() * height * .12f;
            particle.velocityX = (-34 + dinoRandom.nextFloat() * 68) * density;
            particle.velocityY = (20 + dinoRandom.nextFloat() * 90) * density;
        } else {
            // Enter from a random edge and curve toward the center.
            boolean horizontal = dinoRandom.nextBoolean();
            if (horizontal) {
                boolean left = dinoRandom.nextBoolean();
                particle.x = left ? -particle.size : width + particle.size;
                particle.y = dinoRandom.nextFloat() * height;
                particle.velocityX = (left ? 1 : -1) * (190 + dinoRandom.nextFloat() * 190) * density;
                particle.velocityY = (centerY - particle.y) * (1.1f + dinoRandom.nextFloat() * .5f);
            } else {
                boolean top = dinoRandom.nextBoolean();
                particle.x = dinoRandom.nextFloat() * width;
                particle.y = top ? -particle.size : height + particle.size;
                particle.velocityX = (centerX - particle.x) * (1.1f + dinoRandom.nextFloat() * .5f);
                particle.velocityY = (top ? 1 : -1) * (190 + dinoRandom.nextFloat() * 190) * density;
            }
        }
        orangeRain.add(particle);
    }

    private void advanceOrangeRain(float seconds) {
        if (!orangeRainActive) return;
        if (orangeRainHolding) {
            orangeRainSpawn += seconds * 52;
            while (orangeRainSpawn >= 1 && orangeRain.size() < 420) {
                orangeRainSpawn -= 1;
                spawnOrangeParticle();
            }
        }
        for (int i = orangeRain.size() - 1; i >= 0; i--) {
            OrangeParticle particle = orangeRain.get(i);
            particle.age += seconds;
            particle.velocityY += particle.gravity * seconds;
            particle.x += particle.velocityX * seconds;
            particle.y += particle.velocityY * seconds;
            View root = getRootView();
            if (root != null) {
                float floor = root.getHeight() - particle.size
                        - getResources().getDisplayMetrics().density * 2;
                if (particle.y > floor) {
                    particle.y = floor;
                    if (Math.abs(particle.velocityY) > 50) {
                        particle.velocityY = -Math.abs(particle.velocityY) * .62f;
                    } else {
                        particle.velocityY = 0;
                    }
                    particle.velocityX *= .94f;
                }
            }
            particle.velocityX += (float) Math.sin(particle.age * 2.4f + particle.rotation) * seconds * 18;
            particle.rotation += particle.rotationSpeed * seconds;
            if (orangeRainFading) {
                if (!particle.popping) {
                    particle.popDelay -= seconds;
                    if (particle.popDelay <= 0) {
                        particle.popping = true;
                        particle.popAge = 0;
                    }
                } else {
                    particle.popAge += seconds;
                    if (particle.popAge >= particle.popDuration) {
                        orangeRain.remove(i);
                        continue;
                    }
                }
            }
        }
        resolveOrangeRainCollisions();
        if (orangeRainFading && orangeRain.isEmpty()) clearOrangeRain();
    }

    /** Resolve the orange particles as soft, slightly bouncy circles. */
    private void resolveOrangeRainCollisions() {
        for (int i = 0; i < orangeRain.size(); i++) {
            OrangeParticle first = orangeRain.get(i);
            for (int j = i + 1; j < orangeRain.size(); j++) {
                OrangeParticle second = orangeRain.get(j);
                float dx = second.x - first.x;
                float dy = second.y - first.y;
                float minimum = first.size + second.size;
                float distanceSquared = dx * dx + dy * dy;
                if (distanceSquared >= minimum * minimum) continue;
                float distance = (float) Math.sqrt(Math.max(.0001f, distanceSquared));
                float nx = dx / distance;
                float ny = dy / distance;
                float correction = (minimum - distance) * .5f;
                first.x -= nx * correction;
                first.y -= ny * correction;
                second.x += nx * correction;
                second.y += ny * correction;
                float relativeVelocity = (second.velocityX - first.velocityX) * nx
                        + (second.velocityY - first.velocityY) * ny;
                if (relativeVelocity < 0) {
                    float impulse = -relativeVelocity * .72f;
                    first.velocityX -= nx * impulse;
                    first.velocityY -= ny * impulse;
                    second.velocityX += nx * impulse;
                    second.velocityY += ny * impulse;
                }
            }
        }
        View root = getRootView();
        if (root == null) return;
        float density = getResources().getDisplayMetrics().density;
        for (OrangeParticle particle : orangeRain) {
            float floor = root.getHeight() - particle.size - density * 2;
            if (particle.y > floor) {
                particle.y = floor;
                if (particle.velocityY > 0) particle.velocityY *= -.62f;
            }
        }
    }

    private final class TouchFeedbackOverlay extends View {
        TouchFeedbackOverlay(Context context) { super(context); setWillNotDraw(false); }

        @Override protected void onDraw(Canvas canvas) {
            drawTouchFeedback(canvas);
            drawOrangeRain(canvas);
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateOnTap() {
        if (!isHapticFeedbackEnabled() || VibrationSettings.getAmplitude(getContext()) <= 0
                || Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        // Keep both amplitude and duration responsive. A few older motors
        // ignore amplitude, so duration remains a visible fallback there.
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int duration = VibrationSettings.getPulseDuration(getContext());
        if (Build.VERSION.SDK_INT >= 26) {
            int amplitude = VibrationSettings.hasAmplitudeControl(getContext())
                    ? VibrationSettings.getAmplitude(getContext()) : 255;
            vibrator.vibrate(VibrationEffect.createOneShot(duration,
                    amplitude), touch);
        } else {
            vibrator.vibrate(duration, touch);
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateOnChargeReady() {
        if (!isHapticFeedbackEnabled() || VibrationSettings.getAmplitude(getContext()) <= 0
                || Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        if (Build.VERSION.SDK_INT >= 26) {
            int amplitude = VibrationSettings.hasAmplitudeControl(getContext())
                    ? VibrationSettings.getAmplitude(getContext()) : 255;
            int pulse = VibrationSettings.getPulseDuration(getContext());
            vibrator.vibrate(VibrationEffect.createWaveform(
                    new long[]{0, pulse / 2L, 35, pulse},
                    new int[]{0, amplitude, 0, amplitude}, -1), touch);
        } else {
            vibrator.vibrate(Math.max(80, VibrationSettings.getPulseDuration(getContext()) * 2), touch);
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateOnLongRelease() {
        if (!isHapticFeedbackEnabled() || VibrationSettings.getAmplitude(getContext()) <= 0
                || Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int duration = Math.max(110, VibrationSettings.getPulseDuration(getContext()));
        if (Build.VERSION.SDK_INT >= 26) {
            int amplitude = VibrationSettings.hasAmplitudeControl(getContext())
                    ? VibrationSettings.getAmplitude(getContext()) : 255;
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude), touch);
        } else {
            vibrator.vibrate(duration, touch);
        }
    }

    // Use the entire window, including the bottom bar. The overlay cannot intercept touches.
    @SuppressWarnings("deprecation")
    private void vibrateOnCelebration() {
        if (!isHapticFeedbackEnabled() || VibrationSettings.getAmplitude(getContext()) <= 0
                || Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        Vibrator vibrator = getContext().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        AudioAttributes touch = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        int duration = Math.max(220, VibrationSettings.getPulseDuration(getContext()) * 3);
        if (Build.VERSION.SDK_INT >= 26) {
            int amplitude = VibrationSettings.hasAmplitudeControl(getContext())
                    ? VibrationSettings.getAmplitude(getContext()) : 255;
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude), touch);
        } else {
            vibrator.vibrate(duration, touch);
        }
    }

    private void updateCelebration() {
        if (celebration.getWidth() != host.getWidth() || celebration.getHeight() != host.getHeight()) {
            celebration.layout(0, 0, host.getWidth(), host.getHeight());
        }
        celebration.time = KitTrack.CELEBRATION_SECONDS - track.celebration;
        celebration.invalidate();
    }

    private void clearCelebration() {
        if (celebration == null) return;
        host.getOverlay().remove(celebration);
        celebration = null;
        host = null;
        track.celebration = 0;
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) {
            if (!clock.isStarted()) {
                previousTime = 0;
                clock.start();
            }
        } else {
            clock.cancel();
            track.cancelLongCharge();
            longPressActive = false;
            feedbackType = 0;
            clearOrangeRain();
            clearFeedbackOverlay();
            removeCallbacks(dinoLongPress);
            dinoMode = false;
            dinoGameOver = false;
            clearCelebration();
        }
    }

    @Override protected void onDetachedFromWindow() {
        clock.cancel();
        track.cancelLongCharge();
        longPressActive = false;
        feedbackType = 0;
        clearOrangeRain();
        clearFeedbackOverlay();
        removeCallbacks(dinoLongPress);
        dinoMode = false;
        dinoGameOver = false;
        clearCelebration();
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        scale = Math.min(h, getResources().getDimensionPixelSize(R.dimen.track_height)) / 132f;
        ballX = w * .29f;
        baseline = h - 11 * scale;
        if (scale > 0) track.fill((w - ballX) / scale);
    }

    private float dinoDp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    /** The game invitation has its own generous target, independent of the global tap ring. */
    private boolean isDinoInviteHit(float x, float y) {
        float centerX = dinoDp(31);
        float centerY = dinoDp(12);
        float radius = Math.max(dinoDp(48), Math.min(getWidth(), getHeight()) * .5f);
        float dx = x - centerX;
        float dy = y - centerY;
        return dx * dx + dy * dy <= radius * radius;
    }

    private void startDinoGame() {
        if (!clock.isRunning()) return;
        removeCallbacks(dinoLongPress);
        track.cancelLongCharge();
        clearOrangeRain();
        clearCelebration();
        track.celebration = 0;
        longPressActive = false;
        feedbackType = 0;
        clearFeedbackOverlay();
        dinoInviteVisible = false;
        dinoMode = true;
        dinoGameOver = false;
        dinoY = 0;
        dinoVelocity = 0;
        dinoAirborne = false;
        dinoImpactAge = 1;
        dinoJumpAge = 0;
        dinoPointerDown = false;
        dinoFeedbackType = 0;
        dinoFeedbackAge = 1;
        dinoSpeed = dinoDp(DINO_START_SPEED);
        dinoScore = 0;
        track.fill(1600);
        dinoObstacleIndex = 0;
        dinoObstacle = track.obstacles.get(dinoObstacleIndex);
        dinoObstacleX = getWidth() + dinoDp(86);
        dinoSpawnGap = dinoDp(82 + dinoRandom.nextInt(80));
        invalidate();
    }

    private void exitDinoGame() {
        removeCallbacks(dinoLongPress);
        dinoMode = false;
        dinoGameOver = false;
        dinoVelocity = 0;
        dinoInviteVisible = true;
        dinoInviteLastActivity = SystemClock.elapsedRealtime();
        invalidate();
    }

    private boolean onDinoTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (event.getX() > getWidth() - dinoDp(54) && event.getY() < dinoDp(30)) {
                exitDinoGame();
                return true;
            }
            if (dinoGameOver) {
                startDinoGame();
                return true;
            }
            dinoLongTriggered = false;
            dinoPointerDown = true;
            dinoFeedbackType = DINO_FEEDBACK_TAP;
            dinoFeedbackAge = 0;
            dinoFeedbackX = event.getX();
            dinoFeedbackY = event.getY();
            postDelayed(dinoLongPress, LONG_PRESS_DELAY_MS);
        } else if (action == MotionEvent.ACTION_UP) {
            removeCallbacks(dinoLongPress);
            dinoPointerDown = false;
            if (dinoLongTriggered) {
                float charge = exponentialFill(Math.min(1, dinoFeedbackAge / .72f));
                dinoJump(charge);
                vibrateOnChargeReady();
                // A long-press indicator belongs to the hold and disappears on release.
                dinoFeedbackType = 0;
            } else {
                dinoJump(0);
                vibrateOnTap();
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(dinoLongPress);
            dinoPointerDown = false;
        }
        return true;
    }

    private void dinoJump(float charge) {
        if (dinoAirborne || dinoGameOver) return;
        charge = Math.max(0, Math.min(1, charge));
        // Jump height is linear in the visible fill amount. Since height is
        // proportional to velocity squared, interpolate height before taking
        // the square root instead of interpolating velocity directly.
        float maxFactor = 1.50f;
        float heightFactor = 1 + charge * (maxFactor * maxFactor - 1);
        dinoVelocity = dinoDp(DINO_JUMP_SPEED
                * (float) Math.sqrt(heightFactor));
        dinoAirborne = true;
        dinoJumpAge = 0;
    }

    private void advanceDino(float seconds) {
        if (dinoGameOver) {
            dinoImpactAge += seconds;
            dinoFeedbackType = 0;
            dinoFeedbackAge = 1;
            return;
        }
        float dt = Math.min(.05f, Math.max(0, seconds));
        float floor = getHeight() - dinoDp(10);
        dinoImpactAge += dt;
        dinoJumpAge += dt;
        dinoFeedbackAge += dt;
        if (!dinoPointerDown && dinoFeedbackAge > .9f) dinoFeedbackType = 0;
        dinoVelocity -= dinoDp(DINO_GRAVITY) * dt;
        dinoY += dinoVelocity * dt;
        if (dinoY < 0) {
            if (dinoAirborne) dinoImpactAge = 0;
            dinoY = 0;
            dinoVelocity = 0;
            dinoAirborne = false;
        }
        dinoSpeed = Math.min(dinoDp(230), dinoSpeed + dinoDp(4) * dt);
        dinoObstacleX -= dinoSpeed * dt;
        dinoScore += dt;
        if (dinoObstacleX < -dinoObstacleWidth() - dinoDp(14)) {
            dinoObstacleIndex = (dinoObstacleIndex + 1) % track.obstacles.size();
            dinoObstacle = track.obstacles.get(dinoObstacleIndex);
            dinoObstacleX = getWidth() + dinoSpawnGap;
            dinoSpawnGap = dinoDp(76 + dinoRandom.nextInt(96));
        }
        float playerLeft = dinoDp(22);
        float playerRight = playerLeft + dinoDp(21);
        float playerBottom = floor - dinoY;
        float playerTop = playerBottom - dinoDp(21);
        if (dinoHitsObstacle(playerLeft, playerTop, playerRight, playerBottom, floor)) {
            dinoGameOver = true;
            dinoPointerDown = false;
            removeCallbacks(dinoLongPress);
            dinoFeedbackType = 0;
            dinoFeedbackAge = 1;
            dinoImpactAge = 0;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }
    }

    private float dinoObstacleWidth() {
        if (dinoObstacle == null) return dinoDp(18);
        float width = dinoObstacle.landmark == null
                ? dinoObstacle.drawWidth() : dinoObstacle.landmarkDrawWidth();
        return width * scale;
    }

    private boolean dinoHitsObstacle(float left, float top, float right, float bottom, float floor) {
        if (dinoObstacle == null) return false;
        if (dinoObstacle.word != null) {
            float row = dinoObstacle.height / 5;
            for (int i = 0; i < dinoObstacle.word.length(); i++) {
                int bits = KitTrack.glyph(dinoObstacle.word.charAt(i));
                for (int j = 0; j < 25; j++) {
                    if ((bits & (1 << (24 - j))) == 0) continue;
                    float x = dinoObstacleX + (6 * i + j % 5) * dinoObstacle.cell * scale;
                    float y = floor - dinoObstacle.height * scale + (j / 5) * row * scale;
                    if (overlaps(left, top, right, bottom, x, y,
                            x + dinoObstacle.cell * scale, y + row * scale)) return true;
                }
            }
            return false;
        }
        if (dinoObstacle.landmark != null) {
            KitTrack.Landmark landmark = dinoObstacle.landmark;
            float x = dinoObstacleX + dinoObstacle.landmarkDrawLeft() * scale;
            float y = floor - dinoObstacle.landmarkDrawRoof() * scale;
            float rightEdge = dinoObstacleX + dinoObstacle.landmarkDrawRight() * scale;
            return overlaps(left, top, right, bottom, x, y, rightEdge, floor);
        }
        float x = dinoObstacleX;
        float width = dinoObstacle.drawWidth();
        float height = dinoObstacle.drawHeight();
        float y = floor - height * scale;
        return overlaps(left, top, right, bottom, x, y,
                x + width * scale, floor);
    }

    private static boolean overlaps(float left, float top, float right, float bottom,
                                    float otherLeft, float otherTop,
                                    float otherRight, float otherBottom) {
        return right > otherLeft && left < otherRight
                && bottom > otherTop && top < otherBottom;
    }

    private void drawDinoGame(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float floor = getHeight() - dinoDp(10);
        float x = dinoDp(22);
        float bottom = floor - dinoY;
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, floor, getWidth(), floor + density, paint);
        paint.setColor(0x33161513);
        float groundOffset = (dinoScore * dinoSpeed) % dinoDp(42);
        for (float line = -groundOffset; line < getWidth(); line += dinoDp(42)) {
            canvas.drawRect(line, floor + dinoDp(4), line + dinoDp(18),
                    floor + dinoDp(5), paint);
        }
        float shadow = Math.max(.25f, 1 - dinoY / dinoDp(70));
        canvas.drawOval(x - dinoDp(2), floor + dinoDp(1),
                x + dinoDp(26) * shadow, floor + dinoDp(4), paint);
        drawDinoDust(canvas, x, floor);
        drawDinoFeedback(canvas);
        paint.setColor(0x59161513);
        // The runner is the existing orange character, with the same leaf and
        // highlight used by the main track.
        canvas.save();
        canvas.translate(x + dinoDp(12), bottom - dinoDp(12));
        float bob = dinoAirborne ? 0 : (float) Math.sin(dinoScore * 18) * .035f;
        float squash = dinoAirborne ? .96f : 1 + bob;
        canvas.scale(density * (2 - squash), density * squash);
        effects.drawOrange(canvas, 1, (dinoScore * 2.2f) % 1);
        canvas.restore();
        drawDinoObstacle(canvas, floor);
        hintPaint.setTextAlign(Paint.Align.LEFT);
        hintPaint.setColor(UiKit.MUTED);
        hintPaint.setTextSize(dinoDp(9));
        hintPaint.setAlpha(220);
        canvas.drawText("ORANGE RUN  " + (int) (dinoScore * 10), dinoDp(10), dinoDp(14), hintPaint);
        float exitRight = getWidth() - dinoDp(8);
        float exitLeft = exitRight - dinoDp(36);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(UiKit.MUTED);
        canvas.drawRect(exitLeft, dinoDp(2), exitRight, dinoDp(20), paint);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("退出", (exitLeft + exitRight) / 2, dinoDp(14), hintPaint);
        hintPaint.setTextAlign(Paint.Align.RIGHT);
        hintPaint.setAlpha(255);
        if (dinoGameOver) {
            feedbackTextPaint.setTextSize(dinoDp(10));
            feedbackTextPaint.setAlpha(235);
            canvas.drawText("GAME OVER · TAP TO RETRY", getWidth() / 2f,
                    dinoDp(30), feedbackTextPaint);
            feedbackTextPaint.setAlpha(255);
        }
    }

    private void drawDinoFeedback(Canvas canvas) {
        if (dinoFeedbackType == 0) return;
        if (dinoFeedbackType == DINO_FEEDBACK_LONG) {
            boolean charging = dinoPointerDown && !dinoGameOver;
            float progress = exponentialFill(Math.min(1, dinoFeedbackAge / .72f));
            float outer = Math.max(dinoDp(48), ordinaryFeedbackRadius() * .25f);
            boolean full = progress >= .999f || !charging && dinoFeedbackAge >= .72f;
            float fullAge = full ? Math.max(0, dinoFeedbackAge - .72f) : 0;
            drawLongEnergyFeedback(canvas, dinoFeedbackX, dinoFeedbackY,
                    outer, progress, full, fullAge, "BIG JUMP");
            return;
        }
        float duration = .62f;
        float progress = smooth(dinoFeedbackAge / duration);
        float max = dinoDp(58);
        feedbackPaint.setStyle(Paint.Style.STROKE);
        feedbackPaint.setStrokeCap(Paint.Cap.ROUND);
        feedbackPaint.setStrokeWidth(dinoDp(2.5f));
        feedbackPaint.setColor(UiKit.ACCENT_TEXT);
        feedbackPaint.setAlpha((int) (210 * (1 - progress)));
        canvas.drawCircle(dinoFeedbackX, dinoFeedbackY,
                dinoDp(7) + (max - dinoDp(7)) * progress, feedbackPaint);
        feedbackPaint.setAlpha(255);
        feedbackTextPaint.setAlpha(255);
    }

    private void drawDinoDust(Canvas canvas, float x, float floor) {
        paint.setStyle(Paint.Style.FILL);
        float phase = dinoScore * 11;
        if (!dinoAirborne || dinoImpactAge < .3f) {
            float impact = Math.max(0, 1 - dinoImpactAge / .3f);
            for (int i = 0; i < 5; i++) {
                float f = (phase * .22f + i * .21f) % 1;
                float px = x - dinoDp(3) - f * dinoDp(22 + i * 3);
                float py = floor - dinoDp(2 + (i % 3) * 2) - f * dinoDp(5);
                paint.setColor(i % 2 == 0 ? UiKit.ACCENT_TEXT : UiKit.MUTED);
                paint.setAlpha((int) (130 * (1 - f) + 100 * impact));
                canvas.drawCircle(px, py, dinoDp(1 + (i % 2)), paint);
            }
        }
        if (dinoImpactAge < .34f) {
            float p = dinoImpactAge / .34f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dinoDp(1.5f));
            paint.setColor(UiKit.ACCENT);
            paint.setAlpha((int) (160 * (1 - p)));
            canvas.drawOval(x - dinoDp(4 + 16 * p), floor - dinoDp(1),
                    x + dinoDp(28 + 16 * p), floor + dinoDp(3), paint);
        }
        paint.setAlpha(255);
    }

    private void drawDinoObstacle(Canvas canvas, float floor) {
        if (dinoObstacle == null) return;
        canvas.save();
        canvas.translate(dinoObstacleX, floor);
        canvas.scale(scale, scale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(UiKit.INK);
        if (dinoObstacle.landmark != null) {
            Drawable building = landmarks[dinoObstacle.landmark.ordinal()];
            // The canvas is already scaled once below. Applying the landmark
            // size here keeps its drawing and collision bounds in the same space.
            building.setBounds(0, -Math.round(dinoObstacle.landmarkArtHeight()),
                    Math.round(dinoObstacle.landmarkDrawWidth()), 0);
            building.draw(canvas);
        } else if (dinoObstacle.word != null) {
            drawWord(canvas, paint, dinoObstacle.word, 0, -dinoObstacle.height,
                    dinoObstacle.cell, dinoObstacle.height / 5);
        } else {
            float width = dinoObstacle.drawWidth();
            float height = dinoObstacle.drawHeight();
            canvas.drawRect(0, -height, width, 0, paint);
            paint.setColor(UiKit.ACCENT);
            canvas.drawRect(0, -height, width, 3 - height, paint);
        }
        canvas.restore();
    }

    private void drawDinoInvite(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float left = dinoDp(8);
        float top = dinoDp(2);
        float right = dinoDp(54);
        float bottom = dinoDp(21);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(UiKit.ACCENT_TEXT);
        canvas.drawRect(left, top, right, bottom, paint);
        feedbackTextPaint.setTextSize(dinoDp(10));
        feedbackTextPaint.setAlpha(235);
        canvas.drawText("TRY?", (left + right) / 2, dinoDp(15), feedbackTextPaint);
        feedbackTextPaint.setAlpha(255);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (scale <= 0) return;
        if (dinoMode) {
            drawDinoGame(canvas);
            return;
        }
        float grid = UiKit.dp(getContext(), 32);
        float stripTop = Math.max(0, getHeight() - getResources().getDimensionPixelSize(R.dimen.track_height));
        // The page already draws the grid above the reserved animation strip.
        canvas.save();
        canvas.clipRect(0, stripTop, getWidth(), getHeight());
        paint.setColor(0x14161513);
        paint.setStrokeWidth(1);
        for (float x = 0; x < getWidth(); x += grid) canvas.drawLine(x, 0, x, getHeight(), paint);
        for (float y = (grid - getTop() % grid) % grid; y < getHeight(); y += grid) {
            canvas.drawLine(0, y, getWidth(), y, paint);
        }
        canvas.restore();
        canvas.drawText(hint, getWidth() - UiKit.dp(getContext(), 16),
                getPaddingTop() - hintPaint.ascent(), hintPaint);
        canvas.save();
        canvas.translate(ballX, baseline);
        canvas.scale(scale, scale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x59161513);
        paint.setStrokeWidth(1);
        canvas.drawLine(-ballX / scale, 0, (getWidth() - ballX) / scale, 0, paint);
        canvas.translate(-track.cameraLead, 0);
        for (int i = 0; i < track.obstacles.size(); i++) {
            KitTrack.Obstacle piece = track.obstacles.get(i);
            if ((piece.x - track.cameraLead) * scale + ballX > getWidth()) break;
            paint.setColor(UiKit.INK);
            if (piece.landmark != null) {
                Drawable building = landmarks[piece.landmark.ordinal()];
                canvas.save();
                canvas.translate(piece.x, 0);
                building.setBounds(0, -Math.round(piece.landmarkArtHeight()), Math.round(piece.landmarkDrawWidth()), 0);
                building.draw(canvas);
                canvas.restore();
            } else if (piece.word != null) {
                drawWord(canvas, paint, piece.word, piece.x, -piece.height, piece.cell, piece.height / 5);
            } else {
                float width = piece.drawWidth();
                float height = piece.drawHeight();
                canvas.drawRect(piece.x, -height, piece.x + width, 0, paint);
                paint.setColor(UiKit.ACCENT);
                canvas.drawRect(piece.x, -height, piece.x + width, 3 - height, paint);
            }
        }
        if (track.impactAge < KitTrack.IMPACT_SECONDS) drawImpact(canvas);
        drawBall(canvas);
        canvas.restore();
        if (dinoInviteVisible) drawDinoInvite(canvas);
    }

    private static float smooth(float value) {
        value = Math.max(0, Math.min(1, value));
        return value * value * (3 - 2 * value);
    }

    /**
     * Fill curve for long press. The first segment ends at 3/10 and uses a
     * reversed exponential (e^(-x+a)) so the thumb-hidden section fills
     * promptly. The remaining segment uses e^x. The endpoint correction
     * matches both value and velocity at 3/10.
     */
    private static float exponentialFill(float value) {
        value = Math.max(0, Math.min(1, value));
        final double breakpoint = .3;
        final double firstExponent = 2.0;
        final double secondExponent = 1.0;
        final double firstSlope = firstExponent
                / (Math.exp(firstExponent) - 1);
        final double secondSlope = secondExponent
                / (Math.exp(secondExponent) - 1);
        final double correction = firstSlope - secondSlope;
        if (value <= breakpoint) {
            double x = value / breakpoint;
            double reversed = (Math.exp(firstExponent)
                    - Math.exp(firstExponent * (1 - x)))
                    / (Math.exp(firstExponent) - 1);
            return (float) (breakpoint * reversed);
        }
        double x = (value - breakpoint) / (1 - breakpoint);
        double forward = (Math.exp(secondExponent * x) - 1)
                / (Math.exp(secondExponent) - 1);
        double matched = breakpoint + (1 - breakpoint) * forward
                + (1 - breakpoint) * correction * x * (1 - x);
        return (float) Math.max(breakpoint, Math.min(1, matched));
    }

    private void drawTouchFeedback(Canvas canvas) {
        if (feedbackType == 0) return;
        feedbackPaint.setStyle(Paint.Style.STROKE);
        feedbackPaint.setStrokeCap(Paint.Cap.ROUND);
        if (feedbackType == FEEDBACK_DOUBLE) {
            for (int i = 0; i < 2; i++) {
                float local = feedbackAge - i * .08f;
                if (local < 0 || local >= .95f) continue;
                float progress = local / .95f;
                float eased = smooth(progress);
                feedbackPaint.setColor(i == 0 ? UiKit.ACCENT : UiKit.INK);
                feedbackPaint.setStrokeWidth(dinoDp(2.5f));
                feedbackPaint.setAlpha((int) (190 * (1 - progress)));
                canvas.drawCircle(feedbackX, feedbackY,
                        dinoDp(8) + (feedbackMaxRadius - dinoDp(8)) * eased, feedbackPaint);
            }
        } else {
            float progress = longPressActive
                    ? exponentialFill(track.longChargeProgress())
                    : (chargeReady ? 1 : exponentialFill(chargeVisualProgress));
            float fullAge = chargeReady ? chargeReadyAge : 0;
            drawLongEnergyFeedback(canvas, feedbackX, feedbackY,
                    feedbackMaxRadius, progress,
                    chargeReady, fullAge, "FULL ENERGY");
        }
        feedbackPaint.setAlpha(255);
    }

    /** Shared single-circle long-press treatment for the track and orange game. */
    private void drawLongEnergyFeedback(Canvas canvas, float x, float y,
                                        float outer, float progress,
                                        boolean full, float fullAge, String label) {
        float amount = Math.max(0, Math.min(1, progress));
        outer *= 7f / 9f;

        // Before the 150 ms threshold, keep the cue small so an ordinary tap
        // cannot be mistaken for a long press.
        if (amount <= 0 && !full) {
            feedbackPaint.setStyle(Paint.Style.FILL);
            feedbackPaint.setShader(null);
            feedbackPaint.setColor(UiKit.ACCENT);
            feedbackPaint.setAlpha(145);
            canvas.drawCircle(x, y, dinoDp(5), feedbackPaint);
            feedbackPaint.setAlpha(255);
            feedbackTextPaint.setAlpha(255);
            return;
        }

        // One boundary remains visible. The fill itself starts at the center
        // with 30% alpha and grows toward this outer ring.
        feedbackPaint.setStyle(Paint.Style.STROKE);
        feedbackPaint.setStrokeCap(Paint.Cap.BUTT);
        feedbackPaint.setStrokeWidth(dinoDp(1.5f));
        feedbackPaint.setShader(null);
        feedbackPaint.setColor(UiKit.ACCENT);
        feedbackPaint.setAlpha(135);
        canvas.drawCircle(x, y, outer, feedbackPaint);

        if (amount > 0) {
            float fillRadius = Math.max(dinoDp(1), outer * amount);
            feedbackPaint.setStyle(Paint.Style.FILL);
            feedbackPaint.setShader(new RadialGradient(x, y, fillRadius,
                    new int[]{Color.argb(77, 255, 178, 104),
                            Color.argb(126, 255, 178, 104),
                            Color.argb(225, 255, 104, 24)},
                    new float[]{0f, .24f, 1f}, Shader.TileMode.CLAMP));
            feedbackPaint.setAlpha(255);
            canvas.drawCircle(x, y, fillRadius, feedbackPaint);
            feedbackPaint.setShader(null);
        }

        if (full) {
            // One-shot burst, matching the double-tap treatment. Both rings
            // start at the outer boundary and travel outward independently.
            final float duration = .78f;
            final float delay = .11f;
            final float spread = Math.max(dinoDp(68), ordinaryFeedbackRadius() * .80f);
            for (int i = 0; i < 2; i++) {
                float local = fullAge - i * delay;
                if (local < 0 || local >= duration) continue;
                float ringProgress = local / duration;
                float eased = smooth(ringProgress);
                feedbackPaint.setStyle(Paint.Style.STROKE);
                feedbackPaint.setStrokeCap(Paint.Cap.ROUND);
                feedbackPaint.setStrokeWidth(dinoDp(2.5f));
                feedbackPaint.setColor(i == 0 ? UiKit.ACCENT : UiKit.INK);
                feedbackPaint.setAlpha((int) (205 * (1 - ringProgress)));
                canvas.drawCircle(x, y, outer + spread * eased, feedbackPaint);
            }
            feedbackTextPaint.setAlpha(230);
            canvas.drawText(label, x, y - dinoDp(30), feedbackTextPaint);
        }
        feedbackPaint.setAlpha(255);
        feedbackTextPaint.setAlpha(255);
    }

    private void drawOrangeRain(Canvas canvas) {
        if (!orangeRainActive || orangeRain.isEmpty()) return;
        float density = getResources().getDisplayMetrics().density;
        for (OrangeParticle particle : orangeRain) {
            float appear = Math.min(1, particle.age * 5);
            float pop = particle.popping
                    ? Math.max(0, Math.min(1, particle.popAge / particle.popDuration)) : 0;
            int alpha = (int) (255 * appear * (1 - pop));
            if (alpha <= 0) continue;
            canvas.save();
            canvas.translate(particle.x, particle.y);
            canvas.rotate(particle.rotation);
            float factor = particle.size / (12 * density);
            canvas.scale(factor * density, factor * density);
            float amount = 1 + .28f * pop;
            effects.drawOrange(canvas, amount, (particle.age * .8f) % 1, alpha);
            if (particle.popping) {
                feedbackPaint.setStyle(Paint.Style.STROKE);
                feedbackPaint.setStrokeCap(Paint.Cap.ROUND);
                feedbackPaint.setStrokeWidth(1.4f);
                feedbackPaint.setColor(UiKit.ACCENT_TEXT);
                feedbackPaint.setAlpha((int) (190 * (1 - pop)));
                canvas.drawCircle(0, 0, 13 + 24 * pop, feedbackPaint);
                feedbackPaint.setAlpha(255);
            }
            canvas.restore();
        }
    }

    static void drawWord(Canvas canvas, Paint paint, String word, float left, float top, float cell, float row) {
        float overlap = Math.min(.2f, cell * .06f);
        for (int i = 0; i < word.length(); i++) {
            int bits = KitTrack.glyph(word.charAt(i));
            for (int j = 0; j < 25; j++) {
                if ((bits & (1 << (24 - j))) == 0) continue;
                float x = left + (6 * i + j % 5) * cell;
                float y = top + (j / 5) * row;
                canvas.drawRect(x, y, x + cell + overlap, y + row + overlap, paint);
            }
        }
    }

    private void drawBall(Canvas canvas) {
        canvas.save();
        float squash = track.squash();
        float side = track.sideCompression();
        canvas.translate(KitTrack.RADIUS * side, -track.lift - KitTrack.RADIUS * (1 - squash));
        canvas.scale(1 + squash - side, 1 - squash + side * .5f);
        KitTrack.Effect effect = track.effect;
        float t = Math.min(1, track.flightTime / track.duration);
        if (effect == KitTrack.Effect.ORANGE) {
            effects.drawOrange(canvas, track.orangeAmount(), t);
            canvas.restore();
            return;
        }
        if (effect != null) effects.draw(canvas, effect, t, track.lift);
        if (effect == KitTrack.Effect.TRAIL) {
            float stretch = Math.max(0, 1 - track.flightTime / .1f) * .25f;
            canvas.translate(0, 10 * stretch);
            canvas.scale(1 + stretch, 1 - stretch);
        }
        float morph = track.morph();
        float radius = KitTrack.RADIUS - 1.25f;
        outline.rewind();
        if (morph > 0) {
            // Start half an edge either side of the downward axis. At contact
            // the turn is an exact multiple of the angle between two edges.
            double angle = track.rotation();
            double step = 2 * Math.PI / track.sides;
            float furthestY = 0;
            if (morph >= .999f) {
                float[][] vertices = new float[track.sides][2];
                for (int i = 0; i < track.sides; i++) {
                    double a = angle + (i - .5) * step;
                    vertices[i][0] = radius * (float) -Math.sin(a);
                    vertices[i][1] = radius * (float) Math.cos(a);
                    furthestY = Math.max(furthestY, vertices[i][1]);
                }
                float corner = track.sides == 3 ? .22f : .14f;
                float[] first = roundedPoint(vertices[0], vertices[1], corner);
                outline.moveTo(first[0], first[1]);
                for (int i = 0; i < track.sides; i++) {
                    int next = (i + 1) % track.sides;
                    float[] end = roundedPoint(vertices[next], vertices[i], corner);
                    float[] startNext = roundedPoint(vertices[next], vertices[(next + 1) % track.sides], corner);
                    outline.lineTo(end[0], end[1]);
                    outline.quadTo(vertices[next][0], vertices[next][1], startNext[0], startNext[1]);
                }
            } else {
                int divisions = 12;
                for (int i = 0; i < track.sides; i++) {
                    double a = angle + (i - .5) * step;
                    float x0 = (float) -Math.sin(a), y0 = (float) Math.cos(a);
                    float x1 = (float) -Math.sin(a + step), y1 = (float) Math.cos(a + step);
                    for (int j = 0; j < divisions; j++) {
                        float fraction = j / (float) divisions;
                        float x = x0 + (x1 - x0) * fraction;
                        float y = y0 + (y1 - y0) * fraction;
                        float r = radius * (morph + (1 - morph) / (float) Math.sqrt(x * x + y * y));
                        if (i == 0 && j == 0) outline.moveTo(x * r, y * r);
                        else outline.lineTo(x * r, y * r);
                        furthestY = Math.max(furthestY, y * r);
                    }
                }
            }
            outline.close();
            canvas.translate(0, (radius - furthestY) * Math.max(0, 1 - track.lift / 10));
        } else {
            outline.addCircle(0, 0, radius, Path.Direction.CW);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(UiKit.PAPER);
        canvas.drawPath(outline, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(2.5f);
        paint.setColor(effect != null || morph > 0 ? UiKit.ACCENT : UiKit.MUTED);
        canvas.drawPath(outline, paint);
        effects.drawFace(canvas, effect);
        canvas.restore();
    }

    private static float[] roundedPoint(float[] from, float[] toward, float amount) {
        return new float[]{from[0] + (toward[0] - from[0]) * amount,
                from[1] + (toward[1] - from[1]) * amount};
    }

    private void drawImpact(Canvas canvas) {
        float t = track.impactAge / KitTrack.IMPACT_SECONDS;
        float fade = 1 - t;
        canvas.save();
        canvas.translate(track.impactX, -track.impactHeight);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.25f);
        paint.setColor(UiKit.ACCENT);
        if (track.impact == KitTrack.Impact.RIPPLES || track.impact == KitTrack.Impact.SPLASH) {
            paint.setAlpha((int) (180 * fade));
            float spread = 7 + 26 * t;
            canvas.drawOval(-spread, -2-2*t, spread, 2+2*t, paint);
            if (track.impact == KitTrack.Impact.RIPPLES) {
                float inner = spread * .58f;
                canvas.drawOval(-inner, -1-1.5f*t, inner, 1+1.5f*t, paint);
            }
        } else {
            paint.setAlpha((int) (130 * fade));
            canvas.drawLine(-9-9*t, 0, 9+9*t, 0, paint);
        }
        for (int i = 0; i < 6; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            float x = side * (7 + (18 + 5 * i) * t);
            float y = -2 - (34 + 16 * (i % 3)) * t * fade;
            float size = 1.3f + (i % 2) * .6f;
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha((int) (255 * fade));
            switch (track.impact) {
                case SPLASH -> canvas.drawCircle(x, y, size, paint);
                case SPARKS -> {
                    float ray = 1 + 6 * fade;
                    canvas.drawLine(x, y, x + side * ray, y - ray * (i%3 + 1) * .55f, paint);
                }
                case RIPPLES -> {
                    paint.setStyle(Paint.Style.STROKE);
                    if (i < 4) canvas.drawCircle(x, y - 8*t, size * (1+t), paint);
                }
                case PIXELS -> canvas.drawRect(x-size, y-size, x+size, y+size, paint);
                case PETALS -> {
                    canvas.save();
                    canvas.translate(x, y-5*t);
                    canvas.rotate(side*(30 + 200*t));
                    canvas.drawOval(-1.25f, -3, 1.25f, 3, paint);
                    canvas.restore();
                }
            }
        }
        canvas.restore();
        paint.setAlpha(255);
    }
}

