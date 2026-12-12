package com.encoredrop.auth.service;

import com.encoredrop.auth.dto.AuthResponse;
import com.encoredrop.auth.dto.LoginRequest;
import com.encoredrop.auth.dto.RegisterOrganizerRequest;
import com.encoredrop.auth.dto.RegisterRequest;
import com.encoredrop.auth.dto.UpdateProfileRequest;
import com.encoredrop.auth.dto.UserResponse;
import com.encoredrop.auth.entity.Role;
import com.encoredrop.auth.entity.User;
import com.encoredrop.auth.exception.EmailAlreadyRegisteredException;
import com.encoredrop.auth.exception.IncorrectPasswordException;
import com.encoredrop.auth.exception.InvalidCredentialsException;
import com.encoredrop.auth.exception.InvalidInviteCodeException;
import com.encoredrop.auth.exception.InvalidTokenException;
import com.encoredrop.auth.repository.UserRepository;
import com.encoredrop.auth.security.JwtService;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String organizerInviteCode;

    /**
     * @param organizerInviteCode the secret needed to sign up as an organizer (env ORGANIZER_INVITE_CODE).
     *                            Blank means organizer sign-up is switched off.
     */
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Value("${ORGANIZER_INVITE_CODE:}") String organizerInviteCode) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.organizerInviteCode = organizerInviteCode;
    }

    /**
     * Everyone who registers here is a plain USER. There is intentionally no
     * way to ask for ORGANIZER or ADMIN in this request, otherwise anyone
     * could grant themselves elevated rights. Organizers sign up through
     * registerOrganizer (needs the invite code); admins are promoted in the database.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        return createUser(request.email(), request.password(), request.fullName(), Role.USER);
    }

    @Transactional
    public UserResponse registerOrganizer(RegisterOrganizerRequest request) {
        if (!inviteCodeMatches(request.inviteCode())) {
            throw new InvalidInviteCodeException();
        }
        return createUser(request.email(), request.password(), request.fullName(), Role.ORGANIZER);
    }

    private UserResponse createUser(String rawEmail, String password, String fullName, Role role) {
        String email = normalize(rawEmail);

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException("That email is already registered");
        }

        User user = new User(email, passwordEncoder.encode(password), fullName.trim(), role);
        return UserResponse.from(userRepository.save(user));
    }

    // Constant-time comparison, and a blank configured code never matches anything
    private boolean inviteCodeMatches(String supplied) {
        if (organizerInviteCode.isBlank() || supplied == null) {
            return false;
        }
        return MessageDigest.isEqual(
                organizerInviteCode.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return issueTokens(user);
    }

    /**
     * Refresh tokens are stateless JWTs, so this simply verifies one and
     * issues a fresh pair. Known limitation: with nothing stored server-side,
     * a stolen refresh token can't be revoked before it expires. A production
     * system would store refresh-token IDs and rotate/revoke them.
     */
    @Transactional(readOnly = true)
    public AuthResponse refresh(String refreshToken) {
        Claims claims = jwtService.parse(refreshToken, JwtService.TYPE_REFRESH)
                .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid or expired"));

        User user = userRepository.findById(UUID.fromString(claims.getSubject()))
                .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid or expired"));

        return issueTokens(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(UUID userId) {
        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new InvalidTokenException("User no longer exists"));
    }

    /**
     * Changes the signed-in user's name and/or password. A new password is only accepted together with the
     * correct current one, and that is checked first so a refused request changes nothing.
     */
    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidTokenException("User no longer exists"));

        if (request.newPassword() != null
                && (request.currentPassword() == null
                        || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash()))) {
            throw new IncorrectPasswordException();
        }
        if (request.fullName() != null) {
            user.rename(request.fullName().trim());
        }
        if (request.newPassword() != null) {
            user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        return UserResponse.from(userRepository.save(user));
    }

    /** Looks up several users at once (at most 1000 distinct ids). */
    @Transactional(readOnly = true)
    public List<UserResponse> getUsers(List<UUID> ids) {
        List<UUID> distinct = ids.stream().distinct().limit(1000).toList();
        return userRepository.findAllById(distinct).stream().map(user -> UserResponse.from(user)).toList();
    }

    private AuthResponse issueTokens(User user) {
        return new AuthResponse(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                jwtService.accessTokenTtlSeconds());
    }

    // Emails are compared case-insensitively by normalizing before every lookup and save.
    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}