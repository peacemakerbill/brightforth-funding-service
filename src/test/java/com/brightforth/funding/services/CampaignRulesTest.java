package com.brightforth.funding.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

class CampaignRulesTest {
    private static final Instant NOW = Instant.parse("2026-12-18T12:00:00Z");
    private static final String A = "0123456789abcdef0123456789abcdef";
    private static final String B = "fedcba9876543210fedcba9876543210";

    @Test
    void aCategoryIsUpperCasedAndNothingMeansOther() {
        assertEquals("EDUCATION", CampaignRules.category(" education "));
        assertEquals("OTHER", CampaignRules.category(null));
        assertEquals("OTHER", CampaignRules.category("  "));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.category("GAMBLING"));
    }

    @Test
    void picturesAreCheckedDedupedAndCapped() {
        assertEquals(List.of(A, B), CampaignRules.pictures(List.of(A, B, A)));
        assertEquals(List.of(), CampaignRules.pictures(null));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.pictures(List.of("../secret")));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.pictures(List.of(A.toUpperCase())));
        List<String> seven = new java.util.ArrayList<>();
        for (int i = 0; i < 7; i++) seven.add(String.format("%032x", i + 1));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.pictures(seven));
        assertEquals(6, CampaignRules.pictures(seven.subList(0, 6)).size());
    }

    @Test
    void aDeadlineIsAtLeastADayAndAtMostAYearAway() {
        assertNull(CampaignRules.deadline(null, NOW));
        assertEquals(NOW.plusSeconds(86_400), CampaignRules.deadline(NOW.plusSeconds(86_400), NOW));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.deadline(NOW.plusSeconds(86_399), NOW));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.deadline(NOW.minusSeconds(60), NOW));
        assertThrows(ResponseStatusException.class, () -> CampaignRules.deadline(NOW.plusSeconds(366L * 86_400), NOW));
        assertEquals(NOW.plusSeconds(365L * 86_400), CampaignRules.deadline(NOW.plusSeconds(365L * 86_400), NOW));
    }

    @Test
    void endedAndDaysLeftFollowTheDeadline() {
        assertFalse(CampaignRules.ended(null, NOW));
        assertFalse(CampaignRules.ended(NOW, NOW));
        assertTrue(CampaignRules.ended(NOW.minusSeconds(1), NOW));
        assertNull(CampaignRules.daysLeft(null, NOW));
        assertEquals(0L, CampaignRules.daysLeft(NOW.minusSeconds(5), NOW));
        assertEquals(1L, CampaignRules.daysLeft(NOW.plusSeconds(1), NOW));
        assertEquals(1L, CampaignRules.daysLeft(NOW.plusSeconds(86_400), NOW));
        assertEquals(2L, CampaignRules.daysLeft(NOW.plusSeconds(86_401), NOW));
    }

    @Test
    void theBrowseOrderDefaultsToNewest() {
        assertEquals(Sort.by(Sort.Direction.DESC, "createdAt"), CampaignRules.order(null));
        assertEquals(Sort.by(Sort.Direction.DESC, "createdAt"), CampaignRules.order("anything else"));
        assertEquals(Sort.by(Sort.Direction.ASC, "deadline"), CampaignRules.order("ending"));
        assertEquals(Sort.by(Sort.Direction.DESC, "raised"), CampaignRules.order("raised"));
    }

    @Test
    void aSearchMatchesTheTypedWordsLiterally() {
        String pattern = CampaignRules.literal("  a.b (c)  ");
        assertTrue("xx A.B (C) yy".matches("(?is).*" + pattern + ".*"));
        assertFalse("axb (c)".matches("(?is).*" + pattern + ".*"));
    }
}
