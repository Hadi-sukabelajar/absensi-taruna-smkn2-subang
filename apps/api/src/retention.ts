// Retensi selfie: foto lebih tua dari masa simpan dihapus dari B2,
// catatan absensi teks tetap ada (photo_deleted_at ditandai).
//
// Dijalankan handler terjadwal Workers (cron harian) dan dapat dipicu
// manual admin lewat POST /admin/maintenance/photo-retention
// (mendukung dryRun untuk melihat jumlahnya dulu tanpa menghapus).

import type { PhotoStore, Store } from "./types.ts";

export interface RetentionResult {
  retentionDays: number;
  cutoff: string;
  dryRun: boolean;
  candidates: number;
  deleted: number;
  failed: number;
}

export async function runPhotoRetention(options: {
  store: Store;
  photoStore: PhotoStore;
  retentionDays: number;
  now?: Date;
  dryRun?: boolean;
  batchLimit?: number;
}): Promise<RetentionResult> {
  const now = options.now ?? new Date();
  const retentionDays = Math.min(730, Math.max(7, Math.floor(options.retentionDays)));
  const cutoff = new Date(now.getTime() - retentionDays * 24 * 60 * 60 * 1000);
  const expired = await options.store.listExpiredPhotos(
    cutoff.toISOString(),
    options.batchLimit ?? 500,
  );

  let deleted = 0;
  let failed = 0;
  if (!options.dryRun) {
    for (const photo of expired) {
      try {
        // Hapus berkas dulu; hanya tandai terhapus bila B2 berhasil,
        // supaya kegagalan dicoba lagi pada jadwal berikutnya.
        await options.photoStore.delete(photo.photoKey);
        await options.store.markPhotoDeleted(photo.id, now.toISOString());
        deleted += 1;
      } catch (err) {
        failed += 1;
        console.error(`Retensi foto gagal untuk catatan ${photo.id}:`, err);
      }
    }
  }

  return {
    retentionDays,
    cutoff: cutoff.toISOString(),
    dryRun: options.dryRun ?? false,
    candidates: expired.length,
    deleted,
    failed,
  };
}
