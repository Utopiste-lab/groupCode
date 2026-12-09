package group8.resort.repository;

import group8.resort.domain.PaymentRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository extends JdbcRepository {
    public PaymentRepository(JdbcTemplate sql) { super(sql); }

    public Optional<PaymentRecord> findSuccess(int id) {
        return one("SELECT * FROM payment WHERE booking_id=?", (r,n) -> new PaymentRecord(
            r.getInt("payment_id"), r.getInt("booking_id"), r.getBigDecimal("amount"), r.getString("method"),
            instant(r,"paid_at")), id);
    }

    public PaymentRecord saveSuccess(int id, BigDecimal amount, String method, Instant paidAt) {
        sql.update("INSERT INTO payment(payment_id,booking_id,amount,method,paid_at) VALUES(?,?,?,?,?)",
            id,id,amount,method,utc(paidAt));
        return findSuccess(id).orElseThrow();
    }
}
