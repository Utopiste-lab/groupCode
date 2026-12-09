package group8.resort.repository;

import group8.resort.domain.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class BookingRepository extends JdbcRepository {
    static final String ACTIVE = """
        (b.status='CONFIRMED' OR (b.status='PENDING_PAYMENT' AND b.hold_until>?))
        """;
    private static final RowMapper<Booking> BOOKING = (r,n) -> new Booking(
        r.getInt("booking_id"), r.getLong("customer_id"), r.getLong("room_id"),
        new StayDates(r.getObject("check_in", LocalDate.class), r.getObject("check_out", LocalDate.class)),
        r.getString("guest_name"), r.getInt("guest_count"), r.getString("contact_email"), r.getBigDecimal("quoted_total"),
        instant(r,"hold_until"), BookingStatus.valueOf(r.getString("status")), r.getString("room_number_snapshot"),
        RoomType.valueOf(r.getString("room_type_snapshot")), r.getBigDecimal("rate_snapshot"), r.getInt("room_quantity"), r.getString("contact_phone"),
        readNames(r.getString("guest_names"), r.getString("guest_name")));

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private static List<String> readNames(String json, String fallback) {
        if (json == null) return List.of(fallback);
        try { return JSON.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {}); }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException(error); }
    }
    private static String writeNames(List<String> names) {
        try { return JSON.writeValueAsString(names); }
        catch (com.fasterxml.jackson.core.JsonProcessingException error) { throw new IllegalStateException(error); }
    }
    public int remainingInventory(Room room, StayDates dates, Instant now, Integer exclude) {
        return remainingInventory(room.id(), room.inventoryTotal(), dates, now, exclude);
    }
    private int remainingInventory(long roomId, int total, StayDates dates, Instant now, Integer exclude) {
        var events = new TreeMap<LocalDate,Integer>();
        for (Booking held : findOverlaps(roomId, dates, now, exclude)) {
            LocalDate start = held.dates().checkIn().isBefore(dates.checkIn()) ? dates.checkIn() : held.dates().checkIn();
            LocalDate end = held.dates().checkOut().isAfter(dates.checkOut()) ? dates.checkOut() : held.dates().checkOut();
            events.merge(start, held.roomQuantity(), Integer::sum);
            events.merge(end, -held.roomQuantity(), Integer::sum);
        }
        int used=0, peak=0;
        for (int delta : events.values()) { used+=delta; peak=Math.max(peak,used); }
        return Math.max(0,total-peak);
    }
    public int committedInventory(long roomId, Instant now) {
        var events = new TreeMap<LocalDate,Integer>();
        for (Booking held : findConflicts(roomId, now)) {
            events.merge(held.dates().checkIn(), held.roomQuantity(), Integer::sum);
            events.merge(held.dates().checkOut(), -held.roomQuantity(), Integer::sum);
        }
        int used=0, peak=0;
        for (int delta : events.values()) { used+=delta; peak=Math.max(peak,used); }
        return peak;
    }

    public BookingRepository(JdbcTemplate sql) { super(sql); }

    public Optional<Booking> findById(int id) {
        return one("SELECT * FROM booking WHERE booking_id=?", BOOKING, id);
    }

    public Optional<Booking> findByIdAndCustomerId(int id, long customer) {
        return one("SELECT * FROM booking WHERE booking_id=? AND customer_id=?", BOOKING, id, customer);
    }

    public Optional<Booking> lockOwnedBooking(int id, long customer) {
        return one("SELECT * FROM booking WHERE booking_id=? AND customer_id=? FOR UPDATE", BOOKING, id, customer);
    }

    public Optional<Long> findRoomIdByBookingAndCustomer(int id, long customer) {
        return one("SELECT room_id FROM booking WHERE booking_id=? AND customer_id=?",
            (r,n) -> r.getLong(1), id, customer);
    }

    public Optional<BigDecimal> findQuotedTotalById(int id) {
        return one("SELECT quoted_total FROM booking WHERE booking_id=?", (r,n) -> r.getBigDecimal(1), id);
    }

    public List<Booking> history(long customer) {
        return sql.query("SELECT * FROM booking WHERE customer_id=? ORDER BY booking_id DESC", BOOKING, customer);
    }

    public List<Booking> findOverlaps(long room, StayDates dates, Instant now, Integer exclude) {
        return sql.query("""
            SELECT b.* FROM booking b WHERE b.room_id=? AND b.check_in<? AND b.check_out>?
            AND (? IS NULL OR b.booking_id<>?) AND
            """ + ACTIVE, BOOKING, room, dates.checkOut(), dates.checkIn(), exclude, exclude, utc(now));
    }

    public List<Booking> findConflicts(long room, Instant now) {
        LocalDate today = now.atZone(group8.resort.ResortApplication.BUSINESS_ZONE).toLocalDate();
        return sql.query("""
            SELECT b.* FROM booking b WHERE b.room_id=? AND
             ((b.status='CONFIRMED' AND b.check_out>?) OR (b.status='PENDING_PAYMENT' AND b.hold_until>?))
            """, BOOKING, room, today, utc(now));
    }

    public boolean occupied(long room, LocalDate date) {
        return one("""
            SELECT 1 FROM booking WHERE room_id=? AND status='CONFIRMED' AND check_in<=? AND check_out>? LIMIT 1
            """, (r,n) -> true, room, date, date).orElse(false);
    }

    public Set<Long> occupiedRooms(LocalDate date) {
        return new HashSet<>(sql.query("""
            SELECT DISTINCT room_id FROM booking WHERE status='CONFIRMED' AND check_in<=? AND check_out>?
            """, (r,n) -> r.getLong(1), date, date));
    }

    public BookingList search(BookingFilter filter) {
        String customer = filter.customer();
        String status = filter.status() == null ? null : filter.status().name();
        return new BookingList(sql.query("""
            SELECT b.*, c.name AS customer_name, c.email AS customer_email
            FROM booking b JOIN customer c ON c.customer_id=b.customer_id
            WHERE (? IS NULL OR b.booking_id=?)
              AND (? IS NULL OR c.email=? OR LOCATE(?,c.name)>0)
              AND (? IS NULL OR (b.check_in<=? AND b.check_out>?))
              AND (? IS NULL OR b.status=?)
            ORDER BY b.booking_id DESC
            """, (r,n) -> new BookingSummary(BOOKING.mapRow(r,n), r.getString("customer_name"),
            r.getString("customer_email")), filter.bookingId(), filter.bookingId(), customer, customer, customer,
            filter.date(), filter.date(), filter.date(), status, status));
    }

    public Booking save(Booking booking) {
        int id = Math.toIntExact(insert("""
            INSERT INTO booking(customer_id,room_id,check_in,check_out,guest_name,guest_count,contact_email,
             quoted_total,hold_until,status,room_number_snapshot,room_type_snapshot,rate_snapshot,room_quantity,contact_phone,guest_names)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, booking.customerId(), booking.roomId(), booking.dates().checkIn(), booking.dates().checkOut(),
            booking.guestName(), booking.guestCount(), booking.contactEmail(), booking.quotedTotal(),
            utc(booking.holdUntil()), booking.status().name(), booking.roomNumber(),
            booking.roomType().name(), booking.nightlyRate(), booking.roomQuantity(), booking.contactPhone(), writeNames(booking.guestNames())));
        return findById(id).orElseThrow();
    }

    public boolean recheckAvailability(int id, Instant now) {
        Booking booking = findById(id).orElseThrow();
        int total = sql.queryForObject("SELECT inventory_total FROM room WHERE room_id=?", Integer.class, booking.roomId());
        return remainingInventory(booking.roomId(), total, booking.dates(), now, id) >= booking.roomQuantity();
    }

    public Booking updatePendingQuote(int id, BigDecimal total) {
        int changed = sql.update("UPDATE booking SET quoted_total=? WHERE booking_id=? AND status='PENDING_PAYMENT'", total, id);
        if (changed != 1) throw new IllegalStateException("Booking can no longer be repriced.");
        return findById(id).orElseThrow();
    }

    public Booking confirm(int id, Instant now) {
        int updated = sql.update("""
            UPDATE booking SET status='CONFIRMED' WHERE booking_id=? AND status='PENDING_PAYMENT' AND hold_until>?
            """, id, utc(now));
        if (updated != 1) {
            throw new IllegalStateException("The booking hold has expired.");
        }
        return findById(id).orElseThrow();
    }

    public int expireDueHolds(Instant now) {
        return sql.update("UPDATE booking SET status='EXPIRED' WHERE status='PENDING_PAYMENT' AND hold_until<=?", utc(now));
    }

    public int completeDueBookings(LocalDate today) {
        return sql.update("UPDATE booking SET status='COMPLETED' WHERE status='CONFIRMED' AND check_out<?", today);
    }

    public List<Booking> findConfirmedCheckingInTomorrow(LocalDate tomorrow) {
        return sql.query("""
            SELECT b.* FROM booking b WHERE b.status='CONFIRMED' AND b.check_in=?
            AND NOT EXISTS (SELECT 1 FROM reminder_log r WHERE r.booking_id=b.booking_id AND r.state<>'READY')
            """, BOOKING, tomorrow);
    }
}
