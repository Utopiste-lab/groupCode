package group8.resort.web;

import group8.resort.domain.*;
import group8.resort.service.*;
import java.time.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class PortalController {
    private final AccountService accounts;
    private final RoomService rooms;
    private final Clock clock;

    public PortalController(AccountService accounts, RoomService rooms, Clock clock) {
        this.accounts = accounts;
        this.rooms = rooms;
        this.clock = clock;
    }

    @GetMapping("/")
    String home() { return "home"; }

    @GetMapping("/login")
    String login() { return "login"; }

    @GetMapping("/register")
    String registration() { return "register"; }

    @PostMapping("/register")
    String register(@RequestParam String name, @RequestParam String email, @RequestParam String password, Model model) {
        try {
            accounts.register(new Registration(name, email, password));
            return "redirect:/login?registered";
        } catch (RuleViolation error) {
            model.addAttribute("error", error.getMessage());
            model.addAttribute("name", name);
            model.addAttribute("email", email);
            return "register";
        }
    }

    @GetMapping("/rooms")
    String rooms(@RequestParam(required = false) LocalDate checkIn, @RequestParam(required = false) LocalDate checkOut,
                 @RequestParam(required = false) RoomType type, @RequestParam(defaultValue = "1") int guests,
                 @RequestParam(defaultValue = "all") String priceRange,
                 @RequestParam(defaultValue = "default") String sort,
                 @RequestParam(required = false) java.util.Set<Amenity> amenities, Model model) {
        boolean searched = checkIn != null || checkOut != null || type != null || guests != 1;
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        if (checkIn == null && checkOut == null) { checkIn = tomorrow; checkOut = tomorrow.plusDays(1); }
        model.addAttribute("checkIn", searched ? checkIn : tomorrow);
        model.addAttribute("checkOut", searched ? checkOut : tomorrow.plusDays(1));
        model.addAttribute("type", type);
        model.addAttribute("guests", guests);
        model.addAttribute("roomTypes", RoomType.values());
        model.addAttribute("searched", searched);
        model.addAttribute("priceRange", priceRange);
        model.addAttribute("sort", sort);
        var selectedAmenities = amenities == null ? java.util.Set.<Amenity>of() : amenities;
        model.addAttribute("amenityOptions", Amenity.values());
        model.addAttribute("selectedAmenities", selectedAmenities);
        try {
            if (!java.util.Set.of("all", "0-100", "100-200", "200-plus").contains(priceRange)) {
                throw new RuleViolation("Choose a valid price range.");
            }
            if (!java.util.Set.of("default", "price-asc", "price-desc").contains(sort)) {
                throw new RuleViolation("Choose a valid sort order.");
            }
            java.util.Comparator<Room> byPrice = java.util.Comparator.comparing(Room::nightlyRate);
            java.util.Comparator<Room> order = switch (sort) {
                case "price-asc" -> byPrice.thenComparingLong(Room::id);
                case "price-desc" -> byPrice.reversed().thenComparingLong(Room::id);
                default -> (left, right) -> 0;
            };
            var available = rooms.search(new SearchCriteria(
                new StayDates(searched ? checkIn : tomorrow, searched ? checkOut : tomorrow.plusDays(1)), type, guests)).rooms();
            var hundred = new java.math.BigDecimal("100");
            var twoHundred = new java.math.BigDecimal("200");
            model.addAttribute("rooms", rooms.withAmenities(available, selectedAmenities).stream().filter(room -> switch (priceRange) {
                case "0-100" -> room.nightlyRate().compareTo(hundred) <= 0;
                case "100-200" -> room.nightlyRate().compareTo(hundred) > 0 && room.nightlyRate().compareTo(twoHundred) <= 0;
                case "200-plus" -> room.nightlyRate().compareTo(twoHundred) > 0;
                default -> true;
            }).sorted(order).toList());
        } catch (RuleViolation error) {
            model.addAttribute("error", error.getMessage());
        }
        return "rooms";
    }

    @GetMapping("/rooms/{id}")
    String details(@PathVariable long id, @RequestParam(required = false) LocalDate checkIn,
                   @RequestParam(required = false) LocalDate checkOut, @RequestParam(defaultValue = "1") int guests,
                   @AuthenticationPrincipal Principal principal, Model model) {
        if (checkIn == null && checkOut == null) {
            checkIn = LocalDate.now(clock).plusDays(1);
            checkOut = checkIn.plusDays(1);
        }
        RoomDetails details = rooms.details(id, new StayDates(checkIn, checkOut), principal, guests);
        model.addAttribute("details", details);
        model.addAttribute("profile", RoomProfile.forRoom(details.room()));
        model.addAttribute("guests", guests);
        return "room-details";
    }
}
