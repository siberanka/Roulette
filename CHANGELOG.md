# Changelog

All notable changes to the SiberAnka fork are documented here.

## 3.3.1 — 2026-07-21

### Reliability and security

- Fixed held sneak/jump input reopening menus every tick on Minecraft 1.21.2+; leaving a table is now processed once per key press.
- Added one authoritative GUI session per player, server-side slot sealing, leaked-menu-item cleanup and fail-closed handling for drag, collect, hotbar, offhand and unsupported clicks.
- Replaced stale menu revival with fresh sessions and guarded leave operations against duplicate execution.
- Added bounded rotating `plugins/Roulette/error.log` diagnostics with contextual stack traces for plugin warnings, caught failures, scheduler errors and worker-thread failures.
- Fixed empty chip collections and stale chair-transfer state from breaking normal game/menu behavior.

### Compatibility and administration

- Fixed the Minecraft 26.2 entity-type mapping through the supported CraftBukkit conversion path.
- Fixed `/roulette create` vertical placement by anchoring the table at the administrator's feet.
- Restored croupier/editor opening for both entity interaction packet variants and declared `roulette.edit` permissions under `roulette.admin`.

## 3.3.0 — 2026-07-20

### Compatibility

- Added one-JAR support for Minecraft 1.21.x and 26.x using a Java 21 bytecode baseline.
- Added Minecraft 26.1+ reflection mappings and replaced version-sensitive inventory-title packets with the supported Bukkit API.
- Updated PacketEvents, XSeries, GlowingEntities, SQLite, bStats and build tooling.

### Security and stability

- Added server-authoritative GUI, entity reach and game-state validation.
- Added rate limits and transaction locks for command, GUI, join, bet and refund paths.
- Made refunds idempotent and protected economy changes against duplicate requests.
- Moved Bukkit API access back to the server thread and bounded network/database worker queues.
- Hardened external requests with repository validation, HTTPS, timeouts and response-size limits.
- Improved reload/shutdown cleanup for menus, tasks, player state and database work.

### Operations

- Added a GitHub release checker that notifies console and `roulette.update` users (OP by default) without downloading code.
- Added pinned CI, JDK 21/JDK 25 verification, dependency review and CodeQL workflows.
- Added bilingual README and operations wiki; credited SiberAnka as maintainer/author.
