package com.ruml.ecommerce.core.support.entity;

import com.ruml.ecommerce.core.shared.entity.Entity;
import com.ruml.ecommerce.core.support.identity.SupportId;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@jakarta.persistence.Entity
@Table(name = "contact_messages")
public class ContactMessageEntity implements Entity<SupportId> {
    
    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private SupportId id;

    @Column(name = "sender_email", nullable = false)
    private String senderEmail;

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "message_body", nullable = false, columnDefinition = "text")
    private String messageBody;

    @Column(name = "replied", nullable = false)
    private boolean replied;

    @Column(name = "name")
    private String name;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "reply_body", columnDefinition = "text")
    private String replyBody;

    @Column(name = "replied_at")
    private Instant repliedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ContactMessageEntity() {
        // JPA requires default constructor
    }

    public ContactMessageEntity(SupportId id, String senderEmail, String subject, String messageBody) {
        this(id, senderEmail, subject, messageBody, null, null);
    }

    public ContactMessageEntity(SupportId id, String senderEmail, String subject, String messageBody, String name, String phone) {
        this.id = id;
        this.senderEmail = senderEmail;
        this.subject = subject;
        this.messageBody = messageBody;
        this.name = name;
        this.phone = phone;
        this.replied = false;
    }

    @Override
    public SupportId getId() {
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

    public String getSenderEmail() { return senderEmail; }
    public String getSubject() { return subject; }
    public String getMessageBody() { return messageBody; }
    public boolean isReplied() { return replied; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getReplyBody() { return replyBody; }
    public Instant getRepliedAt() { return repliedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public void markAsReplied() {
        this.replied = true;
        this.repliedAt = Instant.now();
    }

    public void reply(String replyBody) {
        this.replyBody = replyBody;
        this.replied = true;
        this.repliedAt = Instant.now();
    }
}
