# Opt-in Family Key Sharing
Based on Tometo Music 2.5. No existing recovery backups are shared. No passwords, service-role credentials or API keys are stored in plaintext.

## Setup
1. Apply `tometo_family_key_sharing.sql` to the intended project.
2. Build the Android source in this branch. The existing verified super admin opens Settings > Account > Family Key Sharing and registers their admin device.
3. On another verified user's phone, add their Gemini key as usual, open Family Key Sharing and tap **Share API Key with Admin**. The English consent dialog identifies the recipient and warns of usage charges. No is the default safe outcome; declining does not prevent app use.
4. After **Yes, share my key**, the admin refreshes status and taps **Reveal shared Gemini key**. The full value opens only on the registered Android device; it is never displayed in Supabase SQL. The reveal dialog is secure and expires after 30 seconds.
5. The donor can revoke at any time. Revocation prevents future retrieval, not retention of previously seen values. Rotate provider keys to invalidate an old copy. A changed local key is not shared automatically.

## Design
RSA-3072 OAEP wraps a random AES-256-GCM key; AAD binds donor/recipient IDs. Only the admin Android Keystore has the private key. No key, passphrase or reusable plaintext is recorded by the server. The separate private schema has no table grants for authenticated/anonymous clients, RLS enabled, and a restricted RPC that checks the authenticated UID and current verified admin metadata. The audit table logs share/revoke/reveal metadata, not credentials. Registration is bound to a single admin device; a device replacement requires audited support and fresh user shares, not recovery of old ciphertext.

## Acceptance test (two verified phones, synthetic or throwaway provider key only)
- Confirm ordinary settings and cloud sync still work.
- Before registration confirm sharing is unavailable.
- Register with verified admin. A normal user must not register an admin device or reveal a share.
- Decline consent; confirm no share row is created.
- Consent explicitly; confirm only the encrypted envelope is stored, admin can reveal the dummy key, and audit records the reveal.
- Revoke on donor phone; admin refresh must remove the entry and an attempted stale reveal must fail.
- Replace local key; confirm no automatic sharing. Explicit new consent required.
- Sign out/switch profiles; no revealed text remains. Confirm secure reveal hides after 30 seconds.
- Test on the actual iQOO Android handset and confirm Android Keystore RSA-3072/OAEP compatibility before release.

The security advisor's informational 'RLS enabled, no policy' for the three private tables is intentional: the tables have no direct client read/write access; only the checked RPC may operate on them.
