package com.brightforth.funding.services;

import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** What a campaign document may be. Plain functions, so they can be tested without a database. */
public final class DocumentRules {
    public static final Set<String> KINDS = Set.of("BUSINESS", "CERTIFICATE", "FINANCIAL", "LETTER", "QUOTE", "PROPERTY", "OTHER");
    public static final int MOST_PER_CAMPAIGN = 10;
    public static final int MOST_BYTES = 8 * 1024 * 1024;
    public static final int LONGEST_TITLE = 80;

    private DocumentRules() {}

    /** The kind in upper case. Nothing means OTHER. */
    public static String kind(String given) {
        if (given == null || given.isBlank()) return "OTHER";
        String k = given.trim().toUpperCase(Locale.ROOT);
        if (!KINDS.contains(k)) throw bad("Choose what kind of document this is");
        return k;
    }

    /** A short name the owner and staff will recognise. */
    public static String title(String given) {
        String t = given == null ? "" : given.trim();
        if (t.isEmpty()) throw bad("Give the document a short name, for example Business registration");
        if (t.length() > LONGEST_TITLE) throw bad("The name can be at most " + LONGEST_TITLE + " characters");
        return t;
    }

    /** The type of file from its first bytes, or null when it is not a JPG, PNG or PDF. The name the sender gave is never trusted. */
    public static String sniff(byte[] d) {
        if (d == null || d.length < 8) return null;
        if ((d[0] & 0xff) == 0xff && (d[1] & 0xff) == 0xd8 && (d[2] & 0xff) == 0xff) return "image/jpeg";
        if ((d[0] & 0xff) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F') return "application/pdf";
        return null;
    }

    public static String extension(String type) {
        return switch (type) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> "pdf";
        };
    }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, why);
    }
}
