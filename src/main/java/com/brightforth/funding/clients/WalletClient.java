package com.brightforth.funding.clients;

import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/** Ledger operations: contribute, release and refund. Each body carries its own idempotency key. */
@HttpExchange("/internal/ledger")
public interface WalletClient {
    @PostExchange(url = "/{action}", contentType = "application/json")
    void move(@PathVariable("action") String action, @RequestBody Map<String, Object> body);
}
