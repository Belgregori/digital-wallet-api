package com.digitalmoneyhouse.users.service;

import com.digitalmoneyhouse.users.client.AccountProvisioning;
import com.digitalmoneyhouse.users.dto.AccountResponse;
import com.digitalmoneyhouse.users.dto.UserProfileResponse;
import com.digitalmoneyhouse.users.dto.UserRegisterRequest;
import com.digitalmoneyhouse.users.dto.UserResponse;
import com.digitalmoneyhouse.users.dto.UserUpdateRequest;
import com.digitalmoneyhouse.users.entity.User;
import com.digitalmoneyhouse.users.exception.ForbiddenException;
import com.digitalmoneyhouse.users.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.users.exception.UnauthorizedException;
import com.digitalmoneyhouse.users.exception.ValidationException;
import com.digitalmoneyhouse.users.mail.MailNotice;
import com.digitalmoneyhouse.users.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final String INVALID_CREDENTIALS = "Email o contraseña incorrectos";
    private static final String UNVERIFIED_EMAIL = "Tenés que verificar tu correo antes de iniciar sesión";
    private static final String INVALID_CODE = "El código es incorrecto o está vencido";
    private static final String INVALID_TOKEN = "El token no es válido o está vencido";
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}$");
    private static final Duration CODE_TTL = Duration.ofMinutes(15);
    private static final Duration RESET_TTL = Duration.ofMinutes(30);

    private final UserRepository userRepository;
    private final AccountProvisioning accountProvisioning;
    private final PasswordEncoder passwordEncoder;
    private final MailNotice mailNotice;
    private final Clock clock;
    private final String frontendUrl;
    private final String dummyHash;
    private final SecureRandom random = new SecureRandom();

    public UserService(
            UserRepository userRepository,
            AccountProvisioning accountProvisioning,
            PasswordEncoder passwordEncoder,
            MailNotice mailNotice,
            Clock clock,
            @Value("${app.frontend-url}") String frontendUrl) {
        this.userRepository = userRepository;
        this.accountProvisioning = accountProvisioning;
        this.passwordEncoder = passwordEncoder;
        this.mailNotice = mailNotice;
        this.clock = clock;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        this.dummyHash = passwordEncoder.encode("dummy-password");
    }

    @Transactional
    public UserResponse register(UserRegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ValidationException("El email ya está registrado");
        }

        String dni = request.dni().trim();
        if (userRepository.existsByDni(dni)) {
            throw new ValidationException("El DNI ya está registrado");
        }

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setDni(dni);
        user.setEmail(email);
        user.setPhoneNumber(request.phoneNumber().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        String code = verificationCode();
        user.setEmailVerified(false);
        user.setVerificationCode(code);
        user.setVerificationExpiresAt(clock.instant().plus(CODE_TTL));
        User saved = userRepository.save(user);
        mailNotice.sendVerificationCode(saved.getEmail(), code);
        AccountResponse account = accountProvisioning.openAccount(saved.getId(), saved.getEmail());
        return UserResponse.of(saved, account);
    }

    @Transactional
    public void verifyEmail(String email, String code) {
        String normalized = normalizeEmail(email);
        String submitted = code == null ? "" : code.trim();
        User user = userRepository.findByEmailIgnoreCase(normalized).orElse(null);
        Instant now = clock.instant();
        if (user == null
                || user.getVerificationCode() == null
                || user.getVerificationExpiresAt() == null
                || now.isAfter(user.getVerificationExpiresAt())
                || !user.getVerificationCode().equals(submitted)) {
            throw new ValidationException(INVALID_CODE);
        }
        user.setEmailVerified(true);
        user.setVerificationCode(null);
        user.setVerificationExpiresAt(null);
        userRepository.save(user);
    }

    @Transactional
    public void requestPasswordReset(String email) {
        String normalized = normalizeEmail(email);
        User user = userRepository.findByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("El email no está registrado"));
        String token = java.util.UUID.randomUUID().toString();
        user.setPasswordResetToken(token);
        user.setPasswordResetExpiresAt(clock.instant().plus(RESET_TTL));
        userRepository.save(user);
        String link = frontendUrl + "/reset-password?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        mailNotice.sendPasswordReset(user.getEmail(), link);
    }

    @Transactional
    public void resetPassword(String token, String newPassword, String confirmPassword) {
        if (token == null || token.isBlank()) {
            throw new ValidationException("El token es obligatorio");
        }
        if (newPassword == null || confirmPassword == null) {
            throw new ValidationException("La contraseña es obligatoria");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ValidationException("Las contraseñas no coinciden");
        }
        if (newPassword.length() < 8 || newPassword.length() > 72) {
            throw new ValidationException("La contraseña debe tener entre 8 y 72 caracteres");
        }
        User user = userRepository.findByPasswordResetToken(token.trim())
                .filter(found -> found.getPasswordResetExpiresAt() != null
                        && !clock.instant().isAfter(found.getPasswordResetExpiresAt()))
                .orElseThrow(() -> new ValidationException(INVALID_TOKEN));
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse profile(Long id, String email) {
        return toProfile(ownedUser(id, email));
    }

    @Transactional
    public UserProfileResponse update(Long id, String email, UserUpdateRequest request) {
        User user = ownedUser(id, email);
        boolean changed = false;
        if (request.firstName() != null) {
            user.setFirstName(requiredText(request.firstName(), "El nombre es obligatorio"));
            changed = true;
        }
        if (request.lastName() != null) {
            user.setLastName(requiredText(request.lastName(), "El apellido es obligatorio"));
            changed = true;
        }
        if (request.dni() != null) {
            String dni = request.dni().trim();
            if (userRepository.existsByDniAndIdNot(dni, user.getId())) {
                throw new ValidationException("El DNI ya está registrado");
            }
            user.setDni(dni);
            changed = true;
        }
        if (request.email() != null) {
            String updatedEmail = request.email().trim().toLowerCase();
            if (!EMAIL.matcher(updatedEmail).matches()) {
                throw new ValidationException("El email no es válido");
            }
            if (userRepository.existsByEmailIgnoreCaseAndIdNot(updatedEmail, user.getId())) {
                throw new ValidationException("El email ya está registrado");
            }
            if (!updatedEmail.equalsIgnoreCase(user.getEmail())) {
                accountProvisioning.updateOwnerEmail(user.getId(), updatedEmail);
            }
            user.setEmail(updatedEmail);
            changed = true;
        }
        if (request.phoneNumber() != null) {
            user.setPhoneNumber(request.phoneNumber().trim());
            changed = true;
        }
        if (request.password() != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
            changed = true;
        }
        if (!changed) {
            throw new ValidationException("No hay datos para actualizar");
        }
        return toProfile(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public String verifyCredentials(String email, String rawPassword) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (normalized.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new ValidationException("El email y la contraseña son obligatorios");
        }

        Optional<User> user = userRepository.findByEmailIgnoreCase(normalized);
        String hash = user.map(User::getPassword).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(rawPassword, hash);
        if (user.isEmpty() || !matches) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        if (Boolean.FALSE.equals(user.get().getEmailVerified())) {
            throw new ForbiddenException(UNVERIFIED_EMAIL);
        }
        return user.get().getEmail();
    }

    private String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (!EMAIL.matcher(normalized).matches()) {
            throw new ValidationException("El email no es válido");
        }
        return normalized;
    }

    private String verificationCode() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    private String requiredText(String value, String message) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new ValidationException(message);
        }
        return trimmed;
    }

    private User ownedUser(Long id, String email) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario no existe"));
        if (!user.getEmail().equalsIgnoreCase(email)) {
            throw new ForbiddenException("No tenés permiso para ver este usuario");
        }
        return user;
    }

    private UserProfileResponse toProfile(User user) {
        AccountResponse account = accountProvisioning.findByUserId(user.getId());
        return new UserProfileResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getDni(),
                user.getEmail(),
                user.getPhoneNumber(),
                account.cvu(),
                account.alias());
    }
}
