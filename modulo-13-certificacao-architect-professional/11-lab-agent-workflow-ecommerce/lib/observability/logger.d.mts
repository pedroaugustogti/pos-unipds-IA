export type LogAttrs = Record<string, unknown>;

export interface Span {
  spanId: string;
  end(status?: "ok" | "error" | "blocked", extra?: LogAttrs): unknown;
}

export interface Logger {
  traceId: string;
  rootSpan: string;
  info(phase: string, attrs?: LogAttrs, parent?: string | null): unknown;
  warn(phase: string, attrs?: LogAttrs, parent?: string | null): unknown;
  error(phase: string, attrs?: LogAttrs, parent?: string | null): unknown;
  span(phase: string, attrs?: LogAttrs, parent?: string | null): Span;
}

export function createLogger(opts: {
  service: string;
  traceId?: string;
  caseId?: string | null;
  auditPath?: string | null;
  echo?: boolean;
}): Logger;

export function redactDeep<T>(value: T, depth?: number): T;
export function redactString(value: unknown): string;
export function hashEmail(email: string): string;
export function newTraceId(): string;
export function newSpanId(): string;
