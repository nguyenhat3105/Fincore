# Staging smoke testing

The smoke test verifies TLS, health, correlation IDs and a complete minimal customer path: register, login, current user, create a VND wallet and list wallets. It creates a uniquely named synthetic account and never prints its password or JWT.

Run from Bash (also used by GitHub Actions):

```bash
bash scripts/smoke-test.sh https://staging.example.com
```

Run from PowerShell:

```powershell
.\scripts\smoke-test.ps1 -BaseUrl https://staging.example.com
```

The target must use a trusted HTTPS certificate. A failure returns a non-zero exit code and blocks the deployment workflow. Synthetic accounts use the reserved `.invalid` domain and may be removed later by an explicit data-retention job; the deployment workflow does not run destructive cleanup.
