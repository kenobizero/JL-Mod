package javax.microedition.shell;


import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Keep;

import java.util.HashMap;
import java.util.Map;

/** {@link java.lang.System} Delegate for Midlet */
@Keep
public final class MidletSystem {
    private static final String TAG = MidletSystem.class.getSimpleName();

    public static final int MIN_SPEED = 1;
    public static final int MAX_SPEED = 5;

    private static final Map<String, String> PROPERTY = new HashMap<>();

    /**
     * Time scale seen by the midlet (1 = normal). Volatile because it is written once
     * at startup from the UI thread and read from every midlet thread.
     */
    private static volatile int speed = MIN_SPEED;
    /** Real time at the moment the speed was set; virtual time is measured from here. */
    private static volatile long baseMillis;
    private static volatile long baseNanos;

    static void setProperty(String key, String value) {
        PROPERTY.put(key, value);
    }

    /**
     * Sets the "CPU speed" multiplier (1x..5x).
     * <p>
     * The emulator runs midlet code natively, so there is no CPU to overclock. Instead the clock
     * the midlet sees is made to run {@code speed} times faster and its sleeps/timers are shortened
     * by the same factor. Games that pace themselves with {@code Thread.sleep},
     * {@code System.currentTimeMillis()}, {@code System.nanoTime()} or {@code java.util.Timer}
     * will therefore run faster. It does not make CPU-bound code compute faster.
     */
    static void setSpeed(int value) {
        int v = Math.max(MIN_SPEED, Math.min(MAX_SPEED, value));
        // the virtual clock is continuous with the real one at the moment of the switch
        baseMillis = System.currentTimeMillis();
        baseNanos = System.nanoTime();
        speed = v;
    }

    public static int getSpeed() {
        return speed;
    }

    public static long currentTimeMillis() {
        long now = System.currentTimeMillis();
        int s = speed;
        if (s == 1) return now;
        long base = baseMillis;
        return base + (now - base) * s;
    }

    public static long nanoTime() {
        long now = System.nanoTime();
        int s = speed;
        if (s == 1) return now;
        long base = baseNanos;
        return base + (now - base) * s;
    }

    public static void sleep(long millis) throws InterruptedException {
        int s = speed;
        if (s == 1 || millis <= 0) {
            Thread.sleep(millis);
            return;
        }
        sleepScaled(millis, 0, s);
    }

    public static void sleep(long millis, int nanos) throws InterruptedException {
        int s = speed;
        if (s == 1 || (millis <= 0 && nanos <= 0)) {
            Thread.sleep(millis, nanos);
            return;
        }
        sleepScaled(millis, nanos, s);
    }

    private static void sleepScaled(long millis, int nanos, int s) throws InterruptedException {
        long totalNanos = millis * 1_000_000L + nanos;
        long scaled = totalNanos / s;
        Thread.sleep(scaled / 1_000_000L, (int) (scaled % 1_000_000L));
    }

    /** Converts a delay requested by the midlet to the real delay to wait. */
    public static long scaleDelay(long delayMillis) {
        int s = speed;
        return s == 1 || delayMillis <= 0 ? delayMillis : delayMillis / s;
    }

    public static String getProperty(String key) {
        String value = PROPERTY.get(key);
        if (TextUtils.isEmpty(value)) value = System.getProperty(key);
        Log.d(TAG, "System.getProperty: " + key + "=" + value);
        return value;
    }

    public static String getProperty(String key, String def) {
        String value = PROPERTY.get(key);
        if (TextUtils.isEmpty(value)) value = System.getProperty(key, def);
        Log.d(TAG, "System.getProperty: " + key + "=" + value);
        return value;
    }

}
