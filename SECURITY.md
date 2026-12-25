# Security Policy

## Supported Versions

Only the **latest release** built from `master` receives security fixes and updates:

| Version | Supported |
|---------|-----------|
| Latest `master` release | Yes |
| Older releases / custom forks | No |

---

## Reporting a Vulnerability

**Please do NOT open a public GitHub issue for active security vulnerabilities, auth bypasses, exposed secrets, or exploits.**

Instead, please report security issues privately using **GitHub Private Vulnerability Reporting** (Security Advisories):
- [`https://github.com/irulune/recomikku/security/advisories/new`](https://github.com/irulune/recomikku/security/advisories/new)

*(If private vulnerability reporting is not enabled in repository settings, open a minimal issue requesting a private contact method without including exploit details, secrets, or user data.)*

Please include:
- A clear description of the vulnerability and potential impact
- Affected component/file path(s) and app version
- Minimal reproduction steps or proof of concept (never include real user tokens or passwords)
- Any suggested fix, if available

---

## Scope

### In scope
- Recomikku Android app source code (`app/`, `domain/`, `data/`, `core/`, etc.)
- Authentication / session cookie handling (`RecomAccount.kt`, `RecomSync.kt`)
- In-app updater logic and verification
- GitHub Actions workflow security (`.github/workflows/recomikku.yml`)

### Out of scope
- Third-party extensions or external websites accessed via extensions
- Vulnerabilities already known or publicly tracked upstream in Komikku/TachiyomiSY/Mihon (please also report upstream where appropriate)
- Denial-of-service / stress testing against `getrecom.vercel.app`, Supabase, AniList, or GitHub
- Social engineering, phishing, or automated scanner noise without demonstrated impact

---

## Good-Faith Research (Safe Harbor)

We welcome responsible, good-faith security research. Do not access, modify, or exfiltrate other users' data, and do not disrupt production services. Report findings promptly and give reasonable time for a fix before public disclosure.
