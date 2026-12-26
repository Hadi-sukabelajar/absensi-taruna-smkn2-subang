// Buat akun admin pertama di Neon.
//   ADMIN_NIT=admin01 ADMIN_NAME="Nama Admin" ADMIN_PASSWORD='...' \
//     npm run db:create-admin
// atau isi ADMIN_* di .env. Password di-hash dengan fungsi yang sama
// seperti API dan wajib diganti saat login pertama.
// Menolak bila sudah ada admin, kecuali --force (mis. admin kedua).

import { hashPassword } from "../src/auth.ts";
import { hasFlag, requireSchoolId, scriptSql } from "./_db.ts";

const nit = process.env.ADMIN_NIT?.trim() ?? "";
const name = process.env.ADMIN_NAME?.trim() ?? "";
const password = process.env.ADMIN_PASSWORD ?? "";

if (!nit || !name || !password) {
  console.error(
    "Isi ADMIN_NIT, ADMIN_NAME, dan ADMIN_PASSWORD di .env atau environment, " +
      "lalu jalankan lagi. Contoh ada di README bagian panduan pemasangan.",
  );
  process.exit(1);
}
if (password.length < 10) {
  console.error("ADMIN_PASSWORD minimal 10 karakter. Pakai password yang kuat dan unik.");
  process.exit(1);
}

const sql = scriptSql();
const schoolId = await requireSchoolId(sql);

const existingAdmins = await sql(
  "SELECT nit FROM users WHERE school_id = $1 AND role = 'admin'",
  [schoolId],
);
if (existingAdmins.length > 0 && !hasFlag("--force")) {
  console.error(
    `Sudah ada ${existingAdmins.length} admin di database. ` +
      "Script menolak membuat admin baru; tambahkan --force bila memang disengaja.",
  );
  process.exit(1);
}

const existingNit = await sql(
  "SELECT id FROM users WHERE school_id = $1 AND nit = $2",
  [schoolId, nit],
);
if (existingNit.length > 0) {
  console.error(`NIT ${nit} sudah terdaftar. Pilih NIT/username lain.`);
  process.exit(1);
}

await sql(
  `INSERT INTO users
     (school_id, nit, name, role, class_id, password_hash, must_change_password)
   VALUES ($1, $2, $3, 'admin', NULL, $4, TRUE)`,
  [schoolId, nit, name, await hashPassword(password)],
);

console.log(`Admin "${name}" (${nit}) dibuat.`);
console.log(
  "Login pertama lewat dashboard/API akan diminta mengganti password. " +
    "Hapus ADMIN_PASSWORD dari .env setelah ini.",
);
