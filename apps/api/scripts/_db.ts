// Pembantu bersama script pemasangan lokal (migrasi/admin/impor).
// DATABASE_URL dibaca dari environment dan TIDAK PERNAH dicetak.
// Jalankan lewat npm script yang memuat .env, mis. `npm run db:migrate`.

import { neon } from "@neondatabase/serverless";
import type { SqlExecutor } from "../src/neon-store.ts";

export function requireDatabaseUrl(): string {
  const url = process.env.DATABASE_URL?.trim();
  if (!url) {
    console.error(
      "DATABASE_URL belum diisi. Salin .env.example menjadi .env lalu isi " +
        "connection string Neon di sana (file .env sudah di-gitignore). " +
        "Jangan membagikan isi .env ke siapa pun.",
    );
    process.exit(1);
  }
  return url;
}

export function scriptSql(): SqlExecutor {
  const sql = neon(requireDatabaseUrl());
  return async (text, params = []) => {
    const rows = await sql.query(text, params as never[]);
    return rows as Array<Record<string, unknown>>;
  };
}

export async function requireSchoolId(sql: SqlExecutor): Promise<string> {
  const rows = await sql(
    "SELECT id FROM schools WHERE name = $1 ORDER BY created_at LIMIT 1",
    ["SMKN 2 Subang"],
  );
  const id = rows[0]?.id;
  if (!id) {
    console.error(
      'Sekolah "SMKN 2 Subang" belum ada di database. ' +
        "Jalankan migrasi dulu: npm run db:migrate",
    );
    process.exit(1);
  }
  return String(id);
}

export function hasFlag(name: string): boolean {
  return process.argv.includes(name);
}

export function argValue(name: string): string | null {
  const index = process.argv.indexOf(name);
  if (index >= 0 && process.argv[index + 1]) return process.argv[index + 1] as string;
  const prefixed = process.argv.find((arg) => arg.startsWith(`${name}=`));
  return prefixed ? prefixed.slice(name.length + 1) : null;
}
