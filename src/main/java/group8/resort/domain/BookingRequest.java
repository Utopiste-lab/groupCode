package group8.resort.domain;
import java.util.List;
public record BookingRequest(long roomId, StayDates dates, String guestName, int guestCount, String contactEmail,
                             String specialRequest, int roomQuantity, List<String> guestNames, String contactPhone) {
    public BookingRequest(long roomId, StayDates dates, String guestName, int guestCount, String contactEmail, String specialRequest) {
        this(roomId, dates, guestName, guestCount, contactEmail, specialRequest, 1,
            guestName == null ? List.of() : List.of(guestName), null);
    }
}
