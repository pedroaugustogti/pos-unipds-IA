import { Kafka, Partitioners } from "kafkajs";

process.env.KAFKAJS_NO_PARTITIONER_WARNING = "1";

/**
 * @param {{ brokers: string[], clientId: string, topics: { queue: string, dlq: string }, groupId?: string }} cfg
 */
export function createKafkaClients(cfg) {
  const kafka = new Kafka({
    clientId: cfg.clientId,
    brokers: cfg.brokers,
  });

  function createPublisher() {
    const producer = kafka.producer({
      createPartitioner: Partitioners.DefaultPartitioner,
    });
    return {
      async connect() {
        await producer.connect();
      },
      async disconnect() {
        await producer.disconnect();
      },
      async publish(emailId, headers = {}) {
        await producer.send({
          topic: cfg.topics.queue,
          messages: [
            {
              key: emailId,
              value: JSON.stringify({ emailId }),
              headers: {
                correlationId: emailId,
                ...Object.fromEntries(
                  Object.entries(headers).map(([k, v]) => [k, String(v)]),
                ),
              },
            },
          ],
        });
      },
      async publishDlq(payload) {
        await producer.send({
          topic: cfg.topics.dlq,
          messages: [
            {
              key: payload.emailId || "unknown",
              value: JSON.stringify(payload),
              headers: {
                correlationId: String(payload.emailId || ""),
                reason: "max_retries",
              },
            },
          ],
        });
      },
    };
  }

  function createConsumer() {
    const groupId = cfg.groupId || "lab-inbox-triage";
    const consumer = kafka.consumer({ groupId });
    const producer = kafka.producer({
      createPartitioner: Partitioners.DefaultPartitioner,
    });

    return {
      async run(handler) {
        await producer.connect();
        await consumer.connect();
        await consumer.subscribe({
          topic: cfg.topics.queue,
          fromBeginning: cfg.fromBeginning !== false,
        });
        await consumer.run({
          eachMessage: async ({ message }) => {
            const raw = message.value?.toString() || "{}";
            let parsed;
            try {
              parsed = JSON.parse(raw);
            } catch {
              parsed = {};
            }
            const emailId = parsed.emailId || message.key?.toString();
            if (!emailId) return;
            const attempt = Number(
              message.headers?.attempt?.toString() || parsed.attempt || 1,
            );
            await handler({ emailId, attempt });
          },
        });
      },
      async disconnect() {
        await consumer.disconnect();
        await producer.disconnect();
      },
      /** republish helper for retries */
      async republish(emailId, attempt) {
        await producer.send({
          topic: cfg.topics.queue,
          messages: [
            {
              key: emailId,
              value: JSON.stringify({ emailId, attempt }),
              headers: {
                correlationId: emailId,
                attempt: String(attempt),
              },
            },
          ],
        });
      },
      async publishDlq(payload) {
        await producer.send({
          topic: cfg.topics.dlq,
          messages: [
            {
              key: payload.emailId || "unknown",
              value: JSON.stringify(payload),
            },
          ],
        });
      },
    };
  }

  return { createPublisher, createConsumer };
}
