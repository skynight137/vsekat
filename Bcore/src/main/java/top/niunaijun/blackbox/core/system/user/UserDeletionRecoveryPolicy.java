package top.niunaijun.blackbox.core.system.user;

/**
 * Pure decision for a durable pending-deletion tombstone found at
 * startup. The main space (user 0) is always active: its
 * tombstone is stale (an auto-cleanup once journaled an empty
 * user 0 and the deletion failed midway, locking every install
 * until app data was cleared), so it is cancelled, never
 * replayed. Any other user was really being deleted: retry.
 */
public final class UserDeletionRecoveryPolicy {

    public enum Action {
        CANCEL_TOMBSTONE,
        RETRY_DELETION
    }

    private UserDeletionRecoveryPolicy() {
    }

    public static Action decide(int userId) {
        return userId == BUserManagerService.MAIN_USER_ID
                ? Action.CANCEL_TOMBSTONE
                : Action.RETRY_DELETION;
    }

    /** The createUser/install gate: pending deletion rejects. */
    public static boolean blocksCreateUser(UserDeletionJournal journal, int userId) {
        return journal.contains(userId);
    }
}
