# RS256 / JWKS migration

## Contract

- Signing algorithm: RS256 only. HS512 tokens issued before cutover are rejected; users must sign in again.
- Default issuer: `abug.com` (an exact identifier, not an OIDC discovery URL).
- Default audience: `order-system`. This is a shared application audience for this migration, not per-service isolation.
- Required access claims: `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, and string `scope`.
- Identity publishes public keys at `http://localhost:8080/identity/oauth2/jwks`.
- Gateways and resource services fetch/cache JWKS using Nimbus. They do not introspect every request. A new/unknown key can require a JWKS fetch; an unavailable key must fail closed.
- In containers, replace localhost with the reachable Identity service URL. Use HTTPS for JWKS outside a trusted local environment.

## Key provisioning

Generate keys OUTSIDE source control, for example in a protected secrets directory:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out identity.private.pem
openssl pkey -in identity.private.pem -pubout -out identity.public.pem
```

The private key is unencrypted PKCS#8 PEM; the public key is X.509 PEM. Restrict filesystem access to the Identity runtime account. For production use a managed secret mount or adapt signing to KMS; do not put PEM contents in application YAML or commit private keys. Do not regenerate keys on each application restart.

Identity requires these environment variables (locations must be external `file:` URLs):

```text
JWT_PRIVATE_KEY_LOCATION=file:/absolute/path/identity.private.pem
JWT_PUBLIC_KEY_LOCATION=file:/absolute/path/identity.public.pem
JWT_KEY_ID=identity-rsa-2026-01
JWT_ISSUER=abug.com
JWT_AUDIENCE=order-system
```

On Windows use a URL such as `file:/C:/secure/identity.private.pem`. The public and private keys must match and RSA keys must be at least 2048 bits. Receivers do not receive the private key; set their `JWT_JWKS_URI` to Identity's reachable public-key endpoint.

## Deployment order

1. Provision a matching RSA key pair and stable unique key ID for Identity.
2. Configure identical issuer/audience values across Identity, Gateway and resource services (`JWT_ISSUER`, `JWT_AUDIENCE`; the root application uses `JWT_ISSUER_URI` for its issuer). Configure each receiver's `JWT_JWKS_URI`. The root application uses an explicit JWK-set URI, so the issuer identifier does not trigger discovery.
3. Deploy as a coordinated breaking cutover (or drain traffic for the transition). This implementation does not provide a dual HS512/RS256 compatibility window.
4. Restart clients' authentication sessions and obtain new RS256 tokens.
5. Verify JWKS publishes only public material and no private RSA parameters.
6. Verify valid tokens work through Gateway AND directly against each protected service; wrong signature, algorithm, issuer, audience and expired tokens return 401.
7. Warm JWKS caches, temporarily stop Identity, and verify valid tokens signed with cached keys still work. Login/refresh and unknown-key verification still depend on Identity availability.

## Operational limitations

Offline JWT validation does not consult Identity's invalidated-token store. Logout/revocation at Identity does not immediately invalidate an access token at downstream services; it remains usable until expiry (plus allowed clock skew). Use short access-token lifetimes and do not promise immediate global logout.

The existing refresh API is retained for compatibility; this migration does not introduce opaque refresh tokens, token families, client credentials or token exchange. Service-to-service caller identity and user delegation remain separate follow-up work.

The current Identity implementation supports one active key only; overlapping-key rotation is NOT implemented. Identity uses zero clock skew while downstream decoders allow 60 seconds. Before production rotation, add a verification/publication key ring. For rotation, retain old public keys in JWKS until every access token they signed expires plus clock skew. Also account for Identity's refresh acceptance window before removing a verification key. Do not replace the only published key and assume cached receivers will transparently continue to work. Check Identity's available key configuration before enabling live overlapping-key rotation.

Shared audience does not authorize a caller service to use every internal API. Existing public/internal route exceptions require a separate scope/caller-identity audit; this migration alone is not a claim that internal endpoints are secured.
