package com.acme.ecommerce.mcp.persistence.jpa;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;

/** Único ponto de acesso ao {@link EntityManager} de uma persistence unit. */
public class JpaStore {

  private EntityManager em;

  protected void bind(EntityManager em) {
    this.em = em;
  }

  public <T> TypedQuery<T> typedQuery(String jpql, Class<T> resultType) {
    return em.createQuery(jpql, resultType);
  }

  public <T> Optional<T> first(TypedQuery<T> query) {
    return TypedQueries.first(query);
  }

  public <T> List<T> list(TypedQuery<T> query) {
    return query.getResultList();
  }

  public void persist(Object entity) {
    em.persist(entity);
  }

  public <T> T merge(T entity) {
    return em.merge(entity);
  }

  public void flush() {
    em.flush();
  }
}
