# Eclipse — import do lab 13

## Causa do erro “Invalid project description”

O workspace **não pode ficar dentro** da pasta do projeto (`…/13-lab-…/eclipse-workspace`). O Eclipse trata isso como descrição inválida na importação Maven.

Workspace correto (fora do repo do Maven):

`modulo-13-certificacao-architect-professional/eclipse-workspaces/lab13-agent-workflow-java`

Use o atalho da área de trabalho **Eclipse - Lab 13 Agent Workflow Java** (já aponta para esse workspace).

## Importar (primeira vez ou workspace novo)

1. Feche o Eclipse.
2. Abra pelo atalho da área de trabalho (workspace externo).
3. **File → Import → Maven → Existing Maven Projects**
4. **Root Directory:** pasta `13-lab-agent-workflow-ecommerce-java` (pom **parent** `packaging=pom`)
5. Marque **parent**, **app** e **mcp-ecommerce-server** → **Finish**
6. Maven → Update Project… em todos (OK). Runner: módulo **app** (`LabApplication`). Antes do 1º run: `mcp-ecommerce-server` → `mvn package`.

**Não** use “Import → General → Existing Projects into Workspace” se o wizard Maven falhar — prefira sempre **Existing Maven Projects**.

JDK **21**: Window → Preferences → Java → Installed JREs.

## PKIX / certificate_unknown no Maven Central

Na rede corporativa o Maven CLI usa o trust store do Windows (`MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=Windows-ROOT`). O Eclipse precisa da mesma flag.

- Já aplicado em `eclipse.ini` (`-Djavax.net.ssl.trustStoreType=Windows-ROOT`) e em `.mvn/jvm.config` deste projeto.
- **Reabra o Eclipse** após qualquer alteração no `eclipse.ini`.
### Maven → Installations (tela que você está vendo)

| Linha | O que fazer |
|--------|-------------|
| **EMBEDDED** | Pode desmarcar depois de adicionar o BEES |
| **WORKSPACE — NOT AVAILABLE** | **Normal** — o lab 13 não usa Maven Wrapper; ignore essa linha |
| **BEES (adicionar)** | **Add…** → pasta `C:\BEES\tools\apache-maven-3.9.9` → **Finish** → marque **só** essa instalação |

O Maven do terminal já usa `MAVEN_OPTS` com trust store Windows; a instalação BEES replica isso no Eclipse.

**Apply** → feche Preferences → botão direito no projeto → **Maven → Update Project…** (Force Update).

### User Settings

**Window → Preferences → Maven → User Settings**

- Arquivo: `C:\Users\Pedro Augusto\.m2\m2_settings.xml` (já apontado neste workspace) **ou** `settings.xml`
- **Update Settings** → Apply

Se o import ainda falhar, reinicie o Eclipse (atalho da área de trabalho) para carregar o `eclipse.ini` com `-Djavax.net.ssl.trustStoreType=Windows-ROOT`.