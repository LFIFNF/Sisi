package app.sishi.domain

import org.junit.Assert.*
import org.junit.Test

class BackupPolicyTest {
    @Test fun firstChangeIsEligibleAndCleanDataIsNot() {
        assertTrue(automaticBackupDue(true,1,0,0,100))
        assertFalse(automaticBackupDue(true,0,0,0,100))
        assertFalse(automaticBackupDue(false,1,0,0,100))
    }
    @Test fun successIntervalIsAtLeastTwentyFourHours() {
        assertFalse(automaticBackupDue(true,2,1,100,86400099))
        assertTrue(automaticBackupDue(true,2,1,100,86400100))
        assertFalse(automaticBackupDue(true,1,1,100,86400100))
    }
    @Test fun clockRollbackDoesNotCreateRepeatedBackups() {
        assertFalse(automaticBackupDue(true,2,1,100,99))
    }
}
