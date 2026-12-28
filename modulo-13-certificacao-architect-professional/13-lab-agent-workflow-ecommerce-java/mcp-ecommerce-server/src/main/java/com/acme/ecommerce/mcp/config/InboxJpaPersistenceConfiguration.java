package com.acme.ecommerce.mcp.config;

import com.acme.ecommerce.mcp.persistence.inbox.entity.EmailReplyEntity;
import com.acme.ecommerce.mcp.persistence.inbox.entity.EmailSendIdempotencyEntity;
import com.acme.ecommerce.mcp.persistence.inbox.entity.InboundEmailEntity;
import com.acme.ecommerce.mcp.persistence.jpa.InboxJpaStore;
import jakarta.persistence.EntityManagerFactory;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;

/** EMF inbox separado do EverShop — persistência inbox via {@code InboxJpaStore}. */
@Configuration
public class InboxJpaPersistenceConfiguration {

  @Bean(defaultCandidate = false)
  @Qualifier("inbox")
  LocalContainerEntityManagerFactoryBean inboxEntityManagerFactory(
      @Qualifier("inbox") DataSource inboxDataSource) {
    JpaProperties jpaProperties = new JpaProperties();
    jpaProperties.setOpenInView(false);
    EntityManagerFactoryBuilder builder = createBuilder(jpaProperties);
    return builder
        .dataSource(inboxDataSource)
        .packages(InboundEmailEntity.class, EmailReplyEntity.class, EmailSendIdempotencyEntity.class)
        .persistenceUnit("inbox")
        .properties(Map.of("hibernate.hbm2ddl.auto", "none"))
        .build();
  }

  @Bean(defaultCandidate = false)
  PlatformTransactionManager inboxTransactionManager(
      @Qualifier("inboxEntityManagerFactory") EntityManagerFactory inboxEntityManagerFactory) {
    return new JpaTransactionManager(inboxEntityManagerFactory);
  }

  private static EntityManagerFactoryBuilder createBuilder(JpaProperties jpaProperties) {
    JpaVendorAdapter adapter = new HibernateJpaVendorAdapter();
    Function<DataSource, Map<String, ?>> props =
        dataSource -> new LinkedHashMap<>(jpaProperties.getProperties());
    return new EntityManagerFactoryBuilder(adapter, props, null);
  }
}
