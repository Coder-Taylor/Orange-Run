package com.codertaylor.orangerun;

import java.util.Random;

/** Run on the desktop JVM with KitTrack.java, without an Android device. */
public final class KitTrackCheck {
    public static void main(String[] args) {
        checkTiming();
        checkCelebrationStyles();
        checkDraws();
        checkLetters();
        checkAmbient();
        checkRoute();
        checkCamera();
        checkRunningSpeed();
        checkChargeHops();
        checkLongCharge();
        int passes = 0, boosts = 0, words = 0, buildings = 0, retries = 0;
        for (int seed = 0; seed < 128; seed++) {
            KitTrack track = new KitTrack(new Random(seed));
            Random taps = new Random(seed + 100);
            java.util.ArrayDeque<Long> window = new java.util.ArrayDeque<>();
            boolean touched = false;
            for (int frame = 0; frame < 60000; frame++) {
                track.fill(450);
                long now = frame * 1000L / 120;
                if (seed % 4 != 0 && taps.nextInt(1 + seed * 2) == 0 && track.boost(now)) {
                    boosts++;
                    while (!window.isEmpty() && now - window.peekFirst() > 30000) window.removeFirst();
                    window.addLast(now);
                    check((window.size() == 7) == (track.celebration == KitTrack.CELEBRATION_SECONDS));
                    if (window.size() == 7) window.clear();
                    check(!track.boost(now));
                }
                float before = track.flightTime;
                float pause = track.hold;
                track.advance(1f / 120);
                if (pause == 0 && track.hold > 0) retries++;
                check(track.lift >= 0 && track.lift <= KitTrack.MAX_PEAK + .01f);
                KitTrack.Obstacle piece = track.obstacles.get(0);
                float leftEdge = piece.x + (piece.landmark == null ? 0 : piece.landmarkEaveX());
                if (leftEdge < KitTrack.RADIUS-.01f && piece.x + piece.width > -KitTrack.RADIUS+.01f
                        && track.lift < piece.height - .001f) {
                    throw new AssertionError("seed=" + seed + " frame=" + frame + " x=" + piece.x
                            + " item=" + piece.landmark + "/" + piece.word + " height=" + piece.height + " lift=" + track.lift);
                }
                if (track.flightTime < before && track.impactHeight > 0) {
                    float relative = track.impactX - piece.x;
                    if (piece.landmark != null) {
                        check(Math.abs(relative-piece.firstFoot) < .05f || Math.abs(relative-piece.lastFoot) < .05f);
                    } else if (piece.word != null) {
                        check(Math.abs(piece.landingX(track.impactX)-track.impactX)<.05f);
                    }
                    touched = true;
                }
                if (piece.x + piece.width < -KitTrack.RADIUS) {
                    if (seed % 4 == 0 && !touched) {
                        throw new AssertionError("Skipped " + piece.landmark + "/" + piece.word + " seed=" + seed + " frame=" + frame);
                    }
                    touched = false;
                    passes++;
                    float gap = track.obstacles.get(1).x - piece.x - piece.width;
                    check(gap >= 179.9f && gap <= 320.1f);
                    if (piece.landmark != null) {
                        buildings++;
                    } else if (piece.word == null) {
                        check(piece.width >= 20 && piece.width <= 60 && piece.height >= 8 && piece.height <= 34);
                    } else {
                        words++;
                    }
                    track.trim(-KitTrack.RADIUS);
                }
            }
        }
        check(retries > 50 && buildings > 2000);
        System.out.println("Passed " + passes + " obstacles, " + buildings + " buildings, "
                + words + " words, " + boosts + " boosts, " + retries + " retries");
    }

    private static void checkRunningSpeed() {
        int flats = 0, roofHops = 0, exits = 0, impacts = 0;
        float low = Float.MAX_VALUE, high = 0;
        for (int seed = 0; seed < 32; seed++) {
            KitTrack t = new KitTrack(new Random(seed));
            for (int hop = 0; hop < 2000; hop++) {
                t.fill(450);
                boolean retry = t.hold > 0;
                t.advance(t.hold);
                KitTrack.Obstacle piece = t.obstacles.get(0);
                float start = t.lift, x = piece.x, duration = t.duration;
                float camera = t.cameraLead;
                t.advance(duration * .5f);
                float half = t.lift, xHalf = piece.x;
                t.advance(duration - t.flightTime);
                // Solve the actual apex from the sampled midpoint and gravity.
                float up = 2 * (half - start) / duration + KitTrack.GRAVITY * duration / 4;
                float rise = up * up / (2 * KitTrack.GRAVITY);
                float speed = (x - piece.x) / duration;
                check(rise >= 3 * KitTrack.RADIUS - .001f);
                if (t.hold > 0) {
                    check(t.morph() == 0);
                    impacts++;
                } else if (!retry && speed > 0) {
                    float screenSpeed = speed + (t.cameraLead - camera) / duration;
                    check(Math.abs(speed - KitTrack.SPEED) < .05f);
                    check(Math.abs((x - xHalf) * 2 / duration - KitTrack.SPEED) < .05f);
                    check(Math.abs(screenSpeed - KitTrack.SPEED) < 25f);
                    if (start == 0 && t.lift == 0) {
                        check(rise <= KitTrack.FLAT_MAX + .001f);
                        low = Math.min(low, rise);
                        high = Math.max(high, rise);
                        flats++;
                    } else if (start > 0 && t.lift > 0) roofHops++;
                    else if (start > 0) exits++;
                }
                t.trim(-KitTrack.RADIUS);
            }
        }
        check(flats > 30000 && high - low > 2 && roofHops > 1500 && exits > 10000 && impacts > 200);
        System.out.printf("Cruise: %d flat (%.3f..%.3f), %d across tops, %d exits, %d rebounds%n",
                flats, low, high, roofHops, exits, impacts);
    }

    private static void checkChargeHops() {
        int collisions = 0, chargeFlights = 0;
        for (int seed = 0; seed < 64; seed++) {
            KitTrack t = new KitTrack(new Random(seed));
            for (int i = 0; i < 9000; i++) {
                t.fill(450);
                if (t.hold > 0) {
                    collisions++;
                    check(t.chargeHops == 2 || t.chargeHops == 1);
                }
                float pause = t.hold;
                float duration = t.duration;
                float speed = t.horizontalSpeed();
                // A collision frame begins with the short load pause. Include
                // that pause when advancing the first charge hop so the
                // assertion samples a complete physical flight.
                t.advance(pause + duration);
                if (speed == 0) {
                    chargeFlights++;
                    check(t.lift == 0 && (t.horizontalSpeed() == 0 || t.horizontalSpeed() > 0));
                }
                t.trim(-KitTrack.RADIUS);
            }
            // Finish a collision that happens in the final sampled frames.
            // This keeps the aggregate count from depending on where the
            // fixed simulation window happens to end.
            for (int drain = 0; drain < 8 && (t.afterCollision || t.hold > 0); drain++) {
                t.fill(450);
                if (t.hold > 0) {
                    collisions++;
                    check(t.chargeHops == 2 || t.chargeHops == 1);
                }
                float pause = t.hold;
                float duration = t.duration;
                float speed = t.horizontalSpeed();
                t.advance(pause + duration);
                if (speed == 0) {
                    chargeFlights++;
                    check(t.lift == 0 && (t.horizontalSpeed() == 0 || t.horizontalSpeed() > 0));
                }
            }
        }
        check(collisions > 150 && chargeFlights >= collisions * 2);
        System.out.println("Charge hops: " + chargeFlights + " over " + collisions + " collisions");
    }

    private static void checkLongCharge() {
        int charged = 0;
        for (int seed = 0; seed < 64; seed++) {
            KitTrack normal = new KitTrack(new Random(seed));
            normal.fill(450);
            normal.effect = null;
            normal.shapeAge = 4;
            check(normal.boost(seed * 1000L));
            float normalPeak = maxLift(normal);

            KitTrack chargedTrack = new KitTrack(new Random(seed));
            chargedTrack.fill(450);
            chargedTrack.effect = null;
            chargedTrack.shapeAge = 4;
            check(chargedTrack.beginLongCharge());
            check(chargedTrack.isLongCharging());
            chargedTrack.advance(KitTrack.LONG_CHARGE_SECONDS / 2);
            check(Math.abs(chargedTrack.longChargeProgress() - .5f) < .001f);
            check(!chargedTrack.beginLongCharge());
            chargedTrack.advance(KitTrack.LONG_CHARGE_SECONDS / 2);
            check(chargedTrack.longChargeProgress() == 1);
            check(chargedTrack.releaseLongCharge(seed * 1000L));
            check(!chargedTrack.isLongCharging() && chargedTrack.longChargeProgress() == 0);
            float chargedPeak = maxLift(chargedTrack);
            check(chargedPeak > normalPeak + 10);
            check(chargedPeak <= KitTrack.MAX_PEAK + .01f);
            charged++;
        }
        check(charged == 64);
        System.out.println("Long charge: " + charged + " full-height jumps");
    }

    private static float maxLift(KitTrack track) {
        float maximum = track.lift;
        for (int frame = 0; frame < 240; frame++) {
            track.advance(1f / 120);
            maximum = Math.max(maximum, track.lift);
            if (track.flightTime == 0 && track.hold > 0) break;
        }
        return maximum;
    }

    // Force only the random low-jump choice. Gravity, contacts and boosts
    // still use the normal track code.
    private static KitTrack approach(KitTrack.Landmark building, String word) {
        Random random = new Random(43) {
            @Override public float nextFloat() { return .65f; }
            @Override public int nextInt(int bound) { return bound == 9 ? 0 : super.nextInt(bound); }
        };
        KitTrack track = new KitTrack(random);
        track.obstacles.clear();
        KitTrack.Obstacle piece = building == null ? new KitTrack.Obstacle(0, word)
                : new KitTrack.Obstacle(0, building, random, 0);
        piece.prepare(random);
        piece.x = KitTrack.SPEED * track.duration + piece.takeoff;
        track.obstacles.add(piece);
        track.advance(track.duration);
        return track;
    }

    private static void checkCamera() {
        for (KitTrack.Landmark building : KitTrack.Landmark.values()) checkContact(building, null);
        checkContact(null, "HENU");
        checkContact(null, "KIT");
        // The response to a reversal must not depend on how frames straddle it.
        KitTrack reference = approach(KitTrack.Landmark.GATE, null);
        reference.advance(.21f);
        for (int fps : new int[]{30, 60, 90, 120, 144}) {
            KitTrack track = approach(KitTrack.Landmark.GATE, null);
            int count = (int) (.21f * fps);
            for (int i = 0; i < count; i++) track.advance(1f / fps);
            track.advance(.21f - (float) count / fps);
            check(Math.abs(track.cameraLead - reference.cameraLead) < .002f);
            check(Math.abs(track.obstacles.get(0).x - reference.obstacles.get(0).x) < .002f);
        }
    }

    private static void checkContact(KitTrack.Landmark building, String word) {
        KitTrack track = approach(building, word);
        KitTrack.Obstacle piece = track.obstacles.get(0);
        float edge = building == null ? 0 : piece.landmarkEaveX();
        float center = building == null ? 22 : piece.landmarkEaveY();
        track.advance(piece.hitTime);
        check(Math.abs(piece.x + edge - KitTrack.RADIUS) < .001f);
        check(Math.abs(track.lift + KitTrack.RADIUS - center) < .001f);
        float contactX = piece.x, onScreen = piece.x - track.cameraLead;
        track.advance(.016f);
        // The ball has reversed but the camera is still gliding forward.
        check(piece.x > contactX && piece.x - track.cameraLead < onScreen);
        check(track.sideCompression() > 0 && track.lift + KitTrack.RADIUS > center);
        track.advance(track.duration / 2 - track.flightTime);
        check(Math.abs(track.lift - KitTrack.MIN_RISE) < .001f);
        track.advance(track.duration - track.flightTime);
        check(track.hold > 0 && track.lift == 0 && track.squash() == 0);
        float atRest = piece.x, camera = track.cameraLead, load = track.hold;
        track.advance(load / 2);
        check(track.impactAge > 0 && track.squash() > .17f);
        check(piece.x == atRest && track.cameraLead < camera);
        track.advance(load / 2);
        check(track.squash() == 0 && track.chargeHops == 1
                && track.horizontalSpeed() == 0);
        float chargeDuration = track.duration;
        track.advance(chargeDuration);
        check(track.chargeHops == 0 && track.afterCollision && track.horizontalSpeed() == 0);
        track.advance(track.duration);
        check(!track.afterCollision && track.horizontalSpeed() > 0);
        for (float time : new float[]{piece.hitTime - .005f, piece.hitTime, piece.hitTime + .005f,
                2 * (float) Math.sqrt(2 * KitTrack.MIN_RISE / KitTrack.GRAVITY) + .04f}) {
            KitTrack boosted = approach(building, word);
            boosted.advance(time);
            float previous = boosted.cameraLead;
            check(boosted.boost(1000) && boosted.cameraLead == previous);
            for (int i = 0; i < 120; i++) {
                boosted.advance(1f / 120);
                check(boosted.obstacles.get(0).x + edge >= KitTrack.RADIUS - .001f
                        || boosted.lift >= piece.height - .001f);
                if (boosted.impactHeight > 0) break;
            }
            check(boosted.impactHeight == piece.height);
        }
    }

    private static void checkRoute() {
        for (int seed = 0; seed < 32; seed++) {
            KitTrack track = new KitTrack(new Random(seed));
            track.fill(220000);
            int gap = 0, previousBuilding = -1;
            boolean lastSpecialWasBuilding = false;
            for (int block = 0; block < 10; block++) {
                int columns = 0, buildings = 0, henu = 0, kit = 0, phrase = 0;
                for (int i = 0; i < 50; i++) {
                    KitTrack.Obstacle piece = track.obstacles.get(50 * block + i);
                    if (piece.landmark == null && piece.word == null) {
                        gap++;
                        columns++;
                        continue;
                    }
                    check(gap >= 1 && gap <= 4);
                    gap = 0;
                    if (piece.landmark != null) {
                        check(!lastSpecialWasBuilding);
                        check(previousBuilding < 0 || piece.landmark.ordinal() == (previousBuilding + 1) % 4);
                        previousBuilding = piece.landmark.ordinal();
                        buildings++;
                    } else if ("HENU".equals(piece.word)) henu++;
                    else if ("KIT".equals(piece.word)) kit++;
                    else if ("KEEP IN TOUCH".equals(piece.word)) phrase++;
                    lastSpecialWasBuilding = piece.landmark != null;
                }
                check(columns == 35 && buildings == 6 && henu == 4 && kit == 4 && phrase == 1);
            }
            check("HENU".equals(track.obstacles.get(4).word));
        }
    }

    private static void checkTiming() {
        KitTrack track = new KitTrack(new Random(17));
        for (long t : new long[]{0, 5000, 10000, 15000, 20000, 25000, 30001, 35000}) {
            track.fill(450);
            check(track.boost(t));
            check((t == 35000) == (track.celebration == KitTrack.CELEBRATION_SECONDS));
            track.advance(.4f);
            track.advance(4);
            track.trim(-200);
        }
    }

    private static void checkCelebrationStyles() {
        KitTrack track = new KitTrack(new Random(41));
        int mask = 0;
        int previous = -1;
        int[] counts = new int[16];
        for (int round = 0; round < 1600; round++) {
            for (int i = 0; i < 7; i++) {
                track.fill(450);
                check(track.boost((round * 7L + i) * 1000));
                if (i == 6) {
                    check(track.celebration == KitTrack.CELEBRATION_SECONDS);
                    check(previous < 0 || (track.celebrationStyle / 4 != previous / 4
                            && track.celebrationStyle % 4 != previous % 4));
                    previous = track.celebrationStyle;
                    counts[previous]++;
                    mask |= 1 << previous;
                }
                track.advance(4);
                track.trim(-200);
            }
        }
        check(mask == 0xffff);
        for (int n : counts) check(n > 55 && n < 145);
        System.out.println("Style counts: " + java.util.Arrays.toString(counts));
    }

    private static void checkDraws() {
        KitTrack track = new KitTrack(new Random(19));
        KitTrack.Effect last = null;
        check(KitTrack.Effect.values().length == 101);
        for (int round = 0; round < 100; round++) {
            java.util.EnumSet<KitTrack.Effect> seen = java.util.EnumSet.noneOf(KitTrack.Effect.class);
            for (int i = 0; i < KitTrack.Effect.values().length - 2; i++) {
                track.fill(450);
                check(track.boost((59L * round + i) * 5000));
                check(track.effect != KitTrack.Effect.SHAPE && track.effect != KitTrack.Effect.ORANGE);
                check(seen.add(track.effect) && last != track.effect);
                last = track.effect;
                track.advance(.25f);
                check(track.morph() == 0);
                track.advance(4);
                check(track.celebration == 0);
                track.trim(-200);
            }
        }
    }

    private static void checkAmbient() {
        KitTrack track = new KitTrack(new Random(523));
        int fruits = 0, hops = 0, shapes = 0, impacts = 0;
        for (int i = 0; i < 10000; i++) {
            track.fill(450);
            if (track.hold > 0) track.advance(track.hold);
            KitTrack.Impact last = track.impact;
            if (track.effect == KitTrack.Effect.ORANGE) {
                hops++;
                check(track.orangeAmount() == (hops == 1 ? 0 : 1));
            } else if (track.effect == KitTrack.Effect.SHAPE) {
                check(track.sides >= 3 && track.sides <= 6);
                shapes++;
            } else check(track.effect == null);
            track.advance(.05f);
            float first = track.lift;
            track.advance(.05f);
            float second = track.lift;
            track.advance(.05f);
            check(Math.abs((track.lift - 2*second + first) / .0025f + KitTrack.GRAVITY) < .05f);
            track.advance(track.duration-track.flightTime);
            if (hops > 0 && track.effect != KitTrack.Effect.ORANGE) {
                check(hops == KitTrack.ORANGE_HOPS);
                hops = 0;
                fruits++;
            }
            check(last != track.impact && track.impactAge == 0);
            impacts |= 1 << track.impact.ordinal();
            track.trim(-KitTrack.RADIUS);
        }
        float minScale = Float.POSITIVE_INFINITY, maxScale = 0;
        for (int i = 0; i < 32; i++) {
            KitTrack.Landmark landmark = KitTrack.Landmark.values()[i % 4];
            KitTrack.Obstacle building = new KitTrack.Obstacle(0, landmark, new Random(i), i);
            minScale = Math.min(minScale, building.landmarkScale);
            maxScale = Math.max(maxScale, building.landmarkScale);
        }
        check(maxScale - minScale > .5f);
        check(fruits > 100 && shapes > 100 && impacts == 31);
        System.out.println("Ambient: " + fruits + " full orange sequences, " + shapes + " shape changes");
    }

    private static void checkLetters() {
        for (String word : new String[]{"HENU", "KIT", "KEEP IN TOUCH"}) {
            KitTrack.Obstacle piece = new KitTrack.Obstacle(0, word);
            for (float x = -10; x <= piece.width + 10; x += .5f) {
                int cell = (int) (piece.landingX(x) / piece.cell);
                int bits = KitTrack.glyph(word.charAt(cell / 6));
                check(cell % 6 < 5 && (bits & (1 << (24 - cell % 6))) != 0);
            }
        }
    }

    private static void check(boolean result) {
        if (!result) throw new AssertionError();
    }
}

