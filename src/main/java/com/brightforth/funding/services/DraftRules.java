package com.brightforth.funding.services;

import com.brightforth.funding.models.Campaign;

/** When a draft is complete enough to send for review. Plain functions, so they can be tested without a database. */
public final class DraftRules {
    private DraftRules() {}

    /** What is missing, in words the owner can act on, or null when the draft can be submitted. */
    public static String problem(Campaign c) {
        if (c.title == null || c.title.isBlank()) return "Add a title before you submit";
        if (c.title.trim().length() > 140) return "The title can be at most 140 characters";
        if (c.story == null || c.story.isBlank()) return "Tell your story before you submit";
        if (!"PROJECT".equals(c.type) && !"DEBT".equals(c.type)) return "Choose whether this is a project or a debt";
        if ("DEBT".equals(c.type) && (c.creditor == null || c.creditor.isBlank())) return "Say who the debt is owed to";
        if (c.milestones == null || c.milestones.isEmpty()) return "Add at least one milestone";
        for (Campaign.Milestone m : c.milestones) {
            if (m.title == null || m.title.isBlank() || m.amount < 100) return "Every milestone needs a name and at least USD 1.00";
        }
        if (c.draftDays != null && (c.draftDays < 1 || c.draftDays > 365)) return "The deadline must be from 1 to 365 days";
        return null;
    }
}
