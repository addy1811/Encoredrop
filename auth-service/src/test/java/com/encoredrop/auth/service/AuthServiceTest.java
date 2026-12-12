package com.encoredrop.auth.service;

import com.encoredrop.auth.config.JwtProperties;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long!!";
    private static final String INVITE_CODE = "let-me-in";

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;

    JwtService jwtService;
    AuthService authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(new JwtProperties(SECRET, 60_000, 120_000));
        authService = new AuthService(userRepository, passwordEncoder, jwtService, INVITE_CODE);
    }

    private User savedUser() {
        User u = new User("a@b.com", "hash", "A B");
        ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
        return u;
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndTrimsName() {
        when(userRepository.existsByEmail("a@b.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("HASH");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UserResponse r = authService.register(new RegisterRequest("  A@B.COM ", "Password123", " Adi "));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("a@b.com");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("HASH");
        assertThat(r.email()).isEqualTo("a@b.com");
        assertThat(r.fullName()).isEqualTo("Adi");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("a@b.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("a@b.com", "Password123", "Adi")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@b.com", "pw")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsWrongPassword() {
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@b.com", "bad")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginIssuesTokens() {
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(savedUser()));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        AuthResponse r = authService.login(new LoginRequest("A@b.com", "pw"));

        assertThat(r.accessToken()).isNotBlank();
        assertThat(r.refreshToken()).isNotBlank();
        assertThat(r.expiresInSeconds()).isEqualTo(60);
    }

    @Test
    void refreshRejectsAnAccessToken() {
        String access = jwtService.generateAccessToken(savedUser());

        assertThatThrownBy(() -> authService.refresh(access)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void refreshIssuesNewTokensForAValidRefreshToken() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));

        AuthResponse r = authService.refresh(jwtService.generateRefreshToken(u));

        assertThat(r.accessToken()).isNotBlank();
        assertThat(r.refreshToken()).isNotBlank();
    }

    @Test
    void refreshRejectsATokenForADeletedUser() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.empty());
        String refresh = jwtService.generateRefreshToken(u);

        assertThatThrownBy(() -> authService.refresh(refresh)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void getUsersLooksUpEachDistinctIdOnce() {
        User u = savedUser();
        when(userRepository.findAllById(List.of(u.getId()))).thenReturn(List.of(u));

        List<UserResponse> result = authService.getUsers(List.of(u.getId(), u.getId()));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).email()).isEqualTo("a@b.com");
    }

    @Test
    void registerOrganizerCreatesAnOrganizerWhenTheInviteCodeIsRight() {
        when(userRepository.existsByEmail("org@b.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("HASH");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UserResponse r = authService.registerOrganizer(
                new RegisterOrganizerRequest("Org@B.com", "Password123", "Olivia", INVITE_CODE));

        assertThat(r.role()).isEqualTo(Role.ORGANIZER);
        assertThat(r.email()).isEqualTo("org@b.com");
    }

    @Test
    void anOrdinaryRegistrationAlwaysCreatesAPlainUser() {
        when(userRepository.existsByEmail("a@b.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("HASH");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UserResponse r = authService.register(new RegisterRequest("a@b.com", "Password123", "Adi"));

        assertThat(r.role()).isEqualTo(Role.USER);
    }

    @Test
    void registerOrganizerRejectsAWrongInviteCodeWithoutTouchingTheDatabase() {
        assertThatThrownBy(() -> authService.registerOrganizer(
                new RegisterOrganizerRequest("o@b.com", "Password123", "O", "wrong")))
                .isInstanceOf(InvalidInviteCodeException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void organizerSignUpIsOffWhenNoInviteCodeIsConfigured() {
        AuthService disabled = new AuthService(userRepository, passwordEncoder, jwtService, "");

        assertThatThrownBy(() -> disabled.registerOrganizer(
                new RegisterOrganizerRequest("o@b.com", "Password123", "O", "")))
                .isInstanceOf(InvalidInviteCodeException.class);
    }

    // ---- updating your own profile ----

    @Test
    void updateProfileRenamesAndTrimsWithoutTouchingThePassword() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UserResponse r = authService.updateProfile(u.getId(), new UpdateProfileRequest("  New Name ", null, null));

        assertThat(r.fullName()).isEqualTo("New Name");
        assertThat(u.getPasswordHash()).isEqualTo("hash");
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void updateProfileChangesThePasswordWhenTheCurrentOneIsRight() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("OldPassword1", "hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPassword1")).thenReturn("NEWHASH");
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        authService.updateProfile(u.getId(), new UpdateProfileRequest(null, "OldPassword1", "NewPassword1"));

        assertThat(u.getPasswordHash()).isEqualTo("NEWHASH");
        assertThat(u.getFullName()).isEqualTo("A B"); // the name was not part of the request
    }

    @Test
    void updateProfileRefusesAWrongCurrentPasswordAndChangesNothing() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("Wrong1234", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.updateProfile(u.getId(), new UpdateProfileRequest("Sneaky Rename", "Wrong1234", "NewPassword1")))
                .isInstanceOf(IncorrectPasswordException.class);

        assertThat(u.getPasswordHash()).isEqualTo("hash");
        assertThat(u.getFullName()).isEqualTo("A B"); // not even the rename went through
        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateProfileNeedsTheCurrentPasswordToSetANewOne() {
        User u = savedUser();
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> authService.updateProfile(u.getId(), new UpdateProfileRequest(null, null, "NewPassword1")))
                .isInstanceOf(IncorrectPasswordException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateProfileRejectsAUserWhoNoLongerExists() {
        UUID gone = UUID.randomUUID();
        when(userRepository.findById(gone)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.updateProfile(gone, new UpdateProfileRequest("X", null, null)))
                .isInstanceOf(InvalidTokenException.class);
    }
}