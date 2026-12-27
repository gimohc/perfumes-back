package com.ruml.ecommerce.core.storefront.dao;

import com.ruml.ecommerce.core.storefront.entity.NewsletterSubscriberEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsletterSubscriberRepository extends JpaRepository<NewsletterSubscriberEntity, String> {
    Optional<NewsletterSubscriberEntity> findByEmailIgnoreCase(String email);
}
