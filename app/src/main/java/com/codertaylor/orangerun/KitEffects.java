package com.codertaylor.orangerun;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import static com.codertaylor.orangerun.UiKit.ACCENT;
import static com.codertaylor.orangerun.UiKit.INK;
import static com.codertaylor.orangerun.UiKit.MUTED;
import static com.codertaylor.orangerun.UiKit.PAPER;

/** Vector attachments drawn in ball-local coordinates, matching the preview. */
final class KitEffects {
    private static final float TAU = (float) (Math.PI * 2);
    private static final int ORANGE_LEAF = 0xff245238;
    private static final int[] HEART = {54, 127, 127, 62, 28, 8};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float opacity;
    private float alphaScale = 1;

    KitEffects() {
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }

    private Paint brush(int color, float stroke) {
        paint.setStyle(stroke == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * opacity * alphaScale));
        return paint;
    }

    private void rect(Canvas c, int color, float x, float y, float w, float h) {
        c.drawRect(x, y, x + w, y + h, brush(color, 0));
    }

    private void dot(Canvas c, int color, float x, float y, float r) {
        c.drawCircle(x, y, r, brush(color, 0));
    }

    private void line(Canvas c, int color, float x, float y, float x2, float y2) {
        c.drawLine(x, y, x2, y2, brush(color, 2));
    }

    private void polygon(Canvas c, int fill, int stroke, float... points) {
        path.rewind();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        if (fill != 0) {
            path.close();
            c.drawPath(path, brush(fill, 0));
        }
        if (stroke != 0) c.drawPath(path, brush(stroke, 2));
    }

    void draw(Canvas c, KitTrack.Effect effect, float t, float lift) {
        float p = sin(t * TAU / 2);
        if (p <= 0) return;
        c.save();
        opacity = Math.min(1, p * 3);
        float spread = Math.min(1, p * 3.4f);
        c.scale(spread, spread);
        float a = t * TAU;
        switch (effect) {
            case ROCKET -> {
                c.rotate(12 + 46 * t);
                float fire = (14 + 5 * sin(t * 46)) * p;
                polygon(c, ACCENT, 0, -5,12, 0,12+fire, 5,12);
                polygon(c, PAPER, 0, -2,12, 0,12+fire*.55f, 2,12);
                for (int s = -1; s <= 1; s += 2)
                    polygon(c, INK, 0, s*8,0, s*16,9, s*16,16, s*6,11);
                polygon(c, PAPER, INK, -9,12, -10,-5, -7,-15, 0,-24, 7,-15, 10,-5, 9,12);
                polygon(c, ACCENT, 0, -7,-15, 0,-24, 7,-15);
            }
            case WINGS -> {
                for (int s = -1; s <= 1; s += 2) {
                    c.save();
                    c.scale(s, 1);
                    c.rotate(-9 + 20 * cos(a * 3));
                    for (int i = 0; i < 3; i++) {
                        float y = i * 6 - 7, end = 16 + (25 - 6 * i) * p;
                        polygon(c, i == 1 ? ACCENT : INK, 0, 7,y, end,y-7, end-5,y, 7,y+5);
                    }
                    c.restore();
                }
            }
            case TWINS -> {
                for (int s = -1; s <= 1; s += 2) {
                    float x = s * 35 * p, y = s * 12 * sin(a) * p;
                    line(c, MUTED, 0, 0, x, y);
                    dot(c, s == 1 ? INK : ACCENT, x, y, 8);
                    dot(c, PAPER, x, y, 4.5f);
                }
            }
            case LIGHTNING -> {
                for (int s = -1; s <= 1; s += 2) {
                    path.rewind();
                    path.moveTo(s * 8, 0);
                    for (int i = 1; i <= 8; i++)
                        path.lineTo(s * (8 + 7 * i * p), 12 * sin((int)(t * 13) * 2 + s * i * 13.5f) * p);
                    c.drawPath(path, brush(INK, 4));
                    c.drawPath(path, brush(ACCENT, 1.8f));
                }
            }
            case HEART -> {
                for (int i = 0; i < 5; i++) {
                    float x = (i - 2) * 19 * p, y = -(i % 2 == 1 ? 21 : 30) * p + 4 * sin(a * 2 + i);
                    float size = i == 2 ? 3 : 1.65f;
                    for (int r = 0; r < HEART.length; r++) {
                        for (int j = 0; j < 7; j++) {
                            if ((HEART[r] & (1 << j)) != 0)
                                rect(c, i % 2 == 0 ? ACCENT : INK, x+(j-3.5f)*size, y+(r-3)*size, size+.1f, size+.1f);
                        }
                    }
                }
            }
            case PLANET -> {
                c.rotate(-26);
                float r = 23 + 14 * p;
                c.drawOval(-r+6, -r*.32f+2, r-6, r*.32f-2, brush(INK, 2));
                c.drawOval(-r, -r*.32f, r, r*.32f, brush(ACCENT, 2));
                dot(c, ACCENT, r * cos(a), r * sin(a) * .32f, 3.5f);
            }
            case MELODY -> {
                for (int i = 0; i < 5; i++) {
                    float phase = (t * 1.4f + i * .2f) % 1;
                    float x = (i - 2) * 18 * p, y = -34 * phase + 4 * cos(i + a);
                    opacity = p * sin(TAU / 2 * phase);
                    int color = i % 2 == 0 ? ACCENT : INK;
                    dot(c, color, x, y, 4);
                    polygon(c, 0, color, x+3,y, x+3,y-13, x+9,y-10);
                }
            }
            case SPRING -> {
                float base = Math.min(KitTrack.RADIUS + lift, 12 + 42 * p);
                path.rewind();
                path.moveTo(0, 8);
                for (int i = 0; i < 12; i++)
                    path.lineTo((i % 2 == 0 ? -9 : 9) * p, 10 + (base - 12) * i / 11);
                path.lineTo(0, base);
                c.drawPath(path, brush(INK, 2));
                rect(c, ACCENT, -14, base - 3, 28, 3);
            }
            case BLOOM -> {
                c.rotate(180 * t);
                for (int i = 0; i < 8; i++) {
                    c.rotate(45);
                    float r = 7 * p;
                    dot(c, i % 2 == 0 ? ACCENT : PAPER, 11 + r, 0, r);
                    c.drawCircle(11 + r, 0, r, brush(i % 2 == 0 ? ACCENT : INK, 1.5f));
                }
            }
            case CHUTE -> {
                c.rotate(sin(a) * 10);
                float open = Math.min(1, p * 1.8f);
                c.scale(open, open);
                for (int x = -27; x <= 27; x += 18) line(c, INK, 0, 0, x, -23);
                c.drawArc(-27,-50,27,4,180,180,true,brush(ACCENT, 0));
                c.drawArc(-10,-50,10,4,180,180,true,brush(INK, 0));
                line(c, INK, -27, -23, 27, -23);
            }
            case FOCUS -> {
                float d = 34 - 16 * p;
                for (int i = 0; i < 4; i++) {
                    c.rotate(90);
                    polygon(c, 0, INK, -d,-d+10, -d,-d, -d+10,-d);
                }
                rect(c, ACCENT, -d-4, (2*t-1)*d, 2*d+8, 2);
                dot(c, ACCENT, d-3, -d+3, 2.5f);
            }
            case COMET -> {
                c.rotate((t - .5f) * 97);
                for (int i = 0; i < 5; i++) {
                    int y = (i - 2) * 4;
                    float length = (72 - 15 * Math.abs(i - 2) + sin(t * 26 + i) * 8) * p;
                    polygon(c, i % 2 == 0 ? ACCENT : INK, 0, -4,y-3, -length,y+sin(t*15+i)*4, -4,y+3);
                }
                for (int i = 0; i < 8; i++) {
                    float f = (i * .125f + t * 2) % 1;
                    rect(c, i % 2 == 0 ? ACCENT : INK, -f * 83 * p, cos(i * 4) * 13, 3, 3);
                }
            }
            case CROWN -> {
                c.translate(0, -11 - 5 * p);
                c.rotate(9 * sin(a));
                polygon(c, ACCENT, INK, -13,0, -17,-16, -7,-9, 0,-21, 7,-9, 17,-16, 13,0);
                rect(c, INK, -13, 2, 26, 3);
                for (int x = -17; x <= 17; x += 17) dot(c, INK, x, x == 0 ? -21 : -16, 2.5f);
                polygon(c, PAPER, 0, -3,-6, 0,-10, 3,-6, 0,-2);
            }
            case KIT -> {
                c.translate(0, -27 * p);
                c.rotate((1 - p) * -20);
                rect(c, INK, -36, -13, 72, 26);
                polygon(c, ACCENT, 0, -29,6, -23,-6, -17,6);
                KitMotionView.drawWord(c, brush(PAPER, 0), "KIT", -10, -5, 2.3f, 2);
                polygon(c, INK, 0, -5,13, 0,18, 5,13);
            }
            case SHAPE, ORANGE -> { /* Drawn in place of the normal ball. */ }
            case TRAIL -> {
                for (int i = 1; i <= 3; i++) {
                    opacity = (.9f - i * .2f) * p;
                    c.drawCircle(-i * 10, i * 8 * (1 - 2 * t), 9 - i, brush(ACCENT, 2));
                }
            }
            case SLOW -> {
                opacity = .8f * (1 - t);
                c.drawCircle(0, 0, 10 + 28 * t, brush(ACCENT, 2));
            }
            case ORBIT, STAR -> {
                int n = effect == KitTrack.Effect.ORBIT ? 2 : 8;
                c.rotate(t * 360);
                opacity = p;
                for (int i = 0; i < n; i++) {
                    c.rotate(360f / n);
                    float x = 10 + p * (n == 2 ? 16 : 10);
                    if (n == 2) dot(c, ACCENT, x, 0, 3);
                    else rect(c, ACCENT, x, -1.3f, i % 2 == 0 ? 9 : 4, 2.6f);
                }
            }
            case WAVE -> {
                for (int i = 0; i < 3; i++) {
                    float phase = (2 * t + i / 3f) % 1, r = 10 + 26 * phase;
                    opacity = p * (1 - phase);
                    c.drawRect(-r, -r, r, r, brush(ACCENT, 2));
                }
            }
            case GRADUATE -> {
                c.translate(0, -11 - 11 * p);
                c.rotate(16 * sin(a));
                polygon(c, INK, 0, -13,0, 13,0, 13,9, 0,6, -13,9);
                polygon(c, INK, 0, -25,-3, 0,-12, 25,-3, 0,5);
                float end = 19 + 7 * sin(a);
                polygon(c, 0, ACCENT, 0,-4, 19,-1, end,10);
                polygon(c, ACCENT, 0, end,8, end-3,18, end+3,18);
                dot(c, ACCENT, 0, -4, 2.3f);
            }
            case BOOK -> {
                c.translate(0, -17 - 7 * p);
                for (int s = -1; s <= 1; s += 2) {
                    c.save();
                    c.scale(s * (.35f + .65f * p), 1);
                    polygon(c, INK, INK, 0,6, 25,1, 25,-16, 0,-10);
                    polygon(c, PAPER, INK, 0,4, 23,-1, 23,-19, 0,-13);
                    for (int i = 0; i < 3; i++)
                        line(c, i == 0 ? ACCENT : MUTED, 4, -8+i*4, 19, -12+i*4);
                    c.restore();
                }
                float edge = 22 * cos(a);
                polygon(c, PAPER, ACCENT, 0,4, edge,-5, edge,-22, 0,-13);
            }
            case CORRECT -> {
                c.translate(0, -28 * p);
                c.rotate(-7);
                rect(c, PAPER, -15, -16, 30, 32);
                c.drawRect(-15, -16, 15, 16, brush(INK, 2));
                for (int i = 0; i < 3; i++) {
                    int y = i * 9 - 9;
                    line(c, MUTED, -2, y, 10, y);
                    if (t > .09f + i * .14f) polygon(c, 0, ACCENT, -12,y, -9,y+3, -5,y-3);
                }
                if (t > .5f) polygon(c, 0, ACCENT, 18,-7, 24,0, 37,-16);
            }
            case PENCIL -> {
                float end = 62 * t - 31;
                c.translate(0, -20);
                path.rewind();
                path.moveTo(-31, 4 * sin(-31 * .31f));
                for (int x = -30; x <= end; x++) path.lineTo(x, 4 * sin(x * .31f));
                c.drawPath(path, brush(ACCENT, 2));
                c.translate(end, 4 * sin(end * .31f));
                c.rotate(36 + 7 * sin(a * 3));
                polygon(c, ACCENT, INK, 0,0, -4,-9, -4,-33, 4,-33, 4,-9);
                polygon(c, INK, 0, 0,0, -4,-9, 4,-9);
                rect(c, PAPER, -3, -28, 6, 3);
            }
            case PLANE -> {
                for (int i = 1; i <= 7; i++) {
                    float f = t - i * .07f;
                    if (f < 0) break;
                    float d = f * 112 - 56, h = -10 - 21 * sin(TAU / 2 * f);
                    line(c, MUTED, d, h, d+3, h-1);
                }
                c.translate(t * 112 - 56, -10 - 21 * p);
                c.rotate(37 * (2 * t - 1));
                polygon(c, PAPER, INK, -16,-10, 19,-5, -11,13, -6,1);
                polygon(c, ACCENT, 0, 19,-5, -6,1, -11,13);
                polygon(c, 0, INK, 19,-5, -6,1, -16,-10);
            }
            case RAINBOW -> {
                for (int i = 0; i < 3; i++) {
                    int r = 38 - 6 * i;
                    c.drawArc(-r,1-r,r,1+r,180,180 * Math.min(1, 2.4f*t),false,
                            brush(i == 0 ? INK : i == 1 ? ACCENT : MUTED, 4));
                }
                for (int x = -34; x <= 34; x += 68) {
                    for (int dx = -8; dx <= 8; dx += 8)
                        dot(c, INK, x+dx, dx == 0 ? -4 : 0, dx == 0 ? 7 : 5);
                    rect(c, INK, x-9, 0, 18, 5);
                }
            }
            case UMBRELLA -> {
                for (int i = 0; i < 10; i++) {
                    float x = (i - 4.5f) * 10;
                    float y = -49 + ((t*2.1f + i*.39f) % 1) * (Math.abs(x) < 30 ? 13 : 51);
                    line(c, MUTED, x, y, x-2, y+5);
                }
                c.rotate(8 * sin(a));
                line(c, INK, 0, -39, 0, -8);
                polygon(c, ACCENT, INK, -28,-16, -22,-27, -12,-33, 0,-36, 12,-33, 22,-27, 28,-16,
                        18,-20, 9,-16, 0,-20, -9,-16, -18,-20);
                polygon(c, 0, INK, -9,-16, -6,-30, 0,-36, 6,-30, 9,-16);
            }
            case SNOW -> {
                c.rotate(t * 180);
                for (int i = 0; i < 6; i++) {
                    c.rotate(60);
                    float r = 15 + 17 * p;
                    line(c, INK, 9, 0, r, 0);
                    for (int j = 0; j < 2; j++) {
                        float d = r - 3 - j * 8;
                        polygon(c, 0, j == 0 ? INK : ACCENT, d+4,-6, d,0, d+4,6);
                    }
                    dot(c, ACCENT, r + 6, 0, 2);
                }
            }
            case LANTERN -> {
                c.rotate(12 * sin(a));
                line(c, INK, 0, -40, 0, -18);
                dot(c, ACCENT, 0, 0, 19);
                c.drawOval(-12, -19, 12, 19, brush(INK, 2));
                rect(c, INK, -10, -20, 20, 5);
                rect(c, INK, -10, 15, 20, 5);
                for (int i = -2; i <= 2; i++)
                    line(c, ACCENT, i*2, 20, i*3+5*sin(a), 33-Math.abs(i));
            }
            case FISH -> {
                c.rotate(-34 + 68 * t);
                float tail = 9 * sin(a * 3);
                polygon(c, ACCENT, INK, -15,0, -37,tail-12, -31,tail, -37,tail+12);
                polygon(c, INK, 0, -14,-8, 0,-21, 6,-9);
                polygon(c, ACCENT, INK, -23,0, -10,-11, 8,-12, 21,-5, 24,1, 13,10, -6,11);
                dot(c, PAPER, 14, -3, 3);
                dot(c, INK, 15, -3, 1.6f);
                for (int i = 0; i < 3; i++)
                    c.drawCircle(30+i*7, -5-i*8-6*t, 2+i, brush(MUTED, 1.4f));
            }
            case CAT -> {
                c.rotate(8 * sin(a));
                for (int s = -1; s <= 1; s += 2) {
                    float ear = -21 - 3 * sin(a * s);
                    polygon(c, INK, INK, s*3,-7, s*15,ear, s*13,-3);
                    polygon(c, ACCENT, 0, s*8,-8, s*13,ear+5, s*12,-6);
                    for (int i = -1; i <= 1; i++) line(c, INK, s*12, 2+i*3, s*26, 2+i*7);
                }
            }
            case BUNNY -> {
                for (int s = -1; s <= 1; s += 2) {
                    c.save();
                    c.translate(s * 5, -6);
                    c.rotate(s * (14 + 15 * sin(a * 2)));
                    c.scale(1, .6f + .4f * p);
                    polygon(c, PAPER, INK, -4,0, -6,-23, -3,-33, 1,-36, 5,-31, 6,-21, 4,0);
                    rect(c, ACCENT, -2, -27, 4, 22);
                    c.restore();
                    dot(c, ACCENT, s * 12, 5, 3.5f);
                }
            }
            case GHOST -> {
                float sway = 4 * sin(a * 2);
                c.translate(sway, -26 * p);
                path.rewind();
                path.arcTo(-15, -20, 15, 10, 180, 180, true);
                for (int i = 0; i < 7; i++) path.lineTo(15-5*i+sway, 10+5*(i%2));
                path.close();
                c.drawPath(path, brush(INK, 0));
                for (int s = -1; s <= 1; s += 2) {
                    dot(c, PAPER, s * 6, -6, 3);
                    dot(c, ACCENT, s * 6 + 1, -5, 1.6f);
                }
            }
            case BUTTERFLY -> {
                for (int s = -1; s <= 1; s += 2) {
                    c.save();
                    c.scale(s * (.67f + .33f * sin(4*a)), 1);
                    polygon(c, ACCENT, INK, 0,0, 18,-22, 34,-25, 38,-17, 33,-4, 17,3);
                    polygon(c, INK, INK, 0,1, 22,0, 30,11, 21,17, 13,15);
                    dot(c, INK, 27, -13, 5);
                    dot(c, ACCENT, 20, 8, 3);
                    c.restore();
                    line(c, INK, s*3, -8, s*8, -22);
                    dot(c, INK, s*8, -22, 2);
                }
            }
            case BALLOON -> {
                c.rotate(7 * sin(a));
                for (int s = -1; s <= 1; s += 2) line(c, INK, s*7, -5, s*15, -26);
                polygon(c, ACCENT, INK, -6,-18, -17,-32, -16,-44, -9,-51, 0,-53,
                        9,-51, 16,-44, 17,-32, 6,-18);
                polygon(c, PAPER, 0, -2,-18, -7,-36, -5,-47, 0,-53, 5,-47, 7,-36, 2,-18);
                rect(c, INK, -7, -20, 14, 5);
            }
            case UFO -> {
                float x = sin(a) * 16;
                opacity *= .25f;
                polygon(c, ACCENT, 0, x-7,-30, x+7,-30, 21,10, -21,10);
                opacity *= 4;
                c.translate(x, -35 + 3 * sin(a * 2));
                dot(c, PAPER, 0, -3, 11);
                c.drawCircle(0, -3, 11, brush(INK, 2));
                polygon(c, INK, 0, -25,1, -13,-5, 13,-5, 25,1, 16,6, -16,6);
                for (int i = -2; i <= 2; i++)
                    dot(c, ((int)(t*12)+i) % 2 == 0 ? PAPER : ACCENT, i*8, 1, 2);
            }
            case MAGNET -> {
                c.drawArc(-21, -21, 21, 21, 0, 180, false, brush(ACCENT, 8));
                for (int s = -1; s <= 1; s += 2) {
                    c.drawLine(s*21, 0, s*21, -13, brush(ACCENT, 8));
                    rect(c, INK, s*21-4, -20, 8, 8);
                    for (int i = 0; i < 3; i++) {
                        float f = (i / 3f + t * 2) % 1;
                        rect(c, INK, s*(21+12*(1-f)*sin(6*i+t*4))-2, -45+f*21, 4, 5);
                    }
                }
            }
            case PINWHEEL -> {
                line(c, INK, 0, -7, 0, -26);
                c.translate(0, -30);
                c.rotate(t * 540);
                for (int i = 0; i < 4; i++) {
                    c.rotate(90);
                    polygon(c, i % 2 == 0 ? INK : ACCENT, 0, 0,0, 0,-20, 15,-20);
                    polygon(c, i % 2 == 0 ? ACCENT : INK, 0, 0,0, 0,-20, -6,-8);
                }
                dot(c, PAPER, 0, 0, 3);
            }
            case HOURGLASS -> {
                c.translate(0, -29);
                c.rotate(180 * Math.min(1, t * 4));
                float f = Math.max(0, (t - .25f) / .75f);
                polygon(c, PAPER, INK, -12,17, 12,17, 0,0, 12,-17, -12,-17, 0,0);
                polygon(c, ACCENT, 0, -9*(1-f),14*(1-f), 9*(1-f),14*(1-f), 0,0);
                polygon(c, ACCENT, 0, -10,-15, 0,-15+12*f, 10,-15);
                rect(c, ACCENT, -.8f, -15+12*f, 1.6f, 15-12*f);
                rect(c, INK, -15, -20, 30, 4);
                rect(c, INK, -15, 16, 30, 4);
            }
            case GIFT -> {
                float y = 7 + 11 * p;
                rect(c, INK, -18, y, 36, 16);
                rect(c, ACCENT, -3, y, 6, 16);
                c.translate(-13 * p, -9 - 18 * p);
                c.rotate(-29 * p);
                rect(c, ACCENT, -21, -4, 42, 8);
                polygon(c, 0, INK, 0,-4, -12,-9, -10,-16, 0,-4, 10,-16, 12,-9);
                rect(c, INK, -3, -4, 6, 8);
            }
            case SPEECH, CLIPBOARD, KEY, MEDAL, PULSE, FIREWORK, LEAF, SUN, MOON, RAIN,
                    SNOWMAN, CACTUS, BELL, RECORD, DICE, COFFEE, BOOKMARK, CHECKER, PASTA, MUSICBOX,
                    CONFETTI, SPARKLE, BUBBLE, BIRD, FLOWER, TREE, HOUSE, STARBURST, GALAXY, SATELLITE,
                    TRAIN, BICYCLE, CAR, ROCKET_TWO, FLAG, SCALES, LOCK, MAGNIFY, CAMERA, PHONE,
                    MAIL, CLOCK, MAP, COMPASS, LIGHTBULB, ATOM, DNA, INFINITY, PLUS, CHECK,
                    XMARK, ARROW, PALETTE, MUSIC_NOTE, MICROPHONE, GAMEPAD, TROPHY, ORANGE_SLICE,
                    PAPER_PLANE, RAINBOW_DOT -> drawExtra(c, effect, t, p);
        }
        c.restore();
    }

    private void drawExtra(Canvas c, KitTrack.Effect effect, float t, float p) {
        int extra = effect.ordinal() - KitTrack.Effect.SPEECH.ordinal();
        float a = t * TAU;
        switch (extra) {
            case 0 -> { // speech bubble
                polygon(c, PAPER, INK, -28,-20, 28,-20, 28,14, 4,14, -8,26, -7,14, -28,14);
                for (int i = -1; i <= 1; i++) dot(c, ACCENT, i * 9, -3, 3);
            }
            case 1 -> { // clipboard
                polygon(c, PAPER, INK, -17,-22, 17,-22, 17,24, -17,24);
                rect(c, ACCENT, -9, -28, 18, 8);
                for (int i = 0; i < 3; i++) line(c, i == 1 ? ACCENT : MUTED, -9, -8+i*10, 10, -8+i*10);
            }
            case 2 -> { // key
                c.drawCircle(-13, -7, 10, brush(ACCENT, 3));
                line(c, INK, -4, 0, 25, 20);
                line(c, INK, 13, 12, 18, 7);
                line(c, INK, 19, 18, 24, 13);
            }
            case 3 -> { // medal
                polygon(c, ACCENT, INK, -13,-27, 0,-12, 13,-27, 7,-4, -7,-4);
                dot(c, PAPER, 0, 12, 17); c.drawCircle(0, 12, 17, brush(INK, 2));
                dot(c, ACCENT, 0, 12, 5);
            }
            case 4 -> { // pulse
                for (int i = 0; i < 7; i++) {
                    float x = (i - 3) * 8, height = (8 + 20 * p * (1 - Math.abs(i-3)/4f));
                    rect(c, i == 3 ? ACCENT : INK, x - 2, -height, 4, height * 2);
                }
            }
            case 5 -> { // firework
                c.rotate(t * 45);
                for (int i = 0; i < 10; i++) { c.rotate(36); line(c, i % 2 == 0 ? ACCENT : INK, 8, 0, 30 + 12*p, 0); }
                dot(c, PAPER, 0, 0, 5); c.drawCircle(0, 0, 5, brush(INK, 2));
            }
            case 6 -> { // leaf
                c.rotate(-20 + 35 * sin(a));
                polygon(c, ACCENT, INK, 0,0, 9,-26, 27,-32, 23,-9, 8,5);
                line(c, INK, 0, 0, 22, -25);
            }
            case 7 -> { // sun
                for (int i = 0; i < 8; i++) { c.rotate(45); line(c, ACCENT, 18, 0, 31, 0); }
                dot(c, ACCENT, 0, 0, 14); c.drawCircle(0, 0, 14, brush(INK, 2));
            }
            case 8 -> { // moon
                dot(c, PAPER, 0, 0, 21); c.drawCircle(0, 0, 21, brush(INK, 2));
                dot(c, INK, 9, -7, 19); dot(c, ACCENT, -5, 8, 2.5f);
            }
            case 9 -> { // rain cloud
                polygon(c, INK, 0, -24,2, -17,-12, -4,-17, 5,-10, 18,-11, 25,2, 25,8, -24,8);
                for (int i = -2; i <= 2; i++) line(c, ACCENT, i*10, 15, i*10-3, 27);
            }
            case 10 -> { // snowman
                dot(c, PAPER, 0, -14, 13); c.drawCircle(0, -14, 13, brush(INK, 2));
                dot(c, PAPER, 0, 12, 19); c.drawCircle(0, 12, 19, brush(INK, 2));
                dot(c, INK, -5, -17, 2); dot(c, INK, 5, -17, 2); dot(c, ACCENT, 0, -10, 2.5f);
            }
            case 11 -> { // cactus
                line(c, INK, 0, 27, 0, -22); line(c, INK, 0, -8, -14, -8); line(c, INK, -14, -8, -14, 3);
                line(c, INK, 0, 5, 14, 5); line(c, INK, 14, 5, 14, -6);
                rect(c, ACCENT, -3, -22, 6, 4);
            }
            case 12 -> { // bell
                polygon(c, ACCENT, INK, -21,14, -16,-10, -8,-22, 8,-22, 16,-10, 21,14);
                line(c, INK, -23, 14, 23, 14); dot(c, ACCENT, 0, 20, 5);
            }
            case 13 -> { // record
                dot(c, INK, 0, 0, 24); c.drawCircle(0, 0, 24, brush(ACCENT, 2));
                c.drawCircle(0, 0, 16, brush(ACCENT, 1)); dot(c, PAPER, 0, 0, 5);
            }
            case 14 -> { // dice
                polygon(c, PAPER, INK, -20,-20, 20,-20, 20,20, -20,20);
                dot(c, ACCENT, -10, -10, 3); dot(c, ACCENT, 10, 10, 3); dot(c, ACCENT, 0, 0, 3);
            }
            case 15 -> { // coffee
                polygon(c, PAPER, INK, -19,-13, 17,-13, 13,17, -13,17);
                c.drawArc(10,-7,28,12,-90,180,false,brush(INK,2));
                for (int i = -1; i <= 1; i++) line(c, MUTED, i*8, -22, i*8+3, -31);
            }
            case 16 -> { // bookmark
                polygon(c, ACCENT, INK, -15,-26, 15,-26, 15,24, 0,13, -15,24);
                line(c, PAPER, -7, -14, 7, -14);
            }
            case 17 -> { // checker flag
                line(c, INK, -20, 27, -20, -27);
                for (int r = 0; r < 3; r++) for (int col = 0; col < 3; col++)
                    rect(c, (r+col)%2==0 ? ACCENT : PAPER, -17+col*11, -25+r*11, 11, 11);
                c.drawRect(-17,-25,16,8,brush(INK,1.5f));
            }
            case 18 -> { // pasta
                for (int i = 0; i < 4; i++) c.drawArc(-25, -18+i*10, 25, 18+i*10, 10+20*sin(a+i), 150, false, brush(i%2==0?ACCENT:INK, 3));
            }
            case 19 -> { // music box
                rect(c, INK, -23, -2, 46, 26); rect(c, ACCENT, -17, 4, 34, 4);
                line(c, PAPER, 0, -2, 0, -24); dot(c, ACCENT, 0, -27, 5);
                for (int i = -1; i <= 1; i++) line(c, PAPER, i*8, 12, i*8+4, 8);
            }
            case 20 -> { // confetti
                for (int i = 0; i < 12; i++) {
                    float a0 = i * TAU / 12 + a * .35f, r = (12 + 35 * p) * ((i % 3 + 1) / 3f);
                    c.save(); c.rotate(a0); c.translate(r, 0); c.rotate(a * 2 + i);
                    rect(c, i % 2 == 0 ? ACCENT : INK, -2, -4, 4, 8); c.restore();
                }
            }
            case 21 -> { // sparkle
                for (int i = 0; i < 4; i++) {
                    c.save(); c.rotate(i * 90 + 20 * sin(a)); c.translate(0, -18 - 10 * p);
                    polygon(c, PAPER, ACCENT, 0,-10, 3,0, 0,10, -3,0); c.restore();
                }
            }
            case 22 -> { // bubbles
                for (int i = 0; i < 6; i++) {
                    float f = (t * 1.3f + i * .17f) % 1, x = (i - 2.5f) * 11 + 5 * sin(a+i), y = 18 - 52 * f;
                    c.drawCircle(x, y, 4 + (i % 3) * 2, brush(i % 2 == 0 ? ACCENT : INK, 1.5f));
                }
            }
            case 23 -> { // bird
                c.rotate(10 * sin(a));
                for (int side = -1; side <= 1; side += 2) {
                    c.save(); c.scale(side, 1); c.rotate(-8 + 28 * sin(a * 2));
                    polygon(c, ACCENT, INK, 0,0, 21,-13, 13,2, 3,7); c.restore();
                }
                dot(c, INK, 0, 2, 4);
            }
            case 24 -> { // flower
                c.translate(0, 9); line(c, INK, 0, 20, 0, -4);
                for (int i = 0; i < 6; i++) { c.save(); c.rotate(i * 60); dot(c, i % 2 == 0 ? ACCENT : PAPER, 0, -14 - 4 * p, 7); c.restore(); }
                dot(c, INK, 0, -4, 5);
            }
            case 25 -> { // tree
                rect(c, INK, -4, 3, 8, 25);
                dot(c, ACCENT, 0, -13, 17); dot(c, INK, -14, -3, 10); dot(c, INK, 14, -3, 10);
            }
            case 26 -> { // house
                rect(c, PAPER, -25, -4, 50, 31); c.drawRect(-25,-4,25,27,brush(INK,2));
                polygon(c, ACCENT, INK, -31,-4, 0,-29, 31,-4); rect(c, INK, -5, 12, 10, 15);
                for (int side = -1; side <= 1; side += 2) rect(c, ACCENT, side*11-4, 3, 8, 8);
            }
            case 27 -> { // starburst
                c.rotate(a * .35f);
                for (int i = 0; i < 12; i++) { c.rotate(30); line(c, i % 2 == 0 ? ACCENT : INK, 9, 0, 27 + 12 * p, 0); }
                dot(c, PAPER, 0, 0, 5);
            }
            case 28 -> { // galaxy
                c.rotate(a * 20);
                for (int i = 0; i < 12; i++) { float r = 7 + i * 2.8f * p; c.save(); c.rotate(i * 31); dot(c, i % 3 == 0 ? ACCENT : INK, r, 0, 2 + (i % 3)); c.restore(); }
                dot(c, PAPER, 0, 0, 4);
            }
            case 29 -> { // satellite
                c.rotate(10 * sin(a)); rect(c, INK, -8, -8, 16, 16); rect(c, ACCENT, -31, -7, 19, 14); rect(c, ACCENT, 12, -7, 19, 14);
                line(c, PAPER, -22, 0, 22, 0); line(c, INK, 0, 8, 0, 21); dot(c, ACCENT, 0, 24, 3);
            }
            case 30 -> { // train
                rect(c, INK, -30, -7, 53, 25); rect(c, ACCENT, -25, -25, 34, 18);
                c.drawCircle(-16, 20, 7, brush(INK, 2)); c.drawCircle(15, 20, 7, brush(INK, 2));
                for (int x = -21; x <= 3; x += 12) rect(c, PAPER, x, -19, 7, 7);
            }
            case 31 -> { // bicycle
                c.drawCircle(-17, 12, 12, brush(INK, 2)); c.drawCircle(19, 12, 12, brush(INK, 2));
                line(c, ACCENT, -17, 12, -1, -5); line(c, ACCENT, -1, -5, 19, 12); line(c, ACCENT, -17, 12, 19, 12); line(c, INK, -1, -5, 10, -15);
                dot(c, PAPER, -1, -5, 3);
            }
            case 32 -> { // car
                polygon(c, ACCENT, INK, -32,10, -22,-10, -8,-10, 1,-23, 22,-20, 32,10);
                c.drawCircle(-18, 11, 7, brush(INK, 2)); c.drawCircle(18, 11, 7, brush(INK, 2));
                rect(c, PAPER, 3, -18, 15, 8);
            }
            case 33 -> { // second rocket
                c.translate(0, -18 * p); c.rotate(-18 + 36 * t);
                polygon(c, PAPER, INK, -9,18, -8,-20, 0,-31, 8,-20, 9,18); polygon(c, ACCENT, 0, -7,4, 0,27 + 8*p, 7,4);
                line(c, INK, -9,8, -20,17); line(c, INK, 9,8,20,17);
            }
            case 34 -> { // flag
                line(c, INK, -19, 27, -19, -31); polygon(c, ACCENT, INK, -17,-30, 19,-22, -17,-8); dot(c, PAPER, -4, -21, 3);
            }
            case 35 -> { // scales
                line(c, INK, 0, -25, 0, 25); line(c, INK, -20, -18, 20, -18); line(c, INK, -20,-18,-29,8); line(c, INK, 20,-18,29,8);
                c.drawArc(-38,0,-20,14,0,180,false,brush(ACCENT,2)); c.drawArc(20,0,38,14,0,180,false,brush(ACCENT,2));
                rect(c, ACCENT, -11, 24, 22, 4);
            }
            case 36 -> { // lock
                rect(c, ACCENT, -18, -2, 36, 30); c.drawArc(-12,-26,12,9,180,180,false,brush(INK,5)); dot(c, PAPER, 0, 11, 4);
            }
            case 37 -> { // magnifying glass
                c.rotate(-25); c.drawCircle(-7,-8,17,brush(ACCENT,3)); c.drawCircle(-7,-8,11,brush(PAPER,1.5f)); line(c, INK, 6,6,27,27);
            }
            case 38 -> { // camera
                rect(c, INK, -29, -14, 58, 35); rect(c, ACCENT, -12, -21, 24, 8); dot(c, PAPER, 0, 3, 14); c.drawCircle(0,3,14,brush(INK,2)); dot(c, ACCENT, 0,3,5); dot(c, ACCENT, 21,-7,3);
            }
            case 39 -> { // phone
                c.rotate(10 * sin(a)); polygon(c, PAPER, INK, -16,-30, 16,-30, 19,29, -19,29); rect(c, ACCENT, -12, -21, 24, 38); dot(c, INK, 0, 22, 3); line(c, INK, -5,-25,5,-25);
            }
            case 40 -> { // mail
                polygon(c, PAPER, INK, -29,-19, 29,-19, 29,21, -29,21); line(c, ACCENT, -28,-18,0,5); line(c, ACCENT, 0,5,28,-18); line(c, INK, -28,20, -6,-2); line(c, INK, 28,20,6,-2);
            }
            case 41 -> { // clock
                c.drawCircle(0,0,24,brush(PAPER,0)); c.drawCircle(0,0,24,brush(INK,2)); for (int i=0;i<12;i++){c.save();c.rotate(i*30);rect(c,INK,-1,-21,2,4);c.restore();} line(c,ACCENT,0,0,0,-14); line(c,INK,0,0,11,8); dot(c,ACCENT,0,0,3);
            }
            case 42 -> { // map
                polygon(c, PAPER, INK, -31,-19, -10,-26, 10,-19, 31,-26, 31,20, 10,27, -10,20, -31,27); line(c, ACCENT,-10,-26,-10,20); line(c, ACCENT,10,-19,10,27); dot(c, INK, 0,-1,4);
            }
            case 43 -> { // compass
                c.drawCircle(0,0,25,brush(PAPER,0)); c.drawCircle(0,0,25,brush(INK,2)); polygon(c, ACCENT, INK, 0,-19, 5,3, 0,19, -5,-3); dot(c, INK,0,0,3);
            }
            case 44 -> { // lightbulb
                dot(c, ACCENT,0,-8,18); c.drawCircle(0,-8,18,brush(INK,2)); rect(c, INK,-8,10,16,9); line(c, INK,-7,23,7,23); for(int i=0;i<8;i++){c.save();c.rotate(i*45);line(c,ACCENT,0,-29,0,-38);c.restore();}
            }
            case 45 -> { // atom
                for(int i=0;i<3;i++){c.save();c.rotate(i*60+a*15);c.drawOval(-33,-10,33,10,brush(i==0?ACCENT:INK,2));c.restore();} dot(c,PAPER,0,0,5); dot(c,ACCENT,0,0,3);
            }
            case 46 -> { // DNA
                path.rewind(); for(int i=0;i<=20;i++){float x=-25+i*2.5f,y=18*sin(i*.5f+a);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);} c.drawPath(path,brush(ACCENT,2)); path.rewind(); for(int i=0;i<=20;i++){float x=-25+i*2.5f,y=-18*sin(i*.5f+a);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);} c.drawPath(path,brush(INK,2)); for(int i=0;i<=20;i+=3){float x=-25+i*2.5f,y=18*sin(i*.5f+a);line(c,MUTED,x,y,x,-y);}
            }
            case 47 -> { // infinity
                path.rewind(); path.moveTo(-28,0); path.cubicTo(-18,-26,0,-20,0,0); path.cubicTo(0,20,18,26,28,0); path.cubicTo(18,-26,0,-20,0,0); path.cubicTo(0,20,-18,26,-28,0); c.drawPath(path,brush(ACCENT,3));
            }
            case 48 -> { // plus
                rect(c, ACCENT,-5,-30,10,60); rect(c, INK,-30,-5,60,10); c.rotate(45); c.drawCircle(0,0,9,brush(PAPER,0));
            }
            case 49 -> { // check
                path.rewind(); path.moveTo(-28,2); path.lineTo(-8,22); path.lineTo(31,-24); c.drawPath(path,brush(ACCENT,5));
            }
            case 50 -> { // x mark
                line(c,ACCENT,-23,-23,23,23); line(c,INK,23,-23,-23,23); dot(c,PAPER,0,0,4);
            }
            case 51 -> { // arrow
                line(c,INK,-29,0,23,0); line(c,ACCENT,8,-15,25,0); line(c,ACCENT,8,15,25,0); c.rotate(25*sin(a));
            }
            case 52 -> { // palette
                polygon(c, ACCENT, INK, -25,-17, -6,-29, 19,-22, 29,-2, 20,20, -2,28, -25,15, -31,-2); for(int i=0;i<5;i++)dot(c,i%2==0?PAPER:INK,-12+i*10,-10+(i%2)*13,3);
            }
            case 53 -> { // music note
                line(c,INK,10,-28,10,17); line(c,ACCENT,10,-28,29,-22); dot(c,ACCENT,2,19,8); dot(c,INK,25,-4,8);
            }
            case 54 -> { // microphone
                c.drawArc(-12,-27,12,13,0,180,false,brush(ACCENT,6)); line(c,INK,0,13,0,27); line(c,INK,-13,27,13,27); c.drawArc(-19,-5,19,22,0,180,false,brush(INK,2));
            }
            case 55 -> { // gamepad
                polygon(c, INK, 0, -29,-7,-14,-22,14,-22,29,-7,22,18,8,14,-8,14,-22,18,-7); c.drawCircle(-13,0,4,brush(ACCENT,0)); c.drawCircle(13,0,4,brush(ACCENT,0)); line(c,PAPER,-13,-7,-13,7); line(c,PAPER,-17,-3,-9,-3);
            }
            case 56 -> { // trophy
                polygon(c, ACCENT, INK, -15,-25,15,-25,12,8,0,18,-12,8); c.drawArc(-29,-23,-7,9,90,180,false,brush(INK,3)); c.drawArc(7,-23,29,9,-90,180,false,brush(INK,3)); rect(c,INK,-3,17,6,10); rect(c,INK,-16,27,32,4);
            }
            case 57 -> { // orange slice
                dot(c, ACCENT,0,0,25); c.drawCircle(0,0,25,brush(INK,2)); for(int i=0;i<8;i++){c.save();c.rotate(i*45);line(c,PAPER,0,0,0,-22);c.restore();} dot(c,PAPER,0,0,4);
            }
            case 58 -> { // paper plane
                polygon(c, PAPER, INK, -31,-11, 31,-27, 7,29, -2,5, -31,-11); line(c,ACCENT,-2,5,31,-27); line(c,INK,-2,5,-11,22);
            }
            case 59 -> { // rainbow dot
                for(int i=0;i<4;i++){int r=30-i*6;c.drawArc(-r,2-r,r,2+r,180,180, false, brush(i%2==0?ACCENT:INK,3));} dot(c, PAPER,-27,3,6); dot(c,PAPER,27,3,6);
            }
        }
    }

    // One silhouette for both states. Tint the whole fruit and grow the leaf
    // at its stem, without an extra white ball drawn over the centre.
    void drawOrange(Canvas c, float amount, float t) {
        float radius = KitTrack.RADIUS;
        if (amount < 1) {
            opacity = 1;
            dot(c, PAPER, 0, 0, radius - 1.25f);
            c.drawCircle(0, 0, radius - 1.25f, brush(MUTED, 2.5f));
        }
        opacity = amount;
        dot(c, 0xffff8a00, 0, 0, radius);
        c.rotate(12 * sin(t * TAU));
        path.rewind();
        path.moveTo(-8, -2);
        path.quadTo(-7, -5.5f, -4, -7);
        c.drawPath(path, brush(PAPER, 1.5f));
        c.translate(0, 1 - radius);
        c.scale(amount, amount);
        line(c, ORANGE_LEAF, 0, 0, -2, -3);
        path.rewind();
        path.moveTo(-.5f, 0);
        path.cubicTo(.5f, -6, 6, -7, 10, -5);
        path.cubicTo(8, 0, 4, 1, -.5f, 0);
        path.close();
        c.drawPath(path, brush(ORANGE_LEAF, 0));
        c.drawLine(1, -1, 6, -4, brush(PAPER, .7f));
        opacity = 1;
    }

    /** Draw the orange with a separate fade alpha without allocating a full-screen layer. */
    void drawOrange(Canvas c, float amount, float t, int alpha) {
        float previous = alphaScale;
        alphaScale = Math.max(0, Math.min(255, alpha)) / 255f;
        drawOrange(c, amount, t);
        alphaScale = previous;
    }

    void drawFace(Canvas c, KitTrack.Effect effect) {
        if (effect == KitTrack.Effect.CAT || effect == KitTrack.Effect.BUNNY) {
            dot(c, INK, -3.6f, -1.5f, 1.5f);
            dot(c, INK, 3.6f, -1.5f, 1.5f);
            polygon(c, ACCENT, 0, -2,2, 2,2, 0,4);
        } else if (effect == KitTrack.Effect.SLOW) {
            opacity = 1;
            rect(c, INK, -1, -6, 2, 7);
            rect(c, INK, 0, -1, 5, 2);
        }
    }
}


