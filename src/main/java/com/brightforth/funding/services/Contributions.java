package com.brightforth.funding.services;

import com.brightforth.funding.clients.Services;
import com.brightforth.funding.models.Campaign;
import com.brightforth.funding.models.Contribution;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Moves a contribution out of PENDING. Every step is conditional or idempotent, so the sponsor's own request, the
 * scheduled job, an admin and a second instance of this service can all work on the same contribution safely.
 */
@Service
public class Contributions {
    private static final Logger log = LoggerFactory.getLogger(Contributions.class);
    private static final String PENDING = "PENDING";

    private final MongoTemplate mongo;
    private final Services services;
    private final Duration after;

    public Contributions(MongoTemplate mongo, Services services,
                         @Value("${funding.reconcile.after-seconds}") long afterSeconds) {
        this.mongo = mongo;
        this.services = services;
        this.after = Duration.ofSeconds(afterSeconds);
    }

    /** The wallet took the money. */
    public void completed(Contribution k) {
        finish(k.id, "DONE");
        markFundedIfComplete(k.campaignId);
    }

    /** The money was not taken and never will be. Gives the reserved room back to the campaign. */
    public void abandoned(Contribution k) {
        // Room first, status second: if we stop between the two, the contribution is still PENDING and is picked up again.
        mongo.updateFirst(Query.query(Criteria.where("_id").is(k.campaignId).and("reservations").is(k.id)),
                new Update().inc("raised", -k.amount).pull("reservations", k.id), Campaign.class);
        finish(k.id, "FAILED");
    }

    /**
     * Settles a contribution with the wallet and records the answer. Returns true if the money was taken. Throws if the
     * wallet cannot be asked right now; the contribution then stays PENDING.
     */
    public boolean settle(Contribution k) {
        boolean applied;
        try {
            applied = services.settle("contribution:" + k.id);
        } catch (RuntimeException e) {
            int attempts = k.attempts + 1;
            long wait = Math.min(3600, 30L << Math.min(attempts, 7));
            mongo.updateFirst(Query.query(Criteria.where("_id").is(k.id).and("status").is(PENDING)),
                    new Update().set("attempts", attempts).set("lastError", describe(e))
                            .set("nextCheckAt", Instant.now().plusSeconds(wait)), Contribution.class);
            throw e;
        }
        if (applied) completed(k);
        else abandoned(k);
        return applied;
    }

    /** Contributions that have been PENDING for longer than any healthy request takes. */
    public List<Contribution> stuck() {
        Query q = Query.query(overdue()).with(Sort.by(Sort.Direction.ASC, "createdAt")).limit(200);
        return mongo.find(q, Contribution.class);
    }

    @Scheduled(fixedDelayString = "${funding.reconcile.every-seconds}", initialDelayString = "${funding.reconcile.every-seconds}",
               timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public void reconcile() {
        Criteria due = new Criteria().andOperator(overdue(),
                new Criteria().orOperator(Criteria.where("nextCheckAt").is(null), Criteria.where("nextCheckAt").lte(Instant.now())));
        for (Contribution k : mongo.find(Query.query(due).limit(50), Contribution.class)) {
            try {
                boolean applied = settle(k);
                log.info("Reconciled contribution {}: {}", k.id, applied ? "DONE" : "FAILED");
            } catch (RuntimeException e) {
                log.warn("Could not reconcile contribution {}: {}", k.id, describe(e));
            }
        }
        // A campaign whose last contribution was recorded just before a crash can be fully raised and still LIVE.
        Query full = new BasicQuery(new org.bson.Document("status", "LIVE")
                .append("$expr", new org.bson.Document("$eq", List.of("$raised", "$target"))));
        for (Campaign c : mongo.find(full.limit(50), Campaign.class)) markFundedIfComplete(c.id);
    }

    private Criteria overdue() {
        return new Criteria().andOperator(Criteria.where("status").is(PENDING),
                new Criteria().orOperator(Criteria.where("createdAt").is(null), Criteria.where("createdAt").lte(Instant.now().minus(after))));
    }

    private void markFundedIfComplete(String campaignId) {
        Campaign c = mongo.findById(campaignId, Campaign.class);
        if (c == null || c.raised != c.target) return;
        if (mongo.exists(Query.query(Criteria.where("campaignId").is(campaignId).and("status").is(PENDING)), Contribution.class)) return;
        mongo.updateFirst(Query.query(Criteria.where("_id").is(campaignId).and("status").is("LIVE").and("raised").is(c.target)),
                Update.update("status", "FUNDED"), Campaign.class);
    }

    private void finish(String id, String status) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("status").is(PENDING)),
                new Update().set("status", status).unset("lastError").unset("nextCheckAt"), Contribution.class);
    }

    private static String describe(RuntimeException e) {
        // Shown to staff and stored on the contribution, so no internal addresses or response bodies.
        if (e instanceof RestClientResponseException r) return "The wallet answered " + r.getStatusCode().value();
        if (e instanceof ResourceAccessException) return "The wallet could not be reached or did not answer in time";
        return e.getClass().getSimpleName();
    }
}
