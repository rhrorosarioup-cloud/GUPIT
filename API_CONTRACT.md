# GUPIT — Backend API Contract (Milestone 5A Reference)

Base URL: `https://<project-ref>.supabase.co`

## Required Headers

| Endpoint | `Authorization` | `apikey` | `Content-Type` |
|---|---|---|---|
| `POST /functions/v1/gupit-analyze` | `Bearer <user_access_token>` (enforced in-code) | `<sb_publishable_... \| anon_key>` (recommended for gateway routing) | `application/json` (required) |
| `GET /rest/v1/hairstyles` | `Bearer <user_access_token \| anon_key>` | `<sb_publishable_... \| anon_key>` (required by PostgREST) | — |
| `GET / DELETE /rest/v1/saved_hairstyles` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | — |
| `POST /rest/v1/saved_hairstyles` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | `application/json` |
| `GET / PATCH /rest/v1/profiles` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | `application/json` (for `PATCH`) |
| `GET /rest/v1/ai_usage_logs` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | — |

---

## 1. Analyze Face & Recommend Hairstyles

`POST /functions/v1/gupit-analyze`

### Payload Limits, Auth & Daily Quota Constraints
- **Authentication & Email Verification**: Requires a valid `Authorization: Bearer <user_access_token>` (`401 UNAUTHORIZED` if missing/invalid/expired) with a verified email address (`email_confirmed_at` present, else `403 EMAIL_NOT_VERIFIED`).
- **Daily Per-User AI Scan Quota (Asia/Manila `UTC+08:00`)**:
  - Each verified user is allowed **`5` successful `full_scan` (photo analysis) requests per calendar day in `Asia/Manila` (`UTC+08:00`, resets at `00:00:00+08:00`)**.
  - Failed photo scans (e.g., `422 NO_FACE_DETECTED`, `400 INVALID_IMAGE`, `503 UPSTREAM_UNAVAILABLE`) do **not** consume quota.
  - Fast `profileOverride` re-ranks are logged as `profile_override`, do **not** count toward the 5-scan cap, and remain permitted even when `used_today >= 5`.
- Raw HTTP body: `<= 2,500,000` bytes (`413 PAYLOAD_TOO_LARGE`).
- Two request modes are supported:
  1. **Full photo analysis** (`imageBase64` required): runs Stage 1 vision extraction (`MEDIA_RESOLUTION_HIGH`) → Postgres `hairstyles` filter → Stage 2 ranking.
  2. **Fast profile-override re-rank** (`profileOverride` provided, no image required): skips Stage 1 vision extraction completely and runs only the Postgres `hairstyles` filter → Stage 2 ranking (`GEMINI_RANK_MODEL`, defaulting to `gemini-3.5-flash-lite`), returning the exact same `200 OK` Style Results JSON shape (`analysis.confidence` is `1`).
- Decoded image bytes (photo analysis mode): `> 0` (`400 INVALID_IMAGE` if empty/`0`-byte) and `<= 1,572,864` bytes / 1.5 MiB (`413 PAYLOAD_TOO_LARGE`).
- Supported `mimeType`: `"image/jpeg"` (default), `"image/png"`, `"image/webp"` (magic bytes must match `mimeType`, else `400 INVALID_IMAGE`).
- `imageBase64` (alias `image_base64`): raw base64 or `data:image/(jpeg|png|webp);base64,...` data URI (must match `mimeType` if both are supplied; corrupt/non-image base64 returns `400 INVALID_IMAGE`).
- `preferences.notes`: control, format/bidi, and `<>` characters stripped, trimmed, capped at `160` characters.

### Request JSON (Full Photo Analysis)
```json
{
  "imageBase64": "<base64_or_data_uri>",
  "mimeType": "image/jpeg",
  "preferences": {
    "preferredLength": "short",
    "maintenance": "low",
    "hairTypeOverride": "wavy",
    "notes": "Keep sides clean for office"
  }
}
```

### Request JSON (Fast Profile-Override Re-Rank — No Image Required)
```json
{
  "profileOverride": {
    "face_shape": "square",
    "hair_type": "straight",
    "hair_density": "thick",
    "forehead": "average"
  },
  "preferences": {
    "preferredLength": "short",
    "maintenance": "low",
    "notes": "Keep sides clean for office"
  }
}
```

- `preferences` and all its fields are optional.
- When `profileOverride` is supplied, `imageBase64` / `image_base64` is not required and Stage 1 vision extraction is skipped. All four `profileOverride` fields are required (camelCase aliases `faceShape`, `hairType`, `hairDensity`, `foreheadHeight` are also accepted):
  - `face_shape`: `"oval" | "round" | "square" | "oblong" | "heart" | "diamond" | "triangle"`
  - `hair_type`: `"straight" | "wavy" | "curly" | "coily"`
  - `hair_density`: `"thin" | "medium" | "thick"`
  - `forehead`: `"low" | "average" | "high"`
- Preference enums (applied as soft filters in the Postgres `hairstyles` query with automatic fallback to relaxed/unfiltered tiers if fewer than 3 hairstyles match):
  - `preferredLength`: `"short" | "medium" | "long"` (omit when `"Any"` is selected)
  - `maintenance`: `"low" | "medium" | "high"` (omit when `"Any"` is selected)
  - `hairTypeOverride`: `"straight" | "wavy" | "curly" | "coily"`

### Success Response (`200 OK`)
```json
{
  "analysis": {
    "faceShape": "oval",
    "hairType": "wavy",
    "hairDensity": "medium",
    "foreheadHeight": "average",
    "confidence": 0.91
  },
  "recommendations": [
    {
      "id": "textured-crop",
      "name": "Textured French Crop",
      "local_alias": "French Crop / Textured Bangs",
      "barber_script_tl": "Boss, textured French crop: mid taper o mid fade (#1.5 pababa sa #0.5) sa gilid...",
      "length": "short",
      "maintenance": "low",
      "description": "Point-cut 1.5 to 2 inch top with natural forward texture...",
      "stylingTips": "Work a pea-sized amount of matte clay into towel-dried hair...",
      "image_url": "https://<project-ref>.supabase.co/storage/v1/object/public/hairstyle-blueprints/textured-crop.png",
      "matchScore": 94,
      "whyItFits": "Balances your oval proportions and highlights natural wave texture.",
      "barberNotes": "Ask for a #1.5 to #0.5 mid taper fade with 1.5 inches point-cut on top."
    }
  ],
  "quota": {
    "daily_limit": 5,
    "used_today": 1,
    "remaining": 4,
    "resets_at": "2027-01-02T00:00:00+08:00"
  }
}
```

- `analysis.faceShape`: `"oval" | "round" | "square" | "oblong" | "heart" | "diamond" | "triangle"`
- `analysis.hairType`: `"straight" | "wavy" | "curly" | "coily"`
- `analysis.hairDensity`: `"thin" | "medium" | "thick"`
- `analysis.foreheadHeight`: `"low" | "average" | "high"`
- `analysis.confidence`: number in `[0.0, 1.0]`
- `recommendations`: up to 3 items, hydrated from `public.hairstyles` (including `local_alias: string`, `barber_script_tl: string`, and nullable `image_url: string | null`) with integer `matchScore` in `[0, 100]` for both full photo scans and `profileOverride` re-ranks.
- `quota`: current Asia/Manila (`UTC+08:00`) daily quota summary (`daily_limit`: `5`, `used_today`: integer count of today's successful `full_scan` requests, `remaining`: `max(0, 5 - used_today)`, `resets_at`: next Manila midnight ISO-8601 timestamp `YYYY-MM-DDT00:00:00+08:00`).

### Error Responses
All errors follow:
```json
{
  "error": {
    "code": "NO_FACE_DETECTED",
    "message": "No clear face was detected in the photo. Please retake in good lighting facing the camera.",
    "retryable": false
  }
}
```

| HTTP Status | `error.code` | `retryable` | Cause |
|---|---|---|---|
| `400` | `INVALID_PAYLOAD` | `false` | Missing/invalid `Content-Type`, malformed JSON, mismatched `mimeType`, or invalid field/enum |
| `400` | `INVALID_IMAGE` | `false` | Empty/`0`-byte image, corrupt base64, magic-byte mismatch for `mimeType`, or upstream image rejection |
| `401` | `UNAUTHORIZED` | `false` | Missing, malformed, or expired `Authorization: Bearer <jwt>` |
| `403` | `EMAIL_NOT_VERIFIED` | `false` | Authenticated user's email address is not yet verified (`email_confirmed_at` is null) |
| `405` | `METHOD_NOT_ALLOWED` | `false` | HTTP method is not `POST` (or `OPTIONS` preflight) |
| `413` | `PAYLOAD_TOO_LARGE` | `false` | Raw body `> 2,500,000` bytes or decoded image `> 1,572,864` bytes |
| `422` | `NO_FACE_DETECTED` | `false` | Stage 1 vision extraction returned `faceDetected: false` |
| `429` | `UPSTREAM_RATE_LIMITED` | `true` | Gemini API rate limit (`429`) |
| `503` | `UPSTREAM_UNAVAILABLE` | `true` | Gemini timeout/5xx, malformed upstream response, or catalog unavailable |
| `500` | `INTERNAL_ERROR` | `false` | Unexpected server/configuration failure |

#### Daily Quota Exceeded (`429 DAILY_LIMIT_REACHED`)
When a verified user with `used_today >= 5` attempts a `full_scan` (`imageBase64`) request, `gupit-analyze` returns HTTP `429` immediately (before calling Gemini) with the following dedicated JSON shape:
```json
{
  "error": "DAILY_LIMIT_REACHED",
  "message": "You have reached your daily limit of 5 AI style scans.",
  "quota": {
    "daily_limit": 5,
    "used_today": 5,
    "remaining": 0,
    "resets_at": "2027-01-02T00:00:00+08:00"
  }
}
```

---

## 2. PostgREST: Hairstyle Catalog (`public.hairstyles`)

Public read-only catalog (`SELECT` only for `anon` and `authenticated`; `INSERT`/`UPDATE`/`DELETE` revoked).

- **List / filter catalog**:
  `GET /rest/v1/hairstyles?select=id,name,local_alias,barber_script_tl,face_shapes,hair_types,length,maintenance,description,styling_tips,image_url&order=name.asc`
- **Array containment filters (GIN-indexed)**:
  `GET /rest/v1/hairstyles?face_shapes=cs.{oval}&hair_types=cs.{wavy}`

---

## 3. PostgREST: Saved Hairstyles (`public.saved_hairstyles`)

Strict per-user RLS (`(select auth.uid()) = user_id`). `anon` has no access; `authenticated` has `SELECT`, `INSERT`, and `DELETE` only (`UPDATE` is revoked).

- **List user's saved looks (newest first)**:
  `GET /rest/v1/saved_hairstyles?select=id,user_id,hairstyle_id,barber_notes,created_at,hairstyles(id,name,local_alias,barber_script_tl,length,maintenance,description,styling_tips,image_url)&order=created_at.desc`
- **Save a hairstyle**:
  `POST /rest/v1/saved_hairstyles` with header `Prefer: return=representation` (`barber_notes` must be `<= 2000` characters)
  ```json
  {
    "user_id": "<auth_user_uuid>",
    "hairstyle_id": "textured-crop",
    "barber_notes": "Ask for a #1.5 mid taper fade with point-cut texture on top."
  }
  ```
- **Delete a saved hairstyle**:
  `DELETE /rest/v1/saved_hairstyles?id=eq.<saved_row_uuid>`

---

## 4. PostgREST: User Profiles (`public.profiles`)

1:1 user profile table linked to `auth.users(id)` (`on delete cascade`), auto-provisioned on signup via `on_auth_user_created`.

- **Columns**: `id` (`uuid`, PK), `email` (`text`), `full_name` (`text`), `role` (`'customer' | 'barber_owner' | 'system_admin'`), `created_at` (`timestamptz`), `updated_at` (`timestamptz`).
- **Role Separation & Security**:
  - Signup metadata may only request `'customer'` or `'barber_owner'`; `'system_admin'` is never assignable from client signup or updates.
  - `barber_owner` and `system_admin` have zero overlapping admin/shop permissions.
  - **RLS Summary**: `anon` has zero access. `authenticated` has `SELECT` on their own row (`(select auth.uid()) = id`), `system_admin` has `SELECT` on all rows via `public.is_system_admin()`, and `authenticated` has column-scoped `UPDATE (full_name)` on their own row only (attempts to modify `role`, `id`, or `created_at` are rejected with SQLSTATE `42501`).
- **Read own profile**:
  `GET /rest/v1/profiles?id=eq.<auth_user_uuid>&select=id,email,full_name,role,created_at,updated_at`
- **Update own display name**:
  `PATCH /rest/v1/profiles?id=eq.<auth_user_uuid>`
  ```json
  {
    "full_name": "Juan Dela Cruz"
  }
  ```

---

## 5. PostgREST: AI Usage Logs (`public.ai_usage_logs`)

Tracks per-user AI scan and profile-override invocations for Asia/Manila daily quota enforcement.

- **Columns**: `id` (`uuid`, PK), `user_id` (`uuid`, FK -> `auth.users(id)`), `request_type` (`'full_scan' | 'profile_override'`), `created_at` (`timestamptz`).
- **RLS Summary**: `anon` has zero access. `authenticated` has `SELECT` on their own rows only (`(select auth.uid()) = user_id`). All `INSERT` / `UPDATE` / `DELETE` privileges are revoked from `anon` and `authenticated`; rows are inserted exclusively by `gupit-analyze` using `SUPABASE_SERVICE_ROLE_KEY`.
- **List own usage logs (newest first)**:
  `GET /rest/v1/ai_usage_logs?select=id,request_type,created_at&order=created_at.desc`

---

## 6. Server Environment Variables (Edge Function Secrets)

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `GEMINI_API_KEY` | Yes | — | Google Gemini API key (sent via `x-goog-api-key` header) |
| `GEMINI_PRIMARY_MODEL` | No | `gemini-helium` | Default primary Gemini model tried first across all stages |
| `GEMINI_FALLBACK_MODEL` | No | `gemini-3.5-flash-lite` | Automatic fallback model used on transient errors (429, quota, 5xx, timeout) |
| `GEMINI_VISION_MODEL` | No | `GEMINI_PRIMARY_MODEL` (`gemini-helium`) | Optional Stage 1 vision primary model override |
| `GEMINI_RANK_MODEL` | No | `GEMINI_PRIMARY_MODEL` (`gemini-helium`) in photo mode; `gemini-3.5-flash-lite` in `profileOverride` re-rank mode | Optional Stage 2 ranking primary model override |
| `ALLOWED_ORIGIN` | No | `*` | CORS `Access-Control-Allow-Origin` value |
| `SUPABASE_URL` | Auto (Supabase) | — | Supabase project URL for auth & PostgREST |
| `SUPABASE_ANON_KEY` / `SUPABASE_PUBLISHABLE_KEY` | Auto (Supabase) | — | Public key paired with caller JWT in `supabase.auth.getUser(token)` |
| `SUPABASE_SERVICE_ROLE_KEY` | Auto / Yes (Server-only) | — | Service-role key used exclusively server-side in `gupit-analyze` to query and insert `public.ai_usage_logs` (never exposed to clients) |
