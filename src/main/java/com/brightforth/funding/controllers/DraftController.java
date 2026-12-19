package com.brightforth.funding.controllers;

import com.brightforth.funding.clients.Services;
import com.brightforth.funding.models.Campaign;
import com.brightforth.funding.models.Campaign.Milestone;
import com.brightforth.funding.services.CampaignDocuments;
import com.brightforth.funding.services.CampaignRules;
import com.brightforth.funding.services.DraftRules;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * A campaign that is not finished. A draft is private to its owner, needs nothing but a sign-in, and is not checked until it is
 * submitted, so a person can write it over several visits, add documents, and verify their identity in the meantime.
 */
@RestController
public class DraftController {
    public record DraftMilestone(String title, Long amount) {}
    public record Draft(String type, String title, String story, String country, String creditor, List<DraftMilestone> milestones,
                        List<String> media, String category, Integer days) {}

    private static final int MOST_DRAFTS = 10;
    private static final int MOST_MILESTONES = 12;

    private final MongoTemplate mongo;
    private final Services services;
    private final CampaignDocuments documents;

    public DraftController(MongoTemplate mongo, Services services, CampaignDocuments documents) {
        this.mongo = mongo;
        this.services = services;
        this.documents = documents;
    }

    @PostMapping("/api/v1/campaigns/drafts")
    public Campaign create(Principal me, @RequestBody Draft d) {
        if (mongo.count(Query.query(Criteria.where("ownerId").is(me.getName()).and("status").is("DRAFT")), Campaign.class) >= MOST_DRAFTS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have " + MOST_DRAFTS + " drafts. Finish or delete one first");
        }
        Campaign c = new Campaign();
        c.ownerId = me.getName();
        c.status = "DRAFT";
        fill(c, d);
        return mongo.insert(c);
    }

    @PutMapping("/api/v1/campaigns/{id}/draft")
    public Campaign save(Principal me, @PathVariable String id, @RequestBody Draft d) {
        Campaign c = mine(me, id);
        fill(c, d);
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("DRAFT")),
                new Update().set("type", c.type).set("title", c.title).set("story", c.story).set("country", c.country)
                        .set("creditor", c.creditor).set("milestones", c.milestones).set("target", c.target).set("media", c.media)
                        .set("category", c.category).set("draftDays", c.draftDays).set("updatedAt", c.updatedAt),
                Campaign.class).getMatchedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a draft can be edited");
        return mongo.findById(id, Campaign.class);
    }

    /** Checks the draft in full, then sends it for review. From here it is an ordinary campaign. */
    @PostMapping("/api/v1/campaigns/{id}/submit")
    public Campaign submit(Principal me, @PathVariable String id) {
        Campaign c = mine(me, id);
        if (!"DRAFT".equals(c.status)) throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign has already been submitted");
        services.requireCreator(me.getName());
        String problem = DraftRules.problem(c);
        if (problem != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        c.category = CampaignRules.category(c.category);
        c.media = CampaignRules.pictures(c.media);
        Instant now = Instant.now();
        Instant deadline = c.draftDays == null ? null : CampaignRules.deadline(now.plus(Duration.ofDays(c.draftDays)), now);
        Update u = new Update().set("status", "UNDER_REVIEW").set("category", c.category).set("media", c.media)
                .set("createdAt", now).set("updatedAt", now).unset("draftDays");
        if (deadline != null) u.set("deadline", deadline); else u.unset("deadline");
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("DRAFT")), u, Campaign.class).getModifiedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign has already been submitted");
        return mongo.findById(id, Campaign.class);
    }

    @DeleteMapping("/api/v1/campaigns/{id}")
    public void delete(Principal me, @PathVariable String id) {
        mine(me, id);
        long n = mongo.remove(Query.query(Criteria.where("_id").is(id).and("status").is("DRAFT")), Campaign.class).getDeletedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a draft can be deleted");
        documents.deleteAll(id);
    }

    private Campaign mine(Principal me, String id) {
        Campaign c = mongo.findById(id, Campaign.class);
        if (c == null || !c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found");
        return c;
    }

    /** Copies what was sent onto the draft. Nothing is required here, but what is given must be within limits. */
    private static void fill(Campaign c, Draft d) {
        String type = d.type() == null ? "PROJECT" : d.type().trim().toUpperCase(java.util.Locale.ROOT);
        if (!"PROJECT".equals(type) && !"DEBT".equals(type)) throw bad("The type must be PROJECT or DEBT");
        String title = d.title() == null ? "" : d.title().trim();
        String story = d.story() == null ? "" : d.story().trim();
        if (title.length() > 140) throw bad("The title can be at most 140 characters");
        if (story.length() > 10000) throw bad("The story can be at most 10000 characters");
        if (d.days() != null && (d.days() < 1 || d.days() > 365)) throw bad("The deadline must be from 1 to 365 days");
        List<Milestone> ms = new ArrayList<>();
        long total = 0;
        if (d.milestones() != null) {
            if (d.milestones().size() > MOST_MILESTONES) throw bad("A campaign can have up to " + MOST_MILESTONES + " milestones");
            for (DraftMilestone m : d.milestones()) {
                Milestone x = new Milestone();
                x.title = m.title() == null ? "" : m.title().trim();
                if (x.title.length() > 140) throw bad("A milestone name can be at most 140 characters");
                x.amount = m.amount() == null ? 0 : Math.max(0, m.amount());
                if (x.amount > 100_000_000_000L) throw bad("A milestone amount is too large");
                total = Math.addExact(total, x.amount);
                ms.add(x);
            }
        }
        c.type = type;
        c.title = title;
        c.story = story;
        c.country = d.country() == null || d.country().isBlank() ? "KE" : d.country().trim().toUpperCase(java.util.Locale.ROOT);
        c.creditor = d.creditor() == null || d.creditor().isBlank() ? null : d.creditor().trim();
        c.milestones = ms;
        c.target = total;
        c.media = CampaignRules.pictures(d.media());
        c.category = d.category() == null || d.category().isBlank() ? null : CampaignRules.category(d.category());
        c.draftDays = d.days();
        c.updatedAt = Instant.now();
    }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, why);
    }
}
