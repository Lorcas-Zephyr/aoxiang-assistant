package cn.nwpu.campus;

/** Authentication availability shared by foreground and background sync. */
final class PortalSessionPolicy {
    private PortalSessionPolicy() {}

    static boolean isAvailable(boolean verified, boolean webSessionVerified, boolean savedCredentials) {
        return verified && (webSessionVerified || savedCredentials);
    }
}
