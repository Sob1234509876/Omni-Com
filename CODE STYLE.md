# Code Style

This document is the single style baseline for the Omni Com monorepo. It covers every
Java module under `projects/` and the browser client under `web-client/`. It absorbs and
replaces the former `Client-Style-Spec.md` (the old client it described was rewritten as
a Vue shell in Alpha 2.1; its design tokens and intent live on here and in
`web-client/src/shared/styles/tokens.css`, whose header cites this section set).

Nothing here is enforced by a formatter — there is no Checkstyle/Spotless/ESLint/Prettier
in this repo. The rules are kept by hand; keep new code indistinguishable from the
existing code.

## 1. Project layout and naming

- Root project `oc`; modules live under `projects/<family>/<module>` (`oc`, `osa`,
  `osc`, `osftp`). The browser client lives in `web-client/`.
- Root package: `io.github.sob1234509876.<family>...`, e.g.
  `io.github.sob1234509876.osa.server.service`. Never use `com.`/`de.` style prefixes.
- JPMS module names are deliberately one family apart from the packages: the OSLNS
  family uses `osl.projects.*` (`module osl.projects.osa.api`), the oc family uses
  `oc.projects.oc.*` (`module oc.projects.oc.googology`). Keep each module in its
  family's convention.
- Every Java module ships a `module-info.java` on Java 17 toolchains.
- Shared API method bundles live in the `common` package as mixin interfaces
  (`OcEngineApiHasRender`, `OcEngineApiHasTarget`, `OcEngineApiLocated<L>`…),
  named by capability; the `ancestor` package stays reserved for the "what is
  it" base contracts (Type/Instance). When a method signature is declared
  identically on two or more interfaces, extract it into a common mixin and have
  the interfaces `extends` it — never re-declare. Two interfaces with the same
  method *name* but different types or semantics are **not** duplicates and stay
  put (orders' read-only `getLocation()` is payload, not position).
- Versions follow `N.Ma` (e.g. `1.0a`, `2.1a`); `group = 'io.github.sob1234509876'`.
- Type names carry their module prefix: `OsaApiUser`, `OscApiMessage`,
  `OsaServerReadService`, `OscServerEventBusService`, `OsftpLibraryPropertyComponent`,
  `OccObservableList`, `OcEngineApiEntity`. New types must follow this. Known legacy
  exceptions (`FtpTemplate`, `FtpPath`, `DaoUserDetailsService`, `EntityType`) stay as
  they are; do not add to the exception list.
- Build decisions (why a plugin is absent, why encoding is forced, why a source set
  exists) are written as long comments inside the build script, not in separate docs.

## 2. Java formatting

- K&R braces; four-space indent (IntelliJ default scheme).
- A single-statement `if` may drop the braces; anything bigger braces up.
- Chained calls break one call per line, indented under the receiver.
- `var` is welcome where the type is obvious from the right-hand side.
- Imports are explicit, one type each — no `import something.*` wildcards
  (two legacy files still wildcard Lombok; do not imitate them).
- One blank line before the class-closing brace (existing repo habit).
- Comments are English and explain why, not what.
- **No javadoc during the current development phase.** The architecture is still
  settling — javadoc on moving APIs is coupling and churn. Write none in new or
  modified code, and strip it when touching a file that carries stale javadoc
  (as done for `common`). Revisit only once designs stabilize, by explicit
  decision.
- oc-family modules force `UTF-8` on compile/javadoc in `build.gradle` (Chinese Windows
  GBK fallback); OSLNS modules rely on the toolchain default — the oc-family block is
  the template if you hit encoding trouble elsewhere.

## 3. Lombok

- Every module that uses Lombok wires it as `compileOnly` + `annotationProcessor`
  (OSLNS versions come from the Spring Boot BOM; pure oc libraries pin
  `org.projectlombok:lombok:1.18.40`).
- The standard Spring-bean set:
  ```java
  @Slf4j @Data @NoArgsConstructor @RequiredArgsConstructor @Service
  public class OsaServerReadService {
      @NonNull private final-able fields injected by the generated constructor
  }
  ```
  Constructor injection only — no field injection, no `@Autowired`, no setters for
  dependencies. Fields carrying dependencies are annotated `@NonNull`.
- Subclasses of Spring classes add `@EqualsAndHashCode(callSuper = true)`.
- Import each Lombok annotation explicitly; never wildcard `import lombok.*`.
- `@SneakyThrows` is tolerated only where a checked exception is genuinely
  impossible-to-handle (existing usages in `FtpTemplate`); prefer wrapping in
  `RuntimeException` (see §5).

## 4. Nullability

- Annotations state facts, not hopes. Mark `@NonNull` only where the code genuinely
  guarantees it (constructor validation, class invariants); mark JetBrains `@Nullable`
  only where a null actually occurs (inactive kind-dispatch fields, absent bodies).
  Primitives, `Optional` returns, enum constants and local variables take no
  annotation — annotating them is noise and gets rejected in review.
- The required side is Lombok `@NonNull` — fields, parameters, return types, even catch
  parameters (`catch (@NonNull IOException e)`), and inside generics:
  `ResponseEntity<@NonNull List<@NonNull OsaApiUser>>`.
- The nullable side is **JetBrains** `org.jetbrains.annotations.Nullable`, standardized
  repo-wide (the osa modules migrated to it via plain `requires`, because a
  `requires static` broke Lombok). Spring's `org.springframework.lang.Nullable` remains
  only where you override a Spring signature that is itself Spring-`Nullable`; do not
  introduce it on new code.
- The `ResponseEntity` body pattern: a returned `ResponseEntity` itself is never null —
  the annotation goes on the **body type argument**. `ResponseEntity<@NonNull T>` when
  every path is `ok(dto)`; `ResponseEntity<@Nullable T>` when a `notFound().build()`
  style path exists; `ResponseEntity<Void>` needs no annotation (`Void` already says
  the body is absent). Never write `@Nullable ResponseEntity<...>`.
- api modules expose `org.jetbrains:annotations` as an `api` dependency so the
  annotations travel to consumers; servers use `compileOnly`.
- **Fields are never `Optional`.** A field is declared as its concrete type and, when
  it can legitimately be absent, annotated `@Nullable` — never wrapped in
  `Optional<T>` (a wrapping field costs an allocation per instance, defeats
  `@Nullable` honesty, and makes Lombok generate `Optional`-returning getters).
  `Optional` is reserved for **possibly-empty business-logic return values**: API
  contract getters, DAO `findById`, and the `Optional.ofNullable(...)` wrapping
  points that produce them.
- `Optional` belongs to API/DAO return types (Spring Data `findById`). Service code
  consumes it with early returns (`isEmpty()` / `isPresent()`), not with `orElse`/
  `map` chains. Collections are returned empty, never `Optional`.

## 5. Spring server conventions

- Package layers per server module: `annotation`, `component`, `configuration`,
  `controller`, `converter`, `dao.ftp` / `dao.mongo`, `entity`, `security`
  (+ `security.filter`), `service`. api modules keep their DTOs and DAO interfaces in
  `api` (+ domain subpackages such as `request`/`resource`/`social`).
- The startable module exposes a composite annotation `@EnableOsaServer` /
  `@EnableOscServer` that `@Import`s its configuration class; `Main` calls
  `SpringApplication.run(Main.class, args)` — always forward `args`.
- Wiring is manual and explicit: `@Configuration` classes declare `@Bean` methods that
  `new` the beans, including the Mongo DAOs (`OsaServerMongoUserDao` hand-implements
  `CrudRepository` on `MongoTemplate`; there is no repository scanning).
- DTOs are Lombok `@Data @NoArgsConstructor @RequiredArgsConstructor` classes (not
  records in the Spring world), with `public static final String X_FIELD` constants for
  every Mongo field the DAO queries.
- Controllers bind simple inputs with `@RequestParam("id")` (the osc convention;
  osa's older `@ModelAttribute("id")` survives but is not the template).
- The HTTP error contract is shared with the client: error text travels in the
  `description` response header next to the status code — never a JSON error body.
- Checked exceptions are wrapped: `throw new RuntimeException(e)`. Filters and the FTP
  stack use wide `catch (@NonNull Throwable t)` with logging.
- Construction logic that cannot live in the generated constructor goes into an
  instance-initializer block (`{ ... }`), as in `OsaServerPropertyComponent`.

## 6. Value types and the oc libraries

- Value types are immutable: `final` fields, private constructors, static factories —
  named `of(...)` (LadderArgument, LadderOrdinal, BmsMatrix, BmsOrdinal). Verb-named
  factories (`inaccessible()`, `veblen()`) exist in the inaccessible package but are
  not the template. Value types therefore never carry `@NoArgsConstructor` — an
  invalid state must be unconstructible; the no-args form is for Spring-side DTO/bean
  classes only (§5).
- Constructors that do nothing but assign fields (including the null checks Lombok
  generates for `@NonNull` fields) are `@RequiredArgsConstructor` with the original
  access level (`PRIVATE`/`PACKAGE`) — every pure-assignment constructor in the oc
  libraries has been swept this way; do not hand-write a new one. Constructors that
  dispatch on a kind, null out inactive fields, or derive values stay hand-written.
- Nullability is honest on value types: fields that are null in inactive kinds are
  genuinely `@Nullable` (LadderOrdinal, LadderArgument, InaccessibleCardinal,
  IndexLevel), and their accessors say so; everything guaranteed by the constructors
  is `@NonNull` — which is exactly what makes the Lombok-generated null checks real
  validation instead of decoration.
- Accessors are bare nouns (`matrix()`, `value()`, `rank()`, `notation()`), **not**
  `getXxx()`. This is published API — oc-engine-api compiles against it. Do not rename
  accessors to please Lombok; if you use `@Getter`, pair it with
  `@Accessors(fluent = true)` so the names stay.
- Pure data carriers are records (`LadderComparison`, `NonRecursiveExpansion`,
  `Result`). Records and Lombok `@Data` classes are both legal: records for inert
  data in the oc libraries, `@Data` classes for Spring-side DTOs.
- `equals`/`hashCode` that dispatch on a `Kind` first stay hand-written (Natural,
  LadderOrdinal, InaccessibleCardinal). Lombok `@EqualsAndHashCode` is allowed only
  where equality is a plain per-field comparison over the active fields — verify each
  class before converting.
- `toString` is designed output (arrow notation, LaTeX, matrix text) — never Lombok's
  field dump on these classes.
- Operations that cannot decide answer honestly: comparisons return
  `ComparisonResult` (including `PROBABLE_*` leans and `UNKNOWN`) and inverse
  operations return `Optional`, both under explicit budgets. No silent guessing.
- Volatile memoisation fields (`comparisonValue`, cached repository root) must remain
  `volatile` and keep the comment justifying their thread-safety.

## 7. Tests

- The framework is **JUnit 5 (Jupiter)** — the Spring Boot default — everywhere. No
  JUnit 4, no TestNG, no custom check frameworks in new code.
- Spring modules: `testImplementation 'org.springframework.boot:spring-boot-starter-test'`,
  `testRuntimeOnly 'org.junit.platform:junit-platform-launcher'`, and
  ```groovy
  test { useJUnitPlatform() }
  ```
- Pure oc libraries (no Spring BOM): pin the Boot-aligned
  `testImplementation platform('org.junit:junit-bom:5.12.2')` +
  `testImplementation 'org.junit.jupiter:junit-jupiter'` + the launcher, same
  `useJUnitPlatform()`.
- Test classes are named `XxxTest`; one test class per domain, one `@Test` per
  behaviour group. Long section titles may be Chinese and belong in `@DisplayName` /
  comments (the ported oc-googology checks keep this habit).
- Assertions come from `org.junit.jupiter.api.Assertions` (or `AssertJ`, which the
  starter brings along) — never hand-rolled counters.
- Tools are not tests: REPLs (`calc`), benchmarks (`workbench`) and random audits
  (`randomaudit`) stay `main`-based behind JavaExec tasks, outside the test suite.
- `gradlew test` must stay green; a section that cannot run on CI must say so in the
  build script.

## 8. Client (`web-client`) — Vue shell

This section is the successor of `Client-Style-Spec.md`: the tokens and interaction
feel it codified are kept, their defects (§7 there) are now rules instead of warnings.

### 8.1 Stack and tooling

- Vue 3 `<script setup lang="ts">` only — no Options API, no class components.
- TypeScript `strict` plus `noUncheckedIndexedAccess`, `exactOptionalPropertyTypes`,
  `verbatimModuleSyntax`; target ES2022; bundler resolution. `vue-tsc --noEmit && vite
  build` is the quality gate.
- Pinia (Options-style `defineStore`, installed **before** the router), vue-router in
  **hash mode**, vue-i18n with `legacy: false`, browser-language detection
  (zh* → zh-CN, else en-US; fallback en-US).
- pnpm only (`package-lock.json` is ignored on purpose). Runtime dependencies stay
  minimal (vue, pinia, vue-i18n, vue-router) — no UI kit, no axios.
- Formatting by hand: 2-space indent, double quotes, semicolons, trailing commas on
  multiline, `===` (compare emptiness as `=== ""`, not falsy). No `var`, no
  `console.*`, no `as any`, no `@ts-ignore`, no non-null `!` assertions; `let` only
  for real reassignment.

### 8.2 Naming

- SFC files PascalCase; pages end in `Page.vue`; shared primitives are prefixed `Ui*`
  (UiButton, UiCard, UiDialog, UiInput); panels are named by role (ChatPanel,
  MembersPanel).
- TS files lowercase, kebab-case when multi-word (`event-bus.ts`, `pending-requests.ts`);
  fixed nouns for the standard files (`client.ts`, `endpoints.ts`, `types.ts`,
  `errors.ts`, `locales.ts`, `session.ts`, `index.ts`).
- Variables/functions camelCase, `function` declarations with **explicit return
  types**; module constants UPPER_SNAKE_CASE (`RECONNECT_DELAY_MS`, `JWT_KEY`).
- Types/interfaces PascalCase; discriminated unions are `type` aliases (`ToastKind`,
  `WsStatus`).
- CSS classes kebab-case with component prefix (`ui-card-title`, `nav-item`,
  `toast-error`).
- i18n keys are three-part `<plugin>.<section>.<key>` (`osa.nav.login`,
  `shell.dialog.confirm`); every key needs both en-US and zh-CN entries.
- localStorage keys are namespaced strings: `"osa.jwt"`, `"osa.base-url"`,
  `"osc.base-url"`. Pinia store ids match: `"osa-session"`, `"osc-session"`.
- Routes are lowercase kebab under the plugin prefix (`/osa/login`, `/osc/requests`).

### 8.3 Design tokens

- All colors and spacing live in `src/shared/styles/tokens.css` as `--oc-*` CSS
  variables — the single source of truth. No inline styles from script, no color
  literals in scoped styles (new tokens extend `tokens.css`, nothing else).
- Base palette (dark, the only theme): page `#101010`, surface `#202020` (plus raised
  `#242424`/`#2a2a2a`), border `#303030`, text `#e0e0e0` (dim variant), accent
  `#6060ff` (soft variant); semantic toasts: error dark-red family, warning yellow
  family, info grey family.
- Spacing rhythm: 16px (`--oc-space-sm`) and 32px (`--oc-space-md`); corner radius 16px.
- Typeface: JetBrains Mono (Medium), with `monospace` fallback; `input` inherits the
  font. Type scale: 11 (badge) / 13 (caption, label) / 14 (link) / 16 (body) / 17
  (card title) px.

### 8.4 Layout skeleton

- `App.vue` renders the two-column shell: sidebar (`max(160px, 10%)`) + content area
  (`1fr`), body `margin: 0; overflow: hidden`.
- Page content sits in a card centered both ways; cards are fixed 480px wide with
  `max-width: calc(100vw - 64px)` — the old per-page width table is retired.
- `.page-area` is `display: flex; overflow: auto` and centers its child through
  `.page-area > * { margin: auto }`, not through `place-items: center`: centering
  alignment overflows a taller-than-viewport page symmetrically, and the overflow above
  the scroll origin can never be scrolled to (the long profile bio). A page root that
  carries its own `margin` overrides the auto centering and must set `margin: auto`
  itself (see the hint paragraphs in `MePage` / `UserProfilePage`).

### 8.5 Interaction rules

- Hover dims with `filter: brightness(75%)`; add a 0.15s ease transition for state
  changes.
- Interactive elements are real `<button>`/`<RouterLink>`/`<label>` — never
  `div.button`; visible `:focus-visible` accent ring; explicit `disabled` styling.
- Toasts slide in top-right, auto-dismiss after 3 seconds, are removed by id, carry a
  semantic kind (error/warning/default) and `role="status"`; rendering is centralized
  in `ToastHost`.
- Destructive actions (account deletion, logout of unsaved state) confirm through
  `UiDialog` first.
- Dark is the only theme; no `prefers-color-scheme` switch (intentional).
- Never render server data through `innerHTML` — template interpolation only.

### 8.6 Component conventions

- SFC block order: `<script setup>`, `<template>`, `<style scoped>`.
- Props: `defineProps<{...}>()` type syntax with a short comment per prop; no
  `withDefaults` — optional props fall back inline (`props.size ?? 64`).
- Emits: tuple type syntax `defineEmits<{ send: [text: string] }>()`; two-way state
  uses `defineModel` (UiInput, UiDialog).
- A list row's data interface is exported next to the component that renders it
  (`import ContactSide, { type ContactItem } from ...`).
- Async actions: a `busy` ref wrapped in `try`/`catch`/`finally`; fire-and-forget
  promises get `.catch(showError)`; successful mutations navigate with
  `await router.replace(...)`.
- Comments are Chinese, explain contracts (headers, Spring binding quirks, protocol
  shapes); large files use `/* ---------- section ---------- */` dividers.

### 8.7 Plugin registry

- A client feature is a plugin in `src/registry/plugins.ts` implementing
  `ClientPlugin` (`src/registry/types.ts`): `id`, `name`, `home`, `routes`,
  optional `nav` items (`labelKey`, `path`, `visible()`, optional `badge()`) and
  optional `setup(router)`.
- `visible`/`badge` are closures reading the store at render time (that keeps
  reactivity); `setup` runs after pinia is installed and before mount — put router
  guards and request-layer dependency injection there
  (`configureBaseUrlAccessor(() => useSessionStore().baseUrl)`).
- The shell flattens `plugins.flatMap(p => p.routes)` into the hash router, redirects
  `/` to `plugins[0]?.home`, and renders `SidebarNav` purely from the registry.
- Page components load lazily (`() => import("./pages/XxxPage.vue")`); protected
  routes set `meta: { requiresAuth: true }`.
- Plugin internals follow the layered layout:
  `api/client.ts` (fetch wrapper + `ApiError` + base-url injection) →
  `api/endpoints.ts` (`as const` endpoint map, the only place paths live) →
  `api/types.ts` (server DTOs, annotated against the Java field names) →
  `api/auth.ts`/`osc.ts` (one thin function per endpoint) → `stores/session.ts` →
  `errors.ts` (status → localized toast) → `locales.ts` → `components/` + `pages/`.
- Each plugin owns its request layer; `osa/api/client.ts` and `osc/api/client.ts`
  being similar on purpose (plugins stay self-contained). Extract shared code only
  into `src/shared/`, and only when both plugins need the exact same contract.
- Dev proxies (`vite.config.ts`) mirror the server contract: OSA prefixes
  `/anonymous`, `/public`, `/private`, `/.well-known` → `:8080`; OSC `/osc-api`
  (stripped) → `:8081` with `ws: true`.

## 9. Commits and documentation

- Commit subjects stay short (≤ 72 characters). Version markers follow
  `(Version) (Update/Sync/Final)`, e.g. `Alpha 2.1 Sync`. Everything worth remembering
  goes into `CHANGELOG.md`, not into the subject line.
- Repo documentation (README, CHANGELOG, CODE STYLE, module READMEs) is English by
  default with an optional Chinese summary section; keep the pair in sync.
