# Omni Com

Omni Com (`oc`) is a monorepo of Java libraries, Spring services and a browser client.
It grew out of the old *Omni Spring Library N Service* (OSA + OSFTP) and now also hosts
the Omni Com engine contracts, the googology number library and the chat stack. The
whole collection is licensed under the GNU General Public License v3.0; see
[LICENSE.md](LICENSE.md).

## Modules

| Path | What it is |
|---|---|
| `projects/oc/oc-googology` | Googology number library: `Natural` (exact up to 4096 bits, structural towers beyond), ordinals, Bashicu matrix system, the ordinal ladder, cardinal register, inaccessible hierarchy, and a private calculator REPL (`calc` task). |
| `projects/oc/oc-engine-api` | The RTS engine contract: pure interfaces (`OcEngineApi*`), quantities typed as `NaturalNumber`. |
| `projects/oc/oc-collection-library` | Observable collections foundation (`OccObservableList/Map/Set/Queue/Value`). |
| `projects/osa/osa-api` | OSA contract: user/avatar DTOs and DAO interfaces (`OsaApi*` prefix). |
| `projects/osa/osa-server` | Authorization and user database server: Spring Boot, JWT (Ed25519 + JWKS), MongoDB, mail-verified registration, avatar storage via OSFTP. |
| `projects/osc/osc-api` | OSC contract: chat request/resource/social DTOs and DAO interfaces (`OscApi*` prefix). |
| `projects/osc/osc-server` | OSA-companion chat server (2.1a): Spring Boot WebSocket, rooms, files, social requests, OSA-aligned avatars. |
| `projects/osftp/osftp-library` | Light-weight FTP client library (`FtpTemplate`), used by OSA to store user avatars. |
| `web-client` | Vue 3 + Vite browser client: a plugin-registry shell with the `osa` and `osc` plugins (Pinia, vue-router hash mode, vue-i18n, design tokens in `tokens.css`). |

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

# Googology playground:
gradlew :projects:oc:oc-googology:calc

# Tests (JUnit 5 everywhere that has tests):
gradlew test
```

For the web client alone: `cd web-client && pnpm install && pnpm dev` (Vite proxies
`/anonymous`, `/public`, `/private`, `/.well-known` to `localhost:8080` and `/osc-api`
to `localhost:8081`).

## Documentation

- [CHANGELOG.md](CHANGELOG.md) — the milestone history (commit subjects stay short; the
  details live here).
- [CODE STYLE.md](<CODE STYLE.md>) — the repo-wide Java and client style rules, including
  the client design tokens (formerly `Client-Style-Spec.md`).
- `documents/` — bilingual design documents (`Human/` for the cardinals, ordinals and
  the vanilla plugin; `AI/bms/` for the pinned Bashicu matrix reference).
- `documents/Human/Ordinals.md` — the reference that `RelativePath` resolves against.

## 历史（中文摘要）

本仓库由旧的 *Omni Spring Library N Service*（OSA 授权服务器 + OSFTP FTP 库）发展而来，
2026 年 1 月创建 Omni Com（`oc`）后版本线进入 Alpha 2.x：先有引擎与 API 里程碑和 Googology
库，2026 年 10–11 月完成无头 RTS 引擎、游戏服务器与浏览器客户端，随后进行 Alpha 2.1
Rewrite——把 OSLNS 与 Clients 合并为单一 monorepo，并将浏览器客户端重写为带插件注册表的
Vue 壳。完整里程碑见 [CHANGELOG.md](CHANGELOG.md)。
