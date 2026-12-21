# Lab 12 — EverShop e-commerce (local)

Loja EverShop 2.4 para familiarização de layout (storefront + admin) e base de experimentos do módulo Architect.

## Estrutura

```
12-lab-ecommerce-evershop/
├── docker-compose.yml   # Postgres 16 na porta 5441
├── .env.example
└── store/               # app create-evershop-app (@evershop/evershop 2.4)
    ├── .env             # DB_* + PORT (não versionar)
    ├── config/default.json   # lab-email ON; order_confirmation core OFF
    ├── extensions/lab-email/ # order_placed → purchase-confirmation (lab 11)
    ├── extensions/sample/    # scaffold (disabled)
    ├── themes/sample/
    ├── scripts/install-lab.mjs
    └── package.json
```

## E-mail (lab-email → lab 11)

| Evento | Ação no admin | Template |
|--------|---------------|----------|
| `order_placed` | Checkout | `purchase-confirmation` |
| `shipment_created` | **Criar envio** | `shipment-shipped` |
| `shipment_delivered` | **Marcar como entregue** | `shipment-delivered` |

CLI lab 11: `npm run mcp:send-purchase -- <order>` · `npm run mcp:send-shipment -- <shipmentId> <template>`

Core SMTP (`order_confirmation` / `shipment_created` / `shipment_delivered`) fica `enabled=false` para não duplicar.

Opcional: `LAB11_ROOT`, `LAB_EMAIL_PROVIDER`.


## Pré-requisitos

- Node 18+ (lab testado com Node 24)
- Docker Desktop

## Subir

```powershell
cd modulo-13-certificacao-architect-professional/12-lab-ecommerce-evershop
docker compose up -d

cd store
# 1ª vez (se DB vazia):
npm run setup:lab
npm run seed

npm run dev
```

| URL | Uso |
|-----|-----|
| http://localhost:3001 | Storefront |
| http://localhost:3001/admin | Admin |

**Admin:** `ADMIN_EMAIL` / `ADMIN_PASSWORD` em `store/.env` (nunca no git).

## Portas

| Serviço | Porta |
|---------|-------|
| EverShop | **3001** (`PORT` no `store/.env` — 3000 costuma estar ocupada pelo Docker Desktop) |
| Postgres lab | 5441 (`evershop` / `evershop` / db `evershop`) |

Porta 5441 evita conflito com Guardiao (5432), chatbot (5433), inbox antigo (5434) e lab inbox atual (5440).

## Scripts (`store/`)

| Script | Comando |
|--------|---------|
| Setup não-interativo | `npm run setup:lab` |
| Seed demo | `npm run seed` |
| Config vendas BR | `npm run configure:brasil` |
| Dev | `npm run dev` |
| Build + prod | `npm run build` → `npm run start` |

## Vendas Brasil (lab)

`npm run configure:brasil` (com `npm run dev` no ar) aplica:

- Loja: país **BR**, moeda **BRL**, fuso `America/Sao_Paulo`, idioma **pt**
- Sell-to: só **Brasil**
- Zona frete **Brasil** + Core provider
  - Frete padrão (PAC) — R$ 19,90
  - Frete grátis — pedidos ≥ R$ 200
- Pagamento: **COD** (entrega) + **Stripe** (Cartão, Pix, Boleto)
  - `npm run configure:stripe` — nome/modo no admin
  - `npm run configure:stripe-br` — liga Pix/Boleto na conta Stripe

## Idioma (pt-BR)

Traduções em `store/translations/pt/*.csv` (~2826 strings).  
Idioma admin + storefront: `storeLanguage` / `adminLanguage` = `pt`.

```powershell
npm run lang:pt   # se o server já estiver no ar
# reinicie npm run dev para recarregar o dicionário do disco
```

> `npm run setup` (`evershop install`) é interativo e no Windows costuma falhar com pipe; use `setup:lab`.

## Docs

- [EverShop](https://evershop.io/docs/development/getting-started/installation-guide)
- Relacionado: [11-lab-agent-workflow-ecommerce](../11-lab-agent-workflow-ecommerce/) (inbox → triagem)
