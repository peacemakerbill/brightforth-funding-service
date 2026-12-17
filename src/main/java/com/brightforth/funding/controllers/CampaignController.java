package com.brightforth.funding.controllers;

import com.brightforth.funding.models.Campaign;
import com.brightforth.funding.models.Contribution;
import com.brightforth.funding.models.Campaign.Milestone;
import com.brightforth.funding.clients.Services;
import com.brightforth.funding.services.Contributions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class CampaignController {
    public record NewMilestone(@NotBlank String title, @Min(100) long amount) {}
    public record NewCampaign(@Pattern(regexp = "PROJECT|DEBT") @NotBlank String type, @NotBlank @Size(max = 140) String title,
                              @NotBlank @Size(max = 10000) String story, @NotBlank String country, String creditor,
                              @NotEmpty @Valid List<NewMilestone> milestones) {}
    public record Contribute(@Min(100) long amount) {}
    public record Evidence(@NotBlank @Size(max = 4000) String evidence) {}
    public record Decision(boolean approve) {}

    private final MongoTemplate mongo;
    private final Services services;
    private final Contributions contributions;

    public CampaignController(MongoTemplate mongo, Services services, Contributions contributions) {
        this.mongo = mongo; this.services = services; this.contributions = contributions;
    }

    @PostMapping("/api/v1/campaigns")
    public Campaign create(Principal me, @Valid @RequestBody NewCampaign req) {
        services.requireVerified(me.getName());
        if ("DEBT".equals(req.type()) && (req.creditor() == null || req.creditor().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A debt campaign needs a creditor");
        }
        Campaign c = new Campaign();
        c.ownerId = me.getName(); c.type = req.type(); c.title = req.title(); c.story = req.story();
        c.country = req.country(); c.creditor = req.creditor(); c.status = "UNDER_REVIEW";
        for (NewMilestone n : req.milestones()) {
            Milestone m = new Milestone();
            m.title = n.title(); m.amount = n.amount();
            c.milestones.add(m);
            c.target = Math.addExact(c.target, n.amount());
        }
        return mongo.insert(c);
    }

    @GetMapping("/api/v1/campaigns")
    public List<Campaign> browse(@RequestParam(defaultValue = "0") int page) {
        Query q = Query.query(Criteria.where("status").in("LIVE", "FUNDED", "COMPLETED"))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).skip(20L * Math.max(page, 0)).limit(20);
        q.fields().exclude("reservations", "milestones.evidence", "creditor");
        return mongo.find(q, Campaign.class);
    }

    @GetMapping("/api/v1/campaigns/mine")
    public List<Campaign> mine(Principal me) {
        return mongo.find(Query.query(Criteria.where("ownerId").is(me.getName())), Campaign.class);
    }

    @PostMapping("/api/v1/campaigns/{id}/contributions")
    public Contribution contribute(Principal me, @PathVariable String id, @RequestHeader("Idempotency-Key") String key,
                                   @Valid @RequestBody Contribute req) {
        String cid = me.getName() + ":" + key;
        Contribution k = new Contribution();
        k.id = cid; k.campaignId = id; k.sponsorId = me.getName(); k.amount = req.amount(); k.status = "PENDING";
        try {
            mongo.insert(k);
        } catch (DuplicateKeyException e) {
            k = mongo.findById(cid, Contribution.class);
            if (k == null || k.amount != req.amount() || !k.campaignId.equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This Idempotency-Key was used for a different contribution");
            }
            if (!"PENDING".equals(k.status)) return k;
        }
        Campaign c = load(id);
        if (!c.reservations.contains(cid)) {
            // Reserves room under the target atomically, so two sponsors cannot overfund the campaign together.
            long reserved = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("LIVE")
                            .and("reservations").ne(cid).and("raised").lte(c.target - req.amount())),
                    new Update().inc("raised", req.amount()).push("reservations", cid), Campaign.class).getModifiedCount();
            if (reserved != 1 && !load(id).reservations.contains(cid)) {
                finish(cid, "FAILED");
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This campaign is closed or the amount is more than it still needs");
            }
        }
        try {
            services.ledger("contribute", Map.of("key", "contribution:" + cid, "campaignId", id, "userId", k.sponsorId, "amount", k.amount));
        } catch (ResponseStatusException e) {
            int code = e.getStatusCode().value();
            if (code == 410) {
                contributions.abandoned(k);
                throw e;
            }
            if (code != 422) throw e;
            // Refused now, but an earlier attempt with this key may still be on its way. Close the key before giving up.
            boolean applied;
            try {
                applied = contributions.settle(k);
            } catch (RuntimeException unknown) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Wallet did not answer. Retry with the same Idempotency-Key");
            }
            if (!applied) throw e;
        }
        contributions.completed(k);
        k.status = "DONE";
        return k;
    }

    @PostMapping("/api/v1/campaigns/{id}/milestones/{index}/evidence")
    public Campaign evidence(Principal me, @PathVariable String id, @PathVariable int index, @Valid @RequestBody Evidence req) {
        Campaign c = load(id);
        if (!c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign");
        if (index < 0 || index >= c.milestones.size()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such milestone");
        for (int i = 0; i < index; i++) {
            if (!"RELEASED".equals(c.milestones.get(i).status)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Finish the earlier milestones first");
        }
        String p = "milestones." + index;
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("FUNDED").and(p + ".status").is("LOCKED")),
                new Update().set(p + ".status", "IN_REVIEW").set(p + ".evidence", req.evidence()), Campaign.class).getModifiedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "This milestone is not open for evidence");
        return load(id);
    }

    @GetMapping("/api/v1/admin/campaigns")
    public List<Campaign> queue(@RequestParam(defaultValue = "UNDER_REVIEW") String status) {
        return mongo.find(Query.query(Criteria.where("status").is(status)).limit(200), Campaign.class);
    }

    @PostMapping("/api/v1/admin/campaigns/{id}/decision")
    public Campaign decide(Principal me, @PathVariable String id, @RequestBody Decision d) {
        notOwn(me, load(id));
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("UNDER_REVIEW")),
                Update.update("status", d.approve() ? "LIVE" : "REJECTED"), Campaign.class).getModifiedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Campaign is not under review");
        return load(id);
    }

    @PostMapping("/api/v1/admin/campaigns/{id}/milestones/{index}/release")
    public Campaign release(Principal me, @PathVariable String id, @PathVariable int index) {
        Campaign c = load(id);
        notOwn(me, c);
        if (index < 0 || index >= c.milestones.size()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such milestone");
        String p = "milestones." + index + ".status";
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is("FUNDED").and(p).in("IN_REVIEW", "RELEASING")),
                Update.update(p, "RELEASING"), Campaign.class).getMatchedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "This milestone is not awaiting release");
        // Debt money never goes to the applicant. It goes to a creditor account that an admin pays out.
        String to = "DEBT".equals(c.type) ? "creditor:" + id : "user:" + c.ownerId;
        services.ledger("release", Map.of("key", "release:" + id + ":" + index, "campaignId", id,
                "destination", to, "amount", c.milestones.get(index).amount));
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), Update.update(p, "RELEASED"), Campaign.class);
        Campaign after = load(id);
        if (after.milestones.stream().allMatch(m -> "RELEASED".equals(m.status))) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), Update.update("status", "COMPLETED"), Campaign.class);
        }
        return load(id);
    }

    /** Cancels a campaign that has released nothing and returns every contribution. Safe to run again. */
    @PostMapping("/api/v1/admin/campaigns/{id}/refund")
    public Campaign refund(@PathVariable String id) {
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").in("LIVE", "FUNDED", "REFUNDING")
                        .and("milestones.status").nin("RELEASING", "RELEASED")),
                Update.update("status", "REFUNDING"), Campaign.class).getMatchedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a campaign with no released milestones can be refunded");
        if (mongo.exists(Query.query(Criteria.where("campaignId").is(id).and("status").is("PENDING")), Contribution.class)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Some contributions are still pending. Resolve them, then run the refund again");
        }
        for (Contribution k : mongo.find(Query.query(Criteria.where("campaignId").is(id).and("status").is("DONE")), Contribution.class)) {
            services.ledger("refund", Map.of("key", "refund:" + k.id, "campaignId", id, "userId", k.sponsorId, "amount", k.amount));
            finish(k.id, "REFUNDED");
        }
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), Update.update("status", "REFUNDED"), Campaign.class);
        return load(id);
    }

    private Campaign load(String id) {
        Campaign c = mongo.findById(id, Campaign.class);
        if (c == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found");
        return c;
    }

    private void finish(String contributionId, String status) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(contributionId)), Update.update("status", status), Contribution.class);
    }

    private void notOwn(Principal me, Campaign c) {
        if (c.ownerId.equals(me.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot review your own campaign");
    }
}
