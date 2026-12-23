package com.acme.lab.inbox.persistence;

import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;

final class TypedQueries {

  private TypedQueries() {}

  static <T> Optional<T> first(TypedQuery<T> query) {
    List<T> rows = query.setMaxResults(1).getResultList();
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
  }
}
