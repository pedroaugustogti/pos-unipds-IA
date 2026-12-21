# Eclipse — import do lab 13

## Causa do erro “Invalid project description”

O workspace **não pode ficar dentro** da pasta do projeto (`…/13-lab-…/eclipse-workspace`). O Eclipse trata isso como descrição inválida na importação Maven.

Workspace correto (fora do repo do Maven):

`modulo-13-certificacao-architect-professional/eclipse-workspaces/lab13-agent-workflow-java`

Atalho **Eclipse - Lab 13 Agent Workflow Java**: deve apontar para **`C:\BEES\eclipse\eclipse\eclipse.exe`** (não o Eclipse **WinGet**). Regenerar:

```powershell
.\eclipse\create-lab13-shortcut.ps1
```

Pin na barra de tarefas: desafixe o antigo e fixe de novo após recriar o `.lnk`.

## Importar (primeira vez ou workspace novo)

1. Feche o Eclipse.
2. Abra pelo atalho da área de trabalho (workspace externo).
3. **File → Import → Maven → Existing Maven Projects**
4. **Root Directory:** pasta `13-lab-agent-workflow-ecommerce-java` (pom **parent** `packaging=pom`)
5. Marque **todos** os módulos do reactor (parent + `agent-core`, `model-reliability`, `caseflow`, `app`, `inbox-core`, `inbox-obs`, `inbox-producer`, `inbox-consumer`, `mcp-ecommerce-server`) → **Finish**
6. Na raiz: `mvn install -DskipTests` → **Maven → Update Project…** (Force Update) em todos.
7. **Java Compiler → compliance 25** em cada módulo (herdado do `maven-compiler-plugin` se o m2e estiver ok).

Erros do tipo *constructor undefined* / *emailId() undefined* em **records** (`InboxQueueMessage`, `RouterToolCall`, …) **não** são Lombok: quase sempre falta módulo irmão no workspace ou classpath `.m2` desatualizado — não falta plugin de records.

**Não** use “Import → General → Existing Projects into Workspace” se o wizard Maven falhar — prefira sempre **Existing Maven Projects**.

JDK **25**: Window → Preferences → Java → Installed JREs (`eclipse/JDK.md`).

## MCP: consumer + `lab-ecommerce-mcp-server`

| Papel | Profile group | Processo |
|-------|---------------|----------|
| **lab-ecommerce-mcp-server** | `default` ou `eclipse-debug` → `http` | `EcommerceMcpApplication` (porta `8090`) |
| **inbox-consumer** | `default` ou `eclipse-debug` → `mcp-remote` + `local` | HTTP para o MCP acima (sem subprocesso) |

### Debug com breakpoint em `EcommerceMcpTools`

O consumer **não** inicia o MCP; suba o servidor no Eclipse e use **Debug** no consumer:

1. **Import** (opcional): **File → Import → Run/Debug → Launch Configurations** → pasta `eclipse/launch/` deste reactor.
2. **Debug** `EcommerceMcpApplication-eclipse-debug` (`spring.profiles.active=eclipse-debug` → HTTP `:8090/mcp`).
3. Breakpoints em `com.acme.ecommerce.mcp.EcommerceMcpTools` (métodos `@McpTool`).
4. **Debug** `InboxConsumerApplication-eclipse-debug` (mesmo profile group → `mcp-remote`).
5. Console do consumer: `mcp_client mode=remote url=http://localhost:8090/mcp`.
6. Dispare triagem (Kafka/e-mail); a execução da tool para na JVM do MCP.

Profile `eclipse-debug` do consumer/app sobe `spring.ai.mcp.client.request-timeout` para **300s** (`ACME_MCP_CLIENT_REQUEST_TIMEOUT` opcional). Sem isso, breakpoint >20s vira `TimeoutException` no `lookup_order`.

**Working directory** dos launches: raiz do reactor → `local/application-secrets.yml`; profile `eclipse-debug` usa `node-lab-root=lab` (`config/models.json` em `13-lab/.../lab/`).

Profiles manuais (sem launch importado): MCP `http` ou `eclipse-debug`; consumer `mcp-remote,local` ou `eclipse-debug`.

Variáveis opcionais: `ACME_MCP_HTTP_URL`, `ACME_MCP_HTTP_PORT`, `ACME_MCP_HTTP_ENDPOINT`.

Profile group `default` do MCP já inclui `http`. Stdio só se desativar o group e usar o `application.yml` base (não usado pelo lab).

## Debug consumer: `NoClassDefFoundError: ToolLoopEngine$LoopResult`

O `inbox-consumer` usa classes de `agent-core` (`ToolLoopEngine`, `ToolCallbackFactory`). Falta do JAR no classpath do launch (m2e desatualizado ou `agent-core` ausente no workspace).

1. Confirme **`agent-core`** importado no workspace (import Maven do parent, todos os módulos).
2. Na raiz do reactor: `mvn install -DskipTests` (ou `mvn-jdk25.cmd install -DskipTests`).
3. **Maven → Update Project…** em `agent-core`, `caseflow`, `inbox-consumer` (**Force Update**).
4. **Project → Clean…** nos três módulos.
5. Launch: **Run/Debug As → Spring Boot App** em `InboxConsumerApplication` (não “Java Application” só com `target/classes` do consumer).
6. **Run Configurations → Classpath:** deve listar `agent-core`, `caseflow`, Spring AI, MCP.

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