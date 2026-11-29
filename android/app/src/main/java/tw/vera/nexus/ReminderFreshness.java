package tw.vera.nexus;

/** Prevent Android doze or app-restore delays from ringing long-expired local alarms.
 * This is not an exact-alarm guarantee; the OS may still delay execution.
 */
final class ReminderFreshness {
    static final long MAX_LATENESS_MS = 5L * 60L * 1000L;
    private ReminderFreshness() {}
    static boolean stale(long scheduledAtMillis, long nowMillis) {
        return scheduledAtMillis > 0 && nowMillis > scheduledAtMillis
                && nowMillis - scheduledAtMillis > MAX_LATENESS_MS;
    }
}
