package top.niunaijun.blackbox.core.system;

/** Pure decision logic, unit-testable without Android statics. */
public final class DaemonPolicy {
    private DaemonPolicy() {
    }

    /** Foreground only when daemon is enabled / temporarily acquired. */
    public static boolean shouldForeground(String action, boolean extraForeground) {
        return extraForeground && !DaemonService.ACTION_DEMOTE.equals(action);
    }
}
