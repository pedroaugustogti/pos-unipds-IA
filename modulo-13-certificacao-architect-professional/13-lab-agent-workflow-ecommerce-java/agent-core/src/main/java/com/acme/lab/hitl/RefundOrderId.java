package com.acme.lab.hitl;

import java.util.regex.Pattern;

/**
 * Forma canônica do {@code order_id} usado pelo gate: nome do arquivo de aprovação e parte do hash
 * dos args. Sem isso, "#10003" e "10003" seriam pedidos diferentes para o gate (hash e arquivo não
 * batem), e um id com {@code ../} sairia da pasta {@code approvals/}.
 */
public final class RefundOrderId {

  private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  private RefundOrderId() {}

  /**
   * Remove espaços e {@code #} inicial; aceita só {@code [A-Za-z0-9_-]{1,64}}.
   *
   * @throws IllegalArgumentException id vazio ou com caracteres fora do permitido
   */
  public static String normalize(String raw) {
    if (raw == null) {
      throw new IllegalArgumentException("order_id obrigatório");
    }
    String id = raw.trim();
    while (id.startsWith("#")) {
      id = id.substring(1).trim();
    }
    if (!SAFE.matcher(id).matches()) {
      throw new IllegalArgumentException("order_id inválido para o gate: " + raw);
    }
    return id;
  }
}
