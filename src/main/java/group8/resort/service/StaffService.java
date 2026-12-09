package group8.resort.service;

import group8.resort.domain.*;
import group8.resort.repository.*;
import java.time.*;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@PreAuthorize("hasRole('STAFF')")
public class StaffService {
    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final SpecialRequestRepository requests;
    private final Clock clock;

    public StaffService(RoomRepository rooms, BookingRepository bookings, SpecialRequestRepository requests, Clock clock) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.requests = requests;
        this.clock = clock;
    }

    public List<Room> rooms() { return rooms.catalogue(); }

    public record RoomInventory(int total, int reserved, int available, java.util.List<String> units) {}

    public java.util.Map<Long,RoomInventory> inventory(StayDates dates) {
        Rules.require(dates != null && dates.checkIn() != null && dates.checkOut() != null
            && dates.checkOut().isAfter(dates.checkIn()), "Check-out must be after check-in.");
        var inventory = new java.util.LinkedHashMap<Long,RoomInventory>();
        for (Room room : rooms.catalogue()) {
            int remaining = bookings.remainingInventory(room, dates, clock.instant(), null);
            var units = java.util.stream.IntStream.rangeClosed(1, room.inventoryTotal())
                .mapToObj(index -> room.number() + "-" + index).toList();
            inventory.put(room.id(), new RoomInventory(room.inventoryTotal(), room.inventoryTotal()-remaining,
                room.status() == RoomStatus.AVAILABLE ? remaining : 0, units));
        }
        return inventory;
    }

    public Room room(long id) { return rooms.findById(id).filter(r -> !r.deleted()).orElseThrow(); }

    public java.util.Set<Long> occupiedRooms(LocalDate date) { return bookings.occupiedRooms(date); }

    public Room addRoom(RoomCommand command) {
        Rules.require(command.status() != null, "Select a room status.");
        return save(command, 0, command.status());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Room editRoom(RoomCommand command) {
        Room room = lockActiveRoom(command.roomId());
        Rules.require(command.capacity() > 0, "Capacity must be positive.");
        if (command.capacity() < room.capacity()) {
            checkCapacityConflicts(room.id(), command.capacity());
        }
        return save(command, room.id(), room.status());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteRoom(long id) {
        Room room = lockActiveRoom(id);
        checkConflicts(id);
        rooms.softDelete(room);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Room setRoomStatus(long id, RoomStatus status) {
        Room room = lockActiveRoom(id);
        Rules.require(status != null, "Select a room status.");
        if (status != RoomStatus.AVAILABLE && status != room.status()) {
            checkConflicts(id);
        }
        return rooms.save(room.setStatus(status));
    }

    public BookingList searchBookings(BookingFilter filter) {
        return bookings.search(filter);
    }

    public List<SpecialRequest> specialRequests() { return requests.findAll(); }

    public SpecialRequest updateRequestStatus(long id, RequestStatus status) {
        Rules.require(status != null, "Select a request status.");
        return requests.updateStatus(id, status);
    }

    public java.util.Set<Amenity> amenities(long id) { return rooms.amenities(id); }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Room saveWithAmenities(RoomCommand command, java.util.Set<Amenity> selected) {
        Amenity.validate(selected);
        Room saved = command.roomId() == 0 ? addRoom(command) : editRoom(command);
        rooms.saveAmenities(saved.id(), selected);
        return saved;
    }

    private Room lockActiveRoom(long id) {
        Room room = rooms.lockRoom(id);
        if (room.deleted()) {
            throw new java.util.NoSuchElementException();
        }
        return room;
    }

    private void checkConflicts(long id) {
        Rules.require(bookings.findConflicts(id, clock.instant()).isEmpty(),
            "An active hold or confirmed stay prevents this change.");
    }

    private void checkCapacityConflicts(long id, int newCapacity) {
        boolean exceedsNewCapacity = bookings.findConflicts(id, clock.instant()).stream()
            .anyMatch(booking -> booking.guestCount() > newCapacity);
        Rules.require(!exceedsNewCapacity,
            "The new capacity is below the guest count of an active hold or confirmed stay.");
    }

    private Room save(RoomCommand command, long id, RoomStatus status) {
        String number = Rules.text(command.number(), 30, "Room number");
        String facilities = command.facilities() == null ? "" : command.facilities().strip();
        Rules.require(facilities.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 65535,
            "Facilities text is too long.");
        Rules.require(command.type() != null, "Select a room type.");
        Rules.require(command.capacity() > 0, "Capacity must be positive.");
        int inventory = command.inventoryTotal() == null ? (id == 0 ? 1 : rooms.findById(id).orElseThrow().inventoryTotal()) : command.inventoryTotal();
        Rules.require(inventory >= 1 && inventory <= 50, "Room inventory must be between 1 and 50.");
        if (id != 0) Rules.require(inventory >= bookings.committedInventory(id, clock.instant()), "Room inventory cannot be below existing reservations.");
        try {
            return rooms.save(new Room(id, number, command.type(), Rules.money(command.nightlyRate()),
                command.capacity(), facilities, status, false, null, null, null, inventory));
        } catch (DuplicateKeyException ex) {
            throw new RuleViolation("That room number already exists.");
        }
    }
}


