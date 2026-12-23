package com.acme.ecommerce.mcp.email.support.shared;

/** Textos compartilhados do enrich de suporte. */
public final class SupportEnrichmentCopy {

  public static final String DEFAULT_CUSTOMER_NAME = "Cliente";
  public static final String DEFAULT_ITEM_NAME = "item";
  public static final String DEFAULT_TABLE_ITEM_NAME = "Item";
  public static final String DEFAULT_QTY = "1";
  public static final String EMPTY_CELL = "—";
  public static final String ITEMS_NOT_LISTED = "sem itens listados no sistema";
  public static final String ITEMS_REGISTERED = "itens do pedido registrados";
  public static final String ITEM_SUMMARY_SEPARATOR = "; ";
  public static final String ITEM_QTY_SEPARATOR = "× ";
  public static final String EXTRA_ITEMS_PREFIX = " (+";
  public static final String EXTRA_ITEMS_SUFFIX = " itens)";

  public static final String CONTEXT_PREFIX = "Consultamos o pedido ";
  public static final String CONTEXT_AFTER_ORDER = ": ";
  public static final String CONTEXT_TOTAL = ". Valor total ";
  public static final String CONTEXT_ORDER_STATUS = ". Status do pedido: ";
  public static final String CONTEXT_PAYMENT = "; pagamento: ";
  public static final String CONTEXT_SHIPMENT = "; envio: ";
  public static final String CONTEXT_END = ".";

  public static final String MISSING_STRATEGY = "Sem estratégia de enrich para template ";

  private SupportEnrichmentCopy() {}
}
