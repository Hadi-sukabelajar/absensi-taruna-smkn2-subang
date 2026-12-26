// Pemilihan mode API dari environment Workers.
//
// - Produksi: DATABASE_URL (Neon) + konfigurasi Backblaze B2 lengkap
//   (B2_BUCKET, B2_KEY_ID, B2_APPLICATION_KEY, dan B2_ENDPOINT atau
//   B2_REGION) + AUTH_SECRET kuat. Dipakai juga bila APP_ENV=production.
//   Selfie disimpan di B2, bukan Cloudflare R2, karena R2 mewajibkan
//   metode pembayaran untuk aktivasi sedangkan B2 gratis tanpa kartu.
// - Demo lokal: tidak ada konfigurasi produksi sama sekali; data
//   in-memory dengan peringatan jelas di /health.
// - Konfigurasi setengah jadi atau APP_ENV=production tetapi kurang:
//   GAGAL KERAS dengan pesan nama variabel yang kurang, tidak pernah
//   diam-diam jatuh ke demo (data taruna tidak boleh hilang ke memori).

import { regionFromB2Endpoint, type B2Config } from "./b2-photo-store.ts";

export interface WorkerEnv {
  APP_ENV?: string;
  DATABASE_URL?: string;
  AUTH_SECRET?: string;
  /** Endpoint S3 B2 dari halaman bucket, mis. s3.us-west-004.backblazeb2.com. */
  B2_ENDPOINT?: string;
  /** Region B2, mis. us-west-004. Alternatif B2_ENDPOINT. */
  B2_REGION?: string;
  /** Nama bucket B2 privat, mis. absensi-taruna-selfie. */
  B2_BUCKET?: string;
  /** keyID Application Key B2 (bukan master key). Secret. */
  B2_KEY_ID?: string;
  /** applicationKey B2. Secret. */
  B2_APPLICATION_KEY?: string;
  /** Origin dashboard Pages yang diizinkan CORS, pisah koma. */
  DASHBOARD_ORIGIN?: string;
  /** Masa simpan selfie (hari); bawaan mengikuti pengaturan sekolah. */
  SELFIE_RETENTION_DAYS?: string;
  DEMO_SCHOOL_LATITUDE?: string;
  DEMO_SCHOOL_LONGITUDE?: string;
}

export const DEMO_AUTH_SECRET = "secret-demo-jangan-dipakai-produksi";

export class ConfigError extends Error {
  readonly problems: string[];
  constructor(problems: string[]) {
    super(`Konfigurasi produksi belum lengkap: ${problems.join("; ")}`);
    this.problems = problems;
  }
}

export type ResolvedMode =
  | {
      mode: "production";
      databaseUrl: string;
      authSecret: string;
      b2: B2Config;
      corsOrigins: string[];
      retentionDaysOverride: number | null;
    }
  | { mode: "demo"; corsOrigins: string[] };

const LOCAL_DASHBOARD_ORIGINS = [
  "http://localhost:5173",
  "http://127.0.0.1:5173",
];

export function parseCorsOrigins(value: string | undefined): string[] {
  if (!value) return [];
  return value
    .split(",")
    .map((origin) => origin.trim().replace(/\/+$/, ""))
    .filter((origin) => /^https?:\/\/[^/]+$/.test(origin));
}

function authSecretProblem(secret: string | undefined): string | null {
  if (!secret) return "AUTH_SECRET belum dipasang (wrangler secret put AUTH_SECRET)";
  if (secret === DEMO_AUTH_SECRET) {
    return "AUTH_SECRET masih secret demo; buat secret acak baru untuk produksi";
  }
  if (secret.length < 32) {
    return "AUTH_SECRET terlalu pendek; pakai minimal 32 karakter acak";
  }
  return null;
}

/** Kumpulkan masalah konfigurasi B2; kembalikan config bila lengkap. */
function resolveB2Config(
  env: WorkerEnv,
  problems: string[],
): B2Config | null {
  const bucket = env.B2_BUCKET?.trim();
  const keyId = env.B2_KEY_ID?.trim();
  const applicationKey = env.B2_APPLICATION_KEY?.trim();
  const endpoint = env.B2_ENDPOINT?.trim();
  const regionInput = env.B2_REGION?.trim().toLowerCase();

  if (!bucket) {
    problems.push(
      "B2_BUCKET belum dipasang (nama bucket B2 privat, mis. absensi-taruna-selfie)",
    );
  } else if (!/^[a-z0-9][a-z0-9-]{4,48}[a-z0-9]$/.test(bucket)) {
    problems.push(
      "B2_BUCKET tidak valid; pakai nama bucket B2 huruf kecil, angka, dan tanda hubung",
    );
  }
  if (!keyId) {
    problems.push("B2_KEY_ID belum dipasang (wrangler secret put B2_KEY_ID)");
  }
  if (!applicationKey) {
    problems.push(
      "B2_APPLICATION_KEY belum dipasang (wrangler secret put B2_APPLICATION_KEY)",
    );
  }

  let region: string | null = null;
  if (endpoint) {
    region = regionFromB2Endpoint(endpoint);
    if (!region) {
      problems.push(
        "B2_ENDPOINT tidak dikenali; pakai endpoint S3 dari halaman bucket B2, " +
          "mis. s3.us-west-004.backblazeb2.com",
      );
    }
  }
  if (regionInput) {
    if (!/^[a-z]{2}-[a-z]+-\d{3}$/.test(regionInput)) {
      problems.push("B2_REGION tidak valid; mis. us-west-004");
    } else if (region && region !== regionInput) {
      problems.push(
        "B2_ENDPOINT dan B2_REGION tidak cocok; region harus sama dengan segmen endpoint",
      );
    } else {
      region = regionInput;
    }
  }
  if (!endpoint && !regionInput) {
    problems.push(
      "B2_ENDPOINT (atau B2_REGION) belum dipasang; salin endpoint S3 dari halaman bucket B2",
    );
  }

  if (!bucket || !keyId || !applicationKey || !region) return null;
  return { region, bucket, keyId, applicationKey };
}

export function resolveMode(env: WorkerEnv): ResolvedMode {
  const isProductionEnv = env.APP_ENV?.trim().toLowerCase() === "production";
  const hasDatabase = Boolean(env.DATABASE_URL?.trim());
  const hasSecret = Boolean(env.AUTH_SECRET?.trim());
  const hasB2 = Boolean(
    env.B2_ENDPOINT?.trim() ||
      env.B2_REGION?.trim() ||
      env.B2_BUCKET?.trim() ||
      env.B2_KEY_ID?.trim() ||
      env.B2_APPLICATION_KEY?.trim(),
  );
  const anyProductionConfig = hasDatabase || hasB2 || hasSecret;

  if (!isProductionEnv && !anyProductionConfig) {
    return { mode: "demo", corsOrigins: LOCAL_DASHBOARD_ORIGINS };
  }

  const problems: string[] = [];
  if (!hasDatabase) {
    problems.push("DATABASE_URL belum dipasang (wrangler secret put DATABASE_URL)");
  }
  const b2 = resolveB2Config(env, problems);
  const secretProblem = authSecretProblem(env.AUTH_SECRET);
  if (secretProblem) problems.push(secretProblem);

  const corsOrigins = parseCorsOrigins(env.DASHBOARD_ORIGIN);
  if (isProductionEnv && corsOrigins.length === 0) {
    problems.push(
      "DASHBOARD_ORIGIN belum diisi origin dashboard Pages (mis. https://absensi-taruna-dashboard.pages.dev)",
    );
  }
  if (problems.length > 0 || !b2) throw new ConfigError(problems);

  const retentionRaw = env.SELFIE_RETENTION_DAYS
    ? Number(env.SELFIE_RETENTION_DAYS)
    : null;
  return {
    mode: "production",
    databaseUrl: env.DATABASE_URL as string,
    authSecret: env.AUTH_SECRET as string,
    b2,
    corsOrigins,
    retentionDaysOverride:
      retentionRaw !== null && Number.isFinite(retentionRaw) ? retentionRaw : null,
  };
}
