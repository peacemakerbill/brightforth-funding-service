package com.brightforth.funding.services;

import com.brightforth.funding.models.CampaignDocument;
import com.mongodb.client.gridfs.GridFSBucket;
import com.mongodb.client.gridfs.GridFSBuckets;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Documents attached to campaigns. The files are kept in GridFS and are only reachable through links that expire after five
 * minutes, handed out to the owner and to staff.
 */
@Component
public class CampaignDocuments {
    public record Stored(byte[] data, String contentType, String extension) {}

    private static final String BUCKET = "campaign_files";

    private final MongoTemplate mongo;
    private final byte[] key = new byte[32];

    private final UploadLimit uploadLimit;

    public CampaignDocuments(MongoTemplate mongo, UploadLimit uploadLimit) {
        this.uploadLimit = uploadLimit;
        this.mongo = mongo;
        new SecureRandom().nextBytes(key);
    }

    private GridFSBucket bucket() {
        return GridFSBuckets.create(mongo.getDb(), BUCKET);
    }

    public CampaignDocument add(String campaignId, String ownerId, String title, String kind, boolean shared, byte[] data) {
        String type = DocumentRules.sniff(data);
        if (type == null) throw bad("Upload a PDF, JPG or PNG file. A Word or Excel file can be saved as a PDF first");
        long most = uploadLimit.bytes(DocumentRules.MOST_BYTES);
        if (data.length > most) throw bad("The file must be " + UploadLimit.say(most) + " or smaller");
        if (mongo.count(Query.query(Criteria.where("campaignId").is(campaignId)), CampaignDocument.class) >= DocumentRules.MOST_PER_CAMPAIGN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A campaign can have up to " + DocumentRules.MOST_PER_CAMPAIGN + " documents. Remove one first");
        }
        byte[] raw = new byte[16];
        new SecureRandom().nextBytes(raw);
        String id = HexFormat.of().formatHex(raw);
        ObjectId file = bucket().uploadFromStream(id + "." + DocumentRules.extension(type), new ByteArrayInputStream(data));
        CampaignDocument d = new CampaignDocument();
        d.id = id;
        d.campaignId = campaignId;
        d.ownerId = ownerId;
        d.title = DocumentRules.title(title);
        d.kind = DocumentRules.kind(kind);
        d.shared = shared;
        d.contentType = type;
        d.size = data.length;
        d.fileId = file.toHexString();
        try {
            return mongo.insert(d);
        } catch (RuntimeException e) {
            bucket().delete(file);
            throw e;
        }
    }

    public List<CampaignDocument> forCampaign(String campaignId) {
        return mongo.find(Query.query(Criteria.where("campaignId").is(campaignId)).with(Sort.by(Sort.Direction.ASC, "createdAt")),
                CampaignDocument.class);
    }

    public CampaignDocument find(String campaignId, String docId) {
        CampaignDocument d = mongo.findById(docId, CampaignDocument.class);
        if (d == null || !d.campaignId.equals(campaignId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        return d;
    }

    public Stored read(String docId) {
        CampaignDocument d = mongo.findById(docId, CampaignDocument.class);
        if (d == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bucket().downloadToStream(new ObjectId(d.fileId), out);
            return new Stored(out.toByteArray(), d.contentType, DocumentRules.extension(d.contentType));
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The file is no longer stored");
        }
    }

    public void delete(CampaignDocument d) {
        try {
            bucket().delete(new ObjectId(d.fileId));
        } catch (RuntimeException ignored) {
            // The file is already gone. The record still has to go.
        }
        mongo.remove(Query.query(Criteria.where("_id").is(d.id)), CampaignDocument.class);
    }

    public void deleteAll(String campaignId) {
        for (CampaignDocument d : forCampaign(campaignId)) delete(d);
    }

    /** The campaigns that have a document no one has looked at yet. */
    public List<String> waitingCampaignIds() {
        return mongo.findDistinct(Query.query(Criteria.where("status").is("PENDING")), "campaignId", CampaignDocument.class, String.class);
    }

    /** How many verified documents the owner chose to show, for each campaign. */
    public Map<String, Long> verifiedCounts(Collection<String> campaignIds) {
        Map<String, Long> out = new HashMap<>();
        if (campaignIds.isEmpty()) return out;
        for (CampaignDocument d : mongo.find(Query.query(Criteria.where("campaignId").in(campaignIds)
                .and("status").is("VERIFIED").and("shared").is(true)), CampaignDocument.class)) {
            out.merge(d.campaignId, 1L, Long::sum);
        }
        return out;
    }

    // ---------------------------------------------------------------- links

    public String link(String docId) {
        long exp = Instant.now().getEpochSecond() + 300;
        return "/api/v1/campaign-files/" + docId + "?exp=" + exp + "&sig=" + sign(docId, exp);
    }

    public boolean valid(String docId, long exp, String sig) {
        return exp >= Instant.now().getEpochSecond()
                && MessageDigest.isEqual(sign(docId, exp).getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8));
    }

    private String sign(String docId, long exp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((docId + ":" + exp).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- what the app sees

    /** Everything the owner and staff see about a document, except the file. */
    public static Map<String, Object> view(CampaignDocument d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("title", d.title);
        m.put("kind", d.kind);
        m.put("status", d.status);
        if (d.note != null) m.put("note", d.note);
        m.put("shared", d.shared);
        m.put("size", d.size);
        m.put("contentType", d.contentType);
        m.put("createdAt", d.createdAt);
        if (d.reviewedAt != null) m.put("reviewedAt", d.reviewedAt);
        return m;
    }

    /** What supporters see: that a document of this kind was verified. Never the file. */
    public static Map<String, Object> publicView(CampaignDocument d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id);
        m.put("title", d.title);
        m.put("kind", d.kind);
        m.put("verifiedAt", d.reviewedAt);
        return m;
    }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, why);
    }
}
