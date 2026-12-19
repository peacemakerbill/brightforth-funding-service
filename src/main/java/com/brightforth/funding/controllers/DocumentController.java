package com.brightforth.funding.controllers;

import com.brightforth.funding.models.Campaign;
import com.brightforth.funding.models.CampaignDocument;
import com.brightforth.funding.services.CampaignDocuments;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Documents a campaign owner adds to show who they are or what the money is for. Only the owner and staff can open a file.
 * Staff see them once the campaign is submitted, and mark each one verified or not accepted, and the owner chooses whether supporters see that a verified one exists.
 */
@RestController
public class DocumentController {
    public record Sharing(boolean shared) {}
    public record Review(boolean verify, @Size(max = 500) String note) {}

    private static final Set<String> STAFF = Set.of("ROLE_ADMIN", "ROLE_COMPLIANCE", "ROLE_FINANCE");
    private static final Set<String> OPEN = Set.of("DRAFT", "UNDER_REVIEW", "LIVE", "FUNDED", "COMPLETED");

    private final MongoTemplate mongo;
    private final CampaignDocuments documents;

    public DocumentController(MongoTemplate mongo, CampaignDocuments documents) {
        this.mongo = mongo;
        this.documents = documents;
    }

    @PostMapping("/api/v1/campaigns/{id}/documents")
    public Map<String, Object> upload(Principal me, @PathVariable String id, @RequestParam String title,
                                      @RequestParam(defaultValue = "OTHER") String kind, @RequestParam(defaultValue = "false") boolean shared,
                                      @RequestBody byte[] data) {
        Campaign c = campaign(id);
        if (!c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign");
        if (!OPEN.contains(c.status)) throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign is closed, so no more documents can be added");
        return CampaignDocuments.view(documents.add(id, me.getName(), title, kind, shared, data));
    }

    /** The owner sees every document and where it stands. Staff see the same. */
    @GetMapping("/api/v1/campaigns/{id}/documents")
    public List<Map<String, Object>> list(Authentication me, @PathVariable String id) {
        Campaign c = campaign(id);
        ownerOrStaff(me, c);
        return documents.forCampaign(id).stream().map(CampaignDocuments::view).toList();
    }

    @DeleteMapping("/api/v1/campaigns/{id}/documents/{docId}")
    public void remove(Principal me, @PathVariable String id, @PathVariable String docId) {
        Campaign c = campaign(id);
        if (!c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign");
        CampaignDocument d = documents.find(id, docId);
        if ("VERIFIED".equals(d.status) && !"DRAFT".equals(c.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A verified document stays on the record. Ask our team if it must be removed");
        }
        documents.delete(d);
    }

    @PutMapping("/api/v1/campaigns/{id}/documents/{docId}/shared")
    public Map<String, Object> share(Principal me, @PathVariable String id, @PathVariable String docId, @RequestBody Sharing s) {
        Campaign c = campaign(id);
        if (!c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign");
        CampaignDocument d = documents.find(id, docId);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(d.id)), Update.update("shared", s.shared()), CampaignDocument.class);
        d.shared = s.shared();
        return CampaignDocuments.view(d);
    }

    /** A link that opens the file for five minutes. For the owner and for staff. */
    @GetMapping("/api/v1/campaigns/{id}/documents/{docId}/link")
    public Map<String, String> link(Authentication me, @PathVariable String id, @PathVariable String docId) {
        Campaign c = campaign(id);
        ownerOrStaff(me, c);
        documents.find(id, docId);
        return Map.of("url", documents.link(docId));
    }

    @GetMapping("/api/v1/campaign-files/{docId}")
    public ResponseEntity<byte[]> open(@PathVariable String docId, @RequestParam long exp, @RequestParam String sig) {
        if (!documents.valid(docId, exp, sig)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This link has expired. Open the document again");
        CampaignDocuments.Stored f = documents.read(docId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.contentType()))
                .header("Content-Disposition", "inline; filename=\"document." + f.extension() + "\"")
                .header("Cache-Control", "no-store").header("X-Content-Type-Options", "nosniff").body(f.data());
    }

    @PostMapping("/api/v1/admin/campaigns/{id}/documents/{docId}/review")
    public Map<String, Object> review(Principal me, @PathVariable String id, @PathVariable String docId, @Valid @RequestBody Review r) {
        Campaign c = campaign(id);
        if ("DRAFT".equals(c.status)) throw new ResponseStatusException(HttpStatus.CONFLICT, "The campaign has not been submitted yet");
        if (c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot review your own documents");
        CampaignDocument d = documents.find(id, docId);
        String note = r.note() == null || r.note().isBlank() ? null : r.note().trim();
        if (!r.verify() && note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Say why the document is not accepted, so the owner can fix it");
        }
        d.status = r.verify() ? "VERIFIED" : "REJECTED";
        d.note = note;
        d.reviewedAt = Instant.now();
        d.reviewedBy = me.getName();
        mongo.updateFirst(Query.query(Criteria.where("_id").is(d.id)),
                new Update().set("status", d.status).set("note", d.note).set("reviewedAt", d.reviewedAt).set("reviewedBy", d.reviewedBy),
                CampaignDocument.class);
        return CampaignDocuments.view(d);
    }

    private Campaign campaign(String id) {
        Campaign c = mongo.findById(id, Campaign.class);
        if (c == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found");
        return c;
    }

    private static void ownerOrStaff(Authentication me, Campaign c) {
        boolean owner = c.ownerId.equals(me.getName());
        boolean staff = !"DRAFT".equals(c.status) && me.getAuthorities().stream().anyMatch(a -> STAFF.contains(a.getAuthority()));
        if (!owner && !staff) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found");
    }
}
