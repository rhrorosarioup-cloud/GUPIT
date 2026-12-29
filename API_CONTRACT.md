# GUPIT — Backend API Contract (Milestone 4 Reference)

Base URL: `https://<project-ref>.supabase.co`

## Required Headers

| Endpoint | `Authorization` | `apikey` | `Content-Type` |
|---|---|---|---|
| `POST /functions/v1/gupit-analyze` | `Bearer <user_access_token>` (enforced in-code) | `<sb_publishable_... \| anon_key>` (recommended for gateway routing) | `application/json` (required) |
| `GET /rest/v1/hairstyles` | `Bearer <user_access_token \| anon_key>` | `<sb_publishable_... \| anon_key>` (required by PostgREST) | — |
| `GET / DELETE /rest/v1/saved_hairstyles` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | — |
| `POST /rest/v1/saved_hairstyles` | `Bearer <user_access_token>` (required) | `<sb_publishable_... \| anon_key>` (required by PostgREST) | `application/json` |

---

## 1. Analyze Face & Recommend Hairstyles

`POST /functions/v1/gupit-analyze`

### Payload Limits & Constraints
- Raw HTTP body: `<= 2,500,000` bytes (`413 PAYLOAD_TOO_LARGE`).
- Decoded image bytes: `> 0` (`400 INVALID_IMAGE` if empty/`0`-byte) and `<= 1,572,864` bytes / 1.5 MiB (`413 PAYLOAD_TOO_LARGE`).
- Supported `mimeType`: `"image/jpeg"` (default), `"image/png"`, `"image/webp"` (magic bytes must match `mimeType`, else `400 INVALID_IMAGE`).
- `imageBase64`: raw base64 or `data:image/(jpeg|png|webp);base64,...` data URI (must match `mimeType` if both are supplied; corrupt/non-image base64 returns `400 INVALID_IMAGE`).
- `preferences.notes`: control, format/bidi, and `<>` characters stripped, trimmed, capped at `160` characters.

### Request JSON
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

- `preferences` and all its fields are optional.
- Enums:
  - `preferredLength`: `"short" | "medium" | "long"`
  - `maintenance`: `"low" | "medium" | "high"`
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
      "length": "short",
      "maintenance": "low",
      "description": "Point-cut 1.5 to 2 inch top with natural forward texture...",
      "stylingTips": "Work a pea-sized amount of matte clay into towel-dried hair...",
      "matchScore": 94,
      "whyItFits": "Balances your oval proportions and highlights natural wave texture.",
      "barberNotes": "Ask for a #1.5 to #0.5 mid taper fade with 1.5 inches point-cut on top."
    }
  ]
}
```

- `analysis.faceShape`: `"oval" | "round" | "square" | "oblong" | "heart" | "diamond" | "triangle"`
- `analysis.hairType`: `"straight" | "wavy" | "curly" | "coily"`
- `analysis.hairDensity`: `"thin" | "medium" | "thick"`
- `analysis.foreheadHeight`: `"low" | "average" | "high"`
- `analysis.confidence`: number in `[0.0, 1.0]`
- `recommendations`: up to 3 items, hydrated from `public.hairstyles` with integer `matchScore` in `[0, 100]`.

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
| `405` | `METHOD_NOT_ALLOWED` | `false` | HTTP method is not `POST` (or `OPTIONS` preflight) |
| `413` | `PAYLOAD_TOO_LARGE` | `false` | Raw body `> 2,500,000` bytes or decoded image `> 1,572,864` bytes |
| `422` | `NO_FACE_DETECTED` | `false` | Stage 1 vision extraction returned `faceDetected: false` |
| `429` | `UPSTREAM_RATE_LIMITED` | `true` | Gemini API rate limit (`429`) |
| `503` | `UPSTREAM_UNAVAILABLE` | `true` | Gemini timeout/5xx, malformed upstream response, or catalog unavailable |
| `500` | `INTERNAL_ERROR` | `false` | Unexpected server/configuration failure |

---

## 2. PostgREST: Hairstyle Catalog (`public.hairstyles`)

Public read-only catalog (`SELECT` only for `anon` and `authenticated`; `INSERT`/`UPDATE`/`DELETE` revoked).

- **List / filter catalog**:
  `GET /rest/v1/hairstyles?select=id,name,face_shapes,hair_types,length,maintenance,description,styling_tips&order=name.asc`
- **Array containment filters (GIN-indexed)**:
  `GET /rest/v1/hairstyles?face_shapes=cs.{oval}&hair_types=cs.{wavy}`

---

## 3. PostgREST: Saved Hairstyles (`public.saved_hairstyles`)

Strict per-user RLS (`(select auth.uid()) = user_id`). `anon` has no access; `authenticated` has `SELECT`, `INSERT`, and `DELETE` only (`UPDATE` is revoked).

- **List user's saved looks (newest first)**:
  `GET /rest/v1/saved_hairstyles?select=id,user_id,hairstyle_id,barber_notes,created_at,hairstyles(id,name,length,maintenance,description,styling_tips)&order=created_at.desc`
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

## 4. Server Environment Variables (Edge Function Secrets)

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `GEMINI_API_KEY` | Yes | — | Google Gemini API key (sent via `x-goog-api-key` header) |
| `GEMINI_VISION_MODEL` | No | `gemini-helium` | Stage 1 vision trait extraction model |
| `GEMINI_RANK_MODEL` | No | `gemini-3.5-flash-lite` | Stage 3 candidate ranking & barber notes model |
| `ALLOWED_ORIGIN` | No | `*` | CORS `Access-Control-Allow-Origin` value |
| `SUPABASE_URL` | Auto (Supabase) | — | Supabase project URL for auth & PostgREST |
| `SUPABASE_ANON_KEY` / `SUPABASE_PUBLISHABLE_KEY` | Auto (Supabase) | — | Public key paired with caller JWT in `supabase.auth.getUser(token)` |
