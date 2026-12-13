package xyz.novexretailpos.backend.security;

public final class JwtClaimNames {

    public static final String ISSUER = "novexretailpos-backend";
    public static final String TYPE = "type";
    public static final String BUSINESS_ID = "businessId";
    public static final String ROLES = "roles";
    public static final String NAME = "name";
    public static final String TOKEN_VERSION = "tokenVersion";

    private JwtClaimNames() {
    }
}
