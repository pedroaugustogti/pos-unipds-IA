export const LATENCY_BUCKETS_MS: number[];
export function histogram(values: number[], bounds?: number[]): unknown;
export function aggregate(lines: string[]): unknown;
export function buildMetricsFile(auditPath: string, outPath: string): unknown;
