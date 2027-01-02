package cn.nwpu.campus;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AuthenticationPolicyTest {
    @Test public void onlyExplicitCredentialErrorRejectsPassword() {
        assertTrue(AuthenticationPolicy.isExplicitCredentialError("credentials_error"));
        assertFalse(AuthenticationPolicy.isExplicitCredentialError("credentials_required"));
        assertFalse(AuthenticationPolicy.isExplicitCredentialError("credentials_pending"));
    }

    @Test public void submittedCredentialsGetRedirectGracePeriod() {
        long submittedAt = 10_000L;
        assertTrue(AuthenticationPolicy.shouldWaitForCredentialRedirect(
                "credentials_pending", submittedAt, submittedAt + 19_999L));
        assertFalse(AuthenticationPolicy.shouldWaitForCredentialRedirect(
                "credentials_pending", submittedAt,
                submittedAt + AuthenticationPolicy.CREDENTIAL_REDIRECT_GRACE_MS));
        assertFalse(AuthenticationPolicy.shouldWaitForCredentialRedirect(
                "credentials_required", submittedAt, submittedAt + 1_000L));
    }

    @Test public void collectionAuthenticationProblemsRequireVisibleUnifiedLogin() {
        assertTrue(AuthenticationPolicy.requiresInteractiveCollectionLogin("grades", "interactive_login"));
        assertTrue(AuthenticationPolicy.requiresInteractiveCollectionLogin("schedule", "sms_required"));
        assertTrue(AuthenticationPolicy.requiresInteractiveCollectionLogin("electricity", "credentials_required"));
        assertFalse(AuthenticationPolicy.requiresInteractiveCollectionLogin("validate", "sms_required"));
        assertFalse(AuthenticationPolicy.requiresInteractiveCollectionLogin("grades", "data"));
    }

    @Test public void auxiliarySubPortalAuthDoesNotInvalidateVerifiedPrimarySession() {
        assertTrue(AuthenticationPolicy.isAuxiliaryTarget("electricity"));
        assertTrue(AuthenticationPolicy.isAuxiliaryTarget("bus"));
        assertFalse(AuthenticationPolicy.isAuxiliaryTarget("grades"));
        assertFalse(AuthenticationPolicy.isAuxiliaryTarget("schedule"));

        assertFalse(AuthenticationPolicy.shouldInvalidateGlobalSession("electricity", true));
        assertFalse(AuthenticationPolicy.shouldInvalidateGlobalSession("bus", true));
        assertTrue(AuthenticationPolicy.shouldInvalidateGlobalSession("electricity", false));
        assertTrue(AuthenticationPolicy.shouldInvalidateGlobalSession("grades", true));
        assertTrue(AuthenticationPolicy.shouldInvalidateGlobalSession("schedule", true));
    }

    @Test public void bootstrapLoopBreakerStopsRepeatedReauthForSameTarget() {
        long passedAt = 100_000L;
        assertTrue(AuthenticationPolicy.shouldBreakBootstrapLoop(
                "electricity", "electricity", passedAt, passedAt + 5_000L));
        assertFalse(AuthenticationPolicy.shouldBreakBootstrapLoop(
                "electricity", "electricity", passedAt,
                passedAt + AuthenticationPolicy.BOOTSTRAP_LOOP_COOLDOWN_MS));
        assertFalse(AuthenticationPolicy.shouldBreakBootstrapLoop(
                "grades", "electricity", passedAt, passedAt + 5_000L));
        assertFalse(AuthenticationPolicy.shouldBreakBootstrapLoop(
                "electricity", "electricity", 0L, 5_000L));
    }
}
