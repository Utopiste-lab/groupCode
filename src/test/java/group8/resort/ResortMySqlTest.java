package group8.resort;

import group8.resort.domain.*;
import group8.resort.integration.mail.*;
import group8.resort.integration.payment.PaymentSimulator;
import group8.resort.repository.*;
import group8.resort.service.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=${RESORT_TEST_DB_URL}",
    "resort.jobs.enabled=false"
})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RESORT_TEST_DB_URL", matches = "jdbc:mysql://[^/]+/group8_resort_test(?:[?].*)?")
class ResortMySqlTest {
    private static final Instant START = Instant.parse("2026-11-23T15:55:00Z");
    private static final LocalDate ARRIVAL = LocalDate.parse("2026-11-24");
    private static final StayDates DATES = new StayDates(ARRIVAL, ARRIVAL.plusDays(2));
    private static final BigDecimal TOTAL = new BigDecimal("240.00");
    private static final String PASSWORD = "CoursePass8";
    private final AtomicReference<Instant> time = new AtomicReference<>(START);

    @Autowired JdbcTemplate sql;
    @Autowired AccountService accounts;
    @Autowired RoomService rooms;
    @Autowired BookingService bookings;
    @Autowired PaymentService payments;
    @Autowired MembershipService memberships;
    @Autowired StaffService staff;
    @Autowired ReminderService reminders;
    @Autowired ReminderRepository reminderRows;
    @Autowired RoomRepository roomRows;
    @MockitoSpyBean BookingRepository bookingRows;
    @Autowired MockMvc mvc;
    @org.springframework.boot.test.web.server.LocalServerPort int serverPort;
    @MockitoBean Clock clock;
    @MockitoBean MailSender mail;
    @MockitoBean PaymentSimulator simulator;

    private Customer customer;
    private Customer other;
    private Room room;

    @BeforeEach
    void fixtures() {
        assertThat(sql.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("group8_resort_test");
        for (String table : List.of("reminder_log", "special_request", "payment", "booking",
                "membership_payment_record", "membership", "room_amenity", "room", "staff_account", "customer")) {
            sql.update("DELETE FROM " + table);
        }
        time.set(START);
        when(clock.instant()).thenAnswer(invocation -> time.get());
        when(clock.getZone()).thenReturn(ResortApplication.BUSINESS_ZONE);
        when(simulator.process(anyString())).thenReturn(true);
        customer = accounts.register(new Registration("Jin Guest", "jin@example.test", PASSWORD));
        other = accounts.register(new Registration("Other Guest", "other@example.test", PASSWORD));
        sql.update("INSERT INTO staff_account(email,password_hash) VALUES(?,?)", "staff@example.test", customer.passwordHash());
        room = roomRows.save(new Room(0,"101",RoomType.STANDARD,new BigDecimal("120.00"),3,"Wi-Fi",
            RoomStatus.AVAILABLE,false));
    }

    @AfterEach
    void clearSecurity() { SecurityContextHolder.clearContext(); }

    private void threeRoomInventory() {
        room = roomRows.save(new Room(room.id(), room.number(), room.type(), room.nightlyRate(), 1,
            room.facilities(), room.status(), false, null, null, null, 3));
    }
    private BookingRequest multiRequest(StayDates dates, int quantity, List<String> names) {
        return new BookingRequest(room.id(), dates, names.isEmpty() ? "" : names.get(0), 1,
            customer.email(), "", quantity, names, "+86 13800000000");
    }

    @Test
    void multiRoomGuestNamesPriceAndPayment() {
        time.set(START.minusSeconds(1800));
        threeRoomInventory();
        Booking held = bookings.create(customer.id(), multiRequest(DATES, 2, List.of("Alice", "Bob"))).booking();
        assertThat(held.roomQuantity()).isEqualTo(2);
        assertThat(held.guestNames()).containsExactly("Alice", "Bob");
        assertThat(held.contactPhone()).isEqualTo("+86 13800000000");
        assertThat(held.quotedTotal()).isEqualByComparingTo("480.00");
        assertThat(rooms.availableCount(room.id(), DATES)).isEqualTo(1);
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).hasSize(1);
        assertThatThrownBy(() -> bookings.create(other.id(), multiRequest(DATES, 2, List.of("Other"))))
            .isInstanceOf(RuleViolation.class);
        Booking last = bookings.create(other.id(), multiRequest(DATES, 1, List.of("Other"))).booking();
        assertThat(rooms.availableCount(room.id(), DATES)).isZero();
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).isEmpty();
        payments.pay(customer.id(), held.id(), held.quotedTotal(), "Alipay");
        assertThat(bookings.view(customer.id(), held.id()).booking().roomQuantity()).isEqualTo(2);
        time.set(last.holdUntil()); bookings.expireDueHolds(time.get());
        assertThat(rooms.availableCount(room.id(), DATES)).isEqualTo(1);
        assertThat(room.setStatus(RoomStatus.UNAVAILABLE).inventoryTotal()).isEqualTo(3);
    }

    @Test
    void multiRoomPeakAvailabilityUsesEachNightRatherThanOverlapSum() {
        threeRoomInventory();
        var first = new StayDates(ARRIVAL, ARRIVAL.plusDays(1));
        var second = new StayDates(ARRIVAL.plusDays(1), ARRIVAL.plusDays(2));
        bookings.create(customer.id(), multiRequest(first, 2, List.of("Alice")));
        bookings.create(other.id(), multiRequest(second, 2, List.of("Bob")));
        assertThat(rooms.availableCount(room.id(), DATES)).isEqualTo(1);
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).hasSize(1);
        Booking across = bookings.create(customer.id(), multiRequest(DATES, 1, List.of("Third"))).booking();
        assertThat(rooms.availableCount(room.id(), DATES)).isZero();
        payments.pay(customer.id(), across.id(), across.quotedTotal(), "Wechat");
        assertThat(bookings.view(customer.id(), across.id()).booking().status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void multiRoomConcurrentRequestsCannotOversell() throws Exception {
        threeRoomInventory();
        var results = race(() -> bookings.create(customer.id(), multiRequest(DATES, 2, List.of("Alice"))).booking(),
            () -> bookings.create(other.id(), multiRequest(DATES, 2, List.of("Bob"))).booking());
        assertThat(results).filteredOn(Booking.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(RuleViolation.class::isInstance).hasSize(1);
        assertThat(rooms.availableCount(room.id(), DATES)).isEqualTo(1);
    }

    @Test
    void multiRoomGuestLimitsPhonesAndMemberDiscount() {
        threeRoomInventory();
        assertThatThrownBy(() -> bookings.create(customer.id(), multiRequest(DATES, 1, List.of("A", "B")))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> bookings.create(customer.id(), multiRequest(DATES, 0, List.of("A")))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> bookings.create(customer.id(), multiRequest(DATES, 4, List.of("A")))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> bookings.create(customer.id(), multiRequest(DATES, 2, List.of("A", "")))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> bookings.create(customer.id(), new BookingRequest(room.id(), DATES, "A", 1,
            customer.email(), "", 2, List.of("A"), ""))).isInstanceOf(RuleViolation.class);
        assertThat(count("booking")).isZero();
        memberships.join(customer.id(), new BigDecimal("99.00"), "Alipay");
        Booking member = bookings.create(customer.id(), multiRequest(DATES, 2, List.of("A"))).booking();
        assertThat(member.quotedTotal()).isEqualByComparingTo("432.00");
        assertThat(member.guestNames()).hasSize(1);
    }

    @Test
    void themedRoomMetadataFiltersAndBooking() throws Exception {
        var base = new Room(0, "T901", RoomType.THEMED, new BigDecimal("780.00"), 2, "Sea-view terrace", RoomStatus.AVAILABLE, false);
        String profile = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(RoomProfile.forRoom(base));
        Room themed = roomRows.save(new Room(0, "T901", RoomType.THEMED, new BigDecimal("780.00"), 2,
            "Sea-view terrace", RoomStatus.AVAILABLE, false, "Coral Test", "theme-coral.webp", profile));
        assertThat(themed.displayName()).isEqualTo("Coral Test");
        assertThat(themed.imageFile()).isEqualTo("theme-coral.webp");
        assertThat(RoomProfile.forRoom(themed).area()).isEqualTo(38);
        roomRows.saveAmenities(themed.id(), Set.of(Amenity.BREAKFAST, Amenity.NO_PETS));
        var found = rooms.search(new SearchCriteria(DATES, RoomType.THEMED, 2)).rooms();
        assertThat(found).containsExactly(themed);
        assertThat(rooms.withAmenities(found, Set.of(Amenity.BREAKFAST, Amenity.NO_PETS))).containsExactly(themed);
        assertThat(rooms.withAmenities(found, Set.of(Amenity.COOKING_ALLOWED))).isEmpty();
        assertThat(rooms.search(new SearchCriteria(DATES, RoomType.THEMED, 3)).rooms()).isEmpty();
        Room updated = roomRows.save(new Room(themed.id(), themed.number(), themed.type(), themed.nightlyRate(),
            2, "Updated description", RoomStatus.AVAILABLE, false));
        assertThat(updated.themeName()).isEqualTo(themed.themeName());
        assertThat(updated.themeProfile()).isNotBlank();
        var booking = bookings.create(customer.id(), new BookingRequest(themed.id(), DATES, "Theme guest", 2, customer.email(), "")).booking();
        assertThat(booking.roomType()).isEqualTo(RoomType.THEMED);
        assertThat(booking.quotedTotal()).isEqualByComparingTo("1560.00");
        payments.pay(customer.id(), booking.id(), booking.quotedTotal(), "Alipay");
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void TC01_searchAndDateBoundaries() {
        assertThat(rooms.search(new SearchCriteria(DATES, RoomType.STANDARD, 3)).rooms()).containsExactly(room);
        assertThat(rooms.search(new SearchCriteria(DATES, RoomType.FAMILY, 1)).rooms()).isEmpty();
        assertThat(rooms.search(new SearchCriteria(DATES, null, 4)).rooms()).isEmpty();
        assertThat(rooms.search(new SearchCriteria(new StayDates(ARRIVAL, ARRIVAL.plusDays(30)), null, 1)).rooms()).hasSize(1);
        for (StayDates invalid : List.of(new StayDates(ARRIVAL, ARRIVAL), new StayDates(ARRIVAL.minusDays(1), ARRIVAL),
                new StayDates(ARRIVAL, ARRIVAL.plusDays(31)))) {
            assertThatThrownBy(() -> rooms.search(new SearchCriteria(invalid, null, 1))).isInstanceOf(RuleViolation.class);
        }
        reserve(customer, DATES, "");
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).isEmpty();
        assertThat(rooms.search(new SearchCriteria(new StayDates(DATES.checkOut(), DATES.checkOut().plusDays(1)),
            null, 1)).rooms()).hasSize(1);
    }

    @Test
    void TC02_detailsAndMemberPrice() {
        Principal principal = accounts.authenticate(customer.email(), PASSWORD);
        var guest = rooms.details(room.id(), DATES, null);
        assertThat(guest.room().facilities()).isEqualTo("Wi-Fi");
        assertThat(guest.availability()).isEqualTo("AVAILABLE");
        assertThat(guest.memberRate()).isNull();
        memberships.join(customer.id(), new BigDecimal("99.00"), "Alipay");
        assertThat(rooms.details(room.id(), DATES, principal).memberRate()).isEqualByComparingTo("108.00");
        assertThat(reserve(customer, DATES, "").quotedTotal()).isEqualByComparingTo("216.00");
    }

    @Test
    void TC03_registrationHashAndAuthentication() {
        assertThat(customer.passwordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(accounts.authenticate("JIN@example.test", PASSWORD).id()).isEqualTo(customer.id());
        assertThat(accounts.authenticate("staff@example.test", PASSWORD).role()).isEqualTo("STAFF");
        assertThatThrownBy(() -> accounts.authenticate(customer.email(), "wrong"))
            .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class);
        assertThatThrownBy(() -> accounts.register(new Registration("Jin", "JIN@example.test", PASSWORD)))
            .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> accounts.register(new Registration("Jin", "staff@example.test", PASSWORD)))
            .isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> accounts.register(new Registration("Jin", "new@example.test", "lettersOnly")))
            .isInstanceOf(RuleViolation.class);
    }

    @Test
    void TC04_membershipSimulationAndSeparation() {
        when(simulator.process("Wechat")).thenReturn(false);
        assertThatThrownBy(() -> memberships.join(customer.id(), new BigDecimal("99.00"), "Wechat"))
            .isInstanceOf(RuleViolation.class);
        assertThat(memberships.status(customer.id()).active()).isFalse();
        assertThatThrownBy(() -> memberships.join(customer.id(), new BigDecimal("98.99"), "Alipay"))
            .isInstanceOf(RuleViolation.class);
        assertThat(memberships.join(customer.id(), new BigDecimal("99.00"), "Alipay").startDate())
            .isEqualTo(ARRIVAL.minusDays(1));
        memberships.join(customer.id(), new BigDecimal("99.00"), "Alipay");
        verify(simulator, times(1)).process("Alipay");
        assertThat(count("membership_payment_record")).isEqualTo(1);
        assertThat(count("payment")).isZero();
    }

    @Test
    void TC05_twoConcurrentCreatesAndExactExpiry() throws Exception {
        time.set(START.minusSeconds(1800));
        List<Object> results = race(() -> reserve(customer, DATES, ""), () -> reserve(other, DATES, ""));
        assertThat(results).filteredOn(Booking.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(RuleViolation.class::isInstance).hasSize(1);
        Booking held = results.stream().filter(Booking.class::isInstance).map(Booking.class::cast).findFirst().orElseThrow();
        assertThat(held.holdUntil()).isEqualTo(time.get().plusSeconds(600));
        time.set(held.holdUntil());
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).hasSize(1);
        assertThatThrownBy(() -> payments.pay(held.customerId(), held.id(), TOTAL, "Alipay")).isInstanceOf(RuleViolation.class);
        assertThat(bookings.expireDueHolds(time.get())).isEqualTo(1);
        assertThat(bookings.view(held.customerId(), held.id()).booking().status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(reserve(other, DATES, "").status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
    }

    @Test
    void TC06_ownershipAndLifecycle() {
        Booking booking = reserve(customer, DATES, "");
        assertThatThrownBy(() -> bookings.view(other.id(), booking.id())).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> payments.pay(other.id(), booking.id(), TOTAL, "Alipay")).isInstanceOf(NoSuchElementException.class);
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        assertThat(bookings.history(other.id())).isEmpty();
        assertThat(bookings.completeDueBookings(DATES.checkOut())).isZero();
        assertThat(bookings.completeDueBookings(DATES.checkOut().plusDays(1))).isEqualTo(1);
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.COMPLETED);
    }

    @Test
    void TC07_failedPaymentAndConcurrentDuplicateReceipts() throws Exception {
        Booking booking = reserve(customer, DATES, "");
        when(simulator.process("Wechat")).thenReturn(false);
        assertThatThrownBy(() -> payments.pay(customer.id(), booking.id(), TOTAL, "Wechat")).isInstanceOf(RuleViolation.class);
        assertThat(count("payment")).isZero();
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        List<Object> results = race(() -> payments.pay(customer.id(), booking.id(), TOTAL, "Alipay"),
            () -> payments.pay(customer.id(), booking.id(), TOTAL, "Alipay"));
        assertThat(results.get(0)).isInstanceOf(Receipt.class).isEqualTo(results.get(1));
        verify(simulator, times(1)).process("Alipay");
        time.set(START.plusSeconds(601));
        assertThat(payments.pay(customer.id(), booking.id(), TOTAL, "Alipay")).isEqualTo(results.get(0));
        assertThat(count("payment")).isEqualTo(1);
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void TC08_q6AmountMismatchAndPrecision() {
        Booking booking = reserve(customer, DATES, "");
        Payment mismatch = new Payment(booking.id(), booking.id(), 239.99, "Alipay");
        assertThatThrownBy(mismatch::processPayment).isInstanceOf(IllegalArgumentException.class);
        assertThat(mismatch.isProcessed()).isFalse();
        Payment nonFinite = new Payment(booking.id(), booking.id(), Double.NaN, "Alipay");
        assertThatThrownBy(nonFinite::processPayment).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payments.pay(customer.id(), booking.id(), new BigDecimal("240.001"), "Alipay"))
            .isInstanceOf(RuleViolation.class);
        assertThat(count("payment")).isZero();
        verifyNoInteractions(simulator);
    }

    @Test
    void TC09_q6ExactMethodAndFlag() {
        Booking booking = reserve(customer, DATES, "");
        for (String method : Arrays.asList(null, "", "alipay", "WeChat", "Wechat ", "Card")) {
            Payment invalid = new Payment(booking.id(), booking.id(), 240.0, method);
            assertThatThrownBy(invalid::processPayment).isInstanceOf(IllegalArgumentException.class);
            assertThat(invalid.isProcessed()).isFalse();
        }
        for (String method : List.of("Alipay", "Wechat")) {
            Payment valid = new Payment(booking.id(), booking.id(), 240.0, method);
            assertThat(valid.processPayment()).isTrue();
            assertThat(valid.isProcessed()).isTrue();
            assertThat(valid.getAmount()).isEqualTo(240.0);
        }
    }

    @Test
    void TC10_staffCrudAndHistoricalSnapshots() {
        asStaff();
        Room added = staff.addRoom(new RoomCommand(0,"202",RoomType.DELUXE,new BigDecimal("100.00"),2,"Desk",RoomStatus.AVAILABLE));
        assertThat(staff.rooms()).contains(added);
        Booking booking = reserve(customer, DATES, "");
        assertThatThrownBy(() -> staff.deleteRoom(room.id())).isInstanceOf(RuleViolation.class);
        staff.editRoom(new RoomCommand(room.id(),"109",RoomType.FAMILY,new BigDecimal("200.00"),3,"Updated",RoomStatus.UNAVAILABLE));
        assertThat(staff.room(room.id()).status()).isEqualTo(RoomStatus.AVAILABLE);
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        assertThatThrownBy(() -> staff.deleteRoom(room.id())).isInstanceOf(RuleViolation.class);
        time.set(START.plus(Duration.ofDays(5)));
        bookings.completeDueBookings(LocalDate.now(clock));
        staff.deleteRoom(room.id());
        assertThat(rooms.catalogue()).extracting(Room::id).containsExactly(added.id());
        assertThat(roomRows.findById(room.id()).orElseThrow().deleted()).isTrue();
        assertThat(bookings.view(customer.id(), booking.id()).booking().roomNumber()).isEqualTo("101");
    }

    @Test
    void TC10_capacityEditCannotInvalidateExistingHoldAndPaymentRechecksGuests() {
        Booking booking = reserve(customer, DATES, "", 3);
        asStaff();

        assertThatThrownBy(() -> staff.editRoom(new RoomCommand(room.id(), "101", RoomType.STANDARD,
            new BigDecimal("120.00"), 1, "Wi-Fi", RoomStatus.AVAILABLE)))
            .isInstanceOf(RuleViolation.class)
            .hasMessageContaining("new capacity");
        assertThat(staff.room(room.id()).capacity()).isEqualTo(3);

        // An increase during the hold and a reduction back to the actual guest count remain valid.
        staff.editRoom(new RoomCommand(room.id(), "101", RoomType.STANDARD,
            new BigDecimal("120.00"), 4, "Wi-Fi", RoomStatus.AVAILABLE));
        assertThat(staff.room(room.id()).capacity()).isEqualTo(4);
        staff.editRoom(new RoomCommand(room.id(), "101", RoomType.STANDARD,
            new BigDecimal("120.00"), 3, "Wi-Fi", RoomStatus.AVAILABLE));
        assertThat(staff.room(room.id()).capacity()).isEqualTo(3);

        // Defensive payment-time check: reject even if inconsistent data is
        // introduced outside the StaffService business path.
        sql.update("UPDATE room SET capacity=1 WHERE room_id=?", room.id());
        assertThatThrownBy(() -> payments.pay(customer.id(), booking.id(), TOTAL, "Alipay"))
            .isInstanceOf(RuleViolation.class)
            .hasMessageContaining("no longer available");
        assertThat(count("payment")).isZero();
        assertThat(bookings.view(customer.id(), booking.id()).booking().status())
            .isEqualTo(BookingStatus.PENDING_PAYMENT);
    }

    @Test
    void TC10_capacityReductionCannotInvalidateConfirmedFutureStay() {
        Booking booking = reserve(customer, DATES, "", 3);
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        asStaff();

        assertThatThrownBy(() -> staff.editRoom(new RoomCommand(room.id(), "101", RoomType.STANDARD,
            new BigDecimal("120.00"), 1, "Wi-Fi", RoomStatus.AVAILABLE)))
            .isInstanceOf(RuleViolation.class)
            .hasMessageContaining("new capacity");
        assertThat(staff.room(room.id()).capacity()).isEqualTo(3);
        assertThat(bookings.view(customer.id(), booking.id()).booking().status())
            .isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void TC10_capacityReductionAndThreeGuestBookingSerialize() throws Exception {
        List<Object> results = race(() -> reserve(customer, DATES, "", 3), () -> {
            asStaff();
            try {
                return staff.editRoom(new RoomCommand(room.id(), "101", RoomType.STANDARD,
                    room.nightlyRate(), 1, "Wi-Fi", RoomStatus.AVAILABLE));
            } finally {
                SecurityContextHolder.clearContext();
            }
        });

        if (results.get(0) instanceof Booking booking) {
            assertThat(booking.guestCount()).isEqualTo(3);
            assertThat(results.get(1)).isInstanceOf(RuleViolation.class);
            assertThat(roomRows.findById(room.id()).orElseThrow().capacity()).isEqualTo(3);
            assertThat(count("booking")).isEqualTo(1);
        } else {
            assertThat(results.get(0)).isInstanceOf(RuleViolation.class);
            assertThat(results.get(1)).isInstanceOf(Room.class);
            assertThat(roomRows.findById(room.id()).orElseThrow().capacity()).isEqualTo(1);
            assertThat(count("booking")).isZero();
        }
    }

    @Test
    void TC11_manualStatusAndDerivedOccupancy() {
        asStaff();
        staff.setRoomStatus(room.id(), RoomStatus.UNDER_MAINTENANCE);
        assertThat(rooms.search(new SearchCriteria(DATES, null, 1)).rooms()).isEmpty();
        staff.setRoomStatus(room.id(), RoomStatus.AVAILABLE);
        Booking booking = reserve(customer, DATES, "");
        assertThatThrownBy(() -> staff.setRoomStatus(room.id(), RoomStatus.UNAVAILABLE)).isInstanceOf(RuleViolation.class);
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        assertThat(staff.occupiedRooms(ARRIVAL)).contains(room.id());
        assertThat(staff.occupiedRooms(DATES.checkOut())).doesNotContain(room.id());
        assertThat(staff.room(room.id()).status()).isEqualTo(RoomStatus.AVAILABLE);
    }

    @Test
    void TC12_staffFiltersAndAuthorization() {
        Booking record = reserve(customer, DATES, "");
        BookingFilter filter = new BookingFilter(record.id(), "Jin", ARRIVAL, BookingStatus.PENDING_PAYMENT);
        assertThatThrownBy(() -> staff.searchBookings(filter)).isInstanceOf(
            org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
        asStaff();
        assertThat(staff.searchBookings(filter).bookings()).extracting(BookingSummary::booking).containsExactly(record);
        assertThat(staff.searchBookings(new BookingFilter(record.id(), null, DATES.checkOut(), null)).bookings()).isEmpty();
    }

    @Test
    void TC13_reminderCatchUpRetriesAcrossMidnightAndBudget() {
        Booking booking = reserve(customer, DATES, "");
        reminders.runDueChecks(time.get());
        verifyNoInteractions(mail);
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        doThrow(new MailFailure(true)).when(mail).send(any());
        reminders.catchUpCheck(booking.id());
        assertThat(reminderState(booking.id())).isEqualTo("RETRY_WAIT");
        time.set(START.plusSeconds(599));
        reminders.runDueChecks(time.get());
        verify(mail, times(1)).send(any());
        for (int attempt = 1; attempt <= 3; attempt++) {
            time.set(START.plusSeconds(attempt * 600L));
            reminders.runDueChecks(time.get());
        }
        reminders.runDueChecks(time.get());
        verify(mail, times(4)).send(argThat(msg -> msg.body().contains("room 101")
            && msg.body().contains(ARRIVAL.toString()) && msg.to().equals(customer.email())));
        assertThat(reminderState(booking.id())).isEqualTo("FAILED");
        assertThat(count("reminder_log")).isEqualTo(1);
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void TC13_reminderSuccessFencingAndAmbiguousOutcomes() {
        Booking first = reserve(customer, DATES, "");
        payments.pay(customer.id(), first.id(), TOTAL, "Alipay");
        reminders.runDueChecks(time.get());
        reminders.runDueChecks(time.get());
        verify(mail, times(1)).send(any());
        assertThat(reminderState(first.id())).isEqualTo("SENT");

        Room secondRoom = roomRows.save(new Room(0,"102",RoomType.STANDARD,room.nightlyRate(),2,"",RoomStatus.AVAILABLE,false));
        Booking second = bookings.create(other.id(), new BookingRequest(secondRoom.id(), DATES, "Other", 1, other.email(), "")).booking();
        payments.pay(other.id(), second.id(), TOTAL, "Alipay");
        reminderRows.createIfAbsentAndClaim(second.id(), "owned", START.plusSeconds(120), START);
        assertThat(reminderRows.markSent(second.id(), "stale", START)).isFalse();
        time.set(START.plusSeconds(120));
        reminders.runDueChecks(time.get());
        assertThat(reminderState(second.id())).isEqualTo("DELIVERY_UNKNOWN");
        assertThat(reminderRows.markSent(second.id(), "owned", time.get())).isFalse();
        time.set(START.plusSeconds(720));
        reminders.runDueChecks(time.get());
        assertThat(reminderState(second.id())).isEqualTo("DELIVERY_UNKNOWN");
        verify(mail, times(1)).send(any());
    }

    @Test
    void TC13_unknownSmtpOutcomeIsNotRetriedAndHasDistinctState() {
        Booking booking = reserve(customer, DATES, "");
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        doThrow(new MailFailure(false)).when(mail).send(any());

        reminders.catchUpCheck(booking.id());
        assertThat(reminderState(booking.id())).isEqualTo("DELIVERY_UNKNOWN");
        assertThat(sql.queryForObject("SELECT last_error FROM reminder_log WHERE booking_id=?", String.class, booking.id()))
            .contains("SMTP outcome unknown");

        time.set(START.plusSeconds(3600));
        reminders.runDueChecks(time.get());
        verify(mail, times(1)).send(any());
        assertThat(reminderState(booking.id())).isEqualTo("DELIVERY_UNKNOWN");
    }

    @Test
    void TC13_lateConfirmationCatchUpSurvivesMidnight() {
        Booking booking = reserve(customer, DATES, "");
        time.set(START.plusSeconds(299));
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        time.set(START.plusSeconds(300));

        reminders.runDueChecks(time.get());
        reminders.catchUpCheck(booking.id());
        reminders.catchUpCheck(booking.id());

        verify(mail, times(1)).send(argThat(message -> message.bookingId() == booking.id()));
        assertThat(reminderState(booking.id())).isEqualTo("SENT");
    }

    @Test
    void TC13_schedulerDispatchesAnExistingReadyReminder() {
        Booking booking = reserve(customer, DATES, "");
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        sql.update("INSERT INTO reminder_log(booking_id,state,attempt_count) VALUES(?,'READY',0)", booking.id());

        reminders.runDueChecks(time.get());
        reminders.runDueChecks(time.get());

        verify(mail, times(1)).send(argThat(message -> message.bookingId() == booking.id()));
        assertThat(reminderState(booking.id())).isEqualTo("SENT");
    }

    @Test
    void TC13_oldLeaseCannotWriteDuringANewRetryLease() {
        Booking booking = reserve(customer, DATES, "");
        payments.pay(customer.id(), booking.id(), TOTAL, "Alipay");
        int id = booking.id();
        assertThat(reminderRows.createIfAbsentAndClaim(id, "first-token", START.plusSeconds(120), START)).isPresent();
        Instant retryAt = START.plusSeconds(600);
        assertThat(reminderRows.recordFailureAndScheduleRetry(id, "first-token", "Definite rejection", retryAt)).isTrue();
        assertThat(reminderRows.createIfAbsentAndClaim(id, "second-token", retryAt.plusSeconds(120), retryAt)).isPresent();

        assertThat(reminderRows.markSent(id, "first-token", retryAt)).isFalse();
        assertThat(reminderRows.markFailed(id, "first-token", "stale")).isFalse();
        assertThat(reminderRows.markDeliveryUnknown(id, "first-token", "stale")).isFalse();
        assertThat(reminderRows.recordFailureAndScheduleRetry(id, "first-token", "stale", retryAt)).isFalse();
        assertThat(reminderRows.expireAmbiguousLease(id, "first-token", retryAt)).isFalse();
        assertThat(reminderState(id)).isEqualTo("SENDING");
        assertThat(reminderRows.markSent(id, "second-token", retryAt)).isTrue();
        assertThat(reminderState(id)).isEqualTo("SENT");
    }

    @Test
    void TC14_requestBoundariesAndStaffUpdates() {
        assertThatThrownBy(() -> reserve(customer, DATES, "a".repeat(501))).isInstanceOf(RuleViolation.class);
        assertThat(count("booking")).isZero();
        Booking first = reserve(customer, DATES, "a".repeat(500));
        Booking second = reserve(customer, new StayDates(DATES.checkOut(), DATES.checkOut().plusDays(1)), " ");
        assertThat(bookings.view(customer.id(), second.id()).request()).isNull();
        SpecialRequest request = bookings.view(customer.id(), first.id()).request();
        assertThat(request.status()).isEqualTo(RequestStatus.PENDING);
        assertThat(first.quotedTotal()).isEqualByComparingTo(TOTAL);
        asStaff();
        staff.updateRequestStatus(request.id(), RequestStatus.ACKNOWLEDGED);
        assertThat(bookings.view(customer.id(), first.id()).request().status()).isEqualTo(RequestStatus.ACKNOWLEDGED);
        staff.updateRequestStatus(request.id(), RequestStatus.UNABLE_TO_ACCOMMODATE);
        assertThat(bookings.view(customer.id(), first.id()).request().status()).isEqualTo(RequestStatus.UNABLE_TO_ACCOMMODATE);
    }

    @Test
    void TCNFR02_csrfAuthenticationAndRoleIsolation() throws Exception {
        mvc.perform(post("/register").param("name","Third").param("email","third@example.test")
            .param("password",PASSWORD)).andExpect(status().isForbidden());
        mvc.perform(get("/staff/rooms")).andExpect(status().is3xxRedirection());
        Booking booking = reserve(customer, DATES, "");
        MockHttpSession otherSession = signIn(other.email());
        mvc.perform(get("/customer/bookings/" + booking.id()).session(otherSession)).andExpect(status().isNotFound());
        mvc.perform(get("/staff/bookings").session(otherSession)).andExpect(status().isForbidden());
        MockHttpSession staffSession = signIn("staff@example.test");
        mvc.perform(get("/customer/bookings").session(staffSession)).andExpect(status().isForbidden());
        mvc.perform(get("/staff/rooms").session(staffSession)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(otherSession).with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    void TCNFR03_databaseConstraintsAndRollback() {
        Booking booking = reserve(customer, DATES, "");
        assertThatThrownBy(() -> sql.update("UPDATE booking SET room_id=987654321 WHERE booking_id=?", booking.id()))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertCheckRejected(() -> sql.update("UPDATE booking SET check_out=check_in WHERE booking_id=?", booking.id()));
        sql.update("INSERT INTO payment VALUES(?,?,?,?,?)", booking.id(), booking.id(), TOTAL, "Alipay",
            LocalDateTime.ofInstant(START, ZoneOffset.UTC));
        assertThatThrownBy(() -> sql.update("INSERT INTO payment VALUES(?,?,?,?,?)", booking.id(), booking.id(),
            TOTAL,"Alipay",LocalDateTime.ofInstant(START,ZoneOffset.UTC))).isInstanceOf(DataIntegrityViolationException.class);
        sql.update("DELETE FROM payment WHERE booking_id=?", booking.id());
        assertCheckRejected(() -> sql.update("INSERT INTO payment VALUES(?,?,?,?,?)", booking.id(), booking.id(), TOTAL,"Wechat ",LocalDateTime.ofInstant(START,ZoneOffset.UTC)));
        sql.update("INSERT INTO reminder_log(booking_id,state,attempt_count) VALUES(?,'DELIVERY_UNKNOWN',1)", booking.id());
        assertThat(reminderState(booking.id())).isEqualTo("DELIVERY_UNKNOWN");
        sql.update("DELETE FROM reminder_log WHERE booking_id=?", booking.id());
        assertCheckRejected(() -> sql.update("INSERT INTO reminder_log(booking_id,state,attempt_count) VALUES(?,'NOT_A_STATE',1)", booking.id()));
        doThrow(new IllegalStateException("Simulated confirmation write failure"))
            .when(bookingRows).confirm(eq(booking.id()), any());
        assertThatThrownBy(() -> payments.pay(customer.id(), booking.id(), TOTAL, "Alipay")).isInstanceOf(IllegalStateException.class);
        assertThat(count("payment")).isZero();
        assertThat(bookings.view(customer.id(), booking.id()).booking().status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
    }

    @Test
    void TCNFR04_mvcCorePagesAndForms() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/rooms").param("checkIn",ARRIVAL.toString()).param("checkOut",DATES.checkOut().toString()))
            .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Room 101")));
        mvc.perform(post("/register").with(csrf()).param("name","New Guest")
            .param("email","new@example.test").param("password",PASSWORD)).andExpect(redirectedUrl("/login?registered"));
        MockHttpSession session = signIn("new@example.test");
        mvc.perform(get("/customer").session(session)).andExpect(status().isOk());
        mvc.perform(get("/customer/membership").session(session)).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("One-time fee CNY 99.00")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("for=\"payment-method\"")));
        mvc.perform(get("/rooms/" + room.id())).andExpect(status().isOk());
        mvc.perform(get("/customer/bookings/new").session(session).param("roomId",Long.toString(room.id()))
            .param("checkIn",ARRIVAL.toString()).param("checkOut",DATES.checkOut().toString())).andExpect(status().isOk());
        String target = mvc.perform(post("/customer/bookings").session(session).with(csrf())
            .param("roomId",Long.toString(room.id())).param("checkIn",ARRIVAL.toString())
            .param("checkOut",DATES.checkOut().toString()).param("guestName","Guest").param("guestCount","2").param("callingCode","+86").param("phoneNumber","13800000000")
            .param("contactEmail","new@example.test").param("specialRequest","Quiet room"))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(target + "/payment").session(session)).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"method\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
        mvc.perform(post(target + "/payment").session(session).with(csrf()).param("amount","240.00").param("method","Alipay"))
            .andExpect(redirectedUrl(target));
        mvc.perform(get(target).session(session)).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Payment receipt")));
        mvc.perform(get("/customer/bookings").session(session)).andExpect(status().isOk());
        MockHttpSession staffSession = signIn("staff@example.test");
        for (String path : List.of("/staff","/staff/rooms/new","/staff/rooms/" + room.id(),"/staff/bookings","/staff/requests")) {
            mvc.perform(get(path).session(staffSession)).andExpect(status().isOk());
        }
    }

    @Test
    void TCNFR01_hundredSearchesAndTenConcurrentUsers() throws Exception {
        for (int index = 1; index < 100; index++) {
            roomRows.save(new Room(0, "BENCH-" + index, RoomType.STANDARD, room.nightlyRate(), 3,
                "Wi-Fi", RoomStatus.AVAILABLE, false));
        }
        assertThat(count("room")).isEqualTo(100);
        var client = java.net.http.HttpClient.newHttpClient();
        var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(
            "http://127.0.0.1:" + serverPort + "/rooms?checkIn=" + ARRIVAL + "&checkOut=" + DATES.checkOut()
                + "&type=STANDARD&guests=2")).timeout(Duration.ofSeconds(15)).build();
        assertThat(client.send(request, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
        long[] durations = new long[100];
        ExecutorService users = Executors.newFixedThreadPool(10);
        CyclicBarrier together = new CyclicBarrier(10);
        try {
            List<Future<Void>> sessions = new ArrayList<>();
            for (int user = 0; user < 10; user++) {
                int startIndex = user * 10;
                sessions.add(users.submit(() -> {
                    for (int i = 0; i < 10; i++) {
                        together.await(15, TimeUnit.SECONDS);
                        long started = System.nanoTime();
                        var result = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
                        durations[startIndex + i] = System.nanoTime() - started;
                        assertThat(result.statusCode()).isEqualTo(200);
                        assertThat(result.body()).contains("Room BENCH-99", "Available rooms");
                    }
                    return null;
                }));
            }
            for (Future<Void> session : sessions) {
                session.get(60, TimeUnit.SECONDS);
            }
        } finally {
            users.shutdownNow();
        }
        Arrays.sort(durations);
        long withinTarget = Arrays.stream(durations).filter(ns -> ns <= 2_000_000_000L).count();
        System.out.printf(Locale.ROOT, "TC-NFR-01 local: %d/100 within 2s, p95 %.2f ms, max %.2f ms%n",
            withinTarget, durations[94] / 1e6, durations[99] / 1e6);
        assertThat(withinTarget).isGreaterThanOrEqualTo(95);
    }

    private void assertCheckRejected(org.assertj.core.api.ThrowableAssert.ThrowingCallable update) {
        assertThatThrownBy(update).hasRootCauseInstanceOf(java.sql.SQLException.class)
            .rootCause().satisfies(error -> assertThat(((java.sql.SQLException) error).getErrorCode()).isEqualTo(3819));
    }

    private Booking reserve(Customer owner, StayDates dates, String note) {
        return reserve(owner, dates, note, 2);
    }

    private Booking reserve(Customer owner, StayDates dates, String note, int guests) {
        return bookings.create(owner.id(), new BookingRequest(room.id(), dates, owner.name(), guests, owner.email(), note)).booking();
    }

    private int count(String table) { return sql.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }

    private String reminderState(int id) {
        return sql.queryForObject("SELECT state FROM reminder_log WHERE booking_id=?", String.class, id);
    }

    private void asStaff() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "staff@example.test", null, List.of(new SimpleGrantedAuthority("ROLE_STAFF"))));
    }

    private MockHttpSession signIn(String email) throws Exception {
        var result = mvc.perform(post("/login").with(csrf()).param("email",email).param("password",PASSWORD))
            .andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private List<Object> race(Callable<?> left, Callable<?> right) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(2);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<?> action : List.of(left,right)) {
                futures.add(pool.submit(() -> {
                    gate.countDown();
                    if (!gate.await(5, TimeUnit.SECONDS)) {
                        throw new TimeoutException("Concurrent start barrier");
                    }
                    try { return action.call(); }
                    catch (RuleViolation failure) { return failure; }
                }));
            }
            return List.of(futures.get(0).get(15,TimeUnit.SECONDS),futures.get(1).get(15,TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}


