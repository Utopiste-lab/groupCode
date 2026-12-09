package group8.resort.repository;

import group8.resort.domain.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class RoomRepository extends JdbcRepository {
    private static final RowMapper<Room> ROOM = (r,n) -> new Room(r.getLong("room_id"),
        r.getString("room_number"), RoomType.valueOf(r.getString("room_type")), r.getBigDecimal("nightly_rate"),
        r.getInt("capacity"), r.getString("facilities"), RoomStatus.valueOf(r.getString("status")), r.getBoolean("deleted"),
        r.getString("theme_name"), r.getString("theme_image"), r.getString("theme_profile"), r.getInt("inventory_total"));

    public RoomRepository(JdbcTemplate sql) { super(sql); }

    public Optional<Room> findById(long id) {
        return one("SELECT * FROM room WHERE room_id=?", ROOM, id);
    }

    public Room lockRoom(long id) {
        return one("SELECT * FROM room WHERE room_id=? FOR UPDATE", ROOM, id).orElseThrow();
    }

    public List<Room> catalogue() {
        return sql.query("SELECT * FROM room WHERE deleted=FALSE ORDER BY room_number", ROOM);
    }

    public RoomList findAvailable(SearchCriteria criteria, Instant now) {
        String type = criteria.type() == null ? null : criteria.type().name();
        return new RoomList(sql.query("""
            WITH RECURSIVE stay_day(day) AS (
              SELECT CAST(? AS DATE)
              UNION ALL SELECT DATE_ADD(day, INTERVAL 1 DAY) FROM stay_day WHERE day < DATE_SUB(?, INTERVAL 1 DAY)
            ), daily_usage AS (
              SELECT b.room_id, d.day, SUM(b.room_quantity) AS used
              FROM booking b JOIN stay_day d ON b.check_in<=d.day AND b.check_out>d.day
              WHERE
            """ + BookingRepository.ACTIVE + """
              GROUP BY b.room_id,d.day
            ), peak AS (SELECT room_id, MAX(used) AS used FROM daily_usage GROUP BY room_id)
            SELECT r.* FROM room r LEFT JOIN peak ON peak.room_id=r.room_id
            WHERE r.deleted=FALSE AND r.status='AVAILABLE' AND r.capacity>=?
              AND (? IS NULL OR r.room_type=?) AND r.inventory_total>COALESCE(peak.used,0)
            ORDER BY r.room_number
            """, ROOM, criteria.dates().checkIn(), criteria.dates().checkOut(), utc(now), criteria.guestCount(), type, type));
    }

    public Room save(Room room) {
        if (room.id() == 0) {
            long id = insert("""
                INSERT INTO room(room_number,room_type,nightly_rate,capacity,facilities,status,theme_name,theme_image,theme_profile,inventory_total)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """, room.number(), room.type().name(), room.nightlyRate(), room.capacity(),
                room.facilities(), room.status().name(), room.themeName(), room.themeImage(), room.themeProfile(), room.inventoryTotal());
            return findById(id).orElseThrow();
        }
        sql.update("""
            UPDATE room SET room_number=?,room_type=?,nightly_rate=?,capacity=?,facilities=?,status=?,
             theme_name=COALESCE(?,theme_name),theme_image=COALESCE(?,theme_image),theme_profile=COALESCE(?,theme_profile),inventory_total=?
            WHERE room_id=? AND deleted=FALSE
            """, room.number(), room.type().name(), room.nightlyRate(), room.capacity(), room.facilities(),
            room.status().name(), room.themeName(), room.themeImage(), room.themeProfile(), room.inventoryTotal(), room.id());
        return findById(room.id()).orElseThrow();
    }

    public java.util.Set<Amenity> amenities(long id) {
        return new java.util.HashSet<>(sql.query("SELECT amenity_code FROM room_amenity WHERE room_id=?",
            (row, index) -> Amenity.valueOf(row.getString(1)), id));
    }

    public java.util.Set<Long> matchingAmenities(java.util.Set<Amenity> selected) {
        var params = new java.util.ArrayList<Object>();
        selected.forEach(item -> params.add(item.name()));
        String placeholders = String.join(",", java.util.Collections.nCopies(selected.size(), "?"));
        params.add(selected.size());
        return new java.util.HashSet<>(sql.queryForList("SELECT room_id FROM room_amenity WHERE amenity_code IN ("
            + placeholders + ") GROUP BY room_id HAVING COUNT(DISTINCT amenity_code)=?", Long.class, params.toArray()));
    }

    public void saveAmenities(long id, java.util.Set<Amenity> selected) {
        sql.update("DELETE FROM room_amenity WHERE room_id=?", id);
        selected.forEach(item -> sql.update("INSERT INTO room_amenity(room_id,amenity_code) VALUES(?,?)", id, item.name()));
    }

    public Room softDelete(Room room) {
        Room deleted = room.softDelete();
        sql.update("UPDATE room SET deleted=TRUE WHERE room_id=?", room.id());
        return deleted;
    }
}
