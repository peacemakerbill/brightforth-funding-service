package com.brightforth.funding.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.brightforth.funding.models.Campaign;
import org.junit.jupiter.api.Test;

class DraftRulesTest {
    private static Campaign complete() {
        Campaign c = new Campaign();
        c.type = "PROJECT";
        c.title = "Solar dryer";
        c.story = "A dryer for the market.";
        Campaign.Milestone m = new Campaign.Milestone();
        m.title = "Materials";
        m.amount = 4000;
        c.milestones.add(m);
        return c;
    }

    @Test
    void aCompleteDraftHasNoProblem() {
        assertNull(DraftRules.problem(complete()));
        Campaign withDays = complete();
        withDays.draftDays = 30;
        assertNull(DraftRules.problem(withDays));
    }

    @Test
    void anIncompleteDraftSaysWhatIsMissing() {
        Campaign c = complete();
        c.title = " ";
        assertEquals("Add a title before you submit", DraftRules.problem(c));
        c = complete();
        c.story = "";
        assertEquals("Tell your story before you submit", DraftRules.problem(c));
        c = complete();
        c.milestones.clear();
        assertEquals("Add at least one milestone", DraftRules.problem(c));
        c = complete();
        c.milestones.get(0).amount = 50;
        assertEquals("Every milestone needs a name and at least USD 1.00", DraftRules.problem(c));
        c = complete();
        c.milestones.get(0).title = "";
        assertEquals("Every milestone needs a name and at least USD 1.00", DraftRules.problem(c));
        c = complete();
        c.draftDays = 366;
        assertEquals("The deadline must be from 1 to 365 days", DraftRules.problem(c));
    }

    @Test
    void aDebtNeedsACreditor() {
        Campaign c = complete();
        c.type = "DEBT";
        assertEquals("Say who the debt is owed to", DraftRules.problem(c));
        c.creditor = "KCB Bank";
        assertNull(DraftRules.problem(c));
    }
}
