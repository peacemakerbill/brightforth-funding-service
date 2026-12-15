package com.brightforth.funding.campaign;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("contributions")
public class Contribution {
    @Id public String id;
    @Indexed public String campaignId;
    public String sponsorId;
    public long amount;
    /** PENDING, DONE, FAILED, REFUNDED */
    public String status;

    public Contribution() {}
}
