package group8.resort.repository;

import group8.resort.domain.*;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MembershipRepository extends JdbcRepository {
    public MembershipRepository(JdbcTemplate sql) { super(sql); }

    public Optional<Membership> findByCustomer(long customer) {
        return one("SELECT * FROM membership WHERE customer_id=?", (r,n) -> new Membership(
            r.getLong("membership_id"), customer, r.getBoolean("active"), r.getObject("start_date", LocalDate.class)),
            customer);
    }

    public MembershipDetails details(long customer) {
        var membership = findByCustomer(customer);
        Long paidNights = sql.queryForObject("""
            SELECT COALESCE(SUM(DATEDIFF(b.check_out,b.check_in)),0) FROM booking b
            WHERE b.customer_id=? AND EXISTS (SELECT 1 FROM payment p WHERE p.booking_id=b.booking_id)
            """, Long.class, customer);
        return membership.map(value -> new MembershipDetails(value.active(), value.startDate(), paidNights == null ? 0 : paidNights))
            .orElse(new MembershipDetails(false, null, paidNights == null ? 0 : paidNights));
    }

    public Membership saveMembershipAndPayment(Membership membership, MembershipPaymentRecord payment) {
        long id = insert("INSERT INTO membership(customer_id,active,start_date) VALUES(?,?,?)",
            membership.customerId(), membership.active(), membership.startDate());
        sql.update("INSERT INTO membership_payment_record(membership_id,amount,method,paid_at) VALUES(?,?,?,?)",
            id, payment.amount(), payment.method(), utc(payment.paidAt()));
        return new Membership(id, membership.customerId(), membership.active(), membership.startDate());
    }
}
