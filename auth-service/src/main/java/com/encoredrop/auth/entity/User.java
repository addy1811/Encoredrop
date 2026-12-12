package com.encoredrop.auth.entity;


import jakarta.persistence.*;
 
import java.time.Instant;
import java.util.UUID;


@Entity
@Table(name = "users")
public class User {
 
    @Id
    @GeneratedValue
    private UUID id;
 
    @Column(nullable = false, unique = true)
    private String email;
 
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
 
    @Column(name = "full_name", nullable = false)
    private String fullName;
 
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.USER;
 
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
 
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
 
    protected User() {
        // JPA
    }
 
    public User(String email, String passwordHash, String fullName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
    }
 
    public User(String email, String passwordHash, String fullName, Role role) {
        this(email, passwordHash, fullName);
        this.role = role;
    }
 
    public void rename(String fullName) {
        this.fullName = fullName;
        this.updatedAt = Instant.now();
    }

    public void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}