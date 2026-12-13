package xyz.novexretailpos.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "owners")
public class Owner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = false;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Owner() {
    }

    public Owner(String name, String passwordHash) {
        setName(name);
        setPasswordHash(passwordHash);
        this.active = false;
    }

    public void activate(String email, String passwordHash) {
        setEmail(email);
        setPasswordHash(passwordHash);
        this.active = true;
        this.activatedAt = Instant.now();
    }

    public void deactivate() {
        this.active = false;
        this.incrementTokenVersion();
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }

    public String getEmail() { return email; }
    public void setEmail(String email) {
        if (email != null) {
            if (email.isBlank() || email.trim().length() > 255) {
                throw new IllegalArgumentException("Owner email must be 1-255 characters if provided");
            }
            this.email = email.trim().toLowerCase();
        } else {
            this.email = null;
        }
    }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Owner password hash is required");
        }
        this.passwordHash = passwordHash;
    }

    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 100) {
            throw new IllegalArgumentException("Owner name must be 1-100 characters");
        }
        this.name = name.trim();
    }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getTokenVersion() { return tokenVersion; }
    public void incrementTokenVersion() { this.tokenVersion++; }

    public Instant getActivatedAt() { return activatedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
