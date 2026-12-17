package com.brightforth.funding.clients;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class Services {
    private final String authUrl, walletUrl, key;
    private final RestClient http = RestClient.create();

    public Services(@Value("${services.auth-url}") String authUrl, @Value("${services.wallet-url}") String walletUrl,
                    @Value("${internal.api-key}") String key) {
        this.authUrl = authUrl; this.walletUrl = walletUrl; this.key = key;
    }

    public void requireVerified(String userId) {
        Map<?, ?> u;
        try {
            u = http.get().uri(authUrl + "/internal/users/{id}", userId).header("X-Internal-Api-Key", key)
                    .retrieve().body(Map.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check your verification, try again");
        }
        if (u == null || !"VERIFIED".equals(u.get("kycStatus"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Verify your identity first");
        }
    }

    /**
     * Calls a ledger endpoint. A 422 means the wallet definitely refused. Anything else that goes wrong is
     * unknown, and the caller must retry with the same key and never assume the money did not move.
     */
    public void ledger(String action, Map<String, Object> body) {
        try {
            http.post().uri(walletUrl + "/internal/ledger/" + action).header("X-Internal-Api-Key", key)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 422) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Insufficient balance");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Wallet rejected the request");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Wallet did not answer. Retry with the same Idempotency-Key");
        }
    }
}
