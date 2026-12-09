package group8.resort.domain;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
public record Booking(int id, long customerId, long roomId, StayDates dates, String guestName, int guestCount,
                      String contactEmail, BigDecimal quotedTotal, Instant holdUntil, BookingStatus status,
                      String roomNumber, RoomType roomType, BigDecimal nightlyRate,
                      int roomQuantity, String contactPhone, List<String> guestNames) {
    public String displayName() {
        return switch (roomType) {
            case STANDARD -> "Standard Room";
            case FAMILY -> "Double Room";
            case DELUXE -> "Suite";
            case THEMED -> "Room " + roomNumber;
        };
    }
    public Booking(int id, long customerId, long roomId, StayDates dates, String guestName, int guestCount,
                   String contactEmail, BigDecimal quotedTotal, Instant holdUntil, BookingStatus status,
                   String roomNumber, RoomType roomType, BigDecimal nightlyRate) {
        this(id, customerId, roomId, dates, guestName, guestCount, contactEmail, quotedTotal, holdUntil, status,
             roomNumber, roomType, nightlyRate, 1, null, List.of(guestName));
    }
}
