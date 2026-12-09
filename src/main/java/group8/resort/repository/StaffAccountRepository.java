package group8.resort.repository;

import group8.resort.domain.StaffAccount;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class StaffAccountRepository extends JdbcRepository {
    public StaffAccountRepository(JdbcTemplate sql) { super(sql); }

    public boolean existsByEmail(String email) { return findByEmail(email).isPresent(); }

    public Optional<StaffAccount> findByEmail(String email) {
        return one("SELECT * FROM staff_account WHERE email=?",
            (r,n) -> new StaffAccount(r.getLong("staff_id"), r.getString("email"), r.getString("password_hash")), email);
    }
}
