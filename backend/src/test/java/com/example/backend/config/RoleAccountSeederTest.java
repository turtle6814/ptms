package com.example.backend.config;

import com.example.backend.user.entity.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoleAccountSeederTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(UserRepository.class, () -> mock(UserRepository.class))
            .withBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class))
            .withUserConfiguration(RoleAccountSeeder.class);

    @Test
    void disabledByDefaultWhenPropertyIsUnsetOrFalse() {
        contextRunner.run(context -> assertFalse(context.containsBean("roleAccountSeeder")));

        contextRunner.withPropertyValues("app.seed-dev-accounts=false")
                .run(context -> assertFalse(context.containsBean("roleAccountSeeder")));
    }

    @Test
    void enabledOnlyWhenExplicitlyOptedIn() {
        contextRunner.withPropertyValues("app.seed-dev-accounts=true")
                .run(context -> assertTrue(context.containsBean("roleAccountSeeder")));
    }

    @Test
    void skipsSeedAccountWhenEitherUsernameOrPhoneNumberAlreadyExists() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.existsByUsername("admin")).thenReturn(true);
        when(userRepository.existsByPhoneNumber("0900000002")).thenReturn(true);

        RoleAccountSeeder seeder = new RoleAccountSeeder(userRepository, passwordEncoder);
        seeder.run();

        // admin skipped by username, organizer skipped by phoneNumber -> only referee & user saved
        verify(userRepository, times(2)).save(any(User.class));
    }
}
