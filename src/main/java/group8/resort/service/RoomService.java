package group8.resort.service;

import group8.resort.domain.*;
import group8.resort.repository.*;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RoomService {
    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final MembershipRepository memberships;
    private final Clock clock;

    public RoomService(RoomRepository rooms, BookingRepository bookings, MembershipRepository memberships, Clock clock) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.memberships = memberships;
        this.clock = clock;
    }

    public RoomList search(SearchCriteria criteria) {
        Rules.dates(criteria.dates(), clock);
        Rules.require(criteria.guestCount() > 0, "Guest count must be positive.");
        return rooms.findAvailable(criteria, clock.instant());
    }

    public List<Room> withAmenities(List<Room> available, java.util.Set<Amenity> selected) {
        Amenity.validate(selected);
        if (selected.isEmpty()) return available;
        var ids = rooms.matchingAmenities(selected);
        return available.stream().filter(room -> ids.contains(room.id())).toList();
    }

    public List<Room> catalogue() { return rooms.catalogue(); }

    public Room activeRoom(long id) {
        return rooms.findById(id).filter(room -> !room.deleted()).orElseThrow();
    }

    public int availableCount(long id, StayDates dates) {
        Rules.dates(dates, clock);
        Room room = activeRoom(id);
        return room.status() == RoomStatus.AVAILABLE ? bookings.remainingInventory(room, dates, clock.instant(), null) : 0;
    }

    public RoomDetails details(long id, StayDates dates, Principal customer) {
        return details(id, dates, customer, 1);
    }

    public RoomDetails details(long id, StayDates dates, Principal customer, int guests) {
        Room room = activeRoom(id);
        Rules.require(guests > 0, "Guest count must be positive.");
        Rules.dates(dates, clock);
        String availability = room.status().name();
        if (room.status() == RoomStatus.AVAILABLE && bookings.remainingInventory(room, dates, clock.instant(), null) == 0
            && bookings.occupied(id, dates.checkIn())) {
            availability = "OCCUPIED";
        } else if (room.status() == RoomStatus.AVAILABLE
                && (!room.isBookable(guests) || bookings.remainingInventory(room, dates, clock.instant(), null) == 0)) {
            availability = "UNAVAILABLE";
        }
        MembershipDetails membership = customer != null && "CUSTOMER".equals(customer.role())
            ? memberships.details(customer.id()) : new MembershipDetails(false, null);
        return new RoomDetails(room, dates, availability, membership.active() ? Rules.charge(room.nightlyRate(), membership.discountFactor()) : null);
    }
}
