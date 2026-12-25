# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository. All project instructions live in `AGENTS.md` so every AI agent shares one source of truth — edit that file, not this one.

@AGENTS.md

## Recomikku quick reminders

- Default branch is **`master`** (no `main` branch). Always work on a feature branch and open a PR; never skip build CI (`.github/workflows/recomikku.yml`).
- All new strings go in `i18n-kmk/src/commonMain/moko-resources/base/strings.xml` (`KMR`) only — never edit non-`base` locale files.
- Never commit API secrets, service-role keys, signing keystores, or user session tokens.
- Keep [`PRIVACY.md`](./PRIVACY.md), [`LEGAL.md`](./LEGAL.md), [`TERMS.md`](./TERMS.md), [`DMCA.md`](./DMCA.md), and [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md) accurate whenever network endpoints, synced fields, permissions, or third-party integrations change.
