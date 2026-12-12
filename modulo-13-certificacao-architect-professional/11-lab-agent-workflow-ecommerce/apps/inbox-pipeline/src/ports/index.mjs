/**
 * Ports (interfaces via JSDoc). Adapters implementam estes contratos.
 *
 * @typedef {object} Logger
 * @property {(fields: object) => void} info
 * @property {(fields: object) => void} warn
 * @property {(fields: object) => void} error
 *
 * @typedef {object} InboxMessage
 * @property {string} kvId
 * @property {string} [from]
 * @property {string} [to]
 * @property {string} [subject]
 * @property {string} [slug]
 * @property {Buffer} raw
 *
 * @typedef {object} InboxSource
 * @property {() => Promise<InboxMessage[]>} listPending
 *
 * @typedef {object} EmailRecord
 * @property {string} id
 * @property {string} content
 * @property {string|null} contentExtract
 * @property {string} status
 * @property {boolean} queued
 * @property {string|null} queuedAt
 * @property {string|null} consumedAt
 * @property {number} retryCount
 * @property {string|null} sourceKvId
 * @property {string} createdAt
 *
 * @typedef {object} EmailRepository
 * @property {(input: { content: string, sourceKvId: string, contentExtract?: string }) => Promise<EmailRecord>} insertPending
 * @property {(sourceKvId: string) => Promise<EmailRecord|null>} findBySourceKvId
 * @property {(id: string) => Promise<void>} markQueued
 * @property {(id: string) => Promise<void>} markConsumed
 * @property {(id: string, status: string) => Promise<void>} updateStatus
 * @property {(id: string) => Promise<number>} incrementRetry
 * @property {(id: string) => Promise<{ email: EmailRecord, replies: object[] }|null>} loadHistory
 * @property {(emailId: string, brief: object) => Promise<void>} saveTriageBrief
 * @property {() => Promise<EmailRecord[]>} listUnqueued
 *
 * @typedef {object} QueuePublisher
 * @property {(emailId: string, headers?: Record<string,string>) => Promise<void>} publish
 * @property {(payload: object) => Promise<void>} publishDlq
 * @property {() => Promise<void>} connect
 * @property {() => Promise<void>} disconnect
 *
 * @typedef {object} QueueConsumer
 * @property {(handler: (msg: { emailId: string, attempt: number }) => Promise<void>) => Promise<void>} run
 * @property {() => Promise<void>} disconnect
 */

export {};
