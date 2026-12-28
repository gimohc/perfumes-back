package com.ruml.ecommerce.presentation.spring.config;

import com.ruml.ecommerce.core.audit.port.AuditPort;
import com.ruml.ecommerce.core.audit.port.AuditReadPort;
import com.ruml.ecommerce.core.audit.usecase.ListAuditLogsQuery;
import com.ruml.ecommerce.core.audit.usecase.LogAuditActionUseCase;
import com.ruml.ecommerce.core.audit.usecase.impl.DefaultListAuditLogsQuery;
import com.ruml.ecommerce.core.audit.usecase.impl.DefaultLogAuditActionUseCase;
import com.ruml.ecommerce.core.auth.dao.RefreshTokenDao;
import com.ruml.ecommerce.core.auth.function.PasswordHasher;
import com.ruml.ecommerce.core.auth.function.TokenGenerator;
import com.ruml.ecommerce.core.auth.port.AuthPort;
import com.ruml.ecommerce.core.auth.usecase.AuthLifecycleService;
import com.ruml.ecommerce.core.auth.usecase.DefaultGetSessionUseCase;
import com.ruml.ecommerce.core.auth.usecase.DefaultLoginUseCase;
import com.ruml.ecommerce.core.auth.usecase.DefaultLogoutUseCase;
import com.ruml.ecommerce.core.auth.usecase.GetSessionUseCase;
import com.ruml.ecommerce.core.auth.usecase.LoginUseCase;
import com.ruml.ecommerce.core.auth.usecase.LogoutUseCase;
import com.ruml.ecommerce.core.auth.usecase.RefreshTokenService;
import com.ruml.ecommerce.core.b2b.port.B2BQuotePort;
import com.ruml.ecommerce.core.b2b.port.QuoteReadPort;
import com.ruml.ecommerce.core.b2b.usecase.ApproveQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.ConvertQuoteToOrderUseCase;
import com.ruml.ecommerce.core.b2b.usecase.ListInvoicesQuery;
import com.ruml.ecommerce.core.b2b.usecase.NegotiateQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.RejectQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.SubmitQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultApproveQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultConvertQuoteToOrderUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultListInvoicesQuery;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultNegotiateQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultRejectQuoteUseCase;
import com.ruml.ecommerce.core.b2b.usecase.impl.DefaultSubmitQuoteUseCase;
import com.ruml.ecommerce.core.inventory.port.InventoryMovementPort;
import com.ruml.ecommerce.core.inventory.port.InventoryPort;
import com.ruml.ecommerce.core.inventory.usecase.DeductStockUseCase;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.inventory.usecase.ReleaseStockUseCase;
import com.ruml.ecommerce.core.inventory.usecase.ReserveStockUseCase;
import com.ruml.ecommerce.core.inventory.usecase.impl.DefaultDeductStockUseCase;
import com.ruml.ecommerce.core.inventory.usecase.impl.DefaultReleaseStockUseCase;
import com.ruml.ecommerce.core.inventory.usecase.impl.DefaultReserveStockUseCase;
import com.ruml.ecommerce.core.order.port.OrderCatalogPort;
import com.ruml.ecommerce.core.order.port.OrderPort;
import com.ruml.ecommerce.core.order.port.OrderReadPort;
import com.ruml.ecommerce.core.order.port.PromoCodePort;
import com.ruml.ecommerce.core.order.usecase.CancelOrderUseCase;
import com.ruml.ecommerce.core.order.usecase.DefaultCancelOrderUseCase;
import com.ruml.ecommerce.core.order.usecase.DefaultGetOrderByIdQuery;
import com.ruml.ecommerce.core.order.usecase.DefaultListOrdersQuery;
import com.ruml.ecommerce.core.order.usecase.DefaultRefundOrderUseCase;
import com.ruml.ecommerce.core.order.usecase.DefaultSubmitOrderCommand;
import com.ruml.ecommerce.core.order.usecase.DefaultUpdateOrderStatusUseCase;
import com.ruml.ecommerce.core.order.usecase.GetOrderByIdQuery;
import com.ruml.ecommerce.core.order.usecase.ListOrdersQuery;
import com.ruml.ecommerce.core.order.usecase.PricingCalculationService;
import com.ruml.ecommerce.core.order.usecase.PromoService;
import com.ruml.ecommerce.core.order.usecase.RefundOrderUseCase;
import com.ruml.ecommerce.core.order.usecase.SubmitOrderCommand;
import com.ruml.ecommerce.core.order.usecase.UpdateOrderStatusUseCase;
import com.ruml.ecommerce.core.payment.port.PaymentGatewayPort;
import com.ruml.ecommerce.core.payment.port.PaymentIntentPort;
import com.ruml.ecommerce.core.perfume.port.PerfumePort;
import com.ruml.ecommerce.core.perfume.port.PerfumeReadPort;
import com.ruml.ecommerce.core.perfume.port.ProductVariantPort;
import com.ruml.ecommerce.core.perfume.usecase.CreatePerfumeUseCase;
import com.ruml.ecommerce.core.perfume.usecase.DefaultGetPerfumeDetailsQuery;
import com.ruml.ecommerce.core.perfume.usecase.DefaultListPerfumesQuery;
import com.ruml.ecommerce.core.perfume.usecase.GetPerfumeDetailsQuery;
import com.ruml.ecommerce.core.perfume.usecase.GetPerfumesUseCase;
import com.ruml.ecommerce.core.perfume.usecase.ListPerfumesQuery;
import com.ruml.ecommerce.core.perfume.usecase.impl.DefaultCreatePerfumeUseCase;
import com.ruml.ecommerce.core.perfume.usecase.impl.DefaultGetPerfumesUseCase;
import com.ruml.ecommerce.core.perfume.usecase.port.PerfumeQueryPort;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.shared.usecase.WelcomePromoIssuer;
import com.ruml.ecommerce.core.store.port.StorePort;
import com.ruml.ecommerce.core.store.port.StoreReadPort;
import com.ruml.ecommerce.core.store.usecase.GetStoreSettingsUseCase;
import com.ruml.ecommerce.core.store.usecase.UpdateStoreSettingsUseCase;
import com.ruml.ecommerce.core.store.usecase.impl.DefaultGetStoreSettingsUseCase;
import com.ruml.ecommerce.core.store.usecase.impl.DefaultUpdateStoreSettingsUseCase;
import com.ruml.ecommerce.core.support.function.EmailSender;
import com.ruml.ecommerce.core.support.port.SupportPort;
import com.ruml.ecommerce.core.support.port.SupportReadPort;
import com.ruml.ecommerce.core.support.usecase.GetMessagesUseCase;
import com.ruml.ecommerce.core.support.usecase.SubmitContactFormUseCase;
import com.ruml.ecommerce.core.support.usecase.impl.DefaultGetMessagesUseCase;
import com.ruml.ecommerce.core.support.usecase.impl.DefaultSubmitContactFormUseCase;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionInterceptor;

@Configuration
@EnableTransactionManagement
public class UseCaseConfiguration {

    private static <T> T txProxy(
            Class<T> type,
            T target,
            PlatformTransactionManager txManager,
            boolean readOnly) {
        ProxyFactory factory = new ProxyFactory(target);
        if (type.isInterface()) {
            factory.setInterfaces(type);
            factory.setProxyTargetClass(false);
        } else {
            factory.setProxyTargetClass(true);
        }
        MatchAlwaysTransactionAttributeSource attributeSource = new MatchAlwaysTransactionAttributeSource();
        RuleBasedTransactionAttribute attribute = new RuleBasedTransactionAttribute();
        attribute.setReadOnly(readOnly);
        attributeSource.setTransactionAttribute(attribute);
        factory.addAdvice(new TransactionInterceptor(txManager, attributeSource));
        return type.cast(factory.getProxy());
    }

    // Auth
    @Bean
    public LoginUseCase loginUseCase(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            PlatformTransactionManager txManager) {
        return txProxy(
                LoginUseCase.class,
                new DefaultLoginUseCase(authPort, passwordHasher, tokenGenerator),
                txManager,
                true);
    }

    @Bean
    public GetSessionUseCase getSessionUseCase(
            AuthPort authPort,
            PlatformTransactionManager txManager) {
        return txProxy(GetSessionUseCase.class, new DefaultGetSessionUseCase(authPort), txManager, true);
    }

    @Bean
    public RefreshTokenService refreshTokenService(
            RefreshTokenDao refreshTokenDao,
            @Value("${security.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs,
            PlatformTransactionManager txManager) {
        return txProxy(
                RefreshTokenService.class,
                new RefreshTokenService(refreshTokenDao, refreshExpirationMs),
                txManager,
                false);
    }

    @Bean
    public LogoutUseCase logoutUseCase(
            RefreshTokenService refreshTokenService,
            PlatformTransactionManager txManager) {
        return txProxy(LogoutUseCase.class, new DefaultLogoutUseCase(refreshTokenService), txManager, false);
    }

    @Bean
    public AuthLifecycleService authLifecycleService(
            AuthPort authPort,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator,
            RefreshTokenService refreshTokenService,
            EmailSender emailSender,
            ObjectProvider<WelcomePromoIssuer> welcomePromoIssuerProvider,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                AuthLifecycleService.class,
                new AuthLifecycleService(
                        authPort, passwordHasher, tokenGenerator, refreshTokenService, emailSender,
                        eventPublisher, welcomePromoIssuerProvider.getIfAvailable()),
                txManager,
                false);
    }

    // Store
    @Bean
    public GetStoreSettingsUseCase getStoreSettingsUseCase(
            StoreReadPort storeReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                GetStoreSettingsUseCase.class,
                new DefaultGetStoreSettingsUseCase(storeReadPort),
                txManager,
                true);
    }

    @Bean
    public UpdateStoreSettingsUseCase updateStoreSettingsUseCase(
            StorePort storePort,
            PlatformTransactionManager txManager) {
        return txProxy(
                UpdateStoreSettingsUseCase.class,
                new DefaultUpdateStoreSettingsUseCase(storePort),
                txManager,
                false);
    }

    // Perfume
    @Bean
    public CreatePerfumeUseCase createPerfumeUseCase(
            PerfumePort perfumePort,
            PlatformTransactionManager txManager) {
        return txProxy(
                CreatePerfumeUseCase.class,
                new DefaultCreatePerfumeUseCase(perfumePort),
                txManager,
                false);
    }

    @Bean
    public GetPerfumesUseCase getPerfumesUseCase(
            PerfumeQueryPort perfumeQueryPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                GetPerfumesUseCase.class,
                new DefaultGetPerfumesUseCase(perfumeQueryPort),
                txManager,
                true);
    }

    @Bean
    public ListPerfumesQuery listPerfumesQuery(
            PerfumeReadPort perfumeReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                ListPerfumesQuery.class,
                new DefaultListPerfumesQuery(perfumeReadPort),
                txManager,
                true);
    }

    @Bean
    public GetPerfumeDetailsQuery getPerfumeDetailsQuery(
            PerfumeReadPort perfumeReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                GetPerfumeDetailsQuery.class,
                new DefaultGetPerfumeDetailsQuery(perfumeReadPort),
                txManager,
                true);
    }

    // Order
    @Bean
    public PromoService promoService(PromoCodePort promoCodePort) {
        return new PromoService(promoCodePort);
    }

    @Bean
    public PricingCalculationService pricingCalculationService(
            PerfumePort perfumePort,
            ProductVariantPort productVariantPort,
            OrderCatalogPort orderCatalogPort,
            PromoService promoService,
            PlatformTransactionManager txManager) {
        return txProxy(
                PricingCalculationService.class,
                new PricingCalculationService(perfumePort, productVariantPort, orderCatalogPort, promoService),
                txManager,
                true);
    }

    @Bean
    public SubmitOrderCommand submitOrderCommand(
            OrderPort orderPort,
            PerfumePort perfumePort,
            ProductVariantPort productVariantPort,
            OrderCatalogPort orderCatalogPort,
            InventoryService inventoryService,
            PricingCalculationService pricingCalculationService,
            PromoService promoService,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                SubmitOrderCommand.class,
                new DefaultSubmitOrderCommand(
                        orderPort, perfumePort, productVariantPort, orderCatalogPort,
                        inventoryService, pricingCalculationService, promoService, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public ListOrdersQuery listOrdersQuery(
            OrderReadPort orderReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(ListOrdersQuery.class, new DefaultListOrdersQuery(orderReadPort), txManager, true);
    }

    @Bean
    public GetOrderByIdQuery getOrderByIdQuery(
            OrderReadPort orderReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(GetOrderByIdQuery.class, new DefaultGetOrderByIdQuery(orderReadPort), txManager, true);
    }

    @Bean
    public UpdateOrderStatusUseCase updateOrderStatusUseCase(
            OrderPort orderPort,
            InventoryService inventoryService,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                UpdateOrderStatusUseCase.class,
                new DefaultUpdateOrderStatusUseCase(orderPort, inventoryService, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public CancelOrderUseCase cancelOrderUseCase(
            OrderPort orderPort,
            InventoryService inventoryService,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                CancelOrderUseCase.class,
                new DefaultCancelOrderUseCase(orderPort, inventoryService, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public RefundOrderUseCase refundOrderUseCase(
            OrderPort orderPort,
            PaymentIntentPort paymentIntentPort,
            PaymentGatewayPort paymentGatewayPort,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                RefundOrderUseCase.class,
                new DefaultRefundOrderUseCase(orderPort, paymentIntentPort, paymentGatewayPort, eventPublisher),
                txManager,
                false);
    }

    // Support
    @Bean
    public SubmitContactFormUseCase submitContactFormUseCase(
            SupportPort supportPort,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                SubmitContactFormUseCase.class,
                new DefaultSubmitContactFormUseCase(supportPort, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public GetMessagesUseCase getMessagesUseCase(
            SupportReadPort supportReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                GetMessagesUseCase.class,
                new DefaultGetMessagesUseCase(supportReadPort),
                txManager,
                true);
    }

    // Audit
    @Bean
    public ListAuditLogsQuery listAuditLogsQuery(
            AuditReadPort auditReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                ListAuditLogsQuery.class,
                new DefaultListAuditLogsQuery(auditReadPort),
                txManager,
                true);
    }

    @Bean
    public LogAuditActionUseCase logAuditActionUseCase(
            AuditPort auditPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                LogAuditActionUseCase.class,
                new DefaultLogAuditActionUseCase(auditPort),
                txManager,
                false);
    }

    // B2B
    @Bean
    public SubmitQuoteUseCase submitQuoteUseCase(
            B2BQuotePort quotePort,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                SubmitQuoteUseCase.class,
                new DefaultSubmitQuoteUseCase(quotePort, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public NegotiateQuoteUseCase negotiateQuoteUseCase(
            B2BQuotePort quotePort,
            PlatformTransactionManager txManager) {
        return txProxy(
                NegotiateQuoteUseCase.class,
                new DefaultNegotiateQuoteUseCase(quotePort),
                txManager,
                false);
    }

    @Bean
    public ApproveQuoteUseCase approveQuoteUseCase(
            B2BQuotePort quotePort,
            EventPublisherPort eventPublisher,
            PlatformTransactionManager txManager) {
        return txProxy(
                ApproveQuoteUseCase.class,
                new DefaultApproveQuoteUseCase(quotePort, eventPublisher),
                txManager,
                false);
    }

    @Bean
    public RejectQuoteUseCase rejectQuoteUseCase(
            B2BQuotePort quotePort,
            PlatformTransactionManager txManager) {
        return txProxy(
                RejectQuoteUseCase.class,
                new DefaultRejectQuoteUseCase(quotePort),
                txManager,
                false);
    }

    @Bean
    public ConvertQuoteToOrderUseCase convertQuoteToOrderUseCase(
            B2BQuotePort quotePort,
            OrderPort orderPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                ConvertQuoteToOrderUseCase.class,
                new DefaultConvertQuoteToOrderUseCase(quotePort, orderPort),
                txManager,
                false);
    }

    @Bean
    public ListInvoicesQuery listInvoicesQuery(
            QuoteReadPort quoteReadPort,
            PlatformTransactionManager txManager) {
        return txProxy(ListInvoicesQuery.class, new DefaultListInvoicesQuery(quoteReadPort), txManager, true);
    }

    // Inventory
    @Bean
    public InventoryService inventoryService(
            ProductVariantPort productVariantPort,
            InventoryMovementPort inventoryMovementPort) {
        return new InventoryService(productVariantPort, inventoryMovementPort);
    }

    @Bean
    public ReserveStockUseCase reserveStockUseCase(
            InventoryPort inventoryPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                ReserveStockUseCase.class,
                new DefaultReserveStockUseCase(inventoryPort),
                txManager,
                false);
    }

    @Bean
    public ReleaseStockUseCase releaseStockUseCase(
            InventoryPort inventoryPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                ReleaseStockUseCase.class,
                new DefaultReleaseStockUseCase(inventoryPort),
                txManager,
                false);
    }

    @Bean
    public DeductStockUseCase deductStockUseCase(
            InventoryPort inventoryPort,
            PlatformTransactionManager txManager) {
        return txProxy(
                DeductStockUseCase.class,
                new DefaultDeductStockUseCase(inventoryPort),
                txManager,
                false);
    }
}
