package top.niunaijun.blackbox.core.system.user;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Reproduction of the trapped install: the journal holds the
 * active main user (0) after a failed clone/space cleanup, so
 * createUser/install is rejected with "User is pending
 * deletion: 0" until app data is cleared. Startup recovery must
 * cancel that stale tombstone; other users retry deletion.
 */
public class UserDeletionRecoveryPolicyTest {

    @Test
    public void staleMainUserTombstoneRecoversAndUnblocksCreateUser() throws Exception {
        MemoryStore store = new MemoryStore();
        UserDeletionJournal journal = new UserDeletionJournal(store);
        journal.load();
        journal.begin(0);
        journal.begin(5);

        // Trapped state: install/createUser for user 0 rejected.
        assertTrue(UserDeletionRecoveryPolicy.blocksCreateUser(journal, 0));

        // Startup recovery, as BUserManagerService runs it.
        for (int userId : journal.getPendingUserIds()) {
            if (UserDeletionRecoveryPolicy.decide(userId)
                    == UserDeletionRecoveryPolicy.Action.CANCEL_TOMBSTONE) {
                journal.cancel(userId);
            }
        }

        assertFalse(UserDeletionRecoveryPolicy.blocksCreateUser(journal, 0));
        assertTrue(journal.contains(5));

        // Durable: still unblocked after a restart reload.
        UserDeletionJournal reloaded = new UserDeletionJournal(store);
        reloaded.load();
        assertFalse(UserDeletionRecoveryPolicy.blocksCreateUser(reloaded, 0));
        assertTrue(reloaded.contains(5));
    }

    @Test
    public void nonMainUsersRetryDeletion() {
        assertEquals(UserDeletionRecoveryPolicy.Action.CANCEL_TOMBSTONE,
                UserDeletionRecoveryPolicy.decide(0));
        assertEquals(UserDeletionRecoveryPolicy.Action.RETRY_DELETION,
                UserDeletionRecoveryPolicy.decide(1));
        assertEquals(UserDeletionRecoveryPolicy.Action.RETRY_DELETION,
                UserDeletionRecoveryPolicy.decide(12));
    }

    private static final class MemoryStore implements UserDeletionJournal.Store {
        private byte[] contents;

        @Override
        public byte[] read() {
            return contents == null ? null : contents.clone();
        }

        @Override
        public void write(byte[] nextContents) throws IOException {
            contents = nextContents.clone();
        }
    }
}
