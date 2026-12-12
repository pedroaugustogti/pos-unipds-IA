/**
 * Migrate data/inbox/*.eml → PostgreSQL (+ Kafka event).
 * Config: config/infra.json
 *
 *   npm run inbox:migrate
 */
import { readdir, readFile } from "node:fs/promises";
import { join } from "node:path";
import pg from "pg";
import { Kafka, Partitioners } from "kafkajs";

process.env.KAFKAJS_NO_PARTITIONER_WARNING = "1";

import {
  loadInfraConfig,
  resolveLabPath,
  postgresConnectionString,
} from "../lib/load-infra.mjs";
import { parseEmlBuffer } from "../lib/parse-eml.mjs";

const { Client } = pg;

async function main() {
  const { root, config } = await loadInfraConfig();
  const inboxDir = resolveLabPath(root, config.paths.inboxDir);
  const skipExisting = config.migrate?.skipExisting !== false;
  const publishToKafka = config.migrate?.publishToKafka !== false;

  const files = (await readdir(inboxDir))
    .filter((f) => f.endsWith(".eml"))
    .sort();

  if (!files.length) {
    console.log("[migrate] no .eml files in", inboxDir);
    return;
  }

  const client = new Client({
    connectionString: postgresConnectionString(config.postgres),
  });
  await client.connect();

  let producer = null;
  if (publishToKafka) {
    const kafka = new Kafka({
      clientId: config.kafka.clientId,
      brokers: config.kafka.brokers,
    });
    producer = kafka.producer({
      createPartitioner: Partitioners.DefaultPartitioner,
    });
    await producer.connect();
  }

  let inserted = 0;
  let skipped = 0;

  try {
    for (const file of files) {
      const raw = await readFile(join(inboxDir, file));
      const msg = await parseEmlBuffer(raw, file);

      if (skipExisting) {
        const exists = await client.query(
          `SELECT id FROM inbox_messages
           WHERE source_filename = $1
              OR ($2::text IS NOT NULL AND message_id = $2)
           LIMIT 1`,
          [msg.sourceFilename, msg.messageId],
        );
        if (exists.rowCount > 0) {
          console.log(`[migrate] skip ${file}`);
          skipped += 1;
          continue;
        }
      }

      const res = await client.query(
        `INSERT INTO inbox_messages (
           source_filename, message_id, from_addr, to_addr, subject,
           body_text, preview, raw_eml, intent, order_id, customer_id, received_at
         ) VALUES (
           $1, $2, $3, $4, $5,
           $6, $7, $8, $9::inbox_intent, $10, $11, $12::timestamptz
         )
         RETURNING id, intent, status`,
        [
          msg.sourceFilename,
          msg.messageId,
          msg.fromAddr,
          msg.toAddr,
          msg.subject,
          msg.bodyText,
          msg.preview,
          msg.rawEml,
          msg.intent,
          msg.orderId,
          msg.customerId,
          msg.receivedAt,
        ],
      );

      const row = res.rows[0];
      const eventPayload = {
        id: row.id,
        sourceFilename: msg.sourceFilename,
        messageId: msg.messageId,
        from: msg.fromAddr,
        subject: msg.subject,
        intent: row.intent,
        orderId: msg.orderId,
        customerId: msg.customerId,
        status: row.status,
      };

      await client.query(
        `INSERT INTO inbox_events (message_id, event_type, topic, payload)
         VALUES ($1, 'ingested', $2, $3::jsonb)`,
        [
          row.id,
          publishToKafka ? config.kafka.topics.ingested : null,
          JSON.stringify(eventPayload),
        ],
      );

      if (producer) {
        await producer.send({
          topic: config.kafka.topics.ingested,
          messages: [
            {
              key: row.id,
              value: JSON.stringify(eventPayload),
              headers: {
                intent: row.intent,
                source: "fs-migrate",
              },
            },
          ],
        });
      }

      console.log(
        `[migrate] inserted ${file} id=${row.id} intent=${row.intent}`,
      );
      inserted += 1;
    }
  } finally {
    if (producer) await producer.disconnect();
    await client.end();
  }

  console.log(`[migrate] done inserted=${inserted} skipped=${skipped}`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
