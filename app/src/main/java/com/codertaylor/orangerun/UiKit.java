package com.codertaylor.orangerun;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.ColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

/** Small XML-free view helpers for the native shell. */
public final class UiKit {
    public static final int PAPER = Color.rgb(242, 240, 234);
    public static final int PAPER_RAISED = Color.WHITE;
    public static final int INK = Color.rgb(22, 21, 19);
    public static final int ACCENT = Color.rgb(255, 77, 0);
    public static final int ACCENT_TEXT = Color.rgb(187, 56, 0);
    public static final int MUTED = Color.rgb(110, 105, 100);
    public static final int LINE = Color.argb(36, 22, 21, 19);

    private UiKit() { }

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context context, String value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        return view;
    }

    public static TextView mono(Context context, String value, float sp, int color) {
        TextView view = text(context, value, sp, color, false);
        view.setTypeface(Typeface.MONOSPACE);
        return view;
    }

    public static GradientDrawable background(int color, int strokeColor, int strokeDp, int radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        // HENU Kit uses an engineering-drawing language. Native surfaces stay square
        // even when a legacy call site still passes an old radius value.
        drawable.setCornerRadius(0);
        if (strokeDp > 0) drawable.setStroke(dp(context, strokeDp), strokeColor);
        return drawable;
    }

    /** Restrained blueprint grid used behind native Kit surfaces. */
    public static Drawable blueprint(Context context) {
        return new BlueprintDrawable(dp(context, 32));
    }

    public static LinearLayout column(Context context, int paddingDp) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = dp(context, paddingDp);
        layout.setPadding(p, p, p, p);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static Space spacer(Context context, int heightDp) {
        Space space = new Space(context);
        space.setLayoutParams(new LinearLayout.LayoutParams(1, dp(context, heightDp)));
        return space;
    }

    public static void margin(View view, Context context, int left, int top, int right, int bottom) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        ViewGroup.MarginLayoutParams params = raw instanceof ViewGroup.MarginLayoutParams
                ? (ViewGroup.MarginLayoutParams) raw
                : new ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(context, left), dp(context, top), dp(context, right), dp(context, bottom));
        view.setLayoutParams(params);
    }

    public static TextView button(Context context, String label, boolean filled) {
        TextView view = text(context, label, 14, filled ? PAPER_RAISED : INK, true);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(context, 44));
        view.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        view.setBackground(background(filled ? INK : PAPER_RAISED, filled ? INK : LINE, 1, 4, context));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    /** Lightweight pressed-state feedback for native cards without adding divider-heavy chrome. */
    public static void pressable(View view) {
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.setAlpha(0.82f);
                v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(90).start();
            } else if (event.getAction() == MotionEvent.ACTION_UP
                    || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.setAlpha(1f);
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }

    /** Small entrance motion shared by native surfaces. */
    public static void reveal(View view, long delayMs) {
        view.setAlpha(0f);
        view.setTranslationY(dp(view.getContext(), 10));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(260)
                .start();
    }

    /** Entrance motion for a primary surface, with a restrained scale. */
    public static void revealScale(View view, long delayMs) {
        view.setAlpha(0f);
        view.setScaleX(0.97f);
        view.setScaleY(0.97f);
        view.setTranslationY(dp(view.getContext(), 6));
        view.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(300)
                .start();
    }

    /** A short horizontal reveal for alternating rows. */
    public static void revealFromRight(View view, long delayMs) {
        view.setAlpha(0f);
        view.setTranslationX(dp(view.getContext(), 12));
        view.animate()
                .alpha(1f)
                .translationX(0f)
                .setStartDelay(delayMs)
                .setDuration(280)
                .start();
    }

    private static final class BlueprintDrawable extends Drawable {
        private final int step;
        private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint marks = new Paint(Paint.ANTI_ALIAS_FLAG);

        BlueprintDrawable(int step) {
            this.step = Math.max(step, 1);
            grid.setColor(Color.argb(20, 22, 21, 19));
            grid.setStrokeWidth(1f);
            marks.setColor(Color.argb(40, 187, 56, 0));
            marks.setStrokeWidth(1.2f);
        }

        @Override public void draw(Canvas canvas) {
            canvas.drawColor(PAPER);
            int width = getBounds().width();
            int height = getBounds().height();
            for (int x = 0; x <= width; x += step) canvas.drawLine(x, 0, x, height, grid);
            for (int y = 0; y <= height; y += step) canvas.drawLine(0, y, width, y, grid);
            float cross = step * .14f;
            float x = step * 1.8f;
            float y = step * 2.4f;
            canvas.drawLine(x - cross, y, x + cross, y, marks);
            canvas.drawLine(x, y - cross, x, y + cross, marks);
            x = Math.max(step, width - step * 1.8f);
            y = Math.max(step, height - step * 2.2f);
            canvas.drawLine(x - cross, y, x + cross, y, marks);
            canvas.drawLine(x, y - cross, x, y + cross, marks);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}

