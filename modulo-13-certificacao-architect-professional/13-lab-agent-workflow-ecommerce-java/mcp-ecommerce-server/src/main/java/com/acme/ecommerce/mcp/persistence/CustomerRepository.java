package com.acme.ecommerce.mcp.persistence;

import com.acme.ecommerce.mcp.persistence.entity.CustomerEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<CustomerEntity, Integer> {

  @Query("SELECT c FROM CustomerEntity c WHERE lower(c.email) = lower(:email)")
  Optional<CustomerEntity> findByEmailKey(@Param("email") String email);
}