# Omni Com

Omni Com (`oc`) is a monorepo of Java libraries, Spring services and a browser client.
It grew out of the old *Omni Spring Library N Service* (OSA + OSFTP) and now also hosts
the Omni Com engine contracts, the googology number library and the chat stack. The
whole collection is licensed under the GNU General Public License v3.0; see
[LICENSE.md](LICENSE.md).

## Modules

| Path | What it is |
|---|---|
| `projects/oc/oc-googology-library` | Googology number library: exact finite and transfinite quantities (`OcGgg*` API), ordinals, Bashicu matrix system and its extensions. |
| `projects/oc/oc-collection-library` | Observable collections (`OccObservableList/Map/Set/Queue/Value`) with decorator implementations, subscription handles and unmodifiable views (factory `Occ`). |
| `projects/oc/oc-engine-api` | The RTS engine contract: pure interfaces (`OcEngineApi*`), quantities typed as `OcGggNaturalNumber`, and the `OcEngineApiLogisticSystem` policy contract (logistics systems are under construction). |
| `projects/oc/oc-engine` | The engine implementation: deterministic single-threaded tick pipeline, the one-shot task family, the inventory/pipe foundation, and the algorithms ported from the pre-rewrite oc-rts-engine (A*, noise terrain, steering, combat, production). |
| `projects/oc/oc-server-api` | The oc-server contract: player/world/entity/command DTOs and DAOs (`OcApi*` prefix). |
| `projects/oc/oc-server` | The game server (2.x): Spring Boot on port 8082 hosting oc-engine — REST bootstrap/chunk/entities/command, WebSocket event bus with dimension interest, MongoDB persistence and FTP chunk-tile blobs, OSA JWT authentication (modeled on osc-server). |
| `projects/osa/osa-api` | OSA contract: user/avatar DTOs and DAO interfaces (`OsaApi*` prefix). |
| `projects/osa/osa-server` | Authorization and user database server: Spring Boot, JWT (Ed25519 + JWKS), MongoDB, mail-verified registration, avatar storage via OSFTP. |
| `projects/osa/osa-client` | OSA client library: `OsaTemplate` over Spring `RestClient` (login/JWT, profile, avatars, search, JWKS). |
| `projects/osc/osc-api` | OSC contract: chat request/resource/social DTOs and DAO interfaces (`OscApi*` prefix). |
| `projects/osc/osc-server` | OSA-companion chat server (2.1a): Spring Boot WebSocket, rooms, files, social requests, OSA-aligned avatars. |
| `projects/osc/osc-client` | OSC client library: `OscTemplate` (all REST endpoints) plus the `OscTemplateEventBus` WebSocket client with reconnect. |
| `projects/oc/oc-plugin-test` | Test game content plugin: the classic content plus extra units and buildings, with a single-process dev launcher (`run` task) hosting OSA, OSC and OC in one JVM. |
| `projects/osftp/osftp-library` | Light-weight FTP client library (`FtpTemplate`), used by OSA and oc-server to store avatars and chunk tiles. |
| `web-client` | Vue 3 + Vite browser client: a plugin-registry shell with the `oc`, `osa` and `osc` plugins (Pinia, vue-router hash mode, vue-i18n, design tokens in `tokens.css`). |

Root package convention: `io.github.sob1234509876.<family>...`; every Java module is a
JPMS module on Java 17. Versioning is `N.Ma` (e.g. `2.1a`).

## Requirements

- JDK 17 (Gradle toolchain; the wrapper is included)
- Node.js + pnpm for `web-client`
- MongoDB for `osa-server` / `osc-server`; an SMTP account for OSA mail
- The quick-start tasks manage Windows console windows (Windows only)

## Quick start

```bash
# Open the servers (and optionally the web client) each in its own console window:
gradlew runOsa            # osa-server only
gradlew runOsaOsc         # osa-server + osc-server
gradlew runOsaOscClient   # osa-server + osc-server + web-client (pnpm run dev)
gradlew runOc             # osa-server + oc-server (the game stack; needs MongoDB + FTP)

# Tests (JUnit 5 everywhere that has tests):
gradlew test
```

For the web client alone: `cd web-client && pnpm install && pnpm dev` (Vite proxies
`/anonymous`, `/public`, `/private`, `/.well-known`, `/osc-api` and `/oc-api` to
`localhost:8080`, the default single-process dev launcher; see `web-client/vite.config.ts`
for the two-process variant).

## Documentation

- [CHANGELOG.md](CHANGELOG.md) — the milestone history (commit subjects stay short; the
  details live here).
- [CODE STYLE.md](<CODE STYLE.md>) — the repo-wide Java and client style rules, including
  the client design tokens (formerly `Client-Style-Spec.md`).
- `documents/` — bilingual design documents (`Human/` for the cardinals, ordinals,
  set theory and the vanilla plugin; `AI/bms/` for the pinned Bashicu matrix reference).
- `documents/Human/Ordinals.md` — the reference that `RelativePath` resolves against.
- [TODO.md](TODO.md) — the open work list for the logistics system currently being built.

## 历史（中文摘要）

本仓库由旧的 *Omni Spring Library N Service*（OSA 授权服务器 + OSFTP FTP 库）发展而来，
2026 年 1 月创建 Omni Com（`oc`）后版本线进入 Alpha 2.x：先有引擎与 API 里程碑和 Googology
库，2026 年 10–11 月完成无头 RTS 引擎、游戏服务器与浏览器客户端，随后进行 Alpha 2.1
Rewrite——把 OSLNS 与 Clients 合并为单一 monorepo，并将浏览器客户端重写为带插件注册表的
Vue 壳。Alpha 2.2 期间把地基逐层立起：可观察集合实现、实现 oc-engine-api 的 oc-engine、
承载引擎的 oc-server（MongoDB + FTP 区块存档、OSA JWT 鉴权）以及 osa/osc/oc 三个
Template 模式客户端库。完整里程碑见 [CHANGELOG.md](CHANGELOG.md)。
