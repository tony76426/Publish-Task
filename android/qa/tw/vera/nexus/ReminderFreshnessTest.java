package tw.vera.nexus;

/** Plain-Java acceptance test: does not require an Android emulator. */
public final class ReminderFreshnessTest {
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        final long due = 1_795_919_400_000L;
        check(!ReminderFreshness.stale(due, due), "on-time alarm");
        check(!ReminderFreshness.stale(due, due + 60_000L), "one-minute grace");
        check(!ReminderFreshness.stale(due, due + 300_000L), "five-minute boundary");
        check(ReminderFreshness.stale(due, due + 300_001L), "late alarm suppressed");
        check(ReminderFreshness.stale(due, due + 90L * 60_000L), "noon resume suppressed");
        check(!ReminderFreshness.stale(due, due - 1000L), "early alarm");
        check(!ReminderFreshness.stale(0, due), "missing due retained for migration");
        System.out.println("VERA freshness guard passed 7 cases");
    }
}
