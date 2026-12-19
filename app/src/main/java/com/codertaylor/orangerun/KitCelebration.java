package com.codertaylor.orangerun;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Transparent window overlay. Only the lettering and particles draw over the page. */
final class KitCelebration extends View {
    private static final int[] COLORS = {UiKit.ACCENT, 0xffffac23, UiKit.INK, 0xffed6337, 0xff188780};
    private static final float TITLE_Y = .44f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path title = new Path();
    private final RectF bounds = new RectF();
    float time;
    int style;

    KitCelebration(Context context) {
        super(context);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cell = Math.min(w / 56, h / 44);
        float fade = ease((KitTrack.CELEBRATION_SECONDS - time) / .45f);
        float appear = ease(time / .32f);
        int fireworkStyle = style % 4;
        int fontStyle = (style / 4) % 4;
        drawConfetti(canvas, w, h, cell, appear * fade);
        if (fireworkStyle == 0) {
            burst(canvas, w * .18f, h * .31f, cell, time, fade, 0);
            burst(canvas, w * .79f, h * .24f, cell, time - .32f, fade, 0);
            burst(canvas, w * .68f, h * .74f, cell, time - .72f, fade, 0);
            burst(canvas, w * .22f, h * .19f, cell, time - 1.24f, fade, 0);
            burst(canvas, w * .86f, h * .38f, cell, time - 1.52f, fade, 0);
        } else if (fireworkStyle == 1) {
            burst(canvas, w * .12f, h * .2f, cell, time - .1f, fade, 1);
            burst(canvas, w * .88f, h * .2f, cell, time - .3f, fade, 1);
            burst(canvas, w * .12f, h * .8f, cell, time - .6f, fade, 1);
            burst(canvas, w * .88f, h * .8f, cell, time - .9f, fade, 1);
        } else if (fireworkStyle == 2) {
            for (int i = 0; i < 7; i++) {
                burst(canvas, w * (.1f + i * .13f), h * (.18f + (i % 2) * .62f),
                        cell, time - i * .16f, fade, 2);
            }
        } else {
            burst(canvas, w * .5f, h * .18f, cell, time, fade, 3);
            burst(canvas, w * .5f, h * .82f, cell, time - .28f, fade, 3);
            burst(canvas, w * .18f, h * .5f, cell, time - .56f, fade, 3);
            burst(canvas, w * .82f, h * .5f, cell, time - .84f, fade, 3);
        }

        canvas.save();
        canvas.translate(w / 2, h * TITLE_Y + (1 - appear) * cell * 5);
        float zoom = cell * (.76f + .24f * appear);
        canvas.scale(zoom, zoom);
        // The layer covers the lettering only. The page stays visible behind it.
        canvas.saveLayerAlpha(-38, -14, 38, 14, (int) (255 * appear * fade));
        drawTitle(canvas, fontStyle);
        canvas.restore();
        canvas.restore();
    }

    private void drawTitle(Canvas canvas, int fontStyle) {
        paint.setAlpha(255);
        if (fontStyle == 0) {
            // Stroke the outside of the pixels lightly, leaving letter gaps open.
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(.52f);
            paint.setColor(UiKit.PAPER_RAISED);
            KitMotionView.drawWord(canvas, paint, "HENU KIT", -23.5f, -2.5f, 1, 1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(UiKit.INK);
            KitMotionView.drawWord(canvas, paint, "HENU", -23.5f, -2.5f, 1, 1);
            paint.setColor(UiKit.ACCENT);
            KitMotionView.drawWord(canvas, paint, "KIT", 6.5f, -2.5f, 1, 1);
            return;
        }

        // Use the actual glyphs' bounds, including the overhang of italic letters.
        if (title.isEmpty()) {
            paint.setTypeface(switch (fontStyle) {
                case 1 -> Typeface.create("sans-serif-black", Typeface.NORMAL);
                case 2 -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC);
                default -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
            });
            paint.setTextSize(128);
            String text = "HENU KIT";
            paint.getTextPath(text, 0, text.length(), 0, 0, title);
            title.computeBounds(bounds, true);
        }
        if (bounds.isEmpty()) return;
        float scale = Math.min(46f / bounds.width(), 9f / bounds.height());
        canvas.scale(scale, scale);
        canvas.translate(-bounds.centerX(), -bounds.centerY());
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(10f);
        paint.setColor(UiKit.PAPER_RAISED);
        canvas.drawPath(title, paint);
        if (fontStyle == 3) {
            paint.setColor(UiKit.INK);
            paint.setStrokeWidth(5f);
            canvas.drawPath(title, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fontStyle == 1 ? UiKit.ACCENT : fontStyle == 2 ? UiKit.INK : UiKit.PAPER_RAISED);
        canvas.drawPath(title, paint);
    }

    private void drawConfetti(Canvas canvas, float w, float h, float cell, float alpha) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 96; i++) {
            float x = (i * 53 % 97) * w / 97 + 2 * cell * (float) Math.sin(i + time * 3);
            float y = ((i * .618034f + time * (.24f + .04f * (i % 6))) % 1) * h;
            if (Math.abs(y - h * TITLE_Y) < 4.5f * cell && Math.abs(x - w / 2) < 25 * cell) continue;
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(i * 31 + time * (i % 2 == 0 ? 170 : -140));
            paint.setColor(COLORS[i % COLORS.length]);
            paint.setAlpha((int) (alpha * (160 + 30 * (i % 4))));
            float size = cell * (.2f + .05f * (i % 4));
            canvas.drawRect(-size, -size * 2, size, size * 2, paint);
            if (i % 7 == 0) canvas.drawRect(-size * 2, -size, size * 2, size, paint);
            canvas.restore();
        }
    }

    private void burst(Canvas canvas, float x, float y, float cell, float age, float fade, int variant) {
        if (age < 0 || age >= 1) return;
        float reach = cell * (1 - (1 - age) * (1 - age));
        canvas.save();
        canvas.translate(x, y + cell * 3 * age * age);
        int alpha = (int) (255 * fade * (1 - ease(age)));
        if (variant == 1) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * .34f);
            for (int i = 0; i < 3; i++) {
                paint.setColor(COLORS[(i + 1) % COLORS.length]);
                paint.setAlpha(alpha);
                float r = reach * (4 + i * 3);
                canvas.drawCircle(0, 0, r, paint);
            }
        } else if (variant == 2) {
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 12; i++) {
                canvas.save();
                canvas.rotate(i * 30);
                paint.setColor(COLORS[i % COLORS.length]);
                paint.setAlpha(alpha);
                float r = reach * (5 + (i % 3) * 2);
                float size = cell * (.45f + .12f * (i % 2));
                canvas.drawRect(r * (.35f + .45f * age), -size, r, size, paint);
                canvas.restore();
            }
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * (variant == 3 ? .48f : .32f));
            int rays = variant == 3 ? 8 : 18;
            for (int i = 0; i < rays; i++) {
                canvas.rotate(360f / rays);
                paint.setColor(COLORS[i % COLORS.length]);
                paint.setAlpha(alpha);
                float r = reach * (i % 2 == 0 ? 10 : 7);
                canvas.drawLine(r * (.48f + .5f * age), 0, r, 0, paint);
            }
        }
        canvas.restore();
    }
}

