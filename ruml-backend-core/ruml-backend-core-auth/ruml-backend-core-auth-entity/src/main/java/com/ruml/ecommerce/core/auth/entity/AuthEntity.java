package com.ruml.ecommerce.core.auth.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@jakarta.persistence.Entity
@Table(name = "auths")
public class AuthEntity implements Entity<AuthId> {

    public static final String DEFAULT_ROLE = "CUSTOMER";
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private AuthId id;
    
    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "role", nullable = false)
    private String role;

    @Column(name = "name")
    private String name;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "verification_token")
    private String verificationToken;

    @Column(name = "verification_token_expires_at")
    private Instant verificationTokenExpiresAt;

    @Column(name = "reset_token")
    private String resetToken;

    @Column(name = "reset_token_expires_at")
    private Instant resetTokenExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected AuthEntity() {
        // JPA requires default constructor
    }

    public AuthEntity(AuthId id, String email, String passwordHash) {
        this(id, email, passwordHash, DEFAULT_ROLE);
    }

    public AuthEntity(AuthId id, String email, String passwordHash, String role) {
        this(id, email, passwordHash, role, null, null);
    }

    public AuthEntity(AuthId id, String email, String passwordHash, String role, String name, String phone) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = (role == null || role.isBlank()) ? DEFAULT_ROLE : role;
        this.name = name;
        this.phone = phone;
        this.emailVerified = false;
    }

    @Override
    public AuthId getId() {
        return id;
    }
    
    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getVerificationToken() { return verificationToken; }
    public Instant getVerificationTokenExpiresAt() { return verificationTokenExpiresAt; }
    public String getResetToken() { return resetToken; }
    public Instant getResetTokenExpiresAt() { return resetTokenExpiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void updateProfile(String name, String phone) {
        this.name = name;
        this.phone = phone;
    }

    public void updateRole(String role) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Role must not be blank");
        }
        this.role = role.trim();
    }

    public void updatePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash must not be blank");
        }
        this.passwordHash = passwordHash;
    }

    public void issueVerificationToken(String token) {
        issueVerificationToken(token, Instant.now().plus(java.time.Duration.ofHours(24)));
    }

    public void issueVerificationToken(String token, Instant expiresAt) {
        this.verificationToken = token;
        this.verificationTokenExpiresAt = expiresAt;
        this.emailVerified = false;
    }

    public void clearVerificationToken() {
        this.verificationToken = null;
        this.verificationTokenExpiresAt = null;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
        this.verificationToken = null;
        this.verificationTokenExpiresAt = null;
    }

    public void issueResetToken(String token, Instant expiresAt) {
        this.resetToken = token;
        this.resetTokenExpiresAt = expiresAt;
    }

    public void clearResetToken() {
        this.resetToken = null;
        this.resetTokenExpiresAt = null;
    }
}
