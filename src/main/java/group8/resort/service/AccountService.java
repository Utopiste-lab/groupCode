package group8.resort.service;

import group8.resort.domain.*;
import group8.resort.repository.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final CustomerRepository customers;
    private final StaffAccountRepository staff;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public AccountService(CustomerRepository customers, StaffAccountRepository staff, PasswordEncoder encoder) {
        this.customers = customers;
        this.staff = staff;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("UnusedPassword0");
    }

    public Customer register(Registration request) {
        String name = Rules.text(request.name(), 100, "Name");
        String email = Rules.email(request.email());
        String password = request.password();
        Rules.require(password != null && password.codePointCount(0, password.length()) >= 8
            && password.getBytes(StandardCharsets.UTF_8).length <= 72
            && password.codePoints().anyMatch(Character::isLetter)
            && password.codePoints().anyMatch(Character::isDigit),
            "Use at least 8 characters with a letter and a number, within BCrypt's 72-byte limit.");
        if (staff.existsByEmail(email) || customers.existsByEmail(email)) {
            throw new RuleViolation("That email is already registered.");
        }
        try {
            return customers.save(new Customer(0, name, email, encoder.encode(password)));
        } catch (DuplicateKeyException ex) {
            throw new RuleViolation("That email is already registered.");
        }
    }

    public Principal authenticate(String email, String password) {
        String key = email.strip().toLowerCase(Locale.ROOT);
        var staffAccount = staff.findByEmail(key);
        var customer = customers.findByEmail(key);
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid email or password.");
        }
        if (staffAccount.isPresent()) {
            StaffAccount account = staffAccount.get();
            if (encoder.matches(password, account.passwordHash())) {
                return new Principal(account.id(), account.email(), account.role().name());
            }
        } else if (customer.isPresent()) {
            Customer account = customer.get();
            if (encoder.matches(password, account.passwordHash())) {
                return new Principal(account.id(), account.email(), "CUSTOMER");
            }
        } else {
            encoder.matches(password, dummyHash);
        }
        throw new BadCredentialsException("Invalid email or password.");
    }
}
