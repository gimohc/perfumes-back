package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.CartRepository;
import com.ruml.ecommerce.core.storefront.entity.CartEntity;
import com.ruml.ecommerce.core.storefront.entity.CartItemEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Cart", description = "Authenticated shopping cart API")
@RequestMapping("/api/cart")
@PreAuthorize("isAuthenticated()")
public class CartController {

    private final CartRepository cartRepository;

    public CartController(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Get current user's cart")
    public ResponseEntity<CartDto> getCart() {
        String userId = requireUserId();
        return ResponseEntity.ok(cartRepository.findByUserId(userId)
                .map(CartDto::from)
                .orElseGet(() -> new CartDto(null, userId, List.of(), BigDecimal.ZERO)));
    }

    @PutMapping
    @Transactional
    @Operation(summary = "Replace current user's cart items")
    public ResponseEntity<CartDto> replaceCart(@Valid @RequestBody UpdateCartRequest request) {
        String userId = requireUserId();
        CartEntity cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> new CartEntity(UUID.randomUUID().toString(), userId));
        List<CartItemEntity> items = request.items() == null ? List.of() : request.items().stream()
                .map(CartController::toEntity)
                .toList();
        cart.replaceItems(items);
        return ResponseEntity.ok(CartDto.from(cartRepository.save(cart)));
    }

    @PostMapping("/merge")
    @Transactional
    @Operation(summary = "Merge guest cart items into current user's cart")
    public ResponseEntity<CartDto> mergeCart(@Valid @RequestBody UpdateCartRequest request) {
        String userId = requireUserId();
        CartEntity cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> new CartEntity(UUID.randomUUID().toString(), userId));
        if (request.items() != null) {
            for (CartItemRequest incoming : request.items()) {
                CartItemEntity match = findMatchingItem(cart.getItems(), incoming);
                if (match != null) {
                    match.addQuantity(incoming.quantity());
                } else {
                    cart.addItem(toEntity(incoming));
                }
            }
        }
        return ResponseEntity.ok(CartDto.from(cartRepository.save(cart)));
    }

    @DeleteMapping
    @Transactional
    @Operation(summary = "Clear current user's cart")
    public ResponseEntity<Void> clearCart() {
        String userId = requireUserId();
        cartRepository.findByUserId(userId).ifPresent(cart -> {
            cart.replaceItems(List.of());
            cartRepository.save(cart);
        });
        return ResponseEntity.noContent().build();
    }

    private static CartItemEntity findMatchingItem(List<CartItemEntity> existing, CartItemRequest incoming) {
        for (CartItemEntity item : existing) {
            if (Objects.equals(item.getItemType(), normalizedType(incoming.itemType()))
                    && Objects.equals(item.getItemId(), incoming.itemId())
                    && Objects.equals(item.getBottleId(), incoming.bottleId())
                    && Objects.equals(item.getEngraving(), incoming.engraving())
                    && Objects.equals(item.getDecorationType(), incoming.decorationType())
                    && Objects.equals(item.getCustomLogoUrl(), incoming.customLogoUrl())
                    && Objects.equals(item.getBackImageUrl(), incoming.backImageUrl())
                    && Objects.equals(item.getHolePosition(), incoming.holePosition())
                    && item.getUnitPrice().compareTo(incoming.unitPrice()) == 0) {
                return item;
            }
        }
        return null;
    }

    private static CartItemEntity toEntity(CartItemRequest req) {
        return new CartItemEntity(
                UUID.randomUUID().toString(),
                normalizedType(req.itemType()),
                req.itemId(),
                req.title(),
                req.imageUrl(),
                req.quantity(),
                req.unitPrice(),
                req.bottleId(),
                req.engraving(),
                req.decorationType(),
                req.customLogoUrl(),
                req.backImageUrl(),
                req.holePosition(),
                req.moq() != null ? req.moq() : 1,
                req.metadata()
        );
    }

    private static String normalizedType(String raw) {
        return (raw == null || raw.isBlank()) ? "PERFUME" : raw.trim().toUpperCase();
    }

    private static String requireUserId() {
        RequesterContext ctx = RequesterContextHolder.getContext();
        if (ctx == null || ctx.userId() == null || ctx.userId().isBlank()) {
            throw new DomainException("UNAUTHORIZED", "Authentication required");
        }
        return ctx.userId();
    }

    public record CartDto(String id, String userId, List<CartItemDto> items, BigDecimal subtotal) {
        static CartDto from(CartEntity cart) {
            List<CartItemDto> itemDtos = new ArrayList<>();
            BigDecimal subtotal = BigDecimal.ZERO;
            for (CartItemEntity item : cart.getItems()) {
                itemDtos.add(CartItemDto.from(item));
                subtotal = subtotal.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
            return new CartDto(cart.getId(), cart.getUserId(), itemDtos, subtotal);
        }
    }

    public record CartItemDto(
            String id, String itemType, String itemId, String title, String imageUrl,
            int quantity, BigDecimal unitPrice, String bottleId, String engraving,
            String decorationType, String customLogoUrl, String backImageUrl,
            String holePosition, int moq, Map<String, Object> metadata
    ) {
        static CartItemDto from(CartItemEntity e) {
            return new CartItemDto(e.getId(), e.getItemType(), e.getItemId(), e.getTitle(),
                    e.getImageUrl(), e.getQuantity(), e.getUnitPrice(), e.getBottleId(),
                    e.getEngraving(), e.getDecorationType(), e.getCustomLogoUrl(),
                    e.getBackImageUrl(), e.getHolePosition(), e.getMoq(), e.getMetadata());
        }
    }

    public record UpdateCartRequest(@Valid List<CartItemRequest> items) {}

    public record CartItemRequest(
            @Size(max = 50) String itemType,
            @NotBlank @Size(max = 255) String itemId,
            @Size(max = 255) String title,
            @Size(max = 1024) String imageUrl,
            @Min(1) int quantity,
            @NotNull @DecimalMin("0.00") BigDecimal unitPrice,
            @Size(max = 255) String bottleId,
            @Size(max = 255) String engraving,
            @Size(max = 100) String decorationType,
            @Size(max = 1024) String customLogoUrl,
            @Size(max = 1024) String backImageUrl,
            @Size(max = 50) String holePosition,
            @Min(1) Integer moq,
            Map<String, Object> metadata
    ) {}
}
