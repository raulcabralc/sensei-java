## 🥋 SENSEI (Java)

🔗 Projeto original: [github.com/raulcabralc/sensei](https://github.com/raulcabralc/sensei)

---

# 🥋 Sensei: O Copiloto Inteligente para Professores

> **"A IA gera, você comanda. O ensino evolui."**

## 🚩 O Problema: A Carga Invisível e as Promessas Esquecidas

Todo professor conhece o caos pós-aula. Durante a explicação, a dinâmica é intensa: dúvidas surgem, debates acontecem e compromissos são firmados (*"Vou deixar 3 exercícios sobre isso para vocês"* ou *"Na próxima aula cobrem essa atividade"*).

Porém, ao fechar a porta da sala, a realidade bate. O cansaço mental e a correria apagam esses detalhes. O professor perde tempo tentando lembrar exatamente o que prometeu ou gasta horas criando atividades do zero. O resultado? Oportunidades de fixação perdidas e um educador sobrecarregado operacionalmente.

## 🚀 A Solução

O **Sensei** não é apenas um gravador; é um **Assistente Pedagógico Ativo**. Ele automatiza a documentação e *propõe* materiais, mas mantém o professor sempre no comando da qualidade pedagógica.

A premissa é o equilíbrio perfeito: **Agilidade na documentação, Curadoria na avaliação.**

### ✨ O Fluxo Inteligente

O Sensei trabalha em dois tempos para garantir eficiência e segurança:

1.  🎙️ **Escuta Ativa:** O professor grava a aula via app. A IA (Whisper) transcreve tudo com precisão.
2.  📝 **Resumo Imediato (Automático):** O sistema identifica os pontos-chave da aula e posta **automaticamente** um resumo estruturado. O aluno sai da aula já com o material de estudo garantido.
3.  ✅ **Geração de Tarefas (Sob Aprovação):**
    * A IA analisa o contexto: *"O professor pediu uma atividade sobre esse tema?"*
    * Se sim, o Sensei **cria um rascunho** da atividade (perguntas, exercícios ou tópicos).
    * Essa atividade **NÃO** é postada automaticamente. Ela fica com status `AGUARDANDO APROVAÇÃO`.
4.  👨‍🏫 **O Toque Humano:** O professor revisa a sugestão da IA. Ele pode ajustar, aprovar ou descartar. Isso evita que a IA crie atividades alucinadas, repetitivas ou que não condizem com a pedagogia da turma.

---

## 🛡️ Por que a "Aprovação" muda o jogo?

Muitas ferramentas de IA falham por tentar substituir o professor. O Sensei acerta por **empoderá-lo**.

* **Segurança Pedagógica:** A IA pode não entender uma ironia ou um contexto específico. A etapa de aprovação garante que nenhum material incorreto chegue aos alunos.
* **Filtro de Relevância:** Às vezes a IA sugere 10 questões, mas o professor sabe que a turma só precisa de 2 bem feitas. O professor tem a palavra final.
* **Zero Alucinação:** Se a IA inventar um tópico que não foi dado, o professor barra o envio com um clique.

---

## 🛠️ Bastidores Técnicos (Tech Stack)

Uma aplicação robusta construída com as melhores práticas de Engenharia de Software:

* **Backend:** Java 17 com Spring Boot 3.5 (Spring Web, Spring Security, Spring Data MongoDB). *O projeto original foi escrito em TypeScript com NestJS.*
* **Banco de dados:** MongoDB.
* **Inteligência Artificial:** Integração via API da OpenAI (Whisper para áudio, GPT para lógica de decisão e geração de texto).
* **Fluxo de Estados:** Implementação lógica de status de material (`WAITING`, `APPROVED`) para gerenciar o ciclo de vida das atividades.
* **Segurança:** Spring Security com autenticação JWT (stateless) e senhas com BCrypt.
* **Arquitetura:** Camadas (controller, service, repository) com Design Patterns aplicados (Repository, DTOs).

## ▶️ Executando localmente

### 1. Pré-requisitos

* **JDK 17.**
* **Maven** — não é necessário instalar: o projeto inclui o Maven Wrapper (`mvnw` / `mvnw.cmd`, Maven 3.9.16), e o IntelliJ IDEA também traz um Maven embutido.
* **MongoDB** acessível. Para desenvolvimento, um MongoDB local na porta `27017` basta; por exemplo, via Docker:
  `docker run -d --name sensei-mongo -p 27017:27017 mongo:7`
* **Chave da API OpenAI** — necessária apenas para os endpoints `/ai/**` (veja o item 8).

### 2. Importando o projeto no IntelliJ IDEA

1. `File > Open...` e selecione a pasta do projeto (a que contém o `pom.xml`).
2. Escolha abrir como projeto Maven e aguarde a importação das dependências.
3. Em `File > Project Structure > Project`, defina o SDK como **Java 17**.

### 3. Variáveis de ambiente

Todas as configurações sensíveis vêm de variáveis de ambiente (arquivos em `src/main/resources/application*.yml`). A lista completa está em [`.env.example`](.env.example).

| Variável | Obrigatória | Observação |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Recomendada | `dev` para desenvolvimento local, `prod` para produção. |
| `JWT_SECRET` | **Sim, em todos os perfis** | Mínimo de **32 bytes**. Sem valor padrão. |
| `JWT_EXPIRATION_MS` | Não | Padrão `86400000` (24 h). Máximo `2147483647`. |
| `MONGODB_URI` | Sim, exceto no `dev` | No `dev`, o padrão é `mongodb://localhost:27017/sensei` quando a variável **não existe** (não a defina vazia). |
| `OPENAI_API_KEY` | Sim, exceto no `dev` | No `dev` pode ficar vazia (os endpoints `/ai/**` falham). |
| `CORS_ALLOWED_ORIGINS` | Não | Origens de navegador autorizadas, separadas por vírgula (ex.: `http://localhost:5173`). Vazio: nenhuma origem externa. `*` não é aceito. |
| `OPENAI_TIMEOUT_CONNECT` | Não | Timeout de conexão com a OpenAI. Padrão `10s`. |
| `OPENAI_TIMEOUT_CHAT_READ` | Não | Timeout de resposta do resumo de texto. Padrão `90s`. |
| `OPENAI_TIMEOUT_TRANSCRIPTION_READ` | Não | Timeout de resposta da transcrição de áudio. Padrão `300s`. |
| `API_DOCS_ENABLED` | Não | Swagger UI / OpenAPI. Padrão: habilitado no `dev`, desabilitado nos demais perfis (inclusive `prod`). |
| `FLYWAY_ENABLED` | Não | Migrações do MongoDB na inicialização. Padrão `true`. |
| `FLYWAY_BASELINE_ON_MIGRATE` | Não | Padrão `false`. Somente para banco já populado sem histórico Flyway, uma única vez (ver seção 12). |

> ⚠️ O Spring Boot **não** lê arquivos `.env` automaticamente. O `.env.example` serve como referência; os valores devem ser informados na Run Configuration (abaixo) ou no shell. Nunca versione um `.env` real (ele já está no `.gitignore`).

Para gerar um `JWT_SECRET` aleatório:

```bash
# Git Bash / Linux / macOS
openssl rand -base64 48
```

```powershell
# PowerShell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

### 4. Run Configuration e perfil `dev`

1. `Run > Edit Configurations... > + >` **Spring Boot** (IntelliJ Ultimate) ou **Application** (Community).
2. **Main class:** `com.sensei.app.SenseiApplication`.
3. **Environment variables:** clique no ícone ao lado do campo e cole as variáveis no formato `NOME=valor`, uma por linha, por exemplo:
   ```
   SPRING_PROFILES_ACTIVE=dev
   MONGODB_URI=mongodb://localhost:27017/sensei_demo
   JWT_SECRET=<valor gerado no passo anterior>
   FLYWAY_ENABLED=true
   FLYWAY_BASELINE_ON_MIGRATE=false
   ```
   `OPENAI_API_KEY` pode ser omitida no `dev` (apenas `/ai/**` deixa de funcionar).

   > ⚠️ Sem `MONGODB_URI`, o perfil `dev` usa o banco `sensei`. Para demonstrações, prefira um banco **novo e exclusivo** (como `sensei_demo`): as migrações Flyway são aplicadas a ele na primeira inicialização. Um banco já populado e sem histórico Flyway impede a inicialização até o procedimento da seção 12.
4. **Perfil:** no IntelliJ Ultimate é possível usar o campo **Active profiles** (`dev`); em qualquer edição, `SPRING_PROFILES_ACTIVE=dev` nas variáveis ou `-Dspring.profiles.active=dev` em *VM options* têm o mesmo efeito.

Sem perfil ativo, a aplicação usa apenas `application.yml` e exige `MONGODB_URI`, `JWT_SECRET` e `OPENAI_API_KEY`.

### 5. Executando

Execute a configuração criada (▶) ou clique no ícone de execução ao lado do método `main` de `SenseiApplication`.

Pelo terminal, com as variáveis já exportadas, usando o Maven Wrapper:

```bash
# Linux / macOS / Git Bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

```powershell
# Windows
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Compilar e executar os testes automatizados (não exigem MongoDB nem OpenAI):

```bash
./mvnw clean verify        # Windows: .\mvnw.cmd clean verify
```

> Linux/macOS: se `./mvnw` responder `Permission denied`, o arquivo perdeu o bit de execução (comum quando o repositório é versionado a partir do Windows). Use `sh mvnw clean verify` ou execute `chmod +x mvnw`.

### 6. Identificando uma inicialização bem-sucedida

No console, procure por (nesta ordem):

* `The following 1 profile is active: "dev"`
* Primeira inicialização em banco novo: `Migrating schema "sensei_demo" to version "1 - users email unique index" [non-transactional]` (… até a versão 4) e `Successfully applied 4 migrations to schema "sensei_demo", now at version v4`
* Inicializações seguintes: `Schema "sensei_demo" is up to date. No migration necessary.`
* `Flyway: N migration(s) applied to database "sensei_demo"; current version: 4`
* `Tomcat started on port 8080 (http)` — o servidor só abre a porta **depois** das migrações.
* `Started SenseiApplication in ... seconds`

Com o Flyway habilitado, o MongoDB precisa estar acessível na inicialização: com o banco desligado, a aplicação **não inicia**. Após cerca de 30 segundos (tempo de seleção de servidor do driver), registra `Flyway migration failed: Timed out while waiting for a server ...` e encerra, sem abrir a porta.

Teste rápido, sem token: `curl -i http://localhost:8080/user/` deve responder **401** em JSON, o que confirma que a cadeia de segurança está ativa.

Erros comuns na inicialização:

| Mensagem | Causa |
|---|---|
| `Could not resolve placeholder 'JWT_SECRET'` | `JWT_SECRET` não definida. |
| `Could not resolve placeholder 'OPENAI_API_KEY'` | Chave ausente fora do perfil `dev` (verifique se o perfil está ativo). |
| Connection string inválida contendo `${MONGODB_URI}` | `MONGODB_URI` ausente fora do perfil `dev`. |
| `Invalid JWT configuration: ... must be at least 32 bytes` | `JWT_SECRET` com menos de 32 bytes (a aplicação não inicia). |
| `Invalid CORS configuration` | `CORS_ALLOWED_ORIGINS` contém `*`. |

### 7. Serviços externos necessários

* **MongoDB:** necessário para qualquer operação com dados, incluindo login.
* **OpenAI:** necessária apenas para `POST /ai/transcribe` (Whisper, arquivos de até **25 MB**) e `POST /ai/summarize` (GPT).

### 8. Chave OpenAI durante o desenvolvimento

* No perfil `dev`, `OPENAI_API_KEY` pode ficar vazia: a aplicação inicia normalmente e apenas os endpoints `/ai/**` retornam erro.
* Cada chamada a esses endpoints é cobrada na sua conta OpenAI.
* Use uma chave pessoal, informe-a apenas como variável de ambiente e nunca a escreva em arquivos do repositório.

### 9. Primeiro acesso

1. Cadastre-se (público): `POST /auth/register` com `{"name", "email", "password", "role"}`; `role` deve ser `TEACHER` ou `STUDENT` e só é definido no cadastro. A senha deve ter de 8 a 72 caracteres.
2. Faça login: `POST /auth/login` com `{"email", "password"}`; a resposta contém o `token`.
3. Envie o token nas demais requisições: `Authorization: Bearer <token>`.
4. `GET /user/me` retorna os dados do usuário autenticado, incluindo o `id` usado em `PATCH /user/update/{id}` e `DELETE /user/delete/{id}` (cada usuário só altera ou exclui a própria conta).

> ℹ️ Alterar o próprio e-mail invalida o token atual (o token identifica o usuário pelo e-mail): faça login novamente com o novo e-mail.

### 10. Formato das respostas de erro

Todos os erros da API seguem o mesmo formato:

```json
{
  "status": 404,
  "error": "Not Found",
  "message": "Class not found.",
  "path": "/class/abc123"
}
```

Erros de validação (`400`) incluem também `fieldErrors`:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed.",
  "path": "/auth/register",
  "fieldErrors": { "email": "Invalid email.", "role": "Role is required." }
}
```

| Status | Significado |
|---|---|
| `400` | Dados inválidos ou JSON malformado |
| `401` | Token ausente, inválido ou expirado; ou credenciais de login inválidas |
| `403` | Usuário autenticado sem permissão para a operação |
| `404` | Recurso inexistente **ou** pertencente a outro usuário (as duas situações são indistinguíveis) |
| `409` | Conflito com o estado atual (e-mail em uso, transição de status inválida, exclusão com dependências) |
| `500` | Erro interno (detalhes apenas no log do servidor) |
| `502` | Falha ou timeout na comunicação com a OpenAI |

### 11. Documentação interativa (Swagger / OpenAPI)

A documentação é gerada pelo [springdoc-openapi](https://springdoc.org/v2/) (`org.springdoc:springdoc-openapi-starter-webmvc-ui` 2.10.1, linha 2.x compatível com Spring Boot 3).

| Recurso | Endereço (perfil `dev`) |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html (redireciona para `/swagger-ui/index.html`) |
| Especificação OpenAPI (JSON) | http://localhost:8080/v3/api-docs |

* **Habilitação:** ligada no perfil `dev`; desligada por padrão nos demais perfis, inclusive `prod`. Para controlar explicitamente, defina `API_DOCS_ENABLED=true` ou `false`. Com a documentação desligada, essas rotas não são servidas nem liberadas (respondem 401 sem token).
* **Documentação ≠ acesso:** abrir o Swagger UI e ler a especificação não exige token, mas **executar** uma operação protegida (ícone de cadeado) exige um JWT válido e respeita as mesmas regras de papel e propriedade da API. Somente `POST /auth/register` e `POST /auth/login` são públicos.

**Fluxo no Swagger UI**

1. Abra http://localhost:8080/swagger-ui.html.
2. Em **1. Autenticação → POST /auth/register**, clique em *Try it out* e cadastre um professor:
   ```json
   { "name": "Ana Souza", "email": "ana@escola.edu.br", "password": "senhaSegura123", "role": "TEACHER" }
   ```
   Resposta esperada: **201**, sem senha no corpo.
3. Em **POST /auth/login**, envie `{"email": "ana@escola.edu.br", "password": "senhaSegura123"}` e copie o valor de `token` da resposta.
4. Clique em **Authorize** (topo da página), cole **somente o token** (o Swagger UI adiciona `Bearer`) e confirme. O token fica apenas na aba aberta do navegador; ao recarregar a página, autorize novamente.
5. Teste um endpoint protegido, por exemplo **2. Usuários → GET /user/me** (200 com os seus dados). Sem autorizar, a mesma chamada retorna 401.

**Roteiro de demonstração acadêmica (≈ 10 min)**

1. **Segurança:** sem Authorize, chame `GET /class/` → 401 no formato padrão de erro.
2. **Cadastro e login:** registre um professor e um aluno (`role: STUDENT`); faça login como professor e use Authorize.
3. **Turmas:** obtenha o `id` do aluno em `GET /user/` e crie uma turma em `POST /class/create` com `studentIds: ["<id do aluno>"]`.
4. **Materiais:** crie um material `BASIC` em `POST /material/create` (status `WAITING`) e aprove-o em `POST /material/status/{materialId}/APPROVED`; aprovar de novo retorna 409.
5. **Autorização por papel:** faça login como aluno, use Authorize com o novo token e mostre:
   * `GET /class/{classId}` sem `studentIds`/`materialIds`;
   * `GET /material/{classId}` apenas com materiais aprovados;
   * `POST /class/create` → 403.
6. **Isolamento:** um segundo professor recebe 404 ao consultar a turma do primeiro (como se não existisse).
7. **IA (opcional, consome créditos):** com `OPENAI_API_KEY` configurada, `POST /ai/summarize` cria um material `WAITING` na turma; `POST /ai/transcribe` aceita upload de áudio de até 25 MB. Sem chave, essas operações retornam 502.

### 12. Versionamento do banco com Flyway

**Para que serve.** O [Flyway](https://documentation.red-gate.com/fd/) aplica mudanças de estrutura do banco como **migrações versionadas** (V1, V2, ...), registra no próprio banco quais já foram aplicadas e nunca as reaplica. Toda instalação do Sensei chega ao mesmo estado de forma reproduzível.

**Por que Native Connectors.** O banco do Sensei é MongoDB. Desde o Flyway 12, o MongoDB é suportado apenas pelos *Native Connectors* (sem JDBC), com migrações em JSON executadas pelo driver oficial do MongoDB (o `mongosh` não é necessário).

**Versão.** Flyway **12.0.2** (edição open source): `flyway-core`, `flyway-database-nc-mongodb`, `flyway-nc-scanners`, `flyway-verb-migrate` e `flyway-verb-info`, todos via a propriedade `flyway.version` do `pom.xml`. A 12.0.2 é a última versão com Jackson 2, compatível com o Spring Boot 3.5 sem ajustes. Os verbos e o scanner são obrigatórios: sem eles o Flyway tenta o caminho JDBC e falha.

**Migrações** (`src/main/resources/db/migration`, um comando MongoDB por arquivo):

| Versão | Arquivo | Coleção | Índice |
|---|---|---|---|
| 1 | `V1__users_email_unique_index.json` | `users` | `ux_users_email` — `{email: 1}`, **único** (diferencia maiúsculas/minúsculas) |
| 2 | `V2__classes_teacher_id_index.json` | `classes` | `ix_classes_teacher_id` — `{teacherId: 1}` |
| 3 | `V3__classes_student_ids_index.json` | `classes` | `ix_classes_student_ids` — `{studentIds: 1}` (multikey: indexa cada aluno do array) |
| 4 | `V4__materials_class_id_status_index.json` | `materials` | `ix_materials_class_id_status` — `{classId: 1, status: 1}` |

**Execução na inicialização.** A classe `config/FlywayMongoConfig` cria o Flyway com a mesma `spring.data.mongodb.uri` da aplicação (incluindo usuário, senha e `authSource`) e executa `migrate` durante a inicialização do Spring, **antes** de o servidor web aceitar requisições. As migrações rodam sem transação (em replica set, o MongoDB não permite criar índices em coleções existentes dentro de transações). Se uma migração falhar, a aplicação **não inicia** e a mensagem indica o motivo, sem credenciais. `clean` está desabilitado. Na inicialização, as migrações são copiadas do classpath para um diretório temporário (`sensei-flyway-migrations-*`, removido ao encerrar a aplicação), pois o Native Connector lê os arquivos do sistema de arquivos e não consegue lê-los dentro do JAR executável.

| Propriedade | Padrão | Efeito |
|---|---|---|
| `spring.flyway.enabled` | `false` | Desliga a autoconfiguração JDBC do Spring Boot (não usada com MongoDB). |
| `app.flyway.enabled` (`FLYWAY_ENABLED`) | `true` | Liga/desliga a integração com o MongoDB. Os testes automatizados a desligam. |
| `app.flyway.baseline-on-migrate` (`FLYWAY_BASELINE_ON_MIGRATE`) | `false` | Baseline na versão 0 para banco populado sem histórico (uso único, após diagnóstico). |

Logs esperados: primeira execução `Successfully applied 4 migrations to schema "sensei", now at version v4`; seguintes `Schema "sensei" is up to date. No migration necessary.`

**Verificar no MongoDB Compass** (banco `sensei`):

* Coleção `flyway_schema_history`: um documento por migração com `version`, `description`, `script`, `checksum`, `installed_on`, `execution_time` e `success` (`true` quando aplicada).
* Aba *Indexes* de `users`, `classes` e `materials`: índices `ux_users_email`, `ix_classes_teacher_id`, `ix_classes_student_ids` e `ix_materials_class_id_status`.

**Diagnóstico somente leitura** (Compass → *Aggregations*/*Shell*; nenhuma dessas consultas altera dados):

```javascript
// E-mails duplicados (impedem a V1)
db.users.aggregate([{ $group: { _id: "$email", total: { $sum: 1 } } }, { $match: { total: { $gt: 1 } } }])
// Status de materiais existentes (esperado: WAITING e/ou APPROVED)
db.materials.distinct("status")
// Índices presentes
db.users.getIndexes(); db.classes.getIndexes(); db.materials.getIndexes()
// Histórico do Flyway
db.flyway_schema_history.find({}, { version: 1, script: 1, checksum: 1, success: 1 }).sort({ installed_rank: 1 })
```

**Nova migração.** Crie o próximo número (`V5__descricao_em_snake_case.json`) com **um** comando MongoDB. Nunca edite uma migração já aplicada: o checksum registrado deixaria de conferir e a inicialização falharia em todos os bancos já migrados (o teste `FlywayMigrationFilesTest` também bloqueia essa edição).

**Banco existente sem histórico.** Se o banco já tem dados mas não tem `flyway_schema_history`, a inicialização é recusada (`Found non-empty schema(s) ... but no schema history table`). Procedimento:

1. Faça backup do banco.
2. Execute o diagnóstico acima: corrija manualmente e-mails duplicados, se houver; confira índices com os mesmos nomes da tabela de migrações.
3. Inicie **uma vez** com `FLYWAY_BASELINE_ON_MIGRATE=true`. O baseline é registrado na versão 0, de modo que **nenhuma** migração é pulada: V1–V4 são aplicadas em seguida.
4. Remova a variável (volte a `false`).

Use baseline somente nesse caso (banco populado criado antes do Flyway), nunca para contornar uma falha.

**Migração com falha.** O histórico registra a migração com `success: false` e as inicializações seguintes param em `Validate failed`. Não há correção automática:

1. Leia a mensagem (ex.: `E11000 duplicate key` na V1 indica e-mails repetidos).
2. Corrija a causa manualmente no banco (ex.: resolva os e-mails duplicados).
3. Remova o registro com falha: `db.flyway_schema_history.deleteOne({ version: "1", success: false })` (equivale ao `repair` do Flyway para este caso).
4. Inicie a aplicação novamente.

**Por que o `repair` não é automático:** ele marca o histórico como consistente; executado sem corrigir a causa, esconderia o problema e deixaria o banco sem as garantias da migração (por exemplo, sem o índice único de e-mail).

**Testar sem modificar dados existentes.**

* `./mvnw clean verify` não usa MongoDB: os testes desligam o Flyway (`src/test/resources/config/application.properties`) e simulam os repositories.
* Teste de integração real (`FlywayMongoIntegrationTest`): cria um `mongod` **temporário** em `127.0.0.1`, numa porta livre e com diretório de dados próprio, e o remove ao final. Requer o executável do MongoDB Community Server:
  ```bash
  ./mvnw verify -Dsensei.it.mongod=/caminho/para/mongod      # Windows: -Dsensei.it.mongod=C:\...\mongod.exe
  ```
  Cobre banco vazio, segunda execução, banco populado sem histórico, baseline 0, e-mails duplicados, índices preexistentes, histórico divergente, replica set e autenticação. Nunca conecta ao MongoDB de desenvolvimento.

**Roteiro de demonstração (≈ 5 min)**

1. Mostre os arquivos em `src/main/resources/db/migration` e a configuração em `FlywayMongoConfig`.
2. Com um banco **vazio** (ex.: `MONGODB_URI=mongodb://localhost:27017/sensei_demo`), inicie a aplicação: o log mostra `Successfully applied 4 migrations`.
3. No Compass, abra `flyway_schema_history` (versões 1–4, `success: true`) e os índices das coleções.
4. Reinicie a aplicação: `Schema "sensei_demo" is up to date`.
5. No Swagger, cadastre duas vezes o mesmo e-mail: a segunda resposta é **409** (garantida também pelo índice único).

## 🎯 Objetivo

O Sensei entrega **tempo** e **confiança**. O aluno recebe resumos instantâneos para estudar. O professor recebe propostas de atividades prontas, precisando apenas do seu "sim" para engajar a turma, eliminando horas de trabalho braçal.

---

🌪️ *Professor ninja usa **Sensei***
