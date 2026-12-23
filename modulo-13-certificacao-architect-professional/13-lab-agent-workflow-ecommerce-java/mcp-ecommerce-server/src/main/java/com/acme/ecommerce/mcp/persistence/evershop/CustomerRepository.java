package com.acme.ecommerce.mcp.persistence.evershop;

import com.acme.ecommerce.mcp.persistence.evershop.entity.CustomerEntity;
import com.acme.ecommerce.mcp.persistence.jpa.EvershopJpaStore;
import jakarta.persistence.TypedQuery;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class CustomerRepository {

  private static final String JPQL_BY_ID = "SELECT c FROM CustomerEntity c WHERE c.id = :id";
  private static final String JPQL_BY_EMAIL =
      "SELECT c FROM CustomerEntity c WHERE lower(c.email) = lower(:email)";

  private final EvershopJpaStore jpa;

  public CustomerRepository(EvershopJpaStore jpa) {
    this.jpa = jpa;
  }

  public Optional<CustomerEntity> findById(Integer id) {
    TypedQuery<CustomerEntity> query =
        jpa.typedQuery(JPQL_BY_ID, CustomerEntity.class).setParameter("id", id);
    return jpa.first(query);
  }

  public Optional<CustomerEntity> findByEmailKey(String email) {
    TypedQuery<CustomerEntity> query =
        jpa.typedQuery(JPQL_BY_EMAIL, CustomerEntity.class).setParameter("email", email);
    return jpa.first(query);
  }
}
