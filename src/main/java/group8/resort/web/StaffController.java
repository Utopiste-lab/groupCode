package group8.resort.web;

import group8.resort.domain.*;
import group8.resort.service.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff")
public class StaffController {
    private final StaffService staff;
    private final Clock clock;

    public StaffController(StaffService staff, Clock clock) {
        this.staff = staff;
        this.clock = clock;
    }

    @GetMapping
    String dashboard() { return "staff"; }

    @GetMapping("/rooms")
    String rooms(@RequestParam(required = false) LocalDate date,
                 @RequestParam(required = false) LocalDate checkOut, Model model) {
        LocalDate selected = date == null ? LocalDate.now(clock) : date;
        LocalDate end = checkOut == null ? selected.plusDays(1) : checkOut;
        if (!end.isAfter(selected)) {
            model.addAttribute("error", "Check-out must be after check-in.");
            end = selected.plusDays(1);
        }
        model.addAttribute("date", selected);
        model.addAttribute("checkOut", end);
        model.addAttribute("rooms", staff.rooms());
        var inventory = staff.inventory(new StayDates(selected, end));
        model.addAttribute("inventory", inventory);
        model.addAttribute("totalUnits", inventory.values().stream().mapToInt(StaffService.RoomInventory::total).sum());
        model.addAttribute("reservedUnits", inventory.values().stream().mapToInt(StaffService.RoomInventory::reserved).sum());
        model.addAttribute("availableUnits", inventory.values().stream().mapToInt(StaffService.RoomInventory::available).sum());
        return "staff-rooms";
    }

    @GetMapping("/rooms/new")
    String newRoom(Model model) {
        return form(model, new Room(0,"",RoomType.STANDARD,BigDecimal.ZERO,1,"",RoomStatus.AVAILABLE,false,null,null,null,3));
    }

    @GetMapping("/rooms/{id}")
    String editRoom(@PathVariable long id, Model model) {
        return form(model, staff.room(id));
    }

    @PostMapping("/rooms/{id}")
    String save(@PathVariable long id, @RequestParam String number, @RequestParam RoomType type,
                @RequestParam BigDecimal nightlyRate, @RequestParam int capacity,
                @RequestParam(required = false) Integer inventoryTotal,
                @RequestParam(defaultValue = "") String facilities,
                @RequestParam(required = false) Set<Amenity> amenities,
                @RequestParam(defaultValue = "AVAILABLE") RoomStatus status, Model model) {
        RoomCommand command = new RoomCommand(id, number, type, nightlyRate, capacity, facilities, status, inventoryTotal);
        try {
            staff.saveWithAmenities(command, amenities == null ? Set.of() : amenities);
            return "redirect:/staff/rooms";
        } catch (RuleViolation error) {
            model.addAttribute("error", error.getMessage());
            model.addAttribute("selectedAmenities", amenities == null ? Set.of() : amenities);
            return form(model, new Room(id, number, type, nightlyRate, capacity, facilities, status, false, null, null, null, inventoryTotal == null ? 3 : inventoryTotal));
        }
    }

    @PostMapping("/rooms/{id}/status")
    String status(@PathVariable long id, @RequestParam RoomStatus status, RedirectAttributes redirect) {
        try {
            staff.setRoomStatus(id, status);
        } catch (RuleViolation error) {
            redirect.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/staff/rooms";
    }

    @PostMapping("/rooms/{id}/delete")
    String delete(@PathVariable long id, RedirectAttributes redirect) {
        try {
            staff.deleteRoom(id);
        } catch (RuleViolation error) {
            redirect.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/staff/rooms";
    }

    @GetMapping("/bookings")
    String bookings(@RequestParam(required = false) Integer bookingId, @RequestParam(required = false) String customer,
                    @RequestParam(required = false) LocalDate date, @RequestParam(required = false) BookingStatus status,
                    Model model) {
        BookingFilter filter = new BookingFilter(bookingId, customer == null || customer.isBlank() ? null : customer.strip(),
            date, status);
        model.addAttribute("filter", filter);
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("bookings", staff.searchBookings(filter).bookings());
        return "staff-bookings";
    }

    @GetMapping("/requests")
    String requests(Model model) {
        model.addAttribute("requests", staff.specialRequests());
        model.addAttribute("statuses", RequestStatus.values());
        return "staff-requests";
    }

    @PostMapping("/requests/{id}")
    String requestStatus(@PathVariable long id, @RequestParam RequestStatus status) {
        staff.updateRequestStatus(id, status);
        return "redirect:/staff/requests";
    }

    private String form(Model model, Room room) {
        model.addAttribute("room", room);
        model.addAttribute("types", RoomType.values());
        model.addAttribute("amenityOptions", Amenity.values());
        if (!model.containsAttribute("selectedAmenities")) model.addAttribute("selectedAmenities", staff.amenities(room.id()));
        model.addAttribute("statuses", RoomStatus.values());
        return "staff-room-form";
    }
}
