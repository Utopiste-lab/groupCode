package group8.resort.repository;

import group8.resort.domain.Customer;
import java.util.Optional;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerRepository extends JdbcRepository {
    private static final RowMapper<Customer> CUSTOMER = (r,n) ->
        new Customer(r.getLong("customer_id"), r.getString("name"), r.getString("email"), r.getString("password_hash"));

    public CustomerRepository(JdbcTemplate sql) { super(sql); }

    public boolean existsByEmail(String email) { return findByEmail(email).isPresent(); }

    public Optional<Customer> findByEmail(String email) {
        return one("SELECT * FROM customer WHERE email=?", CUSTOMER, email);
    }

    public Customer lockCustomer(long id) {
        return one("SELECT * FROM customer WHERE customer_id=? FOR UPDATE", CUSTOMER, id).orElseThrow();
    }

    public Customer save(Customer customer) {
        long id = insert("INSERT INTO customer(name,email,password_hash) VALUES(?,?,?)",
            customer.name(), customer.email(), customer.passwordHash());
        return new Customer(id, customer.name(), customer.email(), customer.passwordHash());
    }
}
