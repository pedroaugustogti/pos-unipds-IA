package com.acme.lab.refund.approval;

import javax.sql.DataSource;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Dois bancos: inbox (aprovações, primário e com transação) e evershop (somente leitura do pagamento).
 * Declarados à mão porque o autoconfig de DataSource recua quando há um DataSource definido.
 */
@Configuration(proxyBeanMethods = false)
public class ApprovalDataSources {

  @Bean
  @org.springframework.context.annotation.Primary
  DataSource inboxDataSource(ApprovalProperties props) {
    return build(props.inbox());
  }

  @Bean
  DataSource evershopDataSource(ApprovalProperties props) {
    return build(props.evershop());
  }

  @Bean
  JdbcTemplate inboxJdbc(DataSource inboxDataSource) {
    return new JdbcTemplate(inboxDataSource);
  }

  @Bean
  JdbcTemplate evershopJdbc(DataSource evershopDataSource) {
    return new JdbcTemplate(evershopDataSource);
  }

  @Bean
  PlatformTransactionManager inboxTransactionManager(DataSource inboxDataSource) {
    return new DataSourceTransactionManager(inboxDataSource);
  }

  private static DataSource build(ApprovalProperties.Db db) {
    if (db == null || db.url() == null) {
      throw new IllegalStateException("configuração de banco ausente em acme.approval");
    }
    return DataSourceBuilder.create()
        .url(db.url())
        .username(db.username())
        .password(db.password())
        .driverClassName("org.postgresql.Driver")
        .build();
  }
}
