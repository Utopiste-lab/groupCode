package group8.resort.integration.payment;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

@Component
public class PaymentWiring {
    private final BookingAmountLookup lookup;
    private final PaymentSimulator simulator;

    public PaymentWiring(BookingAmountLookup lookup, PaymentSimulator simulator) {
        this.lookup = lookup;
        this.simulator = simulator;
    }

    @PostConstruct
    void initialize() {
        PaymentDependencies.initialize(lookup, simulator);
    }

    @PreDestroy
    void close() {
        PaymentDependencies.clear(lookup);
    }
}
