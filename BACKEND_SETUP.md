# Backend setup

The backend no longer stores credentials in source control. Configure the
variables listed in `.env.example` in your IDE, terminal, container, or hosting
platform before starting the application.

At minimum, local startup requires:

- `DB_PASSWORD`
- `JWT_SECRET`

Features also require their corresponding credentials: mail, Cloudinary,
Gemini, Google OAuth, and VNPay.

`JWT_SECRET` must be Base64 encoded and contain at least 32 random bytes. One
way to generate it in PowerShell is:

```powershell
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[Convert]::ToBase64String($bytes)
```

Run checks from the `hobbystore` directory:

```powershell
mvn test
```

Tests use an isolated in-memory H2 database through the `test` profile. They do
not connect to the local MySQL database.

All credentials that were previously committed must be rotated at the provider
(Gmail, Cloudinary, Gemini, and VNPay). Removing them from the current file does
not invalidate copies in Git history.
