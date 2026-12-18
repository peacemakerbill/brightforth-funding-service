package com.brightforth.funding.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("contributions")
public class Contribution {
    @Id public String id;
    @Indexed public String campaignId;
    public String sponsorId;
    public long amount;
    /** The sponsor asked not to be named on the campaign page. */
    public boolean anonymous;
    /** PENDING, DONE, FAILED, REFUNDED */
    @Indexed public String status;
    public Instant createdAt = Instant.now();
    /** How many times settling this contribution has failed, why, and when to try next. */
    @JsonIgnore public int attempts;
    @JsonIgnore public String lastError;
    @JsonIgnore public Instant nextCheckAt;

    public Contribution() {}
}
