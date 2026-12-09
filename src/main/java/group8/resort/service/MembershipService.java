package group8.resort.service;

import group8.resort.domain.*;
import group8.resort.integration.payment.PaymentSimulator;
import group8.resort.repository.*;
import java.math.BigDecimal;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipService {
    public static final BigDecimal FEE = new BigDecimal("99.00");
    private final MembershipRepository memberships;
    private final CustomerRepository customers;
    private final PaymentSimulator simulator;
    private final Clock clock;

    public MembershipService(MembershipRepository memberships, CustomerRepository customers,
                             PaymentSimulator simulator, Clock clock) {
        this.memberships = memberships;
        this.customers = customers;
        this.simulator = simulator;
        this.clock = clock;
    }

    public MembershipDetails status(long customer) {
        return memberships.details(customer);
    }

    @Transactional
    public MembershipDetails join(long customer, BigDecimal amount, String method) {
        customers.lockCustomer(customer);
        var existing = memberships.findByCustomer(customer);
        if (existing.isPresent()) {
            return status(customer);
        }
        Rules.require(FEE.compareTo(Rules.money(amount)) == 0, "The membership fee is CNY 99.00.");
        Rules.require("Alipay".equals(method) || "Wechat".equals(method), "Select Alipay or Wechat.");
        Rules.require(simulator.process(method), "The simulated membership payment failed.");
        memberships.saveMembershipAndPayment(new Membership(0, customer, true, Rules.today(clock)),
            new MembershipPaymentRecord(0, FEE, method, clock.instant()));
        return status(customer);
    }

    private static MembershipDetails details(Membership membership) {
        return new MembershipDetails(membership.active(), membership.startDate());
    }
}
