package com.encoredrop.auth.controller;

import com.encoredrop.auth.dto.AuthResponse;
import com.encoredrop.auth.dto.LoginRequest;
import com.encoredrop.auth.dto.RefreshRequest;
import com.encoredrop.auth.dto.RegisterOrganizerRequest;
import com.encoredrop.auth.dto.RegisterRequest;
import com.encoredrop.auth.dto.UpdateProfileRequest;
import com.encoredrop.auth.dto.UserResponse;
import com.encoredrop.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Reached via the Gateway at /api/auth/** (see gateway's application.yml routes). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** Needs the organizer invite code; without it the account cannot be created. */
    @PostMapping("/register-organizer")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerOrganizer(@Valid @RequestBody RegisterOrganizerRequest request) {
        return authService.registerOrganizer(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    /** Requires a valid access token; handy for checking that login worked. */
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return authService.getUser(UUID.fromString(authentication.getName()));
    }

    /** Update your own name and/or password. Only the fields you send are changed. */
    @PatchMapping("/me")
    public UserResponse updateMe(Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
        return authService.updateProfile(UUID.fromString(authentication.getName()), request);
    }

    /** Organizers and admins only (see SecurityConfig): the users behind a list of ids, for the sales log. */
    @PostMapping("/users/lookup")
    public List<UserResponse> lookupUsers(@RequestBody List<UUID> ids) {
        return authService.getUsers(ids);
    }
}