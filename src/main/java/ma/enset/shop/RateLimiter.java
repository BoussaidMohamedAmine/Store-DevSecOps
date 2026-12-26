package ma.enset.shop;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Compte les evenements par cle dans une fenetre de temps fixe. Etat en memoire, pour une seule instance. */
class RateLimiter {

    private record Window(int count, Instant end) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int max;
    private final Duration duration;

    RateLimiter(int max, Duration duration) {
        this.max = max;
        this.duration = duration;
    }

    /** Compte un evenement et renvoie false si la limite est depassee. */
    boolean tryAcquire(String key) {
        Instant now = Instant.now();
        if (windows.size() > 10_000) {
            windows.values().removeIf(w -> w.end().isBefore(now));
        }
        return windows.compute(key, (k, w) -> w == null || w.end().isBefore(now)
                ? new Window(1, now.plus(duration))
                : new Window(w.count() + 1, w.end())).count() <= max;
    }

    void reset(String key) {
        windows.remove(key);
    }
}
