package com.acme.ecommerce.mcp.persistence.jpa;

import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;

public final class TypedQueries {

  private TypedQueries() {}

  public static <T> Optional<T> first(TypedQuery<T> query) {
    List<T> rows = query.setMaxResults(1).getResultList();
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
  }
}
