CASE FACTS update (do not drop prior refund trace):

- policy_auto_refund_limit changed: 100 → 75 USD
- order_id and customer_id from prior turns still valid

Re-check only the auto-refund gate against the new limit.
Do not re-explore the whole billing app.
