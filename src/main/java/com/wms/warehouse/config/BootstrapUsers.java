package com.wms.warehouse.config;

import com.wms.warehouse.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class BootstrapUsers implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String adminPassword;
    private final String staffPassword;
    private final String readerPassword;

    BootstrapUsers(UserRepository users, PasswordEncoder passwords,
                   @Value("${WAREHOUSE_ADMIN_PASSWORD:}") String adminPassword,
                   @Value("${WAREHOUSE_STAFF_PASSWORD:}") String staffPassword,
                   @Value("${WAREHOUSE_READER_PASSWORD:}") String readerPassword) {
        this.users = users;
        this.passwords = passwords;
        this.adminPassword = adminPassword;
        this.staffPassword = staffPassword;
        this.readerPassword = readerPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        createIfConfigured("admin", adminPassword, "ADMIN");
        createIfConfigured("staff", staffPassword, "STAFF");
        createIfConfigured("reader", readerPassword, "READER");
    }

    private void createIfConfigured(String username, String password, String role) {
        if (!password.isBlank() && users.findByUsername(username).isEmpty()) {
            users.createIfMissing(username, passwords.encode(password), role);
        }
    }
}
