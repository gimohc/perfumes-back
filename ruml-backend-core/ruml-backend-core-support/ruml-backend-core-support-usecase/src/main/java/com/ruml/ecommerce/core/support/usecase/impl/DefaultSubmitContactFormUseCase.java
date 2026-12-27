package com.ruml.ecommerce.core.support.usecase.impl;

import com.ruml.ecommerce.core.shared.event.ContactMessageReceivedEvent;
import com.ruml.ecommerce.core.shared.port.EventPublisherPort;
import com.ruml.ecommerce.core.support.factory.request.SubmitContactFormRequest;
import com.ruml.ecommerce.core.support.factory.response.SubmitContactFormResponse;
import com.ruml.ecommerce.core.support.port.SupportPort;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.identity.SupportId;
import com.ruml.ecommerce.core.support.usecase.SubmitContactFormUseCase;
import com.ruml.ecommerce.core.support.entity.readmodel.ContactMessageReadModel;

public class DefaultSubmitContactFormUseCase implements SubmitContactFormUseCase {

    private final SupportPort supportPort;
    private final EventPublisherPort eventPublisher;

    public DefaultSubmitContactFormUseCase(SupportPort supportPort) {
        this(supportPort, null);
    }

    public DefaultSubmitContactFormUseCase(SupportPort supportPort, EventPublisherPort eventPublisher) {
        this.supportPort = supportPort;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public SubmitContactFormResponse execute(SubmitContactFormRequest request) {
        ContactMessageEntity message = new ContactMessageEntity(
            new SupportId(java.util.UUID.randomUUID().toString()),
            request.senderEmail(),
            request.subject(),
            request.messageBody(),
            request.name(),
            request.phone()
        );
        
        ContactMessageEntity saved = supportPort.save(message);
        if (eventPublisher != null && saved.getSenderEmail() != null && !saved.getSenderEmail().isBlank()) {
            eventPublisher.publish(new ContactMessageReceivedEvent(
                    saved.getId().value(),
                    saved.getSenderEmail(),
                    saved.getName(),
                    saved.getSubject(),
                    null));
        }
        ContactMessageReadModel readModel = new ContactMessageReadModel(
            saved.getId().value(),
            saved.getSenderEmail(),
            saved.getSubject(),
            saved.getMessageBody(),
            saved.isReplied(),
            saved.getName(),
            saved.getPhone(),
            saved.getReplyBody(),
            saved.getRepliedAt(),
            saved.getCreatedAt()
        );
        
        return new SubmitContactFormResponse(readModel);
    }
}
