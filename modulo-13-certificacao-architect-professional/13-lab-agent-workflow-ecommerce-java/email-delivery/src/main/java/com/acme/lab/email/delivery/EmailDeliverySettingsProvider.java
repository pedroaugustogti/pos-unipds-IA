package com.acme.lab.email.delivery;

/**
 * Port: cada serviço (MCP, inbox-consumer) resolve remetente, provider e credenciais a partir da
 * própria configuração. O transporte compartilhado não lê propriedades de nenhum serviço.
 */
@FunctionalInterface
public interface EmailDeliverySettingsProvider {

  EmailDeliverySettings load();
}
