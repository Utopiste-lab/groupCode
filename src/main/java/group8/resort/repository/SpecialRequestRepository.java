package group8.resort.repository;

import group8.resort.domain.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class SpecialRequestRepository extends JdbcRepository {
    private static final RowMapper<SpecialRequest> REQUEST = (r,n) -> new SpecialRequest(
        r.getLong("id"), r.getInt("booking_id"), r.getString("text"), RequestStatus.valueOf(r.getString("status")));

    public SpecialRequestRepository(JdbcTemplate sql) { super(sql); }

    public Optional<SpecialRequest> findByBooking(int id) {
        return one("SELECT * FROM special_request WHERE booking_id=?", REQUEST, id);
    }

    public List<SpecialRequest> findAll() {
        return sql.query("SELECT * FROM special_request ORDER BY id DESC", REQUEST);
    }

    public SpecialRequest saveRequest(int booking, String text, RequestStatus status) {
        long id = insert("INSERT INTO special_request(booking_id,text,status) VALUES(?,?,?)", booking,text,status.name());
        return new SpecialRequest(id,booking,text,status);
    }

    public SpecialRequest updateStatus(long id, RequestStatus status) {
        sql.update("UPDATE special_request SET status=? WHERE id=?", status.name(), id);
        return one("SELECT * FROM special_request WHERE id=?", REQUEST, id).orElseThrow();
    }
}
