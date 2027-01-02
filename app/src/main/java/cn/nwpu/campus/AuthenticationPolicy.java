package cn.nwpu.campus;

final class AuthenticationPolicy {
    static final long CREDENTIAL_REDIRECT_GRACE_MS = 20_000L;
    static final long BOOTSTRAP_LOOP_COOLDOWN_MS = 30_000L;

    private AuthenticationPolicy() {}

    static boolean isExplicitCredentialError(String phase) {
        return "credentials_error".equals(phase);
    }

    static boolean shouldWaitForCredentialRedirect(String phase, long submittedAt, long now) {
        return "credentials_pending".equals(phase) && submittedAt > 0L
                && now - submittedAt < CREDENTIAL_REDIRECT_GRACE_MS;
    }

    static boolean requiresInteractiveCollectionLogin(String target, String phase) {
        boolean collection = "grades".equals(target) || "schedule".equals(target)
                || "electricity".equals(target) || "bus".equals(target);
        if (!collection) return false;
        return "credentials_required".equals(phase) || "credentials_error".equals(phase)
                || "interactive_login".equals(phase) || "sms_required".equals(phase)
                || "sms_error".equals(phase);
    }

    /** Sub-portals (electricity / bus) carry independent CAS sessions from JWXT. */
    static boolean isAuxiliaryTarget(String target) {
        return "electricity".equals(target) || "bus".equals(target);
    }

    /**
     * An auxiliary sub-portal (e.g. yktapp electricity or hq-bus) failing CAS auth
     * must not wipe out an already-verified primary campus session.
     */
    static boolean shouldInvalidateGlobalSession(String target, boolean webSessionVerified) {
        return !(webSessionVerified && isAuxiliaryTarget(target));
    }

    /** Prevents bootstrap -> resumeTarget -> bootstrap infinite ping-pong loops. */
    static boolean shouldBreakBootstrapLoop(String target, String lastPassedTarget,
                                            long lastPassedAt, long now) {
        if (target == null || target.isEmpty() || lastPassedAt <= 0L) return false;
        return target.equals(lastPassedTarget)
                && now >= lastPassedAt
                && now - lastPassedAt < BOOTSTRAP_LOOP_COOLDOWN_MS;
    }
}
