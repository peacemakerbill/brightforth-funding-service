package com.brightforth.funding.campaign;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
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
    /** UNDER_REVIEW, REJECTED, LIVE, FUNDED, COMPLETED, REFUNDING, REFUNDED */
    public String status;
    public List<Milestone> milestones = new ArrayList<>();
    public List<String> reservations = new ArrayList<>();
    public Instant createdAt = Instant.now();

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
