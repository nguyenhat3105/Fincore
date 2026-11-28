# Identity API

FINCORE stores normalized email addresses and BCrypt password hashes. Access tokens are HS256 JWTs containing the user UUID in `sub`, the configured issuer, issue/expiry times and a `roles` claim. The default local lifetime is 15 minutes.

## Register

```http
POST /api/v1/auth/register
Content-Type: application/json

{"email":"customer@example.com","password":"Secure123"}
```

Successful registration returns `201 Created`. Passwords require at least eight characters with uppercase, lowercase and numeric characters. Duplicate email returns `409 Conflict`.

## Login

```http
POST /api/v1/auth/login
Content-Type: application/json

{"email":"customer@example.com","password":"Secure123"}
```

Successful login returns an access token with `tokenType` set to `Bearer` and `expiresIn` expressed in seconds. Invalid credentials return the same generic `401 Unauthorized` response without revealing whether the email exists.

## Current user

```http
GET /api/v1/users/me
Authorization: Bearer <access-token>
```

The response contains the user ID, normalized email, account status and roles. Missing, expired, incorrectly signed or wrong-issuer tokens return `401 Unauthorized`. Customer tokens receive `403 Forbidden` for `/api/v1/admin/**`.

## Configuration

Local defaults are safe only for development. Production requires `FINCORE_JWT_SECRET` and `FINCORE_JWT_ISSUER`; use a random secret of at least 32 bytes from a secret manager. `FINCORE_JWT_ACCESS_TTL` accepts an ISO-8601 duration such as `PT15M`.

Registration and successful login append immutable `USER_REGISTERED` and `USER_LOGIN_SUCCEEDED` records to the audit log.
