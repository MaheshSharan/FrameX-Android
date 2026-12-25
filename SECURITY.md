# Security Policy

## Supported Versions

| Version | Supported |
| --- | --- |
| [Latest release](https://github.com/MaheshSharan/FrameX-Android/releases/latest) | Yes |
| Older releases | No |

## Reporting a Vulnerability

Do **not** open a public GitHub issue for security vulnerabilities.

Report privately through GitHub Security Advisories:
https://github.com/MaheshSharan/FrameX-Android/security/advisories/new

Include:
- Affected FrameX version and Android / ROM version
- Whether you are using Shizuku or root mode
- Minimal reproduction steps and impact
- Proof of concept if applicable (never include real tokens, keys, IMEI, or serial numbers)

## Scope

Security reports relevant to FrameX include:
- Shell command injection or unsanitized package/setting inputs passed through Shizuku or root
- Privilege-boundary bypasses outside the `privilege` layer
- Update download, checksum verification, or installer flaws
- System-state corruption or broken restoration of suspended apps / settings
- Unintended exposure of local session logs, diagnostics, or crash traces
