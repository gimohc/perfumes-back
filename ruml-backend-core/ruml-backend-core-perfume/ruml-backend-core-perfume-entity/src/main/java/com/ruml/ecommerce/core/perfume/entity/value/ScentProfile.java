package com.ruml.ecommerce.core.perfume.entity.value;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record ScentProfile(
    @Column(name = "top_notes", nullable = false) String topNotes,
    @Column(name = "heart_notes", nullable = false) String heartNotes,
    @Column(name = "base_notes", nullable = false) String baseNotes
) {
    public ScentProfile {
        if (topNotes == null || topNotes.isBlank()) throw new IllegalArgumentException("Top notes required");
        if (heartNotes == null || heartNotes.isBlank()) throw new IllegalArgumentException("Heart notes required");
        if (baseNotes == null || baseNotes.isBlank()) throw new IllegalArgumentException("Base notes required");
    }
}
