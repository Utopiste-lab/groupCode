package group8.resort.repository;

import java.sql.*;
import java.time.*;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;

abstract class JdbcRepository {
    protected final JdbcTemplate sql;

    JdbcRepository(JdbcTemplate sql) { this.sql = sql; }

    protected <T> Optional<T> one(String query, RowMapper<T> mapper, Object... args) {
        return sql.query(query, mapper, args).stream().findFirst();
    }

    protected long insert(String query, Object... args) {
        var key = new GeneratedKeyHolder();
        sql.update(connection -> {
            var statement = connection.prepareStatement(query, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, key);
        return java.util.Objects.requireNonNull(key.getKey()).longValue();
    }

    protected static LocalDateTime utc(Instant time) {
        return LocalDateTime.ofInstant(time, ZoneOffset.UTC);
    }

    protected static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
