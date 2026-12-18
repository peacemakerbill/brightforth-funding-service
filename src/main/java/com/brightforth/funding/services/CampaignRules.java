package com.brightforth.funding.services;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** What a campaign may contain and how the browse list is ordered. Plain functions, so they can be tested without a database. */
public final class CampaignRules {
    public static final Set<String> CATEGORIES = Set.of("EDUCATION", "HEALTH", "BUSINESS", "COMMUNITY", "EMERGENCY", "FAMILY", "OTHER");
    public static final int MOST_PICTURES = 6;
    private static final Pattern PICTURE_ID = Pattern.compile("[a-f0-9]{32}");
    private static final Duration LEAST = Duration.ofDays(1);
    private static final Duration MOST = Duration.ofDays(365);

    private CampaignRules() {}

    /** The category in upper case. Nothing means OTHER. */
    public static String category(String given) {
        if (given == null || given.isBlank()) return "OTHER";
        String c = given.trim().toUpperCase(java.util.Locale.ROOT);
        if (!CATEGORIES.contains(c)) throw bad("Choose one of: " + String.join(", ", CATEGORIES.stream().sorted().toList()));
        return c;
    }

    /** Up to six picture ids from the media endpoint, each once and in the order given. */
    public static List<String> pictures(List<String> given) {
        if (given == null || given.isEmpty()) return List.of();
        List<String> clean = List.copyOf(new LinkedHashSet<>(given));
        if (clean.size() > MOST_PICTURES) throw bad("A campaign can have up to " + MOST_PICTURES + " pictures");
        for (String id : clean) {
            if (id == null || !PICTURE_ID.matcher(id).matches()) throw bad("One of the pictures is not valid. Upload it again");
        }
        return clean;
    }

    /** Nothing means no deadline. Otherwise at least a day from now and at most a year. */
    public static Instant deadline(Instant given, Instant now) {
        if (given == null) return null;
        if (given.isBefore(now.plus(LEAST))) throw bad("The deadline must be at least a day from now");
        if (given.isAfter(now.plus(MOST))) throw bad("The deadline can be at most a year from now");
        return given;
    }

    public static boolean ended(Instant deadline, Instant now) {
        return deadline != null && now.isAfter(deadline);
    }

    /** Whole days until the deadline, rounded up. Null with no deadline, 0 when it has passed. */
    public static Long daysLeft(Instant deadline, Instant now) {
        if (deadline == null) return null;
        if (!deadline.isAfter(now)) return 0L;
        long seconds = Duration.between(now, deadline).getSeconds();
        return (seconds + 86_399) / 86_400;
    }

    /** The order for the browse list: newest, ending (soonest deadline first) or raised (most money first). */
    public static Sort order(String sort) {
        if ("ending".equals(sort)) return Sort.by(Sort.Direction.ASC, "deadline");
        if ("raised".equals(sort)) return Sort.by(Sort.Direction.DESC, "raised");
        return Sort.by(Sort.Direction.DESC, "createdAt");
    }

    /** A regular expression that matches the typed words literally, so a search for "a.b" does not match "axb". */
    public static String literal(String typed) {
        return Pattern.quote(typed.trim());
    }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, why);
    }
}
