---
name: customer-service
description: Use when changing customer/ creation, self-service fields, public customer search, internal customer snapshots or avatar upload through File Service. Keep identity authority and customer privacy distinct.
---

# Customer — personal data and presentation

Read [architecture](../service-architecture/SKILL.md), [security](../spring-security-jwt/SKILL.md) and [transactions](../transactional-patterns/SKILL.md).

## Start here

Inspect `customer/src/main/java/com/abug/customer/`: domain `Customer`, `CreateCustomerService`, `UpdateMyCustomerService`, `UpdateAvatarService`, query service, `CustomerInternalController`, `CustomerRepository`, `MediaUploadPort` and their adapters/security. Trace Identity provisioning and Chat customer snapshots; neither an internal endpoint nor an existence precheck proves secure/idempotent integration.

## Ownership and privacy

- Identity owns credentials, authorities and canonical account identity. Customer owns display/personal information and avatar reference. Never add password/role mutation to Customer.
- Derive self-service userId from current authenticated actor; explicit admin/internal updates need separate capability checks. Authorize internal customer creation and snapshot lookup in Customer itself.
- One customer per identity userId, enforced in the database. Concurrent provisioning/replayed registration should return the existing compatible customer or a documented conflict, not create duplicates.
- Define which fields are user-editable versus Identity-controlled. Do not let customer email/display changes implicitly change login identity without a verified synchronization contract.
- Public search and Chat snapshots expose an allowlist of presentation fields, not private email, address or internal flags. Bound page size, validate search/sort and decide discovery/privacy policy.

## Provisioning target

If adopting UserRegistered events, use stable event ID, inbox uniqueness and local atomic creation. Account deletion/disable needs an explicit retention/tombstone and eventual-synchronization policy. Until wiring is verified, describe it as proposed, not existing behavior. Minimize PII in event payloads and redact logs.

## Avatar flow

- File Service owns bytes/access classification; Customer stores an opaque file reference or established URL contract. Validate allowed image types/size and ownership, not only filename/MIME.
- Current `UpdateAvatarService` calls remote upload inside a local transaction. Database rollback does not delete uploaded bytes.
- Plan pending upload/finalization or explicit cleanup + periodic orphan reconciliation. Replace avatar only after successful upload; clean the previous object only after customer commit and only if not shared/referenced elsewhere.
- Concurrent avatar changes require version/CAS policy; do not delete the winner's media or leak every losing upload. Keep remote credentials out of persisted references and responses.
- If keeping MultipartFile in current ports for compatibility, document boundary debt; prefer transport-neutral upload metadata/stream interfaces when refactoring that flow.

## Verification

Test other-user mutation, internal caller denial, duplicate/concurrent provisioning, public search PII filtering, missing customer, non-image/type spoofed upload, remote success + customer save failure, concurrent avatar replacement and old-media cleanup failure. Use persistence tests for unique userId/version, local stubs for File calls and end-to-end Identity/Customer/Chat contract tests before claiming provisioning consistency.
