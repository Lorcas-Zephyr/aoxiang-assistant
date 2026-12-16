package cn.nwpu.campus;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PortalSessionPolicyTest {
    @Test public void verifiedUnifiedWebSessionWorksWithoutSavedPassword() {
        assertTrue(PortalSessionPolicy.isAvailable(true, true, false));
    }

    @Test public void savedCredentialsNeedVerificationAndSessionMustBeVerified() {
        assertTrue(PortalSessionPolicy.isAvailable(true, false, true));
        assertFalse(PortalSessionPolicy.isAvailable(false, true, true));
        assertFalse(PortalSessionPolicy.isAvailable(true, false, false));
    }
}
