package ems;

import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.Statement;

@Repository
class EmployeeRepository {
    private final JdbcTemplate db;
    EmployeeRepository(JdbcTemplate db) { this.db = db; }

    private final RowMapper<Employee> mapper = (r, row) -> new Employee(
        r.getLong("id"), r.getString("name"), r.getString("email"),
        r.getString("department"), r.getString("designation"), r.getBigDecimal("salary"));

    List<Employee> all() {
        return db.query("SELECT * FROM employees ORDER BY id DESC", mapper);
    }

    Employee find(long id) {
        return db.queryForObject("SELECT * FROM employees WHERE id=?", mapper, id);
    }

    long insert(Employee e) {
        var keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(
                "INSERT INTO employees(name,email,department,designation,salary) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS);
            statement.setString(1,e.name());
            statement.setString(2,e.email().toLowerCase(Locale.ROOT));
            statement.setString(3,e.department());
            statement.setString(4,e.designation());
            statement.setBigDecimal(5,e.salary());
            return statement;
        },keys);
        return keys.getKey().longValue();
    }

    void update(long id, Employee e) {
        db.update("UPDATE employees SET name=?,email=?,department=?,designation=?,salary=? WHERE id=?",
            e.name(), e.email().toLowerCase(Locale.ROOT), e.department(), e.designation(), e.salary(), id);
    }

    int delete(long id) {
        return db.update("DELETE FROM employees WHERE id=?", id);
    }
}
