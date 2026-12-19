package com.brightforth.funding.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DocumentRulesTest {
    @Test
    void aKindIsUpperCasedAndNothingMeansOther() {
        assertEquals("BUSINESS", DocumentRules.kind(" business "));
        assertEquals("OTHER", DocumentRules.kind(null));
        assertEquals("OTHER", DocumentRules.kind(" "));
        assertThrows(ResponseStatusException.class, () -> DocumentRules.kind("PASSWORDS"));
    }

    @Test
    void aTitleIsTrimmedAndLimited() {
        assertEquals("Business registration", DocumentRules.title("  Business registration "));
        assertThrows(ResponseStatusException.class, () -> DocumentRules.title("  "));
        assertThrows(ResponseStatusException.class, () -> DocumentRules.title(null));
        assertThrows(ResponseStatusException.class, () -> DocumentRules.title("x".repeat(81)));
    }

    @Test
    void theTypeComesFromTheFirstBytesNotFromTheName() {
        assertEquals("application/pdf", DocumentRules.sniff("%PDF-1.7 hello".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("image/png", DocumentRules.sniff(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10}));
        assertEquals("image/jpeg", DocumentRules.sniff(new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0, 0, 0, 0, 0}));
        assertNull(DocumentRules.sniff("<html><script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII)));
        assertNull(DocumentRules.sniff("PK\u0003\u0004 a word file".getBytes(StandardCharsets.ISO_8859_1)));
        assertNull(DocumentRules.sniff(new byte[3]));
        assertNull(DocumentRules.sniff(null));
    }
}
