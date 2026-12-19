package com.brightforth.funding.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("campaigns")
public class Campaign {
    @Id public String id;
    public String ownerId;
    /** PROJECT or DEBT */
    public String type;
    public String title;
    public String story;
    public String country;
    public String creditor;
    public long target;
    public long raised;
    /** DRAFT, UNDER_REVIEW, REJECTED, LIVE, FUNDED, COMPLETED, REFUNDING, REFUNDED. A draft is private to its owner. */
    public String status;
    public List<Milestone> milestones = new ArrayList<>();
    public List<String> reservations = new ArrayList<>();
    public Instant createdAt = Instant.now();
    /** Picture ids from the social service media endpoint. */
    public List<String> media = new ArrayList<>();
    /** EDUCATION, HEALTH, BUSINESS, COMMUNITY, EMERGENCY, FAMILY or OTHER. Older campaigns have none. */
    public String category;
    /** When the campaign stops taking contributions. Empty means no deadline. */
    public Instant deadline;
    /** Days the owner wants the campaign to run once it is live. Only a draft has this. */
    public Integer draftDays;
    /** When a draft was last saved. */
    public Instant updatedAt;
    /** Worked out when the campaign is shown, never stored. */
    @Transient public String ownerName;
    @Transient public Long daysLeft;
    /** How many verified documents the owner chose to show supporters. Worked out when shown. */
    @Transient public Long verifiedDocuments;

    public static class Milestone {
        public String title;
        public long amount;
        /** LOCKED, IN_REVIEW, RELEASING, RELEASED */
        public String status = "LOCKED";
        public String evidence;

        public Milestone() {}
    }

    public Campaign() {}
}
