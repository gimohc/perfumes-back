package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.auth.entity.AuthEntity;
import com.ruml.ecommerce.core.auth.identity.AuthId;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.order.entity.OrderEntity;
import com.ruml.ecommerce.core.order.entity.OrderStatus;
import com.ruml.ecommerce.core.shared.exception.DomainException;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContext;
import com.ruml.ecommerce.core.shared.usecase.context.RequesterContextHolder;
import com.ruml.ecommerce.core.storefront.dao.CartRepository;
import com.ruml.ecommerce.core.storefront.dao.SavedRecipeRepository;
import com.ruml.ecommerce.core.storefront.entity.SavedRecipeEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Account", description = "Authenticated customer account API")
@RequestMapping("/api/account")
@PreAuthorize("isAuthenticated()")
public class AccountController {

    private static final List<Map<String, String>> TIMELINE_STEPS = List.of(
            Map.of("id", "PENDING", "labelEn", "Pending Payment", "labelAr", "بانتظار الدفع"),
            Map.of("id", "CONFIRMED", "labelEn", "Processing", "labelAr", "قيد التجهيز"),
            Map.of("id", "SHIPPED", "labelEn", "Waiting for Delivery", "labelAr", "بانتظار التوصيل"),
            Map.of("id", "DELIVERED", "labelEn", "Delivered", "labelAr", "تم التوصيل")
    );

    private final AuthRepository authRepository;
    private final OrderRepository orderRepository;
    private final SavedRecipeRepository recipeRepository;
    private final CartRepository cartRepository;

    public AccountController(
            AuthRepository authRepository,
            OrderRepository orderRepository,
            SavedRecipeRepository recipeRepository,
            CartRepository cartRepository) {
        this.authRepository = authRepository;
        this.orderRepository = orderRepository;
        this.recipeRepository = recipeRepository;
        this.cartRepository = cartRepository;
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    @Operation(summary = "Get current user's profile")
    public ResponseEntity<ProfileDto> getProfile() {
        AuthEntity user = requireCurrentUser();
        return ResponseEntity.ok(ProfileDto.from(user));
    }

    @PutMapping("/profile")
    @Transactional
    @Operation(summary = "Update current user's profile")
    public ResponseEntity<ProfileDto> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        AuthEntity user = requireCurrentUser();
        user.updateProfile(req.name(), req.phone());
        return ResponseEntity.ok(ProfileDto.from(authRepository.save(user)));
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    @Operation(summary = "List current user's orders")
    public ResponseEntity<AccountOrdersResponse> getOrders() {
        String userId = requireUserId();
        List<AccountOrderDto> orders = orderRepository.findByCustomerIdOrderByCreatedAtDesc(userId).stream()
                .map(AccountOrderDto::from)
                .toList();
        return ResponseEntity.ok(new AccountOrdersResponse(orders, TIMELINE_STEPS));
    }

    @GetMapping("/recipes")
    @Transactional(readOnly = true)
    @Operation(summary = "List current user's saved perfume recipes")
    public ResponseEntity<RecipesResponse> getRecipes() {
        String userId = requireUserId();
        List<RecipeDto> recipes = recipeRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(RecipeDto::from)
                .toList();
        return ResponseEntity.ok(new RecipesResponse(recipes));
    }

    @PostMapping("/recipes")
    @Transactional
    @Operation(summary = "Save a custom perfume recipe")
    public ResponseEntity<RecipeDto> createRecipe(@Valid @RequestBody CreateRecipeRequest req) {
        String userId = requireUserId();
        SavedRecipeEntity entity = new SavedRecipeEntity(
                UUID.randomUUID().toString(), userId, req.nameEn(), req.nameAr(),
                req.topNotesEn(), req.topNotesAr(), req.heartNotesEn(), req.heartNotesAr(),
                req.baseNotesEn(), req.baseNotesAr(), req.bottleId(), req.bottleNameEn(),
                req.bottleNameAr(), req.engraving(),
                req.price() != null ? req.price() : BigDecimal.ZERO,
                req.harmonyScore() != null ? req.harmonyScore() : 0
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(RecipeDto.from(recipeRepository.save(entity)));
    }

    @DeleteMapping("/recipes/{id}")
    @Transactional
    @Operation(summary = "Delete a saved recipe owned by current user")
    public ResponseEntity<Void> deleteRecipe(@PathVariable String id) {
        String userId = requireUserId();
        SavedRecipeEntity recipe = recipeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new DomainException("RECIPE_NOT_FOUND", "Recipe not found"));
        recipeRepository.delete(recipe);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/export")
    @Transactional(readOnly = true)
    @Operation(summary = "Export current user's personal data (GDPR)")
    public ResponseEntity<AccountExportDto> exportData() {
        AuthEntity user = requireCurrentUser();
        String userId = user.getId().value();
        List<AccountOrderDto> orders = orderRepository.findByCustomerIdOrderByCreatedAtDesc(userId).stream()
                .map(AccountOrderDto::from)
                .toList();
        List<RecipeDto> recipes = recipeRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(RecipeDto::from)
                .toList();
        return ResponseEntity.ok(new AccountExportDto(ProfileDto.from(user), orders, recipes, Instant.now()));
    }

    @DeleteMapping
    @Transactional
    @Operation(summary = "Delete current user's account and personal data")
    public ResponseEntity<Void> deleteAccount() {
        AuthEntity user = requireCurrentUser();
        String userId = user.getId().value();
        cartRepository.deleteByUserId(userId);
        recipeRepository.deleteByUserId(userId);
        // Preserve order records if foreign key exists; detach only fails if FK enforces existence,
        // so delete account only when no historical orders exist, otherwise anonymize?
        // Actually if orders exist, FK fk_orders_customer blocks deleting auths.
        List<OrderEntity> existingOrders = orderRepository.findByCustomerIdOrderByCreatedAtDesc(userId);
        if (existingOrders.isEmpty()) {
            authRepository.delete(user);
        } else {
            user.updateProfile("Deleted User", null);
            user.clearResetToken();
            authRepository.save(user);
        }
        return ResponseEntity.noContent().build();
    }

    private AuthEntity requireCurrentUser() {
        String userId = requireUserId();
        return authRepository.findById(new AuthId(userId))
                .orElseThrow(() -> new DomainException("USER_NOT_FOUND", "User not found"));
    }

    private static String requireUserId() {
        RequesterContext ctx = RequesterContextHolder.getContext();
        if (ctx == null || ctx.userId() == null || ctx.userId().isBlank()) {
            throw new DomainException("UNAUTHORIZED", "Authentication required");
        }
        return ctx.userId();
    }

    public record ProfileDto(String id, String email, String name, String phone, String role, boolean emailVerified, Instant createdAt) {
        static ProfileDto from(AuthEntity e) {
            return new ProfileDto(e.getId().value(), e.getEmail(), e.getName(), e.getPhone(),
                    e.getRole(), e.isEmailVerified(), e.getCreatedAt());
        }
    }

    public record UpdateProfileRequest(
            @Size(max = 255) String name,
            @Size(max = 50) String phone
    ) {}

    public record AccountOrderDto(String orderId, OrderStatus status, BigDecimal subtotal, BigDecimal tax,
                                  BigDecimal total, int itemCount, Instant createdAt) {
        static AccountOrderDto from(OrderEntity o) {
            return new AccountOrderDto(o.getId().value(), o.getStatus(), o.getSubtotal(), o.getTax(),
                    o.getTotal(), o.getItems() != null ? o.getItems().size() : 0, o.getCreatedAt());
        }
    }

    public record AccountOrdersResponse(List<AccountOrderDto> orders, List<Map<String, String>> timelineSteps) {}

    public record RecipeDto(
            String id, String nameEn, String nameAr, String topNotesEn, String topNotesAr,
            String heartNotesEn, String heartNotesAr, String baseNotesEn, String baseNotesAr,
            String bottleId, String bottleNameEn, String bottleNameAr, String engraving,
            BigDecimal price, int harmonyScore, Instant createdAt
    ) {
        static RecipeDto from(SavedRecipeEntity e) {
            return new RecipeDto(e.getId(), e.getNameEn(), e.getNameAr(), e.getTopNotesEn(), e.getTopNotesAr(),
                    e.getHeartNotesEn(), e.getHeartNotesAr(), e.getBaseNotesEn(), e.getBaseNotesAr(),
                    e.getBottleId(), e.getBottleNameEn(), e.getBottleNameAr(), e.getEngraving(),
                    e.getPrice(), e.getHarmonyScore(), e.getCreatedAt());
        }
    }

    public record RecipesResponse(List<RecipeDto> recipes) {}

    public record CreateRecipeRequest(
            @NotBlank @Size(max = 255) String nameEn,
            @Size(max = 255) String nameAr,
            @Size(max = 500) String topNotesEn,
            @Size(max = 500) String topNotesAr,
            @Size(max = 500) String heartNotesEn,
            @Size(max = 500) String heartNotesAr,
            @Size(max = 500) String baseNotesEn,
            @Size(max = 500) String baseNotesAr,
            @Size(max = 255) String bottleId,
            @Size(max = 255) String bottleNameEn,
            @Size(max = 255) String bottleNameAr,
            @Size(max = 255) String engraving,
            @DecimalMin("0.00") BigDecimal price,
            @Min(0) @Max(100) Integer harmonyScore
    ) {}

    public record AccountExportDto(ProfileDto profile, List<AccountOrderDto> orders,
                                   List<RecipeDto> recipes, Instant exportedAt) {}
}
