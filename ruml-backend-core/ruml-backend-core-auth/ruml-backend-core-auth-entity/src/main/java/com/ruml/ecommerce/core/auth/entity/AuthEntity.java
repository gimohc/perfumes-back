package com.ruml.ecommerce.core.auth.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Table;

@jakarta.persistence.Entity
@Table(name = "auths")
public class AuthEntity implements Entity<AuthId> {

    public static final String DEFAULT_ROLE = "CUSTOMER";
    
    @EmbeddedId
    private AuthId id;
    
    private String email;
    private String passwordHash;

    @Column(name = "role", nullable = false)
    private String role;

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
    
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
}
