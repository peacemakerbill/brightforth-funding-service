package com.brightforth.funding.controllers;

import com.brightforth.funding.models.Campaign;
import com.brightforth.funding.models.Contribution;
import com.brightforth.funding.services.Contributions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** For finance staff: contributions the scheduled job has not been able to settle yet. */
@RestController
@RequestMapping("/api/v1/admin/contributions")
public class StuckContributionsController {
    public record Stuck(String id, String campaignId, String campaignTitle, String sponsorId, long amount,
                        Instant createdAt, int attempts, String lastError) {}
    public record Resolve(@NotBlank String id) {}
    public record Resolved(String status) {}

    private final MongoTemplate mongo;
    private final Contributions contributions;

    public StuckContributionsController(MongoTemplate mongo, Contributions contributions) {
        this.mongo = mongo;
        this.contributions = contributions;
    }

    @GetMapping("/stuck")
    public List<Stuck> stuck() {
        return contributions.stuck().stream().map(k -> {
            Campaign c = mongo.findById(k.campaignId, Campaign.class);
            return new Stuck(k.id, k.campaignId, c == null ? null : c.title, k.sponsorId, k.amount, k.createdAt, k.attempts, k.lastError);
        }).toList();
    }

    /** Asks the wallet now, without waiting for the job. Staff cannot choose the outcome; the wallet's answer decides it. */
    @PostMapping("/resolve")
    public Resolved resolve(@Valid @RequestBody Resolve req) {
        Contribution k = mongo.findById(req.id(), Contribution.class);
        if (k == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contribution not found");
        if (!"PENDING".equals(k.status)) return new Resolved(k.status);
        try {
            contributions.settle(k);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The wallet did not answer. Try again in a few minutes");
        }
        return new Resolved(mongo.findById(req.id(), Contribution.class).status);
    }
}
