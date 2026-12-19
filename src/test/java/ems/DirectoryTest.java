package ems;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:test;MODE=MySQL")
@AutoConfigureMockMvc
class DirectoryTest {
    @Autowired MockMvc api;
    String base="/api/employees";
    String body="""
        {"name":"Mira Rao","email":"mira@example.org","designation":"Trainee","department":"Cloud","salary":30000}
        """;

    @Test void employeeLifecycle() throws Exception {
        api.perform(post(base).contentType("application/json").content(body))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(1));
        api.perform(get(base)).andExpect(jsonPath("$[0].name").value("Mira Rao"));
        api.perform(get(base+"/1")).andExpect(jsonPath("$.department").value("Cloud"));
        api.perform(post(base).contentType("application/json").content(body))
            .andExpect(status().isConflict());
        api.perform(put(base+"/1").contentType("application/json").content(body.replace("Cloud","Platform")))
            .andExpect(jsonPath("$.department").value("Platform"));
        api.perform(delete(base+"/1")).andExpect(status().isNoContent());
        api.perform(get(base+"/1")).andExpect(status().isNotFound());
    }

    @Test void rejectsNegativeSalary() throws Exception {
        api.perform(post(base).contentType("application/json").content(body.replace("30000","-1")))
            .andExpect(status().isBadRequest());
    }
}
