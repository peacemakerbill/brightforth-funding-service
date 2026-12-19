package com.brightforth.funding.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** A file a campaign owner attached to show who they are or what the money is for. The file itself is kept apart, in GridFS. */
@Document("campaign_documents")
public class CampaignDocument {
    @Id public String id;
    @Indexed public String campaignId;
    public String ownerId;
    public String title;
    /** BUSINESS, CERTIFICATE, FINANCIAL, LETTER, QUOTE, PROPERTY or OTHER */
    public String kind;
    public String contentType;
    public long size;
    /** The id of the file in GridFS. Never sent to the app. */
    public String fileId;
    /** PENDING until staff look at it, then VERIFIED or REJECTED. */
    public String status = "PENDING";
    /** Staff's reason, shown to the owner. */
    public String note;
    /** When true and verified, supporters see that the document exists and was verified. They never get the file. */
    public boolean shared;
    public Instant createdAt = Instant.now();
    public Instant reviewedAt;
    public String reviewedBy;

    public CampaignDocument() {}
}
