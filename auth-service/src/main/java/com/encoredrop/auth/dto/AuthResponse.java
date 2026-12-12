package com.encoredrop.auth.dto;
 
/** expiresInSeconds is the ACCESS token's lifetime, so clients know when to refresh. */
public record AuthResponse(String accessToken, String refreshToken, long expiresInSeconds) {
}