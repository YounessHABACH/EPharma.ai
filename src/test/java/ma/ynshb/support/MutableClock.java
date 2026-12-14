package ma.ynshb.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Clock that stays at a chosen instant. By default, it is 2026-12-14 at 10:15:30 UTC, the "today" of the spec. */
public class MutableClock extends Clock {

    public static final Instant DEFAULT_INSTANT = Instant.parse("2026-12-14T10:15:30Z");

    private volatile Clock current;

    /** Creates a clock at the default instant. */
    public MutableClock() {
        reset();
    }

    /** Returns to the default instant, in UTC. */
    public final void reset() {
        set(DEFAULT_INSTANT, ZoneOffset.UTC);
    }

    /**
     * Moves the clock.
     *
     * @param instant new current instant
     * @param zone    new zone
     */
    public final void set(Instant instant, ZoneId zone) {
        current = Clock.fixed(instant, zone);
    }

    @Override
    public ZoneId getZone() {
        return current.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return current.withZone(zone);
    }

    @Override
    public Instant instant() {
        return current.instant();
    }
}
