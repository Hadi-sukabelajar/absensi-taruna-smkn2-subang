// Impor akun taruna dari CSV ke Neon.
//   npm run db:import-taruna -- path/ke/taruna.csv
//   npm run db:import-taruna -- path/ke/taruna.csv --dry-run
//
// Format CSV (baris pertama header): nit,nama,kelas
// Password awal acak dibuat per taruna, wajib diganti saat login pertama,
// dan ditulis SEKALI ke berkas password-awal-taruna.csv di folder kerja
// (sudah di-gitignore, izin 600). Password tidak dicetak ke layar/log.
// Setelah dibagikan ke taruna, hapus berkas password awal itu.
// Baris rusak/duplikat dilewati dan dilaporkan ringkasannya.

import { readFile, writeFile } from "node:fs/promises";
import { hashPassword } from "../src/auth.ts";
import { argValue, hasFlag, requireSchoolId, scriptSql } from "./_db.ts";

const csvPath = process.argv.find(
  (arg) => !arg.startsWith("-") && arg.endsWith(".csv"),
);
const dryRun = hasFlag("--dry-run");
const outputPath = argValue("--output") ?? "password-awal-taruna.csv";

if (!csvPath) {
  console.error(
    "Tentukan berkas CSV: npm run db:import-taruna -- taruna.csv\n" +
      "Contoh format: apps/api/scripts/contoh-taruna.csv",
  );
  process.exit(1);
}

/** Parser CSV sederhana: mendukung field berkutip dan koma di dalam kutip. */
export function parseCsv(text: string): string[][] {
  const rows: string[][] = [];
  let row: string[] = [];
  let field = "";
  let inQuotes = false;
  const source = text.replace(/^\uFEFF/, "");
  for (let i = 0; i < source.length; i += 1) {
    const ch = source[i] as string;
    if (inQuotes) {
      if (ch === '"') {
        if (source[i + 1] === '"') {
          field += '"';
          i += 1;
        } else {
          inQuotes = false;
        }
      } else {
        field += ch;
      }
    } else if (ch === '"') {
      inQuotes = true;
    } else if (ch === ",") {
      row.push(field);
      field = "";
    } else if (ch === "\n" || ch === "\r") {
      if (ch === "\r" && source[i + 1] === "\n") i += 1;
      row.push(field);
      field = "";
      if (row.some((cell) => cell.trim() !== "")) rows.push(row);
      row = [];
    } else {
      field += ch;
    }
  }
  row.push(field);
  if (row.some((cell) => cell.trim() !== "")) rows.push(row);
  return rows;
}

function generateInitialPassword(): string {
  const alphabet = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
  const bytes = new Uint8Array(12);
  crypto.getRandomValues(bytes);
  return [...bytes].map((b) => alphabet[b % alphabet.length]).join("");
}

const rows = parseCsv(await readFile(csvPath, "utf8"));
if (rows.length < 2) {
  console.error("CSV kosong atau hanya berisi header.");
  process.exit(1);
}
const header = (rows[0] ?? []).map((cell) => cell.trim().toLowerCase());
const nitIndex = header.indexOf("nit");
const nameIndex = Math.max(header.indexOf("nama"), header.indexOf("name"));
const classIndex = Math.max(header.indexOf("kelas"), header.indexOf("class"));
if (nitIndex < 0 || nameIndex < 0 || classIndex < 0) {
  console.error("Header CSV wajib: nit,nama,kelas");
  process.exit(1);
}

interface Candidate {
  line: number;
  nit: string;
  name: string;
  className: string;
}
const candidates: Candidate[] = [];
const problems: string[] = [];
const seenNit = new Set<string>();

rows.slice(1).forEach((cells, offset) => {
  const line = offset + 2;
  const nit = (cells[nitIndex] ?? "").trim();
  const name = (cells[nameIndex] ?? "").trim();
  const className = (cells[classIndex] ?? "").trim();
  if (!nit || !name || !className) {
    problems.push(`Baris ${line}: nit/nama/kelas tidak lengkap, dilewati.`);
    return;
  }
  if (seenNit.has(nit)) {
    problems.push(`Baris ${line}: NIT ${nit} duplikat di berkas, dilewati.`);
    return;
  }
  seenNit.add(nit);
  candidates.push({ line, nit, name, className });
});

console.log(
  `CSV terbaca: ${candidates.length} taruna valid, ${problems.length} baris bermasalah.`,
);
for (const problem of problems) console.log(`- ${problem}`);

if (dryRun) {
  console.log("Dry-run: tidak ada yang ditulis ke database.");
  process.exit(0);
}
if (candidates.length === 0) {
  console.error("Tidak ada taruna valid untuk diimpor.");
  process.exit(1);
}

const sql = scriptSql();
const schoolId = await requireSchoolId(sql);

const existingRows = await sql(
  "SELECT nit FROM users WHERE school_id = $1",
  [schoolId],
);
const existingNit = new Set(existingRows.map((row) => String(row.nit)));

const classIdByName = new Map<string, string>();
async function ensureClassId(className: string): Promise<string> {
  const cached = classIdByName.get(className);
  if (cached) return cached;
  const inserted = await sql(
    `INSERT INTO classes (school_id, name) VALUES ($1, $2)
     ON CONFLICT (school_id, name) DO UPDATE SET name = EXCLUDED.name
     RETURNING id`,
    [schoolId, className],
  );
  const id = String(inserted[0]?.id);
  classIdByName.set(className, id);
  return id;
}

let created = 0;
let skippedExisting = 0;
const passwordLines: string[] = ["nit,nama,kelas,password_awal"];

for (const candidate of candidates) {
  if (existingNit.has(candidate.nit)) {
    skippedExisting += 1;
    console.log(`- NIT ${candidate.nit} sudah terdaftar, dilewati.`);
    continue;
  }
  const initialPassword = generateInitialPassword();
  const classId = await ensureClassId(candidate.className);
  await sql(
    `INSERT INTO users
       (school_id, nit, name, role, class_id, password_hash, must_change_password)
     VALUES ($1, $2, $3, 'taruna', $4, $5, TRUE)`,
    [
      schoolId,
      candidate.nit,
      candidate.name,
      classId,
      await hashPassword(initialPassword),
    ],
  );
  created += 1;
  const csvCell = (value: string) =>
    /[",\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value;
  passwordLines.push(
    [candidate.nit, candidate.name, candidate.className, initialPassword]
      .map(csvCell)
      .join(","),
  );
}

if (created > 0) {
  await writeFile(outputPath, `${passwordLines.join("\n")}\n`, { mode: 0o600 });
}

console.log(
  `Impor selesai: ${created} akun dibuat, ${skippedExisting} dilewati (sudah ada), ` +
    `${problems.length} baris bermasalah.`,
);
if (created > 0) {
  console.log(
    `Password awal ditulis ke ${outputPath} (izin 600, di-gitignore). ` +
      "Bagikan ke taruna secara langsung, lalu HAPUS berkas itu.",
  );
}
