/**
 * Registro central das MCP tools de ecommerce.
 * Cada tool vive em seu próprio módulo sob tools/.
 */
import { registerExtractEmail } from "./extract-email.mjs";
import { registerLookupCustomer } from "./lookup-customer.mjs";
import { registerLookupOrder } from "./lookup-order.mjs";
import { registerProcessRefund } from "./process-refund.mjs";
import { registerRedactPii } from "./redact-pii.mjs";
import { registerReportDeliveryDelay } from "./report-delivery-delay.mjs";
import { registerReportProductIssue } from "./report-product-issue.mjs";
import { registerSendEmail } from "./send-email.mjs";
import { registerVerifyPayment } from "./verify-payment.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{
 *   audit: (e: object) => void,
 *   deliverySlaDays: number,
 *   emailSend: object,
 *   inboxPostgres: object,
 * }} deps
 */
export function registerEcommerceTools(server, deps) {
  registerExtractEmail(server, deps);
  registerLookupCustomer(server, deps);
  registerLookupOrder(server, deps);
  registerVerifyPayment(server, deps);
  registerProcessRefund(server, deps);
  registerReportDeliveryDelay(server, deps);
  registerReportProductIssue(server, deps);
  registerRedactPii(server, deps);
  registerSendEmail(server, deps);
}
