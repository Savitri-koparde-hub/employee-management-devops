package ems;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.EmptyResultDataAccessException;
import java.util.List;

@Service
@Transactional
class EmployeeService {
    private final EmployeeRepository repo;
    EmployeeService(EmployeeRepository repo) { this.repo = repo; }

    List<Employee> all() { return repo.all(); }
    Employee find(long id) { return repo.find(id); }

    Employee create(Employee e) {
        return find(repo.insert(e));
    }

    Employee replace(long id, Employee e) {
        repo.update(id,e);
        return find(id);
    }

    void delete(long id) {
        if (repo.delete(id)==0) throw new EmptyResultDataAccessException(1);
    }
}
