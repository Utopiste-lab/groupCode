package group8.resort.web;

import group8.resort.domain.*;
import group8.resort.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customer")
public class CustomerController {
    private final BookingService bookings;
    private final RoomService rooms;
    private final PaymentService payments;
    private final MembershipService memberships;

    public CustomerController(BookingService bookings, RoomService rooms, PaymentService payments,
                              MembershipService memberships) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.payments = payments;
        this.memberships = memberships;
    }

    @GetMapping
    String dashboard(@AuthenticationPrincipal Principal user, Model model) {
        model.addAttribute("membership", memberships.status(user.id()));
        return "customer";
    }

    @GetMapping("/bookings")
    String history(@AuthenticationPrincipal Principal user, Model model) {
        model.addAttribute("bookings", bookings.history(user.id()));
        return "history";
    }

    @GetMapping("/bookings/new")
    String newBooking(@AuthenticationPrincipal Principal user, @RequestParam long roomId,
                      @RequestParam LocalDate checkIn, @RequestParam LocalDate checkOut,
                      @RequestParam(defaultValue = "1") int guests, Model model) {
        RoomDetails details = rooms.details(roomId, new StayDates(checkIn, checkOut), user, guests);
        var form = new BookingRequest(roomId, details.dates(), "", guests, user.email(), "");
        return bookingForm(model, details.room(), form, user);
    }

    @GetMapping("/bookings/availability")
    @ResponseBody
    java.util.Map<String,Object> availability(@AuthenticationPrincipal Principal user, @RequestParam long roomId,
                                              @RequestParam LocalDate checkIn, @RequestParam LocalDate checkOut,
                                              jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, max-age=0");
        StayDates dates = new StayDates(checkIn, checkOut);
        RoomDetails details = rooms.details(roomId, dates, user, 1);
        return java.util.Map.of("available", rooms.availableCount(roomId, dates),
            "unitRate", details.memberRate() == null ? details.room().nightlyRate() : details.memberRate());
    }

    @PostMapping("/bookings")
    String book(@AuthenticationPrincipal Principal user, @RequestParam long roomId,
                @RequestParam LocalDate checkIn, @RequestParam LocalDate checkOut,
                @RequestParam(required = false) String guestName,
                @RequestParam(required = false) java.util.List<String> guestNames,
                @RequestParam(defaultValue = "1") int guestCount,
                @RequestParam(defaultValue = "1") int roomQuantity,
                @RequestParam(defaultValue = "+86") String callingCode,
                @RequestParam(defaultValue = "") String phoneNumber,
                @RequestParam String contactEmail, @RequestParam(required = false) String specialRequest,
                Model model) {
        var names = guestNames == null || guestNames.isEmpty() ? java.util.List.of(guestName == null ? "" : guestName) : guestNames;
        var form = new BookingRequest(roomId, new StayDates(checkIn, checkOut), names.get(0), guestCount,
            contactEmail, specialRequest, roomQuantity, names, callingCode + " " + phoneNumber);
        try {
            if (!callingCode.matches("[+][0-9]{1,4}") || !phoneNumber.matches("[0-9 ()-]{6,20}"))
                throw new RuleViolation("Enter a valid contact phone number.");
            BookingDetails saved = bookings.create(user.id(), form);
            return "redirect:/customer/bookings/" + saved.booking().id();
        } catch (RuleViolation error) {
            model.addAttribute("error", error.getMessage());
            return bookingForm(model, rooms.activeRoom(roomId), form, user);
        }
    }

    private String bookingForm(Model model, Room room, BookingRequest form, Principal user) {
        int available = 0;
        BigDecimal unitRate = room.nightlyRate();
        try {
            available = rooms.availableCount(room.id(), form.dates());
            RoomDetails details = rooms.details(room.id(), form.dates(), user, 1);
            if (details.memberRate() != null) unitRate = details.memberRate();
        } catch (RuleViolation error) {
            if (!model.containsAttribute("error")) model.addAttribute("error", error.getMessage());
        }
        var phone = form.contactPhone() == null ? "" : form.contactPhone();
        int separator = phone.indexOf(' ');
        model.addAttribute("callingCodes", java.util.List.of("+86","+852","+853","+886","+1","+44","+65","+81"));
        model.addAttribute("callingCode", separator > 0 ? phone.substring(0, separator) : "+86");
        model.addAttribute("phoneNumber", separator > 0 ? phone.substring(separator + 1) : "");
        model.addAttribute("guestNames", form.guestNames() == null || form.guestNames().isEmpty() ? java.util.List.of("") : form.guestNames());
        model.addAttribute("availableRooms", available);
        model.addAttribute("selectedRoomQuantity", Math.min(Math.max(1, form.roomQuantity()), Math.max(1,available)));
        model.addAttribute("unitRate", unitRate);
        model.addAttribute("room", room);
        model.addAttribute("form", form);
        return "book";
    }

    @GetMapping("/bookings/{id}")
    String booking(@AuthenticationPrincipal Principal user, @PathVariable int id, Model model) {
        model.addAttribute("details", bookings.view(user.id(), id));
        return "booking-details";
    }

    @GetMapping("/bookings/{id}/payment")
    String payment(@AuthenticationPrincipal Principal user, @PathVariable int id, Model model) {
        payments.refreshQuote(user.id(), id);
        BookingDetails detail = bookings.view(user.id(), id);
        if (!detail.payable()) {
            return "redirect:/customer/bookings/" + id;
        }
        model.addAttribute("details", detail);
        return "payment";
    }

    @PostMapping("/bookings/{id}/payment")
    String pay(@AuthenticationPrincipal Principal user, @PathVariable int id, @RequestParam BigDecimal amount,
               @RequestParam String method, RedirectAttributes redirect) {
        try {
            payments.pay(user.id(), id, amount, method);
            return "redirect:/customer/bookings/" + id;
        } catch (RuleViolation | IllegalArgumentException error) {
            redirect.addFlashAttribute("error", error.getMessage());
            return "redirect:/customer/bookings/" + id + "/payment";
        }
    }

    @GetMapping("/membership")
    String membership(@AuthenticationPrincipal Principal user, Model model) {
        boolean customer = user != null && "CUSTOMER".equals(user.role());
        model.addAttribute("canPurchaseMembership", customer);
        model.addAttribute("membership", customer ? memberships.status(user.id()) : new MembershipDetails(false, null));
        model.addAttribute("fee", MembershipService.FEE);
        return "membership";
    }

    @GetMapping("/membership/join")
    String membershipSignIn() { return "redirect:/customer/membership"; }

    @PostMapping("/membership")
    String join(@AuthenticationPrincipal Principal user, @RequestParam BigDecimal amount,
                @RequestParam String method, RedirectAttributes redirect) {
        try {
            memberships.join(user.id(), amount, method);
        } catch (RuleViolation error) {
            redirect.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/customer/membership";
    }
}
