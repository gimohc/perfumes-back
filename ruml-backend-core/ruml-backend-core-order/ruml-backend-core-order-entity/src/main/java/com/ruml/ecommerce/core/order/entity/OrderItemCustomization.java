package com.ruml.ecommerce.core.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "order_item_customizations")
public class OrderItemCustomization {

    public static final int MAX_ENGRAVING_LENGTH = 24;
    private static final Pattern SAFE_IMAGE_URL_PATTERN =
            Pattern.compile("^(https://[^\\s]+|/[^/\\s][^\\s]*)$");

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "decoration_type", length = 100)
    private String decorationType;

    @Column(name = "engraving_text", length = 24)
    private String engravingText;

    @Column(name = "front_image_url", length = 1024)
    private String frontImageUrl;

    @Column(name = "back_image_url", length = 1024)
    private String backImageUrl;

    @Column(name = "hole_position", length = 50)
    private String holePosition;

    @Column(name = "bottle_id")
    private String bottleId;

    protected OrderItemCustomization() {
        // JPA requires default constructor
    }

    public OrderItemCustomization(
            String decorationType,
            String engravingText,
            String frontImageUrl,
            String backImageUrl,
            String holePosition,
            String bottleId) {
        this.id = UUID.randomUUID().toString();
        this.decorationType = normalize(decorationType);
        this.engravingText = validateEngraving(normalize(engravingText));
        this.frontImageUrl = validateImageUrl(normalize(frontImageUrl), "frontImageUrl");
        this.backImageUrl = validateImageUrl(normalize(backImageUrl), "backImageUrl");
        this.holePosition = normalize(holePosition);
        this.bottleId = normalize(bottleId);
    }

    public boolean isEmpty() {
        return decorationType == null
                && engravingText == null
                && frontImageUrl == null
                && backImageUrl == null
                && holePosition == null
                && bottleId == null;
    }

    public static String validateEngraving(String text) {
        if (text != null && text.length() > MAX_ENGRAVING_LENGTH) {
            throw new IllegalArgumentException(
                    "Engraving text must not exceed " + MAX_ENGRAVING_LENGTH + " characters");
        }
        return text;
    }

    public static String validateImageUrl(String url, String fieldName) {
        if (url == null) {
            return null;
        }
        if (url.length() > 1024 || !SAFE_IMAGE_URL_PATTERN.matcher(url).matches()) {
            throw new IllegalArgumentException(
                    fieldName + " must be a valid HTTPS or relative image URL");
        }
        return url;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public String getId() { return id; }
    public String getDecorationType() { return decorationType; }
    public String getEngravingText() { return engravingText; }
    public String getFrontImageUrl() { return frontImageUrl; }
    public String getBackImageUrl() { return backImageUrl; }
    public String getHolePosition() { return holePosition; }
    public String getBottleId() { return bottleId; }
}
