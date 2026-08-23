package com.example.disbursement.infrastructure.ledger;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection settings for ledger-service.
 *
 * @param connectTimeout deliberately short: a demo has to show the POSTING hold within seconds,
 *                       not after the tens of seconds a library default would take
 */
@ConfigurationProperties(prefix = "ledger")
public record LedgerProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {

    public LedgerProperties {
        baseUrl = baseUrl == null ? "http://localhost:8082" : baseUrl;
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(3) : readTimeout;
    }
}
