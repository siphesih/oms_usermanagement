package fnb.oms_usermanagement.config;

import fnb.oms_usermanagement.entity.Role;
import fnb.oms_usermanagement.entity.User;
import fnb.oms_usermanagement.entity.UserCredentials;
import fnb.oms_usermanagement.repository.UserCredentialsRepository;
import fnb.oms_usermanagement.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// Registration only ever creates CUSTOMER accounts, so this is how the first ADMIN gets created:
// set ADMIN_EMAIL and ADMIN_PASSWORD and the account is created on startup.
@Slf4j
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final UserCredentialsRepository userCredentialsRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminAccountInitializer(UserRepository userRepository,
                                   UserCredentialsRepository userCredentialsRepository,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${oms.admin.email:}") String adminEmail,
                                   @Value("${oms.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail.trim();
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail.isEmpty()) {
            log.info("ADMIN_EMAIL not set; no admin account bootstrapped");
            return;
        }
        if (adminPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters when ADMIN_EMAIL is set");
        }

        Optional<User> existing = userRepository.findByEmail(adminEmail);
        if (existing.isPresent()) {
            // Never promote an existing account: anyone could have registered this email
            // first, and promoting it would hand them admin rights with their own password
            if (existing.get().getRole() != Role.ADMIN) {
                log.warn("ADMIN_EMAIL {} is already registered as a non-admin account; it was NOT promoted. "
                        + "Choose an ADMIN_EMAIL that isn't registered.", adminEmail);
            }
            return;
        }

        User admin = userRepository.save(User.builder()
                .firstName("Admin")
                .surname("Account")
                .email(adminEmail)
                .role(Role.ADMIN)
                .build());

        userCredentialsRepository.save(UserCredentials.builder()
                .user(admin)
                .passwordHash(passwordEncoder.encode(adminPassword))
                .build());

        log.info("Created admin account {}", adminEmail);
    }
}
