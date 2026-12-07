# UniFocus | Gestão de Projetos (v1.0.0)

Aplicativo Android nativo (Kotlin + XML + Room + Retrofit) para planejar e acompanhar projetos acadêmicos, com arquitetura **Single Activity** com **Fragments**, seletores nativos de data/horário, recorrência em múltiplos dias de estudo no calendário do dispositivo e backup na nuvem via API REST (Supabase).

## Arquitetura Single Activity

O aplicativo adota a arquitetura recomendada pelo Android com uma única Activity hospedeira e navegação modular por Fragments:
- **`MainActivity`:** Activity única responsável pelo container de navegação (`mainNavHost`) e orquestração do fluxo de telas através da interface `ProjectNavigator`.
- **`HomeFragment`:** Painel principal com métricas gerais (total, em andamento, concluídos, prazos críticos), barra de progresso reativa ao Room, filtros, listagem de projetos e botão flutuante **Novo projeto** no canto inferior direito com respeito dinâmico aos *insets* de navegação do sistema.
- **`FormFragment`:** Cadastro de projetos com validações, máscaras automáticas de data e horário, pop-ups nativos (`DatePickerDialog` e `TimePickerDialog`) ao tocar nos ícones dos campos, seleção de múltiplos dias da semana para estudo e integração opcional com o calendário.
- **`DetailFragment`:** Visualização detalhada do projeto, cronograma, anotações, status de sincronização na nuvem e atalho para calendário.

## Funcionalidades (v1.0.0)

- **Painel inicial e métricas (`HomeFragment`):** exibe total de projetos, projetos em andamento, concluídos, prazos próximos (até 3 dias) e barra de progresso reativa conectada ao banco local **Room**.
- **Lista e filtros:** alterna entre projetos **Em andamento** e **Concluídos**, com indicadores visuais de prazo (em andamento, prazo próximo, atrasado e finalizado) e alternância rápida entre concluir/reabrir.
- **Cadastro de projetos (`FormFragment`):**
  - Formulário em seções com máscaras automáticas (`dd/MM/yyyy` e `HH:mm`) e pop-ups nativos do Android (`DatePickerDialog` com validação de data mínima na entrega e `TimePickerDialog` 24h) ao tocar no ícone de cada campo.
  - Seleção de **múltiplos dias de estudo** na semana via diálogo de múltipla escolha.
  - Observações e opção para **agendar no calendário ao salvar**.
- **Detalhes e status (`DetailFragment`):** visão completa do cronograma, múltiplos dias de estudo e anotações do projeto, com verificação de status e gatilho de sincronização individual com a nuvem.
- **Agendamento no calendário via Intent nativa (`CalendarIntentHelper`):** abre o aplicativo de calendário do dispositivo (`CalendarContract.Events.CONTENT_URI`) já preenchido com título + disciplina, horários, **observações** e **recorrência semanal (`RRULE`)** para um ou mais dias da semana (`BYDAY=MO,WE,...`) até a data de entrega — sem necessidade de OAuth ou conta vinculada.
- **Backup na nuvem via Web Service REST (`Supabase` + Retrofit + OkHttp):**
  - Arquitetura *offline-first*: salva e atualiza primeiro no Room (`v3`) e sincroniza automaticamente com o endpoint REST `/rest/v1/projects` (`GET`, `POST`, `PATCH`, `DELETE`).
  - Isolamento por **código de sincronização** único gerado por aparelho (`SyncCodeManager`), enviado no cabeçalho `x-sync-code` e validado via **Row Level Security (RLS)** no PostgreSQL.
  - Botão **☁ Nuvem** no topo da tela inicial para consultar status, copiar o código, sincronizar pendências ou **restaurar projetos em outro aparelho**.
  - Status de backup visível na tela de detalhes (`✓ Sincronizado` / `Apenas local`, clicável para reenviar) e logs HTTP na tag `SupabaseApi`.
- **Ergonomia e navegação segura:** botões inferiores (`Novo projeto`, ações do formulário e ações de detalhes) posicionados e compensados dinamicamente via `WindowInsetsCompat` para não interferir com a barra de navegação ou atalhos nativos do Android.

## Segurança (Produção / Google Play Store)

- **Credenciais fora do Git:** `SUPABASE_URL` e `SUPABASE_ANON_KEY` são injetadas em tempo de build via `BuildConfig` a partir de `local.properties` (ignorado pelo Git; modelo em `local.properties.example`) ou variáveis de ambiente no CI/CD.
- **Armazenamento criptografado:** o código de sincronização é salvo criptografado em repouso via **Android Keystore (AES-256-GCM)** em `SecureStorage`, com bloqueio de extração via Auto Backup / ADB (`allowBackup="false"`, `backup_rules.xml` e `data_extraction_rules.xml`).
- **Rede e privacidade:** `network_security_config.xml` bloqueia HTTP em texto claro e aceita apenas CAs do sistema; `OkHttpClient` exige `ConnectionSpec.MODERN_TLS`; logs HTTP e detalhes técnicos de erro ficam desativados em builds `release`; cópia do código marca o `ClipData` como dado sensível (`EXTRA_IS_SENSITIVE`).
- **Validação anti-injeção e R8:** validação estrita por Regex de `sync_code` (80 bits de entropia em novos códigos) e `remoteId` (UUID) antes de compor filtros PostgREST, limites de tamanho nos campos (`ProjectFieldLimits`), R8 ativado em `release` com regras dedicadas em `app/src/main/keepRules/rules.keep` e script SQL de endurecimento em `supabase/security_hardening.sql`.

## Como abrir e executar

1. Clone o repositório e abra a pasta `GestaoDeProjetos` no **Android Studio**.
2. Copie as chaves de exemplo de `local.properties.example` para o seu `local.properties` (com `SUPABASE_URL` e `SUPABASE_ANON_KEY` do seu projeto).
3. Aguarde o **Gradle Sync** baixar as dependências (Room, Retrofit, OkHttp, Gson, Material Components).
4. Execute o módulo `app` em um emulador ou aparelho Android.

## Estrutura principal

- `gestaodeprojetos.alunos`: `MainActivity`, `ProjectNavigator`, `HomeFragment`, `FormFragment`, `DetailFragment`.
- `gestaodeprojetos.alunos.calendar`: `CalendarIntentHelper` (mapeamento de datas, horários, observações e `RRULE` semanal com suporte a múltiplos dias para `Intent.ACTION_INSERT`).
- `gestaodeprojetos.alunos.cloud`: `SupabaseConfig`, `SupabaseApiService`, `SupabaseModels`, `SecureStorage`, `SyncCodeManager` e `SupabaseBackupRepository`.
- `gestaodeprojetos.alunos.db` / `model`: entidade `Project`, `ProjectDao` e `AppDatabase` (Room v3).
- `supabase/security_hardening.sql`: script SQL de endurecimento RLS/constraints e roadmap de migração para Supabase Auth (`auth.uid()`).

## Testes e verificação

- Build verificado com `./gradlew app:assembleDebug` e `./gradlew app:assembleRelease` (com R8 habilitado).
- Testes unitários verificados com `./gradlew app:testDebugUnitTest` (`CalendarIntentHelperTest`, `SupabaseMapperTest` e `SecurityHardeningTest`).
