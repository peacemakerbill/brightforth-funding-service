package com.brightforth.funding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.brightforth.funding.TestSupport.Reply;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Starts the whole funding service against a real MongoDB, with a stand-in for the auth service. Skipped unless
 * BRIGHTFORTH_TEST_MONGODB_URI is set. Point it at a throwaway database, for example:
 * BRIGHTFORTH_TEST_MONGODB_URI="mongodb://localhost:27017/brightforth_test" sh mvnw test -DskipTests=false
 */
@EnabledIfEnvironmentVariable(named = "BRIGHTFORTH_TEST_MONGODB_URI", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FundingIntegrationTest {
    private static final TestSupport S = new TestSupport();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.mongodb.uri", () -> TestSupport.databaseUri("_funding"));
        r.add("jwt.public-key", () -> S.publicKey);
        r.add("internal.api-key", () -> TestSupport.INTERNAL_KEY);
        r.add("AUTH_SERVICE_URL", S::authUrl);
        r.add("services.auth-url", S::authUrl);
        r.add("services.wallet-url", () -> "http://127.0.0.1:1");
        r.add("campaigns.require-sponsor", () -> "true");
    }

    @Value("${local.server.port}")
    int port;

    private static final String CAMPAIGN = "{\"type\":\"PROJECT\",\"title\":\"%s\",\"story\":\"A dryer for the market.\","
            + "\"country\":\"KE\",\"milestones\":[{\"title\":\"Materials\",\"amount\":4000},{\"title\":\"Build\",\"amount\":2500}]}";

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private Reply start(String token, String title) throws Exception {
        return S.call(port, "POST", "/api/v1/campaigns", token, CAMPAIGN.formatted(title));
    }

    @Test
    void healthIsPublic() throws Exception {
        assertEquals(200, S.call(port, "GET", "/health", null, null).status());
    }

    @Test
    void startingACampaignNeedsAToken() throws Exception {
        assertEquals(401, start(null, "No token").status());
    }

    @Test
    void staffRoutesRefuseOrdinaryUsers() throws Exception {
        String id = newId("user");
        S.user(id, "USER", "VERIFIED", "NONE");
        assertEquals(403, S.call(port, "GET", "/api/v1/admin/campaigns", S.token(id, "USER"), null).status());
    }

    @Test
    void internalRoutesNeedTheServiceKey() throws Exception {
        int status = S.call(port, "POST", "/internal/anything", null, "{}").status();
        assertTrue(status == 401 || status == 403, "got " + status);
    }

    @Test
    void aPersonWhoHasNotVerifiedCannotStartOne() throws Exception {
        String id = newId("user");
        S.user(id, "USER", "NONE", "NONE");
        assertEquals(403, start(S.token(id, "USER"), "Unverified").status());
    }

    @Test
    void aVerifiedPersonWhoIsNotASponsorCannotStartOne() throws Exception {
        String id = newId("user");
        S.user(id, "USER", "VERIFIED", "NONE");
        assertEquals(403, start(S.token(id, "USER"), "Not a sponsor").status());
    }

    @Test
    void aPendingSponsorApplicationIsNotEnough() throws Exception {
        String id = newId("user");
        S.user(id, "USER", "VERIFIED", "PENDING");
        assertEquals(403, start(S.token(id, "USER"), "Pending").status());
    }

    @Test
    void anApprovedSponsorWhoHasNotVerifiedCannotStartOne() throws Exception {
        String id = newId("sponsor");
        S.user(id, "SPONSOR", "NONE", "APPROVED");
        assertEquals(403, start(S.token(id, "SPONSOR"), "Sponsor without ID").status());
    }

    @Test
    void anAccountThatIsNotActivatedCannotStartOne() throws Exception {
        String id = newId("sponsor");
        S.user(id, "SPONSOR", "VERIFIED", "APPROVED");
        assertEquals(403, start(S.token(id, "SPONSOR", ",\"unactivated\":true"), "Not activated").status());
    }

    @Test
    void anApprovedVerifiedSponsorStartsACampaignThatWaitsForReview() throws Exception {
        String id = newId("sponsor");
        S.user(id, "SPONSOR", "VERIFIED", "APPROVED");
        Reply r = start(S.token(id, "SPONSOR"), "Solar dryer");
        assertEquals(200, r.status(), r.body());
        assertTrue(r.body().contains("UNDER_REVIEW"), r.body());
        assertTrue(r.body().contains("\"target\":6500"), r.body());
    }

    @Test
    void theApprovalIsReadFromAuthEveryTime() throws Exception {
        String id = newId("sponsor");
        String token = S.token(id, "USER");
        S.user(id, "USER", "VERIFIED", "NONE");
        assertEquals(403, start(token, "Before").status());
        S.user(id, "SPONSOR", "VERIFIED", "APPROVED");
        assertEquals(200, start(token, "After approval").status());
        S.user(id, "USER", "VERIFIED", "REJECTED");
        assertEquals(403, start(token, "After removal").status());
    }

    @Test
    void aDebtCampaignNeedsACreditor() throws Exception {
        String id = newId("sponsor");
        S.user(id, "SPONSOR", "VERIFIED", "APPROVED");
        String body = CAMPAIGN.formatted("Debt").replace("PROJECT", "DEBT");
        assertEquals(400, S.call(port, "POST", "/api/v1/campaigns", S.token(id, "SPONSOR"), body).status());
    }

    @Test
    void eachPersonSeesOnlyTheirOwnCampaigns() throws Exception {
        String a = newId("sponsor");
        String b = newId("sponsor");
        S.user(a, "SPONSOR", "VERIFIED", "APPROVED");
        S.user(b, "SPONSOR", "VERIFIED", "APPROVED");
        String title = "Mine " + UUID.randomUUID();
        assertEquals(200, start(S.token(a, "SPONSOR"), title).status());
        assertTrue(S.call(port, "GET", "/api/v1/campaigns/mine", S.token(a, "SPONSOR"), null).body().contains(title));
        assertFalse(S.call(port, "GET", "/api/v1/campaigns/mine", S.token(b, "SPONSOR"), null).body().contains(title));
    }
}
