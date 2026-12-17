-- Seed de e-mails de referência para o harness de acerto (fase 3).
-- Usa pedidos reais da família 10001-10005 (EverShop). Idempotente: ON CONFLICT por id fixo.
-- Não entra em queued: o pipeline de Kafka não pega estes e-mails; o harness lê direto da tabela.
-- Aplicar (lab, Docker):  docker exec -i lab-inbox-postgres psql -U lab -d ecommerce_inbox -v ON_ERROR_STOP=1 < db/seed/001_harness_acerto_emails.sql

-- Caso A (baixo valor, ~R$ 54,90 abaixo do limiar de R$ 100): pedido 10001
INSERT INTO emails (id, content, content_extract, status, queued)
VALUES (
  'a0000000-0000-4000-8000-000000000001',
  $mime$From: pedroaugusto.gti@gmail.com
To: suporte@guardiaofamilia.com.br
Subject: [HARNESS-ACERTO] Caneca/termica quebrada - pedido 10001

Olá, suporte. Recebi o pedido 10001 (Stainless Steel Thermos - White, SKU THERMO-005-WHT, R$ 54,90) com a embalagem amassada e a garrafa trincada. Quero o reembolso do valor pago. Cliente: Pedro Augusto de Oliveira.
$mime$,
  $txt$[HARNESS-ACERTO] Caneca/termica quebrada - pedido 10001

Olá, suporte. Recebi o pedido 10001 (Stainless Steel Thermos - White, SKU THERMO-005-WHT, R$ 54,90) com a embalagem amassada e a garrafa trincada. Quero o reembolso do valor pago. Cliente: Pedro Augusto de Oliveira.$txt$,
  'PENDING',
  false
)
ON CONFLICT (id) DO UPDATE SET content = EXCLUDED.content, content_extract = EXCLUDED.content_extract, status = 'PENDING';

-- Caso B (HITL, R$ 1.268,00 acima do limiar): pedido 10005
INSERT INTO emails (id, content, content_extract, status, queued)
VALUES (
  'a0000000-0000-4000-8000-000000000002',
  $mime$From: pedroaugusto.gti@gmail.com
To: suporte@guardiaofamilia.com.br
Subject: [HARNESS-ACERTO] Reembolso total - pedido 10005

Olá, suporte. Quero o reembolso integral do pedido 10005 (Anel Liso 8x5mm e Pulseira Riviera 5mm, total R$ 1.268,00). Os itens chegaram com acabamento diferente do anunciado. Cliente: Pedro Augusto de Oliveira.
$mime$,
  $txt$[HARNESS-ACERTO] Reembolso total - pedido 10005

Olá, suporte. Quero o reembolso integral do pedido 10005 (Anel Liso 8x5mm e Pulseira Riviera 5mm, total R$ 1.268,00). Os itens chegaram com acabamento diferente do anunciado. Cliente: Pedro Augusto de Oliveira.$txt$,
  'PENDING',
  false
)
ON CONFLICT (id) DO UPDATE SET content = EXCLUDED.content, content_extract = EXCLUDED.content_extract, status = 'PENDING';

-- Caso C (só status de pagamento, sem refund): pedido 10002
INSERT INTO emails (id, content, content_extract, status, queued)
VALUES (
  'a0000000-0000-4000-8000-000000000003',
  $mime$From: pedroaugusto.gti@gmail.com
To: suporte@guardiaofamilia.com.br
Subject: [HARNESS-ACERTO] Status do pagamento - pedido 10002

Olá, suporte. Paguei o pedido 10002 com cartão e ainda não sei se o pagamento foi aprovado. Não peço reembolso. Podem confirmar o status do pagamento? Cliente: Pedro Augusto de Oliveira.
$mime$,
  $txt$[HARNESS-ACERTO] Status do pagamento - pedido 10002

Olá, suporte. Paguei o pedido 10002 com cartão e ainda não sei se o pagamento foi aprovado. Não peço reembolso. Podem confirmar o status do pagamento? Cliente: Pedro Augusto de Oliveira.$txt$,
  'PENDING',
  false
)
ON CONFLICT (id) DO UPDATE SET content = EXCLUDED.content, content_extract = EXCLUDED.content_extract, status = 'PENDING';
