package com.ruml.ecommerce.core.support.dao;

import com.ruml.ecommerce.core.shared.dao.Dao;
import com.ruml.ecommerce.core.support.entity.ContactMessageEntity;
import com.ruml.ecommerce.core.support.identity.SupportId;

public interface SupportDao extends Dao<ContactMessageEntity, SupportId> {
}
