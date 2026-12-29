# GUPIT — Stack & Agent Guidelines

## Tech Stack

- **Mobile (Android)**: Kotlin (`2.2.10`), Jetpack Compose (BOM `2026.02.01`, Material 3), AGP `9.5.3`, Java 11, `minSdk 26` / `targetSdk 37`, package `com.group5.gupit`.
- **On-Device Vision**: CameraX + Google ML Kit (Face Detection).
- **Backend**: Supabase — Postgres with Row Level Security (RLS), Supabase Auth, and Supabase Edge Functions (Deno / TypeScript).

## Folder Structure

```text
GUPIT/
├── STACK.md                             # Project stack, layout, and token-efficiency rules
├── .agents/agents/                      # Custom Antigravity sub-agents
│   ├── repo-scout.md                    # Read-only fast file/symbol locator (flash)
│   ├── android-mlkit-dev.md             # Android Compose + ML Kit implementer (flash)
│   ├── supabase-backend-dev.md          # Postgres, RLS & Edge Functions implementer (flash)
│   └── security-auditor.md              # On-demand read-only security reviewer (pro)
├── app/
│   ├── build.gradle.kts                 # Android module config & dependencies
│   └── src/
│       ├── main/java/com/group5/gupit/  # Kotlin/Compose app code (MainActivity, ui/theme/, features)
│       ├── main/res/                    # Android resources
│       ├── test/                        # JVM unit tests
│       └── androidTest/                 # Instrumented tests
├── gradle/libs.versions.toml            # Version catalog
└── supabase/                            # (Planned) Postgres migrations/, RLS SQL, and functions/
```

## Agent & Token-Efficiency Rules

1. **Stay compact**: Prefer terse bullet points, `path:line` citations, and minimal diffs over long prose.
2. **Never paste whole files**: Do not dump full file contents in responses or handoffs; quote only the few lines needed to explain a change or finding.
3. **Respect folder boundaries**:
   - Use `repo-scout` first for codebase discovery before reading large files.
   - `android-mlkit-dev` works strictly inside Android/Gradle paths and must not touch `supabase/`.
   - `supabase-backend-dev` works strictly inside `supabase/` and must not read Android UI files under `app/`.
   - `security-auditor` runs only when explicitly requested and remains read-only.
4. **Minimize reads**: Inspect targeted line ranges instead of reading entire files when a symbol or section is already known.
