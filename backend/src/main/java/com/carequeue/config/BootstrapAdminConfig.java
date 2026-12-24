package com.carequeue.config;

import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Configuration
public class BootstrapAdminConfig {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminConfig.class);

    @Bean
    @Transactional
    CommandLineRunner bootstrapAdmin(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String rawPassword,
            @Value("${BOOTSTRAP_ADMIN_FULL_NAME:Clinic Admin}") String fullName) {
        return args -> {
            if (email.isBlank() || rawPassword.isBlank()) {
                return;
            }

            Role adminRole = roleRepository.findByName(RoleName.valueOf("ADMIN"))
                    .orElseThrow(() -> new IllegalStateException("ADMIN role not found in roles table"));

            userRepository.findByEmailIgnoreCase(email).ifPresentOrElse(user -> {
                if (!user.getRoles().contains(adminRole)) {
                    user.getRoles().add(adminRole);
                    userRepository.save(user);
                    log.info("Promoted existing bootstrap user to ADMIN from environment");
                }
            }, () -> {
                User admin = new User();
                admin.setFullName(fullName);
                admin.setEmail(email);
                admin.setPasswordHash(passwordEncoder.encode(rawPassword));
                admin.getRoles().add(adminRole);
                userRepository.save(admin);
                log.info("Created bootstrap ADMIN user from environment");
            });
        };
    }
}