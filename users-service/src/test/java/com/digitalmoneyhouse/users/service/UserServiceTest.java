package com.digitalmoneyhouse.users.service;

import com.digitalmoneyhouse.users.client.AccountProvisioning;
import com.digitalmoneyhouse.users.dto.AccountResponse;
import com.digitalmoneyhouse.users.dto.UserRegisterRequest;
import com.digitalmoneyhouse.users.dto.UserUpdateRequest;
import com.digitalmoneyhouse.users.exception.ForbiddenException;
import com.digitalmoneyhouse.users.dto.UserResponse;
import com.digitalmoneyhouse.users.entity.User;
import com.digitalmoneyhouse.users.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.users.exception.UnauthorizedException;
import com.digitalmoneyhouse.users.exception.ValidationException;
import com.digitalmoneyhouse.users.mail.MailNotice;
import com.digitalmoneyhouse.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountProvisioning accountProvisioning;

    @Mock
    private MailNotice mailNotice;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T15:00:00Z"), ZoneOffset.UTC);
    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository, accountProvisioning, passwordEncoder, mailNotice, clock, "http://localhost:3000");
    }

    @Test
    void registerSavesUserAndAsksAccountServiceForTheWallet() {
        when(userRepository.save(org.mockito.ArgumentMatchers.any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });
        when(accountProvisioning.openAccount(1L, "ana@example.com")).thenReturn(
                new AccountResponse(2L, "1234567890123456789012", "sol.luna.rio", new BigDecimal("0.00")));

        UserResponse response = userService.register(request());

        assertEquals(1L, response.id());
        assertEquals("Ana", response.firstName());
        assertEquals("ana@example.com", response.email());
        assertEquals("1234567890123456789012", response.account().cvu());
        assertEquals("sol.luna.rio", response.account().alias());
        assertEquals(new BigDecimal("0.00"), response.account().balance());
        verify(accountProvisioning).openAccount(1L, "ana@example.com");

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertTrue(captor.getValue().getPassword().startsWith("$2a$"));
        assertFalse(captor.getValue().getPassword().contains("secreta12"));
        assertEquals(Boolean.FALSE, captor.getValue().getEmailVerified());
        assertTrue(captor.getValue().getVerificationCode().matches("\\d{6}"));
        verify(mailNotice).sendVerificationCode(eq("ana@example.com"), eq(captor.getValue().getVerificationCode()));
    }

    @Test
    void profileReturnsCvuAndAliasAndUpdateKeepsThem() {
        User user = savedUser();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(org.mockito.ArgumentMatchers.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(accountProvisioning.findByUserId(1L)).thenReturn(
                new AccountResponse(2L, "1234567890123456789012", "sol.luna.rio", new BigDecimal("0.00")));

        var profile = userService.profile(1L, "ana@example.com");
        var updated = userService.update(1L, "ana@example.com",
                new UserUpdateRequest("Ana Maria", "Perez", null, null, "1199887766", null));

        assertEquals("sol.luna.rio", profile.alias());
        assertEquals("1234567890123456789012", profile.cvu());
        assertEquals("Ana Maria", updated.firstName());
        assertEquals("sol.luna.rio", updated.alias());
        verify(accountProvisioning, org.mockito.Mockito.never()).updateOwnerEmail(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateEmailAlsoUpdatesTheAccountOwner() {
        User user = savedUser();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(org.mockito.ArgumentMatchers.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(accountProvisioning.findByUserId(1L)).thenReturn(
                new AccountResponse(2L, "1234567890123456789012", "sol.luna.rio", new BigDecimal("0.00")));

        var updated = userService.update(1L, "ana@example.com",
                new UserUpdateRequest(null, null, null, "ana.nueva@example.com", null, null));

        assertEquals("ana.nueva@example.com", updated.email());
        verify(accountProvisioning).updateOwnerEmail(1L, "ana.nueva@example.com");
    }

    @Test
    void profileRejectsAnotherUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(savedUser()));

        assertThrows(ForbiddenException.class, () -> userService.profile(1L, "otro@example.com"));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("ana@example.com")).thenReturn(true);

        ValidationException exception = assertThrows(ValidationException.class, () -> userService.register(request()));

        assertEquals("El email ya está registrado", exception.getMessage());
    }

    @Test
    void verifyCredentialsAcceptsMatchingPassword() {
        User user = new User();
        user.setEmail("ana@example.com");
        user.setPassword(passwordEncoder.encode("secreta12"));
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));

        assertEquals("ana@example.com", userService.verifyCredentials(" Ana@Example.com ", "secreta12"));
    }

    @Test
    void verifyCredentialsRejectsUnknownUserAndWrongPasswordWithTheSameMessage() {
        User user = new User();
        user.setEmail("ana@example.com");
        user.setPassword(passwordEncoder.encode("secreta12"));
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userRepository.findByEmailIgnoreCase("otro@example.com")).thenReturn(Optional.empty());

        UnauthorizedException wrongPassword = assertThrows(
                UnauthorizedException.class,
                () -> userService.verifyCredentials("ana@example.com", "otraClave1"));
        UnauthorizedException unknownUser = assertThrows(
                UnauthorizedException.class,
                () -> userService.verifyCredentials("otro@example.com", "secreta12"));

        assertEquals("Email o contraseña incorrectos", wrongPassword.getMessage());
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    @Test
    void verifyCredentialsBlocksAnUnverifiedEmail() {
        User user = new User();
        user.setEmail("ana@example.com");
        user.setPassword(passwordEncoder.encode("secreta12"));
        user.setEmailVerified(false);
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));

        ForbiddenException exception = assertThrows(
                ForbiddenException.class,
                () -> userService.verifyCredentials("ana@example.com", "secreta12"));

        assertEquals("Tenés que verificar tu correo antes de iniciar sesión", exception.getMessage());
    }

    @Test
    void verifyEmailMarksTheAccountAndRejectsAWrongCode() {
        User user = registeredUser();
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.verifyEmail("ana@example.com", "123456");

        assertEquals(Boolean.TRUE, user.getEmailVerified());
        assertNull(user.getVerificationCode());
        assertThrows(ValidationException.class, () -> userService.verifyEmail("ana@example.com", "000000"));
    }

    @Test
    void resetPasswordStoresBcryptAndInvalidatesTheToken() {
        User user = registeredUser();
        user.setPasswordResetToken("token-1");
        user.setPasswordResetExpiresAt(clock.instant().plusSeconds(60));
        when(userRepository.findByPasswordResetToken("token-1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.resetPassword("token-1", "nuevaClave1", "nuevaClave1");

        assertTrue(passwordEncoder.matches("nuevaClave1", user.getPassword()));
        assertNull(user.getPasswordResetToken());
        assertThrows(ValidationException.class, () -> userService.resetPassword("token-1", "nuevaClave1", "otraClave1"));
    }

    @Test
    void forgotPasswordSendsTheFrontendLinkAndUnknownEmailIs404() {
        User user = registeredUser();
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.requestPasswordReset("ana@example.com");

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailNotice).sendPasswordReset(eq("ana@example.com"), link.capture());
        assertTrue(link.getValue().startsWith("http://localhost:3000/reset-password?token="));
        assertThrows(ResourceNotFoundException.class, () -> userService.requestPasswordReset("otro@example.com"));
    }

    private User registeredUser() {
        User user = savedUser();
        user.setEmailVerified(false);
        user.setVerificationCode("123456");
        user.setVerificationExpiresAt(clock.instant().plusSeconds(60));
        return user;
    }

    private User savedUser() {
        User user = new User();
        user.setId(1L);
        user.setFirstName("Ana");
        user.setLastName("Perez");
        user.setDni("12345678");
        user.setEmail("ana@example.com");
        user.setPhoneNumber("1122334455");
        user.setPassword("hash");
        return user;
    }

    private UserRegisterRequest request() {
        return new UserRegisterRequest(" Ana ", "Perez", " Ana@Example.com ", "12345678", "1122334455", "secreta12");
    }
}
