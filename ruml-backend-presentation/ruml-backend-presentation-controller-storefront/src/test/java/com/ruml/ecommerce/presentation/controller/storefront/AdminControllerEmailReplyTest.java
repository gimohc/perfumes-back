package com.ruml.ecommerce.presentation.controller.storefront;

import com.ruml.ecommerce.core.auth.dao.jpa.AuthRepository;
import com.ruml.ecommerce.core.inventory.dao.jpa.InventoryRepository;
import com.ruml.ecommerce.core.inventory.usecase.InventoryService;
import com.ruml.ecommerce.core.order.dao.jpa.OrderRepository;
import com.ruml.ecommerce.core.perfume.dao.jpa.PerfumeRepository;
import com.ruml.ecommerce.core.shared.event.ContactMessageRepliedEvent;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.support.dao.jpa.SupportRepository;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.function.EmailSender;
import com.ruml.ecommerce.core.support.identity.SupportId;
import com.ruml.ecommerce.presentation.controller.storefront.AdminController.MessageReplyDto;
import com.ruml.ecommerce.presentation.controller.storefront.AdminController.MessageReplyRequest;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminControllerEmailReplyTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PerfumeRepository perfumeRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private AuthRepository authRepository;

    @Mock
    private SupportRepository supportRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private EmailSender emailSender;

    @Mock
    private EventPublisherPort eventPublisher;

    @Test
    void replyToMessagePersistsReplyAndDispatchesEmail() {
        ContactMessageEntity message = new ContactMessageEntity(
                new SupportId("msg-1"), "customer@ruml.jo", "Order help", "Where is my order?");
        when(supportRepository.findById(new SupportId("msg-1"))).thenReturn(Optional.of(message));
        when(supportRepository.save(any(ContactMessageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminController controller = new AdminController(
                orderRepository, perfumeRepository, inventoryRepository,
                authRepository, supportRepository, inventoryService, emailSender);

        ResponseEntity<MessageReplyDto> response = controller.replyToMessage(
                "msg-1", new MessageReplyRequest("Your order ships tomorrow."));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().replied());
        assertEquals("Your order ships tomorrow.", response.getBody().replyBody());
        verify(emailSender).sendEmail(
                "customer@ruml.jo",
                "Reply to your Ruml Parfum inquiry",
                "Your order ships tomorrow.");
    }

    @Test
    void replyToMessagePublishesDomainEventWhenEventPublisherConfigured() {
        ContactMessageEntity message = new ContactMessageEntity(
                new SupportId("msg-2"), "customer@ruml.jo", "Order help", "Where is my order?", "Lina", null);
        when(supportRepository.findById(new SupportId("msg-2"))).thenReturn(Optional.of(message));
        when(supportRepository.save(any(ContactMessageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminController controller = new AdminController(
                orderRepository, perfumeRepository, inventoryRepository,
                authRepository, supportRepository, inventoryService, emailSender,
                null, null, eventPublisher);

        ResponseEntity<MessageReplyDto> response = controller.replyToMessage(
                "msg-2", new MessageReplyRequest("Arriving tomorrow."));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(eventPublisher).publish(new ContactMessageRepliedEvent(
                "msg-2", "customer@ruml.jo", "Lina", "Order help", "Arriving tomorrow.", null));
    }
}
