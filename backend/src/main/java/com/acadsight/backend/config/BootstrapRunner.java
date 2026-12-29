package com.acadsight.backend.config;

import com.acadsight.backend.dto.CreateAdminRequest;
import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.service.BootstrapService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs one provisioning command and exits. Exists only when the operator passes
 * --acadsight.bootstrap=... The password comes from the environment so that it is
 * not visible in the process list or shell history.
 */
@Component
@ConditionalOnProperty("acadsight.bootstrap")
public class BootstrapRunner implements ApplicationRunner {

    private final BootstrapService bootstrap;
    private final ConfigurableApplicationContext context;

    public BootstrapRunner(BootstrapService bootstrap, ConfigurableApplicationContext context) {
        this.bootstrap = bootstrap;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        int exitCode = 0;
        try {
            String command = required(args, "acadsight.bootstrap");
            String password = System.getenv("ACADSIGHT_ADMIN_PASSWORD");
            switch (command) {
                case "create-school" -> {
                    CreateSchoolRequest school = new CreateSchoolRequest();
                    school.setName(required(args, "school-name"));
                    school.setAddress(required(args, "school-address"));
                    Long id = bootstrap.createSchool(school, admin(args, password));
                    System.out.println("Created school with ID " + id);
                }
                case "add-admin" -> {
                    Long schoolId = Long.valueOf(required(args, "school-id"));
                    bootstrap.addFirstAdmin(schoolId, admin(args, password));
                    System.out.println("Administrator created for school " + schoolId);
                }
                case "reset-admin-password" -> {
                    bootstrap.resetAdminPassword(required(args, "admin-email"), password);
                    System.out.println("Temporary password set");
                }
                default -> throw new InvalidRequestException("Unknown command: " + command);
            }
        } catch (RuntimeException e) {
            System.err.println("Provisioning failed: " + e.getMessage());
            exitCode = 1;
        }
        int code = exitCode;
        System.exit(SpringApplication.exit(context, () -> code));
    }

    private CreateAdminRequest admin(ApplicationArguments args, String password) {
        CreateAdminRequest admin = new CreateAdminRequest();
        admin.setFullName(required(args, "admin-name"));
        admin.setEmail(required(args, "admin-email"));
        admin.setPassword(password);
        return admin;
    }

    private String required(ApplicationArguments args, String name) {
        List<String> values = args.getOptionValues(name);
        if (values == null || values.isEmpty() || values.get(0).isBlank()) {
            throw new InvalidRequestException("Missing --" + name + "=...");
        }
        return values.get(0);
    }
}
