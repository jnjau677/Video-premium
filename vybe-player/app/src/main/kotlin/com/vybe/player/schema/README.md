Room exports its schema JSON here (`app/schemas/`) because `exportSchema = true`.

Commit that folder: it is what makes a future migration reviewable instead of guessed.
When bumping `@Database(version = …)`, add a `Migration` in `DatabaseModule` and a
migration test under `app/src/test/kotlin/.../db/`.
