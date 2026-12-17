package com.brightforth.funding.clients;

import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/** Ledger operations: contribute, release and refund. Each body carries its own idempotency key. */
@HttpExchange("/internal/ledger")
public interface WalletClient {
    /** Answers {"applied": true|false}. When false, the wallet has cancelled the key and will refuse it from now on. */
    @PostExchange(url = "/settle", contentType = "application/json")
    Map<String, Object> settle(@RequestBody Map<String, Object> body);

    @PostExchange(url = "/{action}", contentType = "application/json")
    void move(@PathVariable("action") String action, @RequestBody Map<String, Object> body);
}
