// Jalankan migrasi SQL ke Neon dari DATABASE_URL di environment.
//   npm run db:migrate            (memuat .env di root repo)
//   npm run db:migrate -- --force (jalankan ulang semua berkas)
// Connection string tidak pernah dicetak. Migrasi idempoten dan dicatat
// di tabel schema_migrations agar tidak dijalankan dua kali.

import { readdir, readFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { hasFlag, scriptSql } from "./_db.ts";
import { splitSqlStatements } from "./sql-split.ts";

const migrationsDir = join(dirname(fileURLToPath(import.meta.url)), "..", "migrations");
const force = hasFlag("--force");
const sql = scriptSql();

await sql(
  `CREATE TABLE IF NOT EXISTS schema_migrations (
     name TEXT PRIMARY KEY,
     applied_at TIMESTAMPTZ NOT NULL DEFAULT now()
   )`,
);
const appliedRows = await sql("SELECT name FROM schema_migrations");
const applied = new Set(appliedRows.map((row) => String(row.name)));

const files = (await readdir(migrationsDir))
  .filter((file) => file.endsWith(".sql"))
  .sort();

let ran = 0;
for (const file of files) {
  if (applied.has(file) && !force) {
    console.log(`Lewati ${file} (sudah pernah dijalankan).`);
    continue;
  }
  const content = await readFile(join(migrationsDir, file), "utf8");
  const statements = splitSqlStatements(content);
  console.log(`Jalankan ${file} (${statements.length} pernyataan)...`);
  for (const statement of statements) {
    await sql(statement);
  }
  await sql(
    `INSERT INTO schema_migrations (name) VALUES ($1)
     ON CONFLICT (name) DO UPDATE SET applied_at = now()`,
    [file],
  );
  ran += 1;
}

console.log(
  ran > 0
    ? `Migrasi selesai: ${ran} berkas dijalankan.`
    : "Tidak ada migrasi baru. Database sudah mutakhir.",
);
console.log(
  "Berikutnya: buat admin pertama dengan `npm run db:create-admin`.",
);
