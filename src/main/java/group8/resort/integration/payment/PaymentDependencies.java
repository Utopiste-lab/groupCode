package group8.resort.integration.payment;

import java.util.Objects;

public final class PaymentDependencies {
    private record Dependencies(BookingAmountLookup lookup, PaymentSimulator simulator) {}

    private static volatile Dependencies dependencies;

    private PaymentDependencies() {}

    public static synchronized void initialize(BookingAmountLookup lookup, PaymentSimulator simulator) {
        if (dependencies != null) {
            throw new IllegalStateException("Payment dependencies already initialized");
        }
        dependencies = new Dependencies(Objects.requireNonNull(lookup), Objects.requireNonNull(simulator));
    }

    private static Dependencies required() {
        Dependencies current = dependencies;
        if (current == null) {
            throw new IllegalStateException("Payment dependencies are unavailable");
        }
        return current;
    }

    public static BookingAmountLookup bookingAmountLookup() { return required().lookup(); }
    public static PaymentSimulator simulator() { return required().simulator(); }

    static synchronized void clear(BookingAmountLookup lookup) {
        if (dependencies != null && dependencies.lookup() == lookup) {
            dependencies = null;
        }
    }
}
