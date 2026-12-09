package xyz.novexretailpos.backend.config;

import xyz.novexretailpos.backend.entity.Employee;
import xyz.novexretailpos.backend.entity.EmployeeRole;
import xyz.novexretailpos.backend.repository.EmployeeRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminPin;

    public AdminBootstrapRunner(
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_PIN:}") String adminPin
    ) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminPin = adminPin;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (employeeRepository.existsByRole(EmployeeRole.ADMIN)) {
            return;
        }

        if (adminPin == null || adminPin.isBlank()) {
            throw new IllegalStateException(
                    "No Admin account exists. Set ADMIN_PIN to provision the initial Admin account."
            );
        }

        if (adminPin.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("ADMIN_PIN exceeds the supported length.");
        }

        Employee admin = new Employee(
                "Manager",
                EmployeeRole.ADMIN,
                passwordEncoder.encode(adminPin)
        );

        employeeRepository.save(admin);
    }
}
