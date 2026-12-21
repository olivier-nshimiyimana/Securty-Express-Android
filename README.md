# Sécurité Express Patrol (Android)

Officer phone for TTGO panel **call/SMS alerts**. House registration lives on the **web admin** — this app only syncs approved homes and monitors alerts.

## Roles

| Job | Where |
|-----|--------|
| Register / approve homes, stations, CFG SMS | Web (`security-express-admin`) |
| Sync approved homes, arm monitor, panic/tamper alerts | This Android app |

Field SOP + printable checklists (**FR first**, then EN):  
`security-express-admin/docs/sop-terrain.md` and `docs/checklists-imprimables.md`.

## Setup

1. Copy `local.properties.example` values into `local.properties` (next to this README; gitignored):

```properties
OFFICER_API_BASE_URL=https://securityexpress.vercel.app
OFFICER_API_KEY=same-value-as-web-OFFICER_API_KEY
# Optional lab default only — each rugged phone sets its number in the app UI
# OFFICER_PATROL_PHONE=+243...station-primary-or-backup
```

**One APK for all officer phones.** Shared build: API URL + API key.  
On each rugged phone, enter the station **primary/backup** number in the app (saved on that device), then sync.

2. Open the project in Android Studio → Sync Gradle → Run / install the same APK on officer phones.

3. On each phone: enter patrol number → **Save** → **Sync now** → arm monitoring.

## Sync API

```http
GET {OFFICER_API_BASE_URL}/api/officer/homes?phone={OFFICER_PATROL_PHONE}
x-officer-api-key: {OFFICER_API_KEY}
```

Only **APPROVED** homes whose effective patrol P1/P2 matches `phone` are returned. If a household is rerouted to a nearer station, the new station phone picks them up on the next sync. Gate photos are cached on the phone for offline alerts.
