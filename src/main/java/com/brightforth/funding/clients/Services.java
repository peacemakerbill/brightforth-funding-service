package com.brightforth.funding.clients;

import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class Services {
    private final AuthClient auth;
    private final WalletClient wallet;

    public Services(@Value("${services.auth-url}") String authUrl, @Value("${services.wallet-url}") String walletUrl,
                    @Value("${internal.api-key}") String key) {
        this.auth = HttpClients.internal(AuthClient.class, authUrl, key, Duration.ofSeconds(5));
        this.wallet = HttpClients.internal(WalletClient.class, walletUrl, key, Duration.ofSeconds(15));
    }

    public void requireVerified(String userId) {
        Map<String, Object> u;
        try {
            u = auth.user(userId);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check your verification, try again");
        }
        if (u == null || !"VERIFIED".equals(u.get("kycStatus"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Verify your identity first");
        }
    }

    /**
     * Asks the wallet whether the posting with this key happened, cancelling it if not. Throws if the wallet cannot
     * give a definite answer, in which case nothing may be assumed.
     */
    public boolean settle(String key) {
        Map<String, Object> answer = wallet.settle(Map.of("key", key));
        if (answer == null || !(answer.get("applied") instanceof Boolean applied)) {
            throw new IllegalStateException("The wallet gave no answer for " + key);
        }
        return applied;
    }

    /**
     * Calls a ledger endpoint. A 422 means the wallet definitely refused. Anything else that goes wrong, including a
     * timeout, is unknown: the caller must retry with the same key and never assume the money did not move.
     */
    public void ledger(String action, Map<String, Object> body) {
        try {
            wallet.move(action, body);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 422) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Insufficient balance");
            if (e.getStatusCode().value() == 410) throw new ResponseStatusException(HttpStatus.GONE, "This payment did not go through and you have not been charged. Please try again");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Wallet rejected the request");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Wallet did not answer. Retry with the same Idempotency-Key");
        }
    }
}
