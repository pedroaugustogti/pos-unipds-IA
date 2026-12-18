package com.acme.ecommerce.mcp.support;

public final class OrderOwnership {

  private OrderOwnership() {}

  public static String normalizeEmail(String email) {
    return email == null ? "" : email.trim().toLowerCase();
  }

  public record OwnershipResult(boolean ok, String code, String error) {}

  public static OwnershipResult assertOrderClaimant(String customerEmail, String claimantEmail) {
    String claim = normalizeEmail(claimantEmail);
    if (claim.isEmpty()) {
      return new OwnershipResult(
          false,
          "claimant_required",
          "claimant_email obrigatório — use o From do inbound (brief.ids.fromEmail)");
    }
    String owner = normalizeEmail(customerEmail);
    if (owner.isEmpty()) {
      return new OwnershipResult(
          false, "order_email_missing", "pedido sem customer_email — ownership não verificável");
    }
    if (!claim.equals(owner)) {
      return new OwnershipResult(
          false,
          "ownership_mismatch",
          "ownership_mismatch: o e-mail do solicitante não corresponde ao titular do pedido");
    }
    return new OwnershipResult(true, "ok", null);
  }
}