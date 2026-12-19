package com.codertaylor.orangerun;

import java.util.ArrayList;
import java.util.Random;

/** Track coordinates use the ball's x as origin and the ground as zero height. */
final class KitTrack {
    static final float RADIUS = 12f;
    static final float MIN_RISE = 3 * RADIUS;
    static final float FLAT_MAX = MIN_RISE + 3;
    static final float PEAK = 89f;
    static final float CELEBRATION_SECONDS = 2.4f;
    static final int ORANGE_HOPS = 6;
    static final float IMPACT_SECONDS = .32f;
    static final float LONG_CHARGE_SECONDS = 1.2f;
    static final float LONG_CHARGE_BONUS = 24f;
    static final float MAX_PEAK = PEAK + LONG_CHARGE_BONUS;
    // Each 50 obstacles include 35 columns and 15 specials. The first four
    // columns come from the last slot of the first bag; shuffle the rest.
    private final int[] columnGaps = {1, 1, 1, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4};
    private static final String[] WORDS = {
            "HENU", "KIT", "HENU", "KIT", "KEEP IN TOUCH", "HENU", "KIT", "HENU", "KIT"
    };
    static final float GRAVITY = 720f;
    static final float SPEED = 100f;
    private static final float MIN_STRIDE = range(0, 0, MIN_RISE);
    private static final float MAX_STRIDE = range(0, 0, FLAT_MAX);
    private static final long COMBO_MS = 30_000;
    private static final float SHAPE_SECONDS = 4f;
    private static final float LEAD = 28f;
    private static final float LOAD_TIME = .09f;
    private static final float RESTITUTION = .46f;
    private static final float CAMERA_TAU = .032f;
    private static final int MIN_GAP = 180;
    private static final int MAX_GAP = 320;

    enum Impact { SPLASH, SPARKS, RIPPLES, PIXELS, PETALS }
    private static final Impact[] IMPACTS = Impact.values();

    // Landing heights follow the actual ink of each roof, not the image box.
    // The school has a high central flagpole between two lower pediments.
    enum Landmark {
        // Last two coordinates mark the outer stroke of the left eave in
        // track units, measured from the bottom-left of each vector.
        SCHOOL(80, 54.4f, 35, 4, 12, .46f, 27.2f),
        GATE(80, 51.2f, 48.6f, 29, 51, 1.07f, 38),
        YOULAN(96, 47.1f, 45, 40, 55, 1.31f, 30.5f),
        HALL(104, 46, 45.4f, 48, 56, .45f, 25);

        final float width, artHeight, roof, left, right, eaveX, eaveY;

        Landmark(float width, float artHeight, float roof, float left, float right,
                 float eaveX, float eaveY) {
            this.width = width;
            this.artHeight = artHeight;
            this.roof = roof;
            this.left = left;
            this.right = right;
            this.eaveX = eaveX;
            this.eaveY = eaveY;
        }
    }
    private static final Landmark[] CAMPUS = Landmark.values();

    enum Effect {
        ROCKET, WINGS, TWINS, LIGHTNING, HEART, PLANET, MELODY, SPRING, BLOOM, CHUTE,
        FOCUS, COMET, CROWN, KIT, SHAPE, TRAIL, SLOW, ORBIT, STAR, WAVE,
        GRADUATE, BOOK, CORRECT, PENCIL, PLANE, RAINBOW, UMBRELLA, SNOW, LANTERN, FISH,
        CAT, BUNNY, GHOST, BUTTERFLY, BALLOON, UFO, MAGNET, PINWHEEL, HOURGLASS, GIFT,
        SPEECH, CLIPBOARD, KEY, MEDAL, PULSE, FIREWORK, LEAF, SUN, MOON, RAIN,
        SNOWMAN, CACTUS, BELL, RECORD, DICE, COFFEE, BOOKMARK, CHECKER, PASTA, MUSICBOX,
        CONFETTI, SPARKLE, BUBBLE, BIRD, FLOWER, TREE, HOUSE, STARBURST, GALAXY, SATELLITE,
        TRAIN, BICYCLE, CAR, ROCKET_TWO, FLAG, SCALES, LOCK, MAGNIFY, CAMERA, PHONE,
        MAIL, CLOCK, MAP, COMPASS, LIGHTBULB, ATOM, DNA, INFINITY, PLUS, CHECK,
        XMARK, ARROW, PALETTE, MUSIC_NOTE, MICROPHONE, GAMEPAD, TROPHY, ORANGE_SLICE,
        PAPER_PLANE, RAINBOW_DOT, ORANGE
    }

    // The renderer and landing solver share the same 5x5 bitmap.
    static int glyph(char letter) {
        return switch (letter) {
            case 'H' -> 0b10001_10001_11111_10001_10001;
            case 'E' -> 0b11111_10000_11110_10000_11111;
            case 'N' -> 0b10001_11001_10101_10011_10001;
            case 'U' -> 0b10001_10001_10001_10001_11111;
            case 'K' -> 0b10001_10010_11100_10010_10001;
            case 'I' -> 0b11111_00100_00100_00100_11111;
            case 'T' -> 0b11111_00100_00100_00100_00100;
            case 'P' -> 0b11110_10001_11110_10000_10000;
            case 'O' -> 0b01110_10001_10001_10001_01110;
            case 'C' -> 0b01111_10000_10000_10000_01111;
            default -> 0;
        };
    }

    static final class Obstacle {
        float x;
        final float width, height, cell;
        final String word;
        final Landmark landmark;
        // Ordinary columns get an independent visual/collision size in the
        // dino game. The main route keeps its established planning geometry.
        final float columnScale;
        // Per-instance scale is used by the rendered landmark and the dino
        // collision bounds across the main track and the dino game.
        final float landmarkScale;
        float firstFoot, middleFoot, lastFoot;
        float takeoff, exit, hitTime;

        Obstacle(float x, Landmark landmark, Random random, int sizeIndex) {
            this.x = x;
            this.landmark = landmark;
            columnScale = 1f;
            // Buildings vary independently from the effect random stream.
            // The same factor drives every dino visual and collision bound.
            int hash = sizeIndex * 0x45d9f3b + landmark.ordinal() * 0x27d4eb2d
                    + 0x9e3779b9;
            hash ^= hash >>> 16;
            float unit = (hash & 0x7fffffff) / (float) 0x7fffffff;
            // A wider range makes the landmark size obvious at a glance.
            // The main track keeps its established route geometry, while the
            // dino collision box follows the same scaled drawing bounds.
            landmarkScale = .68f + unit * .74f;
            width = landmark.width;
            height = landmark.roof;
            firstFoot = landmark.left + (landmark.right - landmark.left)
                    * random.nextFloat();
            lastFoot = firstFoot;
            if (landmark == Landmark.SCHOOL) {
                // The flagpole requires a second landing on the opposite wing.
                // Clamp the supported foot when a small building has less than
                // one normal stride of room, preventing invalid flight ranges.
                float wingEnd = Math.max(firstFoot, width - landmark.left);
                float start = Math.max(width - landmark.right, firstFoot + MIN_STRIDE);
                start = Math.min(wingEnd, start);
                lastFoot = start + Math.max(0, wingEnd - start)
                        * random.nextFloat();
            }
            word = null;
            cell = 0;
        }

        Obstacle(float x, String word) {
            this.x = x;
            this.word = word;
            landmark = null;
            columnScale = 1f;
            landmarkScale = 1f;
            cell = word.contains(" ") ? 2.5f : 5;
            width = (6 * word.length() - 1) * cell;
            height = cell == 5 ? 25 : 15;
        }

        Obstacle(float x, int width, int height, float columnScale) {
            this.x = x;
            this.width = width;
            this.height = height;
            landmark = null;
            this.columnScale = columnScale;
            landmarkScale = 1f;
            word = null;
            cell = 0;
        }

        float landmarkArtHeight() {
            return landmark == null ? 0 : landmark.artHeight * landmarkScale;
        }

        float landmarkDrawWidth() {
            return landmark == null ? 0 : landmark.width * landmarkScale;
        }

        float landmarkDrawRoof() {
            return landmark == null ? 0 : landmark.roof * landmarkScale;
        }

        float landmarkDrawLeft() {
            return landmark == null ? 0 : landmark.left * landmarkScale;
        }

        float landmarkDrawRight() {
            return landmark == null ? 0 : landmark.right * landmarkScale;
        }

        float drawWidth() {
            return width * (landmark == null && word == null ? columnScale : 1f);
        }

        float drawHeight() {
            return height * (landmark == null && word == null ? columnScale : 1f);
        }

        float landmarkEaveX() {
            return landmark == null ? 0 : landmark.eaveX;
        }

        float landmarkEaveY() {
            return landmark == null ? 0 : landmark.eaveY;
        }

        // Choose supported contacts before placing the obstacle. The gap then
        // accommodates whole strides instead of forcing a short hop or a brake.
        void prepare(Random random) {
            if (word != null) {
                if (cell < 5) {
                    firstFoot = random.nextBoolean() ? 11.25f : 21.25f;
                    middleFoot = landingX(x + firstFoot + 69) - x;
                    lastFoot = landingX(x + middleFoot + 71) - x;
                } else if (word.equals("KIT")) {
                    firstFoot = lastFoot = 32.5f + 5 * random.nextInt(3);
                } else {
                    firstFoot = random.nextBoolean() ? 22.5f : 32.5f;
                    lastFoot = landingX(x + firstFoot + 72) - x;
                    if (lastFoot - firstFoot < MIN_STRIDE) lastFoot = width - cell / 2;
                }
            } else if (landmark == null) {
                firstFoot = lastFoot = 4 + random.nextFloat() * Math.min(22, width - 8);
            }
            float peak = Math.max(MIN_RISE, height + 19 + random.nextFloat() * 10);
            if (landmark != null && landmark != Landmark.SCHOOL) peak = PEAK - random.nextFloat() * 3;
            takeoff = Math.max(28, range(0, height, peak) - firstFoot);
            if ((landmark != null || cell == 5) && random.nextInt(9) == 0) {
                float contactY = landmark == null ? 22 : landmark.eaveY;
                float eaveRise = Math.max(0, MIN_RISE + RADIUS - contactY);
                hitTime = (launch(MIN_RISE) - launch(eaveRise)) / GRAVITY;
                takeoff = RADIUS + SPEED * hitTime
                        - (landmark == null ? 0 : landmark.eaveX);
            }
            float rise = Math.max(riseForStride(width - lastFoot + RADIUS + 1), MIN_RISE + random.nextFloat() * 5);
            exit = range(height, 0, Math.min(PEAK, height + rise)) - (width - lastFoot);
        }

        float landingX(float target) {
            if (word == null) return Math.max(x + 4, Math.min(target, x + width - 4));
            float nearest = Float.POSITIVE_INFINITY;
            for (int i = 0; i < word.length(); i++) {
                int bits = glyph(word.charAt(i));
                for (int j = 0; j < 5; j++) {
                    if ((bits & (1 << (24 - j))) == 0) continue;
                    float pixel = x + (6 * i + j + .5f) * cell;
                    if (Math.abs(pixel - target) < Math.abs(nearest - target)) nearest = pixel;
                }
            }
            return nearest;
        }
    }

    final ArrayList<Obstacle> obstacles = new ArrayList<>();
    private final Random random;
    private int gapsLeft = columnGaps.length - 1;
    private int columnsLeft = columnGaps[gapsLeft];
    private int specialIndex;
    private int wordIndex;
    private int landmarkIndex;
    private int landmarkSizeIndex;
    private final Effect[] bag = Effect.values();
    private int remainingEffects;
    private Effect lastEffect;
    private int orangeHops;
    private final long[] combo = new long[7];
    private int comboSize;
    int sides;
    float shapeAge = SHAPE_SECONDS;
    private float startLift, landing;
    private float velocity, scrollSpeed = SPEED;
    private float wallTime = Float.POSITIVE_INFINITY;
    private float reboundSpeed;
    int chargeHops;
    boolean afterCollision;
    private float clearanceTime, approachFraction;
    private float followSpeed = SPEED, cameraSpeed = SPEED;
    float cameraLead, hold;
    float lift; // height of the bottom of the ball
    Effect effect;
    float flightTime, duration;
    float impactAge = 1f, impactHeight, impactX;
    Impact impact = Impact.SPLASH;
    float celebration;
    int celebrationStyle = -1;
    private boolean longCharging;
    private float longCharge;
    private boolean highJump;

    KitTrack(Random random) {
        this.random = random;
        landmarkIndex = random.nextInt(CAMPUS.length);
        append();
        bounce(0);
    }

    private void append() {
        Obstacle previous = obstacles.isEmpty() ? null : obstacles.get(obstacles.size() - 1);
        Obstacle piece;
        if (columnsLeft > 0) {
            int width = 20 + random.nextInt(41);   // planning width 20..60
            int height = 8 + random.nextInt(27);     // planning height 8..34
            float size = .72f + random.nextFloat() * .65f;
            piece = new Obstacle(0, width, height, size);
            columnsLeft--;
        } else {
            // Two landmarks per five specials, always separated by a word.
            if (specialIndex == 1 || specialIndex == 3) {
                piece = new Obstacle(0, CAMPUS[landmarkIndex], random, landmarkSizeIndex++);
                landmarkIndex = (landmarkIndex + 1) % CAMPUS.length;
            } else {
                piece = new Obstacle(0, WORDS[wordIndex]);
                wordIndex = (wordIndex + 1) % WORDS.length;
            }
            specialIndex = (specialIndex + 1) % 5;
            if (gapsLeft == 0) gapsLeft = columnGaps.length;
            int pick = random.nextInt(gapsLeft);
            columnsLeft = columnGaps[pick];
            columnGaps[pick] = columnGaps[--gapsLeft];
            columnGaps[gapsLeft] = columnsLeft;
        }
        piece.prepare(random);
        float base = piece.takeoff + (previous == null ? 0 : previous.exit);
        int min = (int) Math.ceil((MIN_GAP - base) / MIN_STRIDE);
        int max = (int) Math.floor((MAX_GAP - base) / MAX_STRIDE);
        int hops = previous == null ? 2 : min + random.nextInt(max - min + 1);
        piece.x = (previous == null ? 0 : previous.x + previous.width) + base;
        for (int i = 0; i < hops; i++) piece.x += MIN_STRIDE + random.nextFloat() * (MAX_STRIDE - MIN_STRIDE);
        obstacles.add(piece);
    }

    void fill(float right) {
        Obstacle last = obstacles.get(obstacles.size() - 1);
        while (last.x < right + MIN_GAP) {
            append();
            last = obstacles.get(obstacles.size() - 1);
        }
    }

    private Obstacle ahead() {
        for (int i = 0; i < obstacles.size(); i++) {
            if (obstacles.get(i).x > RADIUS) return obstacles.get(i);
        }
        return null;
    }

    private static float launch(float height) {
        return (float) Math.sqrt(2 * GRAVITY * height);
    }

    private static float range(float from, float to, float peak) {
        return SPEED * (launch(peak - from) + launch(peak - to)) / GRAVITY;
    }

    private void bounce(float floor) {
        boolean collisionLanding = Float.isFinite(wallTime);
        boolean retry = collisionLanding || afterCollision;
        highJump = false;
        if (collisionLanding) {
            longCharging = false;
            longCharge = 0;
        }
        wallTime = Float.POSITIVE_INFINITY;
        hold = collisionLanding ? LOAD_TIME : 0;
        if (collisionLanding) {
            afterCollision = true;
            chargeHops = 2;
        }
        lift = floor;
        scrollSpeed = SPEED;
        approachFraction = 1;
        if (flightTime > .04f) {
            impactAge = 0;
            impactHeight = floor;
            impactX = 0;
            impact = IMPACTS[chooseDifferent(IMPACTS.length, impact.ordinal())];
        }
        boolean wasOrange = effect == Effect.ORANGE;
        if (!wasOrange || --orangeHops == 0) effect = null;
        if (!wasOrange && shapeAge >= SHAPE_SECONDS) startAmbientEffect();
        startLift = lift;
        flightTime = 0;
        landing = 0;
        if (floor == 0 && afterCollision && chargeHops > 0) {
            chargeHops--;
            planChargeHop();
            return;
        }
        if (afterCollision) afterCollision = false;
        if (floor > 0) {
            for (int i = 0; i < obstacles.size(); i++) {
                Obstacle top = obstacles.get(i);
                if (top.x > 0 || top.x + top.width < 0) continue;
                jumpFromTop(top);
                return;
            }
        }
        Obstacle next = ahead();
        if (next == null) {
            jumpTo(range(floor, 0, floor + MIN_RISE), 0);
            return;
        }
        float run = next.x - next.takeoff;
        int hops = Math.round(run / ((MIN_STRIDE + MAX_STRIDE) / 2));
        if (!retry && hops > 0 && next.x >= MIN_STRIDE + RADIUS + 3) {
            float low = Math.max(MIN_STRIDE, run - (hops - 1) * MAX_STRIDE);
            float high = Math.min(MAX_STRIDE, run - (hops - 1) * MIN_STRIDE);
            float step = low <= high ? low + random.nextFloat() * (high - low)
                    : Math.max(MIN_STRIDE, Math.min(MAX_STRIDE, run / hops));
            if (next.hitTime > 0 && hops == 1 && shapeAge < SHAPE_SECONDS) {
                // Finish morphing back to a circle before a planned side contact.
                shapeAge = Math.max(shapeAge, SHAPE_SECONDS - step / SPEED);
            }
            jumpTo(step, 0);
            return;
        }
        if (!retry && next.hitTime > 0 && Math.abs(run) < .05f) {
            // Hit the eave on the way up. Gravity keeps acting while the
            // horizontal velocity reflects, so the rebound still reaches 1.5 diameters.
            velocity = launch(MIN_RISE);
            duration = 2 * velocity / GRAVITY;
            wallTime = next.hitTime;
            float edge = RADIUS - (next.landmark == null ? 0 : next.landmarkEaveX());
            scrollSpeed = (next.x - edge) / wallTime;
            // Bound the rebound by the range of the next jump. This prevents
            // the retry from having to sprint or brake to reach the first foot.
            float toFoot = edge + next.firstFoot;
            float min = range(0, next.height, Math.max(MIN_RISE, next.height + 4)) - toFoot;
            float max = range(0, next.height, PEAK) - toFoot;
            float remaining = duration - wallTime;
            reboundSpeed = Math.max(min, Math.min(max, scrollSpeed * RESTITUTION * remaining)) / remaining;
            return;
        }
        jumpTo(next.x + next.firstFoot, next.height);
        // A landmark can expose a low eave before its first supported roof
        // foot.  Keep the track at its normal speed and choose the later
        // supported foot instead of easing the camera-facing motion.
        if (needsClearance(next) && next.lastFoot > next.firstFoot + MIN_STRIDE * .5f) {
            jumpTo(next.x + next.lastFoot, next.height);
        }
        if (needsClearance(next)) {
            if (next.landmark != null) {
                // The low eave is a real side collision. Keep the normal
                // horizontal speed and let the existing rebound path handle
                // the failed approach instead of easing through the wall.
                float contact = (next.x + next.landmarkEaveX() - RADIUS) / SPEED;
                planSideCollision(next, contact, next.landmarkEaveY());
            } else {
                ensureClearance(next);
            }
        }
    }

    private void planChargeHop() {
        startLift = lift = 0;
        flightTime = 0;
        landing = 0;
        velocity = launch(MIN_RISE + random.nextFloat() * 3);
        duration = 2 * velocity / GRAVITY;
        scrollSpeed = 0;
        approachFraction = 1;
        clearanceTime = 0;
        wallTime = Float.POSITIVE_INFINITY;
    }

    private void jumpFromTop(Obstacle top) {
        // A boost may have already passed a planned contact.
        float middle = top.x + top.middleFoot;
        float last = top.x + top.lastFoot;
        if (middle >= MIN_STRIDE - .01f || last >= MIN_STRIDE - .01f) {
            jumpTo(middle >= MIN_STRIDE - .01f ? middle : last, top.height);
            return;
        }
        float edge = top.x + top.width + RADIUS + 1;
        float maxRange = range(top.height, top.height, PEAK);
        if (edge > maxRange && top.word != null) {
            float step = top.landingX(MIN_STRIDE + 9);
            if (step >= MIN_STRIDE) {
                jumpTo(step, top.height);
                return;
            }
        }
        // Clear the far edge at roof height, before descending to ground.
        float rise = Math.min(PEAK - top.height, Math.max(MIN_RISE, riseForStride(edge)));
        float clear = range(top.height, 0, top.height + rise) * Math.max(1, edge / maxRange);
        jumpTo(Math.max(top.x + top.width + top.exit, clear), 0);
    }

    private static float riseForStride(float distance) {
        float halfTime = distance / (2 * SPEED);
        return GRAVITY * halfTime * halfTime / 2;
    }

    // Solve y = v*t - g*t²/2 for the launch impulse. On the planned route
    // horizontal speed stays fixed. Only an interrupted flight can need a
    // target beyond the height budget.
    private void jumpTo(float distance, float floor) {
        float time = distance / SPEED;
        float rise = Math.max(MIN_RISE, floor - startLift + 4);
        float minTime = range(startLift, floor, startLift + rise) / SPEED;
        float maxTime = range(startLift, floor, PEAK) / SPEED;
        duration = Math.max(minTime, Math.min(maxTime, time));
        velocity = (floor - startLift) / duration + GRAVITY * duration / 2;
        scrollSpeed = distance / duration;
        landing = floor;
    }

    private boolean needsClearance(Obstacle piece) {
        if (piece.height <= startLift) return false;
        float upAtRoof = launch(Math.max(0, velocity * velocity / (2 * GRAVITY) + startLift - piece.height));
        float ascent = (velocity - upAtRoof) / GRAVITY;
        return scrollSpeed * ascent > piece.x - RADIUS;
    }

    private void ensureClearance(Obstacle piece) {
        if (!needsClearance(piece)) return;
        float upAtRoof = launch(Math.max(0, velocity * velocity / (2 * GRAVITY) + startLift - piece.height));
        float ascent = (velocity - upAtRoof) / GRAVITY;
        clearanceTime = ascent;
        approachFraction = Math.max(0, piece.x - RADIUS) / (scrollSpeed * ascent);
    }

    private void planSideCollision(Obstacle piece, float contact, float centerHeight) {
        float t = Math.max(.01f, Math.min(.7f, contact));
        float bottom = Math.max(0, centerHeight - RADIUS);
        float required = (bottom + .5f * GRAVITY * t * t) / t;
        velocity = Math.max(launch(MIN_RISE), required);
        duration = 2 * velocity / GRAVITY;
        landing = 0;
        wallTime = Math.min(t, duration - .01f);
        scrollSpeed = SPEED;
        float edge = RADIUS - piece.landmarkEaveX();
        float toFoot = edge + piece.firstFoot;
        float min = range(0, piece.height, Math.max(MIN_RISE, piece.height + 4)) - toFoot;
        float max = range(0, piece.height, PEAK) - toFoot;
        float remaining = duration - wallTime;
        reboundSpeed = Math.max(min, Math.min(max,
                scrollSpeed * RESTITUTION * remaining)) / remaining;
    }

    float horizontalSpeed() {
        return scrollSpeed;
    }

    private void startAmbientEffect() {
        if (random.nextFloat() >= .24f) return;
        if (random.nextFloat() < .5f) {
            Obstacle next = ahead();
            if (next != null && next.hitTime > 0 && next.x < next.takeoff + MAX_STRIDE + 1) return;
            effect = Effect.SHAPE;
            sides = 3 + chooseDifferent(4, sides - 3);
            shapeAge = 0;
        } else {
            effect = Effect.ORANGE;
            orangeHops = ORANGE_HOPS;
        }
    }

    float orangeAmount() {
        if (effect != Effect.ORANGE) return 0;
        float remaining = orangeHops - flightTime / duration;
        float t = Math.min(1, Math.min(ORANGE_HOPS - remaining, remaining) * 4);
        return t * t * (3 - 2 * t);
    }

    boolean beginLongCharge() {
        if (longCharging || hold > 0 || celebration > 0) return false;
        if (effect != null && effect != Effect.SHAPE && effect != Effect.ORANGE) return false;
        longCharging = true;
        longCharge = 0;
        return true;
    }

    boolean isLongCharging() {
        return longCharging;
    }

    float longChargeProgress() {
        return longCharge;
    }

    boolean releaseLongCharge(long nowMs) {
        if (!longCharging) return false;
        longCharging = false;
        float charge = longCharge;
        longCharge = 0;
        return boost(nowMs, charge);
    }

    void cancelLongCharge() {
        longCharging = false;
        longCharge = 0;
    }

    private int chooseDifferent(int count, int previous) {
        if (previous < 0) return random.nextInt(count);
        int pick = random.nextInt(count - 1);
        return pick < previous ? pick : pick + 1;
    }

    private int nextCelebrationStyle() {
        // Two independent draws, each excluding just its previous value.
        int font = chooseDifferent(4, celebrationStyle < 0 ? -1 : celebrationStyle / 4);
        int fireworks = chooseDifferent(4, celebrationStyle % 4);
        return font * 4 + fireworks;
    }

    private Effect drawEffect() {
        // Draw only from the 59 user-triggered effects. Shape and orange stay
        // ambient, and are never allowed to exhaust the bag or cause a retry
        // with an empty random range.
        while (true) {
            if (remainingEffects == 0) remainingEffects = bag.length;
            int eligible = 0;
            for (int i = 0; i < remainingEffects; i++) {
                Effect candidate = bag[i];
                if (candidate != Effect.SHAPE && candidate != Effect.ORANGE && candidate != lastEffect) {
                    eligible++;
                }
            }
            if (eligible == 0) {
                remainingEffects = bag.length;
                continue;
            }
            int target = random.nextInt(eligible);
            int pick = -1;
            for (int i = 0; i < remainingEffects; i++) {
                Effect candidate = bag[i];
                if (candidate == Effect.SHAPE || candidate == Effect.ORANGE || candidate == lastEffect) continue;
                if (target-- == 0) {
                    pick = i;
                    break;
                }
            }
            Effect selected = bag[pick];
            bag[pick] = bag[--remainingEffects];
            bag[remainingEffects] = selected;
            lastEffect = selected;
            return selected;
        }
    }

    boolean boost(long nowMs) {
        return boost(nowMs, 0);
    }

    private boolean boost(long nowMs, float charge) {
        if (effect != null && effect != Effect.SHAPE && effect != Effect.ORANGE) return false;
        longCharging = false;
        longCharge = 0;
        chargeHops = 0;
        afterCollision = false;
        wallTime = Float.POSITIVE_INFINITY;
        hold = 0;
        shapeAge = SHAPE_SECONDS;
        orangeHops = 0;
        highJump = charge > 0;
        // Keep only successful boosts in the trailing 30 seconds, even after tab switches.
        int retained = 0;
        for (int i = 0; i < comboSize; i++) {
            if (nowMs - combo[i] <= COMBO_MS) combo[retained++] = combo[i];
        }
        comboSize = retained;
        // Keep the rolling buffer bounded even if a caller delivers an
        // unusually dense stream of taps while the celebration is resetting.
        if (comboSize >= combo.length) comboSize = 0;
        combo[comboSize++] = nowMs;
        if (comboSize == combo.length) {
            comboSize = 0;
            celebration = CELEBRATION_SECONDS;
            celebrationStyle = nextCelebrationStyle();
        }
        effect = drawEffect();
        float peak = PEAK + LONG_CHARGE_BONUS * Math.max(0, Math.min(1, charge));
        scrollSpeed = SPEED;
        velocity = launch(peak - lift);
        duration = (velocity + launch(peak)) / GRAVITY;
        // A late boost can otherwise land right against the following wall.
        // Ease the terrain back for that flight, leaving room for a takeoff.
        Obstacle next = ahead();
        if (next != null) {
            float gap = next.x - RADIUS;
            float descent = (velocity + launch(peak - next.height)) / GRAVITY;
            if (gap + RADIUS > SPEED * descent && gap < SPEED * duration + LEAD) {
                scrollSpeed = (gap - LEAD) / duration;
            }
        }
        planBoostLanding();
        return true;
    }

    // Solve the descending crossing once per flight. The same contact time drives
    // both gravity and rotation, including when landing on a raised platform.
    private void planBoostLanding() {
        approachFraction = 1;
        startLift = lift;
        flightTime = 0;
        landing = 0;
        float peak = lift + velocity * velocity / (2 * GRAVITY);
        duration = (velocity + launch(peak)) / GRAVITY;
        for (int i = 0; i < obstacles.size(); i++) {
            Obstacle piece = obstacles.get(i);
            if (piece.x > scrollSpeed * duration + RADIUS) break;
            if (piece.height > peak) continue;
            float contact = (velocity + launch(peak - piece.height)) / GRAVITY;
            float x = scrollSpeed * contact;
            if (x < piece.x - RADIUS) continue;
            if (x > piece.x + piece.width + RADIUS) {
                // A boost can clear a narrow column entirely but still brush
                // its leading edge on ascent if it starts right beside it.
                ensureClearance(piece);
                continue;
            }
            if (piece.landmark != null) {
                // Snap only the horizontal motion. Gravity and contact time remain
                // identical to a hop onto a word of the same height.
                float target = piece.x + piece.firstFoot;
                if (target < x * .4f) target = piece.x + piece.lastFoot;
                if (target < x * .4f) {
                    // Already on the last ridge. Clear the eaves on the way down.
                    scrollSpeed = (piece.x + piece.width + RADIUS + 1) / contact;
                    continue;
                }
                scrollSpeed = target / contact;
            } else {
                float aim = piece.word == null ? x : x + (random.nextFloat() - .5f) * 15;
                scrollSpeed = piece.landingX(aim) / contact;
            }
            // A boost right at the wall needs vertical clearance before it can
            // travel forward. Preserve the chosen landing point and gravity.
            ensureClearance(piece);
            duration = contact;
            landing = piece.height;
            break;
        }
    }

    // When a high jump starts near a wall, use the available approach space
    // while rising and smoothly pick up the remaining distance above the roof.
    private float forwardDistance(float t) {
        if (approachFraction == 1) return scrollSpeed * t;
        float u = Math.max(0, (t - clearanceTime) / (duration - clearanceTime));
        return scrollSpeed * (approachFraction * t
                + (1 - approachFraction) * duration * u * u * (2 - u));
    }

    float squash() {
        if (longCharging) return .18f * longChargeProgress();
        if (hold > 0) {
            float t = 1 - hold / LOAD_TIME;
            return .18f * 4 * t * (1 - t);
        }
        return .14f * Math.max(0, 1 - impactAge / .085f);
    }

    float sideCompression() {
        float t = (flightTime - wallTime) / .065f;
        return t > 0 && t < 1 ? .12f * 4 * t * (1 - t) : 0;
    }

    float morph() {
        return Math.max(0, Math.min(1, Math.min(shapeAge / .16f, (SHAPE_SECONDS - shapeAge) / .55f)));
    }

    float rotation() {
        if (sides == 0) return 0;
        // An integral number of edges guarantees a horizontal base at touchdown.
        int edges = Math.max(1, Math.round(duration * scrollSpeed * sides / 65f));
        float turn = Math.max(0, Math.min(1, (flightTime / duration - .025f) / .95f));
        return (float) (2 * Math.PI * edges / sides) * turn;
    }

    // Two cascaded exponential filters give a 64 ms mean lag. Integrate both
    // analytically for each constant-speed segment, including the rest on
    // the ground. The offset is relative to steady running, so it cannot drift.
    private void follow(float speed, float dt) {
        float t = dt / CAMERA_TAU;
        float decay = (float) Math.exp(-t);
        float delta = followSpeed - speed;
        cameraSpeed = speed + (cameraSpeed - speed + delta * t) * decay;
        followSpeed = speed + delta * decay;
        cameraLead = CAMERA_TAU * (2 * SPEED - followSpeed - cameraSpeed);
    }

    void advance(float seconds) {
        if (seconds <= 0) return;
        celebration = Math.max(0, celebration - seconds);
        if (longCharging && hold <= 0) {
            longCharge = Math.min(1, longCharge + seconds / LONG_CHARGE_SECONDS);
        }
        while (seconds > 0) {
            if (hold > 0) {
                float pause = Math.min(hold, seconds);
                hold -= pause;
                seconds -= pause;
                impactAge += pause;
                follow(0, pause);
                continue;
            }
            float remaining = duration - flightTime;
            // Only a user-triggered slow-motion flight runs at reduced speed.
            // Any time left after touchdown belongs to the next normal hop.
            float rate = effect == Effect.SLOW ? .55f : 1;
            float dt = Math.min(seconds * rate, remaining);
            // Process the approach and rebound separately even on a slow frame.
            if (flightTime < wallTime) dt = Math.min(dt, wallTime - flightTime);
            seconds = dt >= seconds * rate ? 0 : seconds - dt / rate;
            float before = flightTime;
            flightTime += dt;
            shapeAge = Math.min(SHAPE_SECONDS, shapeAge + dt);
            impactAge += dt;
            float speed = before >= wallTime ? -reboundSpeed : scrollSpeed;
            if (approachFraction < 1 && dt > 0) {
                speed = (forwardDistance(flightTime) - forwardDistance(before)) / dt;
            }
            float travel = speed * dt;
            follow(speed, dt);
            impactX -= travel;
            for (int i = 0; i < obstacles.size(); i++) obstacles.get(i).x -= travel;
            float ceiling = highJump ? MAX_PEAK : PEAK;
            lift = Math.min(ceiling, startLift + (velocity - GRAVITY * flightTime / 2) * flightTime);
            // Avoid leaving a microscopic positive lift when a frame lands
            // exactly on the end of a charge hop.
            if (dt >= remaining - 1e-6f) bounce(landing);
        }
    }

    void trim(float left) {
        while (obstacles.size() > 1 && obstacles.get(0).x + obstacles.get(0).width < left) {
            obstacles.remove(0);
        }
    }
}

