package com.acme.ecommerce.mcp.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.core.annotation.AliasFor;

/**
 * Escopo singleton explícito no container Spring (1 instância compartilhada por JVM).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Scope(ConfigurableBeanFactory.SCOPE_SINGLETON)
public @interface LabSingletonBean {

  @AliasFor(annotation = Scope.class, attribute = "scopeName")
  String value() default ConfigurableBeanFactory.SCOPE_SINGLETON;
}