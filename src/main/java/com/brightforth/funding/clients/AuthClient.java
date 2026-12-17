package com.brightforth.funding.clients;

import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/internal/users")
public interface AuthClient {
    @GetExchange("/{id}")
    Map<String, Object> user(@PathVariable("id") String id);
}
