package fnb.oms_usermanagement.config;

import fnb.oms_usermanagement.entity.Role;
import fnb.oms_usermanagement.entity.User;
import fnb.oms_usermanagement.entity.UserCredentials;
import fnb.oms_usermanagement.repository.UserCredentialsRepository;
import fnb.oms_usermanagement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

    private static final String EMAIL = "admin@oms.local";
    private static final String PASSWORD = "a-long-admin-password";

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserCredentialsRepository userCredentialsRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void doesNothingWhenAdminEmailIsNotSet() {
        initializer("  ", "").run(null);

        verifyNoInteractions(userRepository, userCredentialsRepository, passwordEncoder);
    }

    @Test
    void refusesToStartWithAShortPassword() {
        assertThatThrownBy(() -> initializer(EMAIL, "short").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD");

        verifyNoInteractions(userRepository, userCredentialsRepository);
    }

    @Test
    void createsAdminWithHashedPasswordWhenEmailIsFree() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");

        initializer(" " + EMAIL + " ", PASSWORD).run(null);

        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(user.capture());
        assertThat(user.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(user.getValue().getRole()).isEqualTo(Role.ADMIN);

        ArgumentCaptor<UserCredentials> credentials = ArgumentCaptor.forClass(UserCredentials.class);
        verify(userCredentialsRepository).save(credentials.capture());
        assertThat(credentials.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(credentials.getValue().getUser()).isSameAs(user.getValue());
    }

    @Test
    void neverPromotesAnExistingCustomerAccount() {
        User squatter = User.builder().email(EMAIL).role(Role.CUSTOMER).build();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(squatter));

        initializer(EMAIL, PASSWORD).run(null);

        assertThat(squatter.getRole()).isEqualTo(Role.CUSTOMER);
        verify(userRepository, never()).save(any());
        verifyNoInteractions(userCredentialsRepository);
    }

    @Test
    void leavesAnExistingAdminAlone() {
        User admin = User.builder().email(EMAIL).role(Role.ADMIN).build();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin));

        initializer(EMAIL, PASSWORD).run(null);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(userCredentialsRepository, passwordEncoder);
    }

    private AdminAccountInitializer initializer(String email, String password) {
        return new AdminAccountInitializer(userRepository, userCredentialsRepository, passwordEncoder, email, password);
    }
}
