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
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = (role == null || role.isBlank()) ? DEFAULT_ROLE : role;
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
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
