package com.brightforth.funding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.brightforth.funding.TestSupport.Reply;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Drafts and campaign documents, against a real MongoDB. Skipped unless BRIGHTFORTH_TEST_MONGODB_URI is set. */
@EnabledIfEnvironmentVariable(named = "BRIGHTFORTH_TEST_MONGODB_URI", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DraftsAndDocumentsIntegrationTest {
    private static final TestSupport S = new TestSupport();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.mongodb.uri", () -> TestSupport.databaseUri("_funding_drafts"));
        r.add("jwt.public-key", () -> S.publicKey);
        r.add("internal.api-key", () -> TestSupport.INTERNAL_KEY);
        r.add("AUTH_SERVICE_URL", S::authUrl);
        r.add("services.auth-url", S::authUrl);
        r.add("services.wallet-url", () -> "http://127.0.0.1:1");
        r.add("campaigns.require-sponsor", () -> "false");
    }

    @Value("${local.server.port}")
    int port;

    private static final String PDF = "%PDF-1.4 a certificate of registration";

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private static String draft(String title, boolean complete) {
        return "{\"type\":\"PROJECT\",\"title\":\"" + title + "\",\"story\":\"A dryer for the market.\",\"days\":30,"
                + "\"milestones\":[" + (complete ? "{\"title\":\"Materials\",\"amount\":4000}" : "") + "]}";
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"([^\"]+)\"").matcher(json);
        assertTrue(m.find(), "no " + name + " in " + json);
        return m.group(1);
    }

    private String startDraft(String token, String title, boolean complete) throws Exception {
        Reply r = S.call(port, "POST", "/api/v1/campaigns/drafts", token, draft(title, complete));
        assertEquals(200, r.status(), r.body());
        assertTrue(r.body().contains("\"DRAFT\""), r.body());
        return field(r.body(), "id");
    }

    @Test
    void aDraftIsPrivateAndNeverListed() throws Exception {
        String me = newId("user");
        String other = newId("user");
        S.user(me, "USER", "NONE", "NONE");
        S.user(other, "USER", "VERIFIED", "NONE");
        String title = "Draft " + UUID.randomUUID();
        String id = startDraft(S.token(me, "USER"), title, false);
        assertTrue(S.call(port, "GET", "/api/v1/campaigns/mine", S.token(me, "USER"), null).body().contains(title));
        String staff = newId("admin");
        S.user(staff, "ADMIN", "VERIFIED", "NONE");
        assertEquals(404, S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(staff, "ADMIN"), null).status());
        assertFalse(S.call(port, "GET", "/api/v1/campaigns", S.token(other, "USER"), null).body().contains(title));
        assertEquals(404, S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(other, "USER"), null).status());
        assertEquals(200, S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(me, "USER"), null).status());
    }

    @Test
    void aDraftCanBeEditedAndThenDeleted() throws Exception {
        String me = newId("user");
        S.user(me, "USER", "NONE", "NONE");
        String id = startDraft(S.token(me, "USER"), "First title", false);
        Reply saved = S.call(port, "PUT", "/api/v1/campaigns/" + id + "/draft", S.token(me, "USER"), draft("Second title", true));
        assertEquals(200, saved.status(), saved.body());
        assertTrue(saved.body().contains("Second title"), saved.body());
        assertTrue(saved.body().contains("\"target\":4000"), saved.body());
        assertEquals(200, S.call(port, "DELETE", "/api/v1/campaigns/" + id, S.token(me, "USER"), null).status());
        assertEquals(404, S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(me, "USER"), null).status());
    }

    @Test
    void someoneElseCannotChangeADraft() throws Exception {
        String me = newId("user");
        String other = newId("user");
        S.user(me, "USER", "NONE", "NONE");
        S.user(other, "USER", "VERIFIED", "NONE");
        String id = startDraft(S.token(me, "USER"), "Mine alone", false);
        assertEquals(404, S.call(port, "PUT", "/api/v1/campaigns/" + id + "/draft", S.token(other, "USER"), draft("Stolen", true)).status());
        assertEquals(404, S.call(port, "DELETE", "/api/v1/campaigns/" + id, S.token(other, "USER"), null).status());
        assertEquals(404, S.call(port, "POST", "/api/v1/campaigns/" + id + "/submit", S.token(other, "USER"), null).status());
    }

    @Test
    void submittingNeedsAVerifiedIdentityAndACompleteDraft() throws Exception {
        String unverified = newId("user");
        S.user(unverified, "USER", "NONE", "NONE");
        String a = startDraft(S.token(unverified, "USER"), "Not yet verified", true);
        assertEquals(403, S.call(port, "POST", "/api/v1/campaigns/" + a + "/submit", S.token(unverified, "USER"), null).status());

        String verified = newId("user");
        S.user(verified, "USER", "VERIFIED", "NONE");
        String b = startDraft(S.token(verified, "USER"), "Missing milestones", false);
        Reply incomplete = S.call(port, "POST", "/api/v1/campaigns/" + b + "/submit", S.token(verified, "USER"), null);
        assertEquals(400, incomplete.status(), incomplete.body());
        assertTrue(incomplete.body().contains("Add at least one milestone"), incomplete.body());

        S.call(port, "PUT", "/api/v1/campaigns/" + b + "/draft", S.token(verified, "USER"), draft("Now complete", true));
        Reply sent = S.call(port, "POST", "/api/v1/campaigns/" + b + "/submit", S.token(verified, "USER"), null);
        assertEquals(200, sent.status(), sent.body());
        assertTrue(sent.body().contains("UNDER_REVIEW"), sent.body());
        assertTrue(sent.body().contains("\"deadline\""), sent.body());
        assertEquals(409, S.call(port, "POST", "/api/v1/campaigns/" + b + "/submit", S.token(verified, "USER"), null).status());
        assertEquals(409, S.call(port, "DELETE", "/api/v1/campaigns/" + b, S.token(verified, "USER"), null).status());
        assertEquals(409, S.call(port, "PUT", "/api/v1/campaigns/" + b + "/draft", S.token(verified, "USER"), draft("Late edit", true)).status());
    }

    @Test
    void aDocumentIsPrivateUntilStaffVerifyItAndTheOwnerSharesIt() throws Exception {
        String me = newId("user");
        String staff = newId("admin");
        String stranger = newId("user");
        S.user(me, "USER", "VERIFIED", "NONE");
        S.user(staff, "ADMIN", "VERIFIED", "NONE");
        S.user(stranger, "USER", "VERIFIED", "NONE");
        String id = startDraft(S.token(me, "USER"), "With papers", true);
        String upload = "/api/v1/campaigns/" + id + "/documents?title=Business%20registration&kind=BUSINESS&shared=true";

        assertEquals(400, S.call(port, "POST", upload, S.token(me, "USER"), "<html>not allowed</html>").status());
        assertEquals(403, S.call(port, "POST", upload, S.token(stranger, "USER"), PDF).status());
        Reply added = S.call(port, "POST", upload, S.token(me, "USER"), PDF);
        assertEquals(200, added.status(), added.body());
        assertTrue(added.body().contains("PENDING"), added.body());
        assertFalse(added.body().contains("fileId"), added.body());
        String doc = field(added.body(), "id");

        // Only the owner and staff can list it or get a link to the file.
        String list = "/api/v1/campaigns/" + id + "/documents";
        assertEquals(404, S.call(port, "GET", list, S.token(stranger, "USER"), null).status());
        assertTrue(S.call(port, "GET", list, S.token(me, "USER"), null).body().contains("Business registration"));
        Reply link = S.call(port, "GET", list + "/" + doc + "/link", S.token(me, "USER"), null);
        assertEquals(200, link.status(), link.body());
        Reply file = S.call(port, "GET", field(link.body(), "url").replace("\\u0026", "&"), null, null);
        assertEquals(200, file.status(), file.body());
        assertTrue(file.body().startsWith("%PDF"), file.body());
        assertEquals(403, S.call(port, "GET", "/api/v1/campaign-files/" + doc + "?exp=1&sig=bad", null, null).status());

        // Staff see it once the campaign is submitted. They accept or refuse it, and a refusal must say why.
        String review = "/api/v1/admin/campaigns/" + id + "/documents/" + doc + "/review";
        assertEquals(409, S.call(port, "POST", review, S.token(staff, "ADMIN"), "{\"verify\":true}").status());
        assertEquals(200, S.call(port, "POST", "/api/v1/campaigns/" + id + "/submit", S.token(me, "USER"), null).status());
        assertTrue(S.call(port, "GET", "/api/v1/admin/campaigns?status=DOCUMENTS", S.token(staff, "ADMIN"), null).body().contains("With papers"));
        assertEquals(403, S.call(port, "POST", review, S.token(me, "USER"), "{\"verify\":true}").status());
        assertEquals(400, S.call(port, "POST", review, S.token(staff, "ADMIN"), "{\"verify\":false}").status());
        Reply refused = S.call(port, "POST", review, S.token(staff, "ADMIN"), "{\"verify\":false,\"note\":\"Page two is cut off\"}");
        assertTrue(refused.body().contains("REJECTED") && refused.body().contains("Page two is cut off"), refused.body());
        Reply verified = S.call(port, "POST", review, S.token(staff, "ADMIN"), "{\"verify\":true}");
        assertTrue(verified.body().contains("VERIFIED"), verified.body());
        assertTrue(S.call(port, "GET", list, S.token(staff, "ADMIN"), null).body().contains("Business registration"));

        // A verified document cannot be taken back once the campaign is no longer a draft.
        assertEquals(409, S.call(port, "DELETE", list + "/" + doc, S.token(me, "USER"), null).status());

        // Once the campaign is live, supporters see that a verified document exists, but not the file.
        assertEquals(200, S.call(port, "POST", "/api/v1/admin/campaigns/" + id + "/decision", S.token(staff, "ADMIN"), "{\"approve\":true}").status());
        Reply seen = S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(stranger, "USER"), null);
        assertTrue(seen.body().contains("Business registration"), seen.body());
        assertTrue(seen.body().contains("\"verifiedDocuments\":1"), seen.body());
        assertFalse(seen.body().contains("PENDING") || seen.body().contains("contentType"), seen.body());
        assertEquals(404, S.call(port, "GET", list + "/" + doc + "/link", S.token(stranger, "USER"), null).status());
    }

    @Test
    void aDocumentNotSharedStaysHiddenEvenWhenVerified() throws Exception {
        String me = newId("user");
        String staff = newId("admin");
        String stranger = newId("user");
        S.user(me, "USER", "VERIFIED", "NONE");
        S.user(staff, "ADMIN", "VERIFIED", "NONE");
        S.user(stranger, "USER", "VERIFIED", "NONE");
        String id = startDraft(S.token(me, "USER"), "Private papers", true);
        Reply added = S.call(port, "POST", "/api/v1/campaigns/" + id + "/documents?title=Lease&kind=PROPERTY", S.token(me, "USER"), PDF);
        String doc = field(added.body(), "id");
        S.call(port, "POST", "/api/v1/campaigns/" + id + "/submit", S.token(me, "USER"), null);
        S.call(port, "POST", "/api/v1/admin/campaigns/" + id + "/documents/" + doc + "/review", S.token(staff, "ADMIN"), "{\"verify\":true}");
        S.call(port, "POST", "/api/v1/admin/campaigns/" + id + "/decision", S.token(staff, "ADMIN"), "{\"approve\":true}");
        Reply seen = S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(stranger, "USER"), null);
        assertFalse(seen.body().contains("Lease"), seen.body());
        Reply share = S.call(port, "PUT", "/api/v1/campaigns/" + id + "/documents/" + doc + "/shared", S.token(me, "USER"), "{\"shared\":true}");
        assertEquals(200, share.status(), share.body());
        assertTrue(S.call(port, "GET", "/api/v1/campaigns/" + id, S.token(stranger, "USER"), null).body().contains("Lease"));
    }
}
