export interface TurnUsage {
  input_tokens?: number;
  output_tokens?: number;
  cache_read_input_tokens?: number;
  cache_creation_input_tokens?: number;
}
export interface TurnCost {
  cost_usd: number | null;
  tier: string | null;
  priced_model: string | null;
}
export function loadPricing(root: string): { models: Record<string, unknown> };
export function findModelPricing(
  pricing: { models: Record<string, unknown> },
  model: string,
): { id: string; rates: unknown } | null;
export function turnCost(
  pricing: { models: Record<string, unknown> },
  model: string,
  usage?: TurnUsage,
): TurnCost;
