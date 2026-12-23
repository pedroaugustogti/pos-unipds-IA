package com.acme.ecommerce.mcp.persistence.jpa;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

@Component
public class InboxJpaStore extends JpaStore {

  @PersistenceContext(unitName = "inbox")
  void setEntityManager(EntityManager em) {
    bind(em);
  }
}
