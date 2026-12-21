# Infra local (lab 13)

Postgres inbox (`:5440`) + Kafka KRaft (`:9094`).

```powershell
cd infra
copy .env.example .env   # preencha ANTHROPIC_API_KEY, senhas
docker compose up -d
.\db\apply-full.ps1
```

Secrets para Spring: `.\scripts\sync-local-secrets-from-env.ps1` (lê `local/.env`).

Dados mutáveis do runtime Java: `acme.lab.data-dir` (default `%USERPROFILE%\.acme-lab-java`).

Config versionada: `classpath:*-defaults.yml` nos módulos Maven — não há pasta `lab/` no repo.