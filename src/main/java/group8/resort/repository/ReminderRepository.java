package group8.resort.repository;

import group8.resort.domain.*;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;

@Repository
public class ReminderRepository extends JdbcRepository {
    private static final RowMapper<ReminderLog> LOG = (r,n) -> new ReminderLog(
        r.getInt("booking_id"), ReminderState.valueOf(r.getString("state")), r.getInt("attempt_count"), r.getString("lease_token"));

    public ReminderRepository(JdbcTemplate sql) { super(sql); }

    public List<ReminderLog> findDueRetries(Instant now) {
        return sql.query("SELECT * FROM reminder_log WHERE state='RETRY_WAIT' AND next_attempt_at<=?", LOG, utc(now));
    }

    public List<ReminderLog> findExpiredLeases(Instant now) {
        return sql.query("SELECT * FROM reminder_log WHERE state='SENDING' AND lease_until<=?", LOG, utc(now));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<ReminderLog> createIfAbsentAndClaim(int bookingId, String token, Instant leaseUntil, Instant now) {
        sql.update("""
            INSERT INTO reminder_log(booking_id,state,attempt_count) VALUES(?,'READY',0)
            ON DUPLICATE KEY UPDATE id=id
            """, bookingId);
        int updated = sql.update("""
            UPDATE reminder_log SET state='SENDING',attempt_count=attempt_count+1,
                lease_token=?,lease_until=?,next_attempt_at=NULL
            WHERE booking_id=? AND attempt_count<4 AND
                (state='READY' OR (state='RETRY_WAIT' AND next_attempt_at<=?))
            """, token, utc(leaseUntil), bookingId, utc(now));
        return updated == 1
            ? one("SELECT * FROM reminder_log WHERE booking_id=?", LOG, bookingId)
            : Optional.empty();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireAmbiguousLease(int bookingId, String observedToken, Instant now) {
        return sql.update("""
            UPDATE reminder_log SET state='DELIVERY_UNKNOWN',lease_token=NULL,lease_until=NULL,
                 last_error='Expired dispatch lease. SMTP outcome unknown. Review required.'
            WHERE booking_id=? AND state='SENDING' AND lease_token=? AND lease_until<=?
            """, bookingId, observedToken, utc(now)) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markSent(int bookingId, String token, Instant sentAt) {
        return sql.update("""
            UPDATE reminder_log SET state='SENT',sent_at=?,lease_token=NULL,lease_until=NULL,last_error=NULL
            WHERE booking_id=? AND state='SENDING' AND lease_token=?
            """, utc(sentAt), bookingId, token) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean recordFailureAndScheduleRetry(int bookingId, String token, String error, Instant nextAttemptAt) {
        return sql.update("""
            UPDATE reminder_log SET state='RETRY_WAIT',last_error=?,next_attempt_at=?,lease_token=NULL,lease_until=NULL
            WHERE booking_id=? AND state='SENDING' AND lease_token=? AND attempt_count<4
            """, error, utc(nextAttemptAt), bookingId, token) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markDeliveryUnknown(int bookingId, String token, String error) {
        return sql.update("""
            UPDATE reminder_log SET state='DELIVERY_UNKNOWN',last_error=?,lease_token=NULL,lease_until=NULL
            WHERE booking_id=? AND state='SENDING' AND lease_token=?
            """, error, bookingId, token) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markFailed(int bookingId, String token, String error) {
        return sql.update("""
            UPDATE reminder_log SET state='FAILED',last_error=?,lease_token=NULL,lease_until=NULL
            WHERE booking_id=? AND state='SENDING' AND lease_token=?
            """, error, bookingId, token) == 1;
    }
}
