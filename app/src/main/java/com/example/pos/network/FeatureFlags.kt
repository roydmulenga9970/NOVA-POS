package com.example.pos.network

/**
 * Feature flags for the NOVEX Retail POS app.
 *
 * SERVER_MODE controls whether login, product fetch, sale submission, and
 * dashboard reads go through the Spring Boot backend (via Retrofit) instead
 * of the existing Firebase/local-sharedPreferences flow.
 *
 * When false (default): the app behaves exactly as before. No network calls
 *   are made to the backend. Existing users are unaffected.
 *
 * When true: CashierLoginActivity, AdminLoginActivity, CounterActivity, and
 *   AdminDashboardActivity route through the backend API. Room still caches
 *   products locally, but no sale or auth attempt writes to Firebase.
 *
 * FLIP TO TRUE ONLY when the full flow has been verified end-to-end against
 * a running backend. The 20 December tripwire flips this on a release build
 * pointed at the hosted HTTPS URL.
 */
object FeatureFlags {
    const val SERVER_MODE: Boolean = false

    /**
     * Base URL for the backend.
     *
     * Debug builds: http://localhost:8080 (via adb reverse tcp:8080 tcp:8080)
     *               or http://10.0.2.2:8080 for the emulator.
     * Release builds: MUST be replaced with the hosted HTTPS URL before shipping
     *               the tripwire build. The release network_security_config does
     *               NOT permit cleartext, so http:// URLs will fail closed.
     */
    const val BASE_URL: String = "http://localhost:8080/"

    /** Request timeout in seconds. Chosen for POS-scale requests. */
    const val TIMEOUT_SECONDS: Long = 30

    /**
     * Default business ID sent with login requests. Represents ELON'S
     * ELECTRONICS (business id=1) on the backend.
     *
     * Temporary: this becomes a per-login business selector once owner
     * login UI lands (post-tripwire). Backend JWT already carries the
     * businessId, so this value is only used for the login POST body,
     * never read back from the token.
     */
    const val DEFAULT_BUSINESS_ID: Long = 1L
}
