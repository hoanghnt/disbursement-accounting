package com.example.disbursement.infrastructure.seed;

import com.example.disbursement.domain.model.ContractStatus;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.Money;
import com.example.disbursement.domain.repository.DisbursementRepository;
import com.example.disbursement.domain.repository.LoanContractRepository;
import com.example.disbursement.domain.service.DisbursementValidator;
import com.example.disbursement.domain.service.ReceivingAccountLookup;
import com.example.disbursement.infrastructure.ledger.LedgerProperties;
import com.example.disbursement.infrastructure.memory.InMemoryDisbursementRepository;
import com.example.disbursement.infrastructure.memory.InMemoryLoanContractRepository;
import java.time.Clock;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Seed data and bean wiring for disbursement-service.
 *
 * <p>Contracts are seed data: this system neither creates nor approves them — that belongs to the
 * loan origination module.
 */
@Configuration
@EnableConfigurationProperties(LedgerProperties.class)
public class SeedDataLoader {

    /**
     * Seed contracts per contract doc 03 §2.10 — enough to demo the happy path and both error paths
     * without editing data mid-presentation.
     */
    private static final List<Supplier<LoanContract>> SEED_CONTRACTS = List.of(
            () -> new LoanContract("KU-2026-0007", "Nguyễn Văn A", "4211-0001",
                    Money.vnd(150_000_000L), ContractStatus.APPROVED, false),
            () -> new LoanContract("KU-2026-0008", "Trần Thị B", "4211-0002",
                    Money.vnd(500_000_000L), ContractStatus.APPROVED, false),
            () -> new LoanContract("KU-2026-0009", "Lê Văn C", "4211-0003",
                    Money.vnd(80_000_000L), ContractStatus.DRAFT, false),
            () -> new LoanContract("KU-2026-0010", "Nguyễn Văn A", "4211-0001",
                    Money.vnd(200_000_000L), ContractStatus.CLOSED, false));

    /** Contracts are mutable, so build fresh instances per start rather than sharing constants. */
    public static List<LoanContract> seedContracts() {
        return SEED_CONTRACTS.stream().map(Supplier::get).toList();
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public LoanContractRepository loanContractRepository() {
        return new InMemoryLoanContractRepository(seedContracts());
    }

    @Bean
    public DisbursementRepository disbursementRepository() {
        return new InMemoryDisbursementRepository();
    }

    @Bean
    public DisbursementValidator disbursementValidator(LoanContractRepository contractRepository,
                                                       ReceivingAccountLookup accountLookup) {
        return new DisbursementValidator(contractRepository, accountLookup);
    }

    /**
     * Timeouts are deliberately short (2s connect, 3s read by default): a demo has to show the
     * POSTING hold within seconds, not after the tens of seconds a library default would take.
     */
    @Bean
    public RestClient ledgerRestClient(LedgerProperties properties) {
        HttpClientSettings settings = HttpClientSettings.defaults()
                .withTimeouts(properties.connectTimeout(), properties.readTimeout());

        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .build();
    }
}
