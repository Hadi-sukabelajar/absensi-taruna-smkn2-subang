// Titik masuk Cloudflare Workers.
//
// Mode ditentukan environment (lihat env.ts):
// - DATABASE_URL + konfigurasi B2 lengkap + AUTH_SECRET kuat
//   -> produksi Neon + Backblaze B2 (selfie).
// - Tanpa konfigurasi produksi sama sekali -> demo in-memory lokal
//   dengan peringatan di /health (hanya untuk wrangler dev).
// - APP_ENV=production tetapi konfigurasi kurang, atau konfigurasi
//   setengah jadi -> gagal keras 500 CONFIG_ERROR, tidak jatuh ke demo.
//
// Secret dipasang lewat `wrangler secret put DATABASE_URL`,
// `AUTH_SECRET`, `B2_KEY_ID`, dan `B2_APPLICATION_KEY`;
// jangan tulis secret di kode/wrangler.toml.

import { createApp } from "./app.ts";
import { ConfigError, DEMO_AUTH_SECRET, resolveMode, type WorkerEnv } from "./env.ts";
import { NeonStore, createNeonSql } from "./neon-store.ts";
import { B2PhotoStore } from "./b2-photo-store.ts";
import { runPhotoRetention } from "./retention.ts";
import { runMarkAlpha, yesterdayInSchoolTimezone } from "./statistics.ts";
import { InMemoryPhotoStore, createDemoStore } from "./store.ts";
import type { PhotoStore, Store } from "./types.ts";

interface Runtime {
  handler: (request: Request) => Promise<Response>;
  store: Store;
  photoStore: PhotoStore;
  mode: "production" | "demo";
  retentionDaysOverride: number | null;
}

let runtimePromise: Promise<Runtime> | null = null;

function getRuntime(env: WorkerEnv): Promise<Runtime> {
  if (!runtimePromise) {
    runtimePromise = (async (): Promise<Runtime> => {
      const resolved = resolveMode(env); // melempar ConfigError bila kurang
      if (resolved.mode === "production") {
        const store = new NeonStore(createNeonSql(resolved.databaseUrl));
        const photoStore = new B2PhotoStore(resolved.b2);
        return {
          handler: createApp({
            store,
            photoStore,
            authSecret: resolved.authSecret,
            demoMode: false,
            corsOrigins: resolved.corsOrigins,
            retentionDaysOverride: resolved.retentionDaysOverride,
          }),
          store,
          photoStore,
          mode: "production",
          retentionDaysOverride: resolved.retentionDaysOverride,
        };
      }
      console.warn(
        "API berjalan MODE DEMO in-memory (belum ada DATABASE_URL/B2/AUTH_SECRET). " +
          "Jangan dipakai untuk taruna asli.",
      );
      const lat = env.DEMO_SCHOOL_LATITUDE ? Number(env.DEMO_SCHOOL_LATITUDE) : null;
      const lng = env.DEMO_SCHOOL_LONGITUDE ? Number(env.DEMO_SCHOOL_LONGITUDE) : null;
      const store = await createDemoStore({
        schoolLatitude: lat !== null && Number.isFinite(lat) ? lat : null,
        schoolLongitude: lng !== null && Number.isFinite(lng) ? lng : null,
      });
      const photoStore = new InMemoryPhotoStore();
      return {
        handler: createApp({
          store,
          photoStore,
          authSecret: DEMO_AUTH_SECRET,
          demoMode: true,
          corsOrigins: resolved.corsOrigins,
        }),
        store,
        photoStore,
        mode: "demo",
        retentionDaysOverride: null,
      };
    })();
    // Kegagalan konfigurasi tidak di-cache: setelah secret dipasang dan
    // Worker di-deploy ulang, permintaan berikutnya mencoba lagi.
    runtimePromise.catch(() => {
      runtimePromise = null;
    });
  }
  return runtimePromise;
}

function configErrorResponse(err: unknown): Response {
  const problems = err instanceof ConfigError ? err.problems : [String(err)];
  console.error("Konfigurasi API belum lengkap:", problems.join("; "));
  return new Response(
    JSON.stringify({
      error: {
        code: "CONFIG_ERROR",
        message:
          "Konfigurasi produksi API belum lengkap. Periksa secret DATABASE_URL, " +
          "AUTH_SECRET, konfigurasi B2, dan DASHBOARD_ORIGIN. API sengaja tidak " +
          "berjalan dalam mode demo.",
        problems,
      },
    }),
    { status: 500, headers: { "content-type": "application/json; charset=utf-8" } },
  );
}

export default {
  async fetch(request: Request, env: WorkerEnv): Promise<Response> {
    try {
      const runtime = await getRuntime(env);
      return await runtime.handler(request);
    } catch (err) {
      if (err instanceof ConfigError) return configErrorResponse(err);
      console.error(err);
      return new Response(
        JSON.stringify({
          error: { code: "INTERNAL", message: "Terjadi kesalahan di server." },
        }),
        { status: 500, headers: { "content-type": "application/json; charset=utf-8" } },
      );
    }
  },

  /**
   * Cron harian (wrangler.toml):
   * - "0 10 * * *" (17.00 WIB, setelah jam pulang 15.30): tandai alfa
   *   hari ini untuk taruna yang tidak absen masuk.
   * - "0 19 * * *" (02.00 WIB): retensi selfie + susulan alfa kemarin
   *   (idempoten, menutup bila cron sore terlewat; pola referensi yang
   *   menandai alfa dini hari untuk hari sebelumnya).
   * Cron tak dikenal menjalankan keduanya agar tidak ada yang terlewat.
   */
  async scheduled(
    event: { cron?: string },
    env: WorkerEnv,
    ctx: { waitUntil(promise: Promise<unknown>): void },
  ): Promise<void> {
    ctx.waitUntil(
      (async () => {
        const runtime = await getRuntime(env);
        if (runtime.mode !== "production") {
          console.warn("Cron dilewati: API masih mode demo.");
          return;
        }
        const settings = await runtime.store.getSettings();
        const cron = event?.cron ?? "";
        if (cron === "0 10 * * *" || cron === "") {
          const result = await runMarkAlpha({
            store: runtime.store,
            settings,
            now: new Date(),
          });
          console.log("Penandaan alfa hari ini selesai:", JSON.stringify(result));
        }
        if (cron === "0 19 * * *" || cron === "") {
          const retention = await runPhotoRetention({
            store: runtime.store,
            photoStore: runtime.photoStore,
            retentionDays:
              runtime.retentionDaysOverride ?? settings.selfieRetentionDays,
          });
          console.log("Retensi selfie selesai:", JSON.stringify(retention));
          const now = new Date();
          const alpha = await runMarkAlpha({
            store: runtime.store,
            settings,
            date: yesterdayInSchoolTimezone(now, settings.timezone),
            now,
          });
          console.log("Penandaan alfa susulan kemarin selesai:", JSON.stringify(alpha));
        }
      })(),
    );
  },
};
