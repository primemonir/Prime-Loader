# Contributing to Prime Loader

Contributions are welcome under the **GNU GPL v3.0** license.

```bash
# 1. Fork & clone
git clone https://github.com/<your-username>/Prime-Loader.git
cd Prime-Loader

# 2. Create a focused branch
git checkout -b feat/your-improvement

# 3. Verify R8 release build before opening a PR
gradle assembleRelease --no-daemon
```

- Follow official Kotlin code style and use `PrimeTheme` + `Modifier.primeClickable`.
- Never commit signing keys (`*.jks`, `*.keystore`, `keystore_base64.txt`).
