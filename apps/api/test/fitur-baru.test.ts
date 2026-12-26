// Tes fitur pembuatan ulang STEMPERT: statistik, ringkasan dashboard,
// approval izin, kelola akun/kelas, rekap kelas, penandaan alfa,
// pengaturan lokasi, dan pemetaan Neon untuk kolom baru.
// Tanpa jadwal piket (keputusan King: fitur itu tidak dibuat).

import assert from "node:assert/strict";
import { test } from "node:test";
import { createApp } from "../src/app.ts";
import { hashPassword } from "../src/auth.ts";
import {
  NeonStore,
  mapDayStatusRow,
  mapLeaveRow,
  mapSettingsRow,
  mapUserRow,
  type SqlExecutor,
} from "../src/neon-store.ts";
import { InMemoryPhotoStore, InMemoryStore } from "../src/store.ts";
import type { AttendanceStatus, User } from "../src/types.ts";

// Jam server dapat digeser; mulai Jumat 25 Des 2026 06.15 WIB.
let now = new Date("2026-12-24T23:15:00Z");

async function makeApp() {
  now = new Date("2026-12-24T23:15:00Z");
  const passwordHash = await hashPassword("demo1234");
  const base = { passwordHash, mustChangePassword: false, isActive: true };
  const users: User[] = [
    { id: "admin-1", nit: "admin01", name: "Admin", role: "admin", classId: null, className: null, gender: null, ...base },
    { id: "guru-a", nit: "guru01", name: "Guru A", role: "guru", classId: "kelas-a", className: "X RPL 1", gender: null, ...base },
    { id: "guru-b", nit: "guru02", name: "Guru B", role: "guru", classId: "kelas-b", className: "XI RPL 1", gender: null, ...base },
    { id: "taruna-1", nit: "2026001", name: "Taruna Satu", role: "taruna", classId: "kelas-a", className: "X RPL 1", gender: "L", ...base },
    { id: "taruna-2", nit: "2026002", name: "Taruna Dua", role: "taruna", classId: "kelas-a", className: "X RPL 1", gender: "P", ...base },
    { id: "taruna-3", nit: "2026003", name: "Taruna Tiga", role: "taruna", classId: "kelas-b", className: "XI RPL 1", gender: "L", ...base },
  ];
  const store = new InMemoryStore(users, {
    schoolName: "SMKN 2 Subang",
    timezone: "Asia/Jakarta",
    checkInOpensAt: "06:10",
    onTimeUntil: "07:30",
    checkOutOpensAt: "15:30",
    radiusMeters: 150,
    schoolLatitude: -6.548012,
    schoolLongitude: 107.735445,
    suspiciousAccuracyMeters: 50,
    maxAccuracyMeters: 100,
    selfieRetentionDays: 45,
    schoolDays: [1, 2, 3, 4, 5],
  });
  const app = createApp({
    store,
    photoStore: new InMemoryPhotoStore(),
    authSecret: "secret-tes",
    now: () => now,
    demoMode: true,
  });

  async function login(nit: string): Promise<string> {
    const response = await app(
      new Request("http://localhost/auth/login", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ nit, password: "demo1234" }),
      }),
    );
    assert.equal(response.status, 200, `login ${nit}`);
    return ((await response.json()) as { token: string }).token;
  }

  function call(
    token: string,
    path: string,
    init: { method?: string; body?: unknown } = {},
  ): Promise<Response> {
    return app(
      new Request(`http://localhost${path}`, {
        method: init.method ?? "GET",
        headers: {
          authorization: `Bearer ${token}`,
          "content-type": "application/json",
        },
        body: init.body === undefined ? undefined : JSON.stringify(init.body),
      }),
    );
  }

  let recordSeq = 0;
  async function seedCheckIn(
    userId: string,
    date: string,
    status: AttendanceStatus = "tepat_waktu",
  ): Promise<void> {
    recordSeq += 1;
    await store.insertAttendance({
      id: `record-${recordSeq}`,
      userId,
      date,
      type: "masuk",
      recordedAt: `${date}T00:15:00.000Z`,
      latitude: -6.548,
      longitude: 107.7354,
      accuracyMeters: 10,
      distanceMeters: 20,
      photoKey: `selfie/uji/${recordSeq}.jpg`,
      status,
      isSuspicious: status === "perlu_verifikasi",
      suspiciousReasons: [],
      note: null,
    });
  }

  return { app, store, login, call, seedCheckIn };
}

test("settings/location: semua peran login dapat titik absen, tanpa token ditolak", async () => {
  const { app, login, call } = await makeApp();
  const noToken = await app(new Request("http://localhost/settings/location"));
  assert.equal(noToken.status, 401);

  for (const nit of ["2026001", "guru01", "admin01"]) {
    const response = await call(await login(nit), "/settings/location");
    assert.equal(response.status, 200, nit);
    const body = (await response.json()) as Record<string, unknown>;
    assert.equal(body.schoolLatitude, -6.548012);
    assert.equal(body.schoolLongitude, 107.735445);
    assert.equal(body.latitude, -6.548012);
    assert.equal(body.radiusMeters, 150);
    assert.equal(body.checkInOpensAt, "06:10");
    assert.equal(body.onTimeUntil, "07:30");
    assert.equal(body.checkOutOpensAt, "15:30");
    assert.equal(body.timezone, "Asia/Jakarta");
    assert.equal(body.schoolLocationSet, true);
  }
});

test("statistik + riwayat menggabungkan hadir/terlambat/izin/alfa/perlu verifikasi", async () => {
  const { store, login, call, seedCheckIn } = await makeApp();
  await seedCheckIn("taruna-1", "2026-12-21", "tepat_waktu");
  await seedCheckIn("taruna-1", "2026-12-22", "terlambat");
  await seedCheckIn("taruna-1", "2026-12-25", "perlu_verifikasi");
  await store.upsertDayStatus({
    userId: "taruna-1", date: "2026-12-23", status: "izin",
    source: "leave_approval", nowIso: now.toISOString(),
  });
  await store.upsertDayStatus({
    userId: "taruna-1", date: "2026-12-24", status: "alfa",
    source: "mark_alpha", nowIso: now.toISOString(),
  });

  const taruna = await login("2026001");
  const response = await call(
    taruna,
    "/attendance/statistics?from=2026-12-21&to=2026-12-25",
  );
  assert.equal(response.status, 200);
  const stats = (await response.json()) as Record<string, number>;
  assert.equal(stats.hadir, 2); // tepat waktu + perlu verifikasi
  assert.equal(stats.perluVerifikasi, 1);
  assert.equal(stats.terlambat, 1);
  assert.equal(stats.izin, 1);
  assert.equal(stats.sakit, 0);
  assert.equal(stats.alfa, 1);
  assert.equal(stats.total, 5);
  assert.equal(stats.percentage, 60);

  // Taruna tidak boleh melihat statistik taruna lain.
  const other = await call(taruna, "/attendance/statistics?userId=taruna-2");
  assert.equal(other.status, 403);
  // Guru kelas lain ditolak, guru kelasnya boleh.
  const guruB = await login("guru02");
  assert.equal(
    (await call(guruB, "/attendance/statistics?userId=taruna-1")).status,
    403,
  );
  const guruA = await login("guru01");
  assert.equal(
    (await call(guruA, "/attendance/statistics?userId=taruna-1&from=2026-12-21&to=2026-12-25")).status,
    200,
  );
  // Tanggal tidak valid / rentang terbalik ditolak.
  assert.equal(
    (await call(taruna, "/attendance/statistics?from=2026-02-31&to=2026-12-25")).status,
    400,
  );
  assert.equal(
    (await call(taruna, "/attendance/statistics?from=2026-12-25&to=2026-12-21")).status,
    400,
  );

  const history = await call(
    taruna,
    "/attendance/history?from=2026-12-21&to=2026-12-25",
  );
  assert.equal(history.status, 200);
  const historyBody = (await history.json()) as {
    records: unknown[];
    days: Array<{ date: string; status: string }>;
  };
  assert.equal(historyBody.records.length, 3);
  assert.deepEqual(
    historyBody.days.map((d) => `${d.date}:${d.status}`),
    [
      "2026-12-25:perlu_verifikasi",
      "2026-12-24:alfa",
      "2026-12-23:izin",
      "2026-12-22:terlambat",
      "2026-12-21:hadir",
    ],
  );
});

test("dashboard/summary taruna, guru (kelasnya), dan admin", async () => {
  const { store, login, call, seedCheckIn } = await makeApp();
  await seedCheckIn("taruna-1", "2026-12-25", "tepat_waktu");
  await store.insertLeaveRequest({
    id: "izin-1", userId: "taruna-2", date: "2026-12-25", kind: "sakit",
    reason: "Demam", status: "menunggu", createdAt: now.toISOString(),
    reviewedBy: null, reviewedAt: null, reviewNote: null,
  });

  const taruna = await login("2026001");
  const tarunaBody = (await (await call(taruna, "/dashboard/summary")).json()) as {
    role: string;
    today: { checkIn: { status: string } | null; checkOut: unknown; leave: unknown; status: string };
    statistics: { hadir: number; total: number };
  };
  assert.equal(tarunaBody.role, "taruna");
  assert.equal(tarunaBody.today.checkIn?.status, "tepat_waktu");
  assert.equal(tarunaBody.today.checkOut, null);
  assert.equal(tarunaBody.today.leave, null);
  assert.equal(tarunaBody.statistics.hadir, 1);

  const guruA = await login("guru01");
  const guruBody = (await (await call(guruA, "/dashboard/summary")).json()) as Record<string, number>;
  assert.equal(guruBody.totalTaruna, 2);
  assert.equal(guruBody.hadir, 1);
  assert.equal(guruBody.belumAbsen, 1);
  assert.equal(guruBody.pendingLeave, 1);

  const admin = await login("admin01");
  const adminBody = (await (await call(admin, "/dashboard/summary")).json()) as Record<string, number>;
  assert.equal(adminBody.totalTaruna, 3);
  assert.equal(adminBody.hadir, 1);
  assert.equal(adminBody.belumAbsen, 2);
  assert.equal(adminBody.pendingLeave, 1);

  // Guru meminta kelas lain ditolak.
  assert.equal((await call(guruA, "/dashboard/summary?class=XI%20RPL%201")).status, 403);
});

test("approval izin: guru kelas lain ditolak, persetujuan mencatat status harian", async () => {
  const { login, call, seedCheckIn } = await makeApp();
  const taruna2 = await login("2026002");
  const created = await call(taruna2, "/leave-requests", {
    method: "POST",
    body: { date: "2026-12-28", kind: "sakit", reason: "Demam, surat dokter menyusul" },
  });
  assert.equal(created.status, 201);
  const leaveId = ((await created.json()) as { leaveRequest: { id: string } }).leaveRequest.id;

  // Guru tidak dapat mengajukan izin.
  const guruA = await login("guru01");
  assert.equal(
    (await call(guruA, "/leave-requests", {
      method: "POST",
      body: { date: "2026-12-28", kind: "izin", reason: "Urusan keluarga" },
    })).status,
    403,
  );

  // Daftar guru A hanya kelasnya; pengajuan taruna-3 tidak terlihat.
  const taruna3 = await login("2026003");
  await call(taruna3, "/leave-requests", {
    method: "POST",
    body: { date: "2026-12-28", kind: "izin", reason: "Urusan keluarga" },
  });
  const listA = (await (await call(guruA, "/admin/leave-requests?status=menunggu")).json()) as {
    leaveRequests: Array<{ id: string; userName: string; nit: string; className: string }>;
  };
  assert.equal(listA.leaveRequests.length, 1);
  assert.equal(listA.leaveRequests[0]?.userName, "Taruna Dua");
  assert.equal(listA.leaveRequests[0]?.nit, "2026002");
  assert.equal(listA.leaveRequests[0]?.className, "X RPL 1");
  assert.equal((await call(guruA, "/admin/leave-requests?status=aneh")).status, 400);

  // Guru kelas lain tidak boleh menyetujui.
  const guruB = await login("guru02");
  assert.equal(
    (await call(guruB, `/admin/leave-requests/${leaveId}`, {
      method: "PATCH", body: { status: "disetujui" },
    })).status,
    403,
  );

  const approved = await call(guruA, `/admin/leave-requests/${leaveId}`, {
    method: "PATCH",
    body: { status: "disetujui", note: "Semoga lekas sembuh" },
  });
  assert.equal(approved.status, 200);
  const approvedBody = (await approved.json()) as {
    leaveRequest: { status: string; reviewedBy: string; reviewNote: string };
    dayStatus: { status: string } | null;
  };
  assert.equal(approvedBody.leaveRequest.status, "disetujui");
  assert.equal(approvedBody.leaveRequest.reviewedBy, "guru-a");
  assert.equal(approvedBody.leaveRequest.reviewNote, "Semoga lekas sembuh");
  assert.equal(approvedBody.dayStatus?.status, "sakit");

  // Sudah diproses tidak dapat diproses lagi.
  assert.equal(
    (await call(guruA, `/admin/leave-requests/${leaveId}`, {
      method: "PATCH", body: { status: "ditolak" },
    })).status,
    409,
  );

  // Statistik + riwayat taruna-2 membaca sakit.
  const stats = (await (await call(
    taruna2,
    "/attendance/statistics?from=2026-12-28&to=2026-12-28",
  )).json()) as Record<string, number>;
  assert.equal(stats.sakit, 1);
  assert.equal(stats.total, 1);

  // Persetujuan saat taruna sudah absen masuk: hadir menang, tanpa status harian.
  await seedCheckIn("taruna-1", "2026-12-25", "tepat_waktu");
  const taruna1 = await login("2026001");
  const leaveToday = await call(taruna1, "/leave-requests", {
    method: "POST",
    body: { date: "2026-12-25", kind: "izin", reason: "Pulang lebih awal" },
  });
  const leaveTodayId = ((await leaveToday.json()) as { leaveRequest: { id: string } }).leaveRequest.id;
  const approvedToday = (await (await call(guruA, `/admin/leave-requests/${leaveTodayId}`, {
    method: "PATCH", body: { status: "disetujui" },
  })).json()) as { dayStatus: unknown };
  assert.equal(approvedToday.dayStatus, null);
  const statsToday = (await (await call(
    taruna1,
    "/attendance/statistics?from=2026-12-25&to=2026-12-25",
  )).json()) as Record<string, number>;
  assert.equal(statsToday.hadir, 1);
  assert.equal(statsToday.izin, 0);
});

test("kelola akun: daftar, ubah terbatas guru, gender, nonaktif", async () => {
  const { app, login, call } = await makeApp();
  const admin = await login("admin01");
  const guruA = await login("guru01");

  const all = (await (await call(admin, "/admin/users")).json()) as { users: unknown[] };
  assert.equal(all.users.length, 6);
  const filtered = (await (await call(admin, "/admin/users?role=taruna&class=X%20RPL%201&q=satu")).json()) as {
    users: Array<{ nit: string; gender: string }>;
  };
  assert.equal(filtered.users.length, 1);
  assert.equal(filtered.users[0]?.gender, "L");
  assert.equal((await call(admin, "/admin/users?role=aneh")).status, 400);

  // Guru selalu hanya melihat taruna kelasnya, apa pun parameternya.
  const guruList = (await (await call(guruA, "/admin/users?role=admin")).json()) as {
    users: Array<{ role: string; className: string }>;
  };
  assert.equal(guruList.users.length, 2);
  assert.ok(guruList.users.every((u) => u.role === "taruna" && u.className === "X RPL 1"));

  // Guru mengubah nama taruna kelasnya boleh; memindah kelas/nonaktif tidak.
  const renamed = await call(guruA, "/admin/users/taruna-1", {
    method: "PATCH", body: { name: "Taruna Satu Baru" },
  });
  assert.equal(renamed.status, 200);
  assert.equal(
    (await call(guruA, "/admin/users/taruna-1", {
      method: "PATCH", body: { className: "XI RPL 1" },
    })).status,
    403,
  );
  assert.equal(
    (await call(guruA, "/admin/users/taruna-1", {
      method: "PATCH", body: { isActive: false },
    })).status,
    403,
  );
  assert.equal(
    (await call(guruA, "/admin/users/taruna-3", {
      method: "PATCH", body: { name: "Bukan Kelas Saya" },
    })).status,
    403,
  );
  assert.equal(
    (await call(guruA, "/admin/users/guru-b", {
      method: "PATCH", body: { name: "Guru Lain" },
    })).status,
    403,
  );

  // Admin memindah kelas + gender; validasi gender.
  const moved = (await (await call(admin, "/admin/users/2026001", {
    method: "PATCH", body: { className: "XI RPL 1", gender: "L" },
  })).json()) as { user: { className: string; gender: string } };
  assert.equal(moved.user.className, "XI RPL 1");
  assert.equal(
    (await call(admin, "/admin/users/taruna-1", {
      method: "PATCH", body: { gender: "X" },
    })).status,
    400,
  );
  assert.equal(
    (await call(admin, "/admin/users/admin-1", {
      method: "PATCH", body: { isActive: false },
    })).status,
    400,
  );

  // Buat akun dengan gender; gender tidak valid ditolak.
  const created = await call(admin, "/admin/users", {
    method: "POST",
    body: { nit: "2026010", name: "Taruna Sepuluh", className: "X RPL 1", gender: "P" },
  });
  assert.equal(created.status, 201);
  assert.equal(((await created.json()) as { user: { gender: string } }).user.gender, "P");
  assert.equal(
    (await call(admin, "/admin/users", {
      method: "POST",
      body: { nit: "2026011", name: "Aneh", className: "X RPL 1", gender: "X" },
    })).status,
    400,
  );

  // Wali kelas wajib menempel pada satu kelas (create maupun edit).
  assert.equal(
    (await call(admin, "/admin/users", {
      method: "POST",
      body: { nit: "guru99", name: "Wali Tanpa Kelas", role: "guru" },
    })).status,
    400,
  );
  const wali = await call(admin, "/admin/users", {
    method: "POST",
    body: { nit: "guru99", name: "Wali Kelas Uji", role: "guru", className: "XI RPL A" },
  });
  assert.equal(wali.status, 201);
  assert.equal(
    (await call(admin, "/admin/users/guru99", {
      method: "PATCH", body: { className: null },
    })).status,
    400,
  );

  // Nonaktifkan taruna: login berikutnya ditolak.
  assert.equal(
    (await call(admin, "/admin/users/taruna-2", {
      method: "PATCH", body: { isActive: false },
    })).status,
    200,
  );
  const relogin = await app(
    new Request("http://localhost/auth/login", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ nit: "2026002", password: "demo1234" }),
    }),
  );
  assert.equal(relogin.status, 401);
  const check = await call(admin, "/admin/users?role=taruna&q=2026002");
  const inactive = (await check.json()) as { users: Array<{ isActive: boolean }> };
  assert.equal(inactive.users[0]?.isActive, false);
});

test("daftar kelas + rekap kelas dengan otorisasi guru", async () => {
  const { store, login, call, seedCheckIn } = await makeApp();
  await seedCheckIn("taruna-1", "2026-12-21", "tepat_waktu");
  await seedCheckIn("taruna-1", "2026-12-22", "terlambat");
  await store.upsertDayStatus({
    userId: "taruna-2", date: "2026-12-21", status: "alfa",
    source: "mark_alpha", nowIso: now.toISOString(),
  });
  await store.upsertDayStatus({
    userId: "taruna-2", date: "2026-12-22", status: "izin",
    source: "leave_approval", nowIso: now.toISOString(),
  });

  const admin = await login("admin01");
  const classes = (await (await call(admin, "/admin/classes")).json()) as {
    classes: Array<{ name: string; tarunaCount: number }>;
  };
  assert.deepEqual(
    classes.classes.map((c) => `${c.name}:${c.tarunaCount}`),
    ["X RPL 1:2", "XI RPL 1:1"],
  );
  const guruA = await login("guru01");
  const guruClasses = (await (await call(guruA, "/admin/classes")).json()) as {
    classes: Array<{ name: string }>;
  };
  assert.deepEqual(guruClasses.classes.map((c) => c.name), ["X RPL 1"]);

  const report = await call(
    guruA,
    "/admin/reports/class?from=2026-12-21&to=2026-12-22",
  );
  assert.equal(report.status, 200);
  const reportBody = (await report.json()) as {
    className: string;
    rows: Array<Record<string, number | string>>;
    records: Array<{ date: string; status: string; nit: string }>;
    summary: Record<string, number>;
  };
  assert.equal(reportBody.className, "X RPL 1");
  assert.equal(reportBody.rows.length, 2);
  const row1 = reportBody.rows.find((r) => r.nit === "2026001");
  assert.equal(row1?.hadir, 1);
  assert.equal(row1?.terlambat, 1);
  assert.equal(row1?.percentage, 100);
  const row2 = reportBody.rows.find((r) => r.nit === "2026002");
  assert.equal(row2?.alfa, 1);
  assert.equal(row2?.izin, 1);
  assert.equal(reportBody.records.length, 4);
  assert.equal(reportBody.summary.total, 4);

  assert.equal(
    (await call(guruA, "/admin/reports/class?class=XI%20RPL%201")).status,
    403,
  );
  assert.equal((await call(admin, "/admin/reports/class")).status, 400);
  assert.equal(
    (await call(admin, "/admin/reports/class?class=Kelas%20Gaib")).status,
    404,
  );
  const adminReport = await call(admin, "/admin/reports/class?class=XI%20RPL%201");
  assert.equal(adminReport.status, 200);
});

test("mark-alpha: idempoten, izin disetujui dilengkapi, hari nonsekolah dilewati", async () => {
  const { store, login, call, seedCheckIn } = await makeApp();
  // Kamis 24 Des 2026: taruna-1 hadir, taruna-2 izin disetujui (data lama
  // tanpa status harian), taruna-3 tidak ada kabar.
  await seedCheckIn("taruna-1", "2026-12-24", "tepat_waktu");
  await store.insertLeaveRequest({
    id: "izin-lama", userId: "taruna-2", date: "2026-12-24", kind: "izin",
    reason: "Urusan keluarga", status: "disetujui",
    createdAt: now.toISOString(), reviewedBy: "guru-a",
    reviewedAt: now.toISOString(), reviewNote: null,
  });

  const admin = await login("admin01");
  const guruA = await login("guru01");
  assert.equal(
    (await call(guruA, "/admin/maintenance/mark-alpha", {
      method: "POST", body: { date: "2026-12-24" },
    })).status,
    403,
  );

  const dry = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: { date: "2026-12-24", dryRun: true },
  })).json()) as { markAlpha: Record<string, number | boolean> };
  assert.equal(dry.markAlpha.markedAlfa, 1);
  assert.equal(dry.markAlpha.markedIzinSakit, 1);
  assert.equal(dry.markAlpha.skipped, 1);
  assert.equal((await store.listDayStatuses({ date: "2026-12-24" })).length, 0);

  const run = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: { date: "2026-12-24" },
  })).json()) as { markAlpha: Record<string, number> };
  assert.equal(run.markAlpha.markedAlfa, 1);
  assert.equal(run.markAlpha.markedIzinSakit, 1);

  const rerun = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: { date: "2026-12-24" },
  })).json()) as { markAlpha: Record<string, number> };
  assert.equal(rerun.markAlpha.markedAlfa, 0);
  assert.equal(rerun.markAlpha.markedIzinSakit, 0);
  assert.equal(rerun.markAlpha.skipped, 3);
  assert.equal((await store.listDayStatuses({ date: "2026-12-24" })).length, 2);

  // Alfa terbaca di statistik taruna-3.
  const taruna3 = await login("2026003");
  const stats = (await (await call(
    taruna3,
    "/attendance/statistics?from=2026-12-24&to=2026-12-24",
  )).json()) as Record<string, number>;
  assert.equal(stats.alfa, 1);

  // Sabtu 19 Des 2026 bukan hari sekolah bawaan (Senin-Jumat).
  const saturday = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: { date: "2026-12-19" },
  })).json()) as { markAlpha: { skippedReason: string; markedAlfa: number } };
  assert.equal(saturday.markAlpha.skippedReason, "bukan_hari_sekolah");
  assert.equal(saturday.markAlpha.markedAlfa, 0);

  // Tanggal masa depan ditolak; hari ini sebelum jam pulang ditolak.
  assert.equal(
    (await call(admin, "/admin/maintenance/mark-alpha", {
      method: "POST", body: { date: "2026-12-26" },
    })).status,
    400,
  );
  assert.equal(
    (await call(admin, "/admin/maintenance/mark-alpha", {
      method: "POST", body: { date: "2026-12-25" },
    })).status,
    422,
  );

  // Admin dapat mengaktifkan Sabtu lewat schoolDays, lalu alfa Sabtu jalan.
  assert.equal(
    (await call(admin, "/admin/settings", {
      method: "PATCH", body: { schoolDays: [1, 2, 3, 4, 5, 6] },
    })).status,
    200,
  );
  assert.equal(
    (await call(admin, "/admin/settings", {
      method: "PATCH", body: { schoolDays: [8] },
    })).status,
    400,
  );
  const saturdayRun = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: { date: "2026-12-19", dryRun: true },
  })).json()) as { markAlpha: { markedAlfa: number; schoolDay: boolean } };
  assert.equal(saturdayRun.markAlpha.schoolDay, true);
  assert.equal(saturdayRun.markAlpha.markedAlfa, 3);
});

test("alfa hari ini setelah jam pulang; absen masuk sesudahnya menimpa alfa", async () => {
  const { store, login, call } = await makeApp();
  const admin = await login("admin01");
  now = new Date("2026-12-25T09:00:00Z"); // 16.00 WIB, setelah jam pulang
  const run = (await (await call(admin, "/admin/maintenance/mark-alpha", {
    method: "POST", body: {},
  })).json()) as { markAlpha: { date: string; markedAlfa: number } };
  assert.equal(run.markAlpha.date, "2026-12-25");
  assert.equal(run.markAlpha.markedAlfa, 3);

  // Taruna-1 akhirnya absen masuk terlambat: alfa terhapus, tercatat hadir.
  const taruna1 = await login("2026001");
  const checkIn = await call(taruna1, "/attendance/check-in", {
    method: "POST",
    body: {
      latitude: -6.548012,
      longitude: 107.735445,
      accuracyMeters: 10,
      selfie: { contentType: "image/jpeg", sizeBytes: 100_000 },
    },
  });
  assert.equal(checkIn.status, 201);
  assert.equal(
    (await store.listDayStatuses({ userId: "taruna-1", date: "2026-12-25" })).length,
    0,
  );
  const stats = (await (await call(
    taruna1,
    "/attendance/statistics?from=2026-12-25&to=2026-12-25",
  )).json()) as Record<string, number>;
  assert.equal(stats.alfa, 0);
  assert.equal(stats.terlambat, 1);
});

test("pemetaan Neon kolom baru + parameter SQL daftar pengguna/izin/status harian", async () => {
  const user = mapUserRow({
    id: "22222222-2222-4222-8222-222222222222",
    nit: "2026001", name: "Taruna Uji", role: "taruna",
    class_id: "33333333-3333-4333-8333-333333333333",
    class_name: "X RPL 1", gender: "P",
    password_hash: "hash", must_change_password: false, is_active: true,
  });
  assert.equal(user.gender, "P");

  const settings = mapSettingsRow({
    school_name: "SMKN 2 Subang", timezone: "Asia/Jakarta",
    latitude: -6.548012, longitude: 107.735445,
    check_in_opens_at: "06:10:00", on_time_until: "07:30:00",
    check_out_opens_at: "15:30:00", radius_meters: 150,
    suspicious_accuracy_meters: 50, max_accuracy_meters: 100,
    selfie_retention_days: 45, school_days: "{1,2,3,4,5,6}",
  });
  assert.deepEqual(settings.schoolDays, [1, 2, 3, 4, 5, 6]);

  const leave = mapLeaveRow({
    id: "44444444-4444-4444-8444-444444444444",
    user_id: user.id, leave_date: "2026-12-28", kind: "sakit",
    reason: "Demam", status: "disetujui",
    created_at: "2026-12-25T00:00:00.000Z",
    reviewed_by: "55555555-5555-4555-8555-555555555555",
    reviewed_at: "2026-12-25T01:00:00.000Z", review_note: "Lekas sembuh",
    user_name: "Taruna Uji", nit: "2026001",
    class_id: user.classId, class_name: "X RPL 1",
  });
  assert.equal(leave.reviewNote, "Lekas sembuh");
  assert.equal(leave.userName, "Taruna Uji");

  const dayStatus = mapDayStatusRow({
    id: "66666666-6666-4666-8666-666666666666",
    user_id: user.id, attendance_date: "2026-12-24", status: "alfa",
    source: "mark_alpha", leave_request_id: null, note: "Tidak absen",
    created_by: null,
    created_at: "2026-12-24T09:00:00.000Z",
    updated_at: "2026-12-24T09:00:00.000Z",
    user_name: "Taruna Uji", nit: "2026001",
    class_id: user.classId, class_name: "X RPL 1",
  });
  assert.equal(dayStatus.status, "alfa");

  const calls: Array<{ text: string; params: unknown[] }> = [];
  const fakeSql: SqlExecutor = async (text, params = []) => {
    calls.push({ text, params });
    if (text.includes("FROM schools")) {
      return [{ id: "11111111-1111-4111-8111-111111111111" }];
    }
    if (text.includes("INSERT INTO attendance_day_statuses")) {
      return [{ id: dayStatus.id }];
    }
    if (text.includes("FROM attendance_day_statuses")) {
      return [{
        id: dayStatus.id, user_id: user.id, attendance_date: "2026-12-24",
        status: "alfa", source: "mark_alpha", leave_request_id: null,
        note: null, created_by: null,
        created_at: "2026-12-24T09:00:00.000Z",
        updated_at: "2026-12-24T09:00:00.000Z",
        user_name: "Taruna Uji", nit: "2026001",
        class_id: user.classId, class_name: "X RPL 1",
      }];
    }
    return [];
  };
  const store = new NeonStore(fakeSql);
  await store.listUsers({ role: "taruna", q: "satu" });
  const listUsersCall = calls.find((c) => c.text.includes("FROM users u"));
  assert.ok(listUsersCall);
  assert.ok(!listUsersCall.text.includes("satu"));
  assert.ok(listUsersCall.params.includes("%satu%"));

  const saved = await store.upsertDayStatus({
    userId: user.id, date: "2026-12-24", status: "alfa",
    source: "mark_alpha", nowIso: "2026-12-24T09:00:00.000Z",
  });
  assert.equal(saved.status, "alfa");
  const upsertCall = calls.find((c) =>
    c.text.includes("INSERT INTO attendance_day_statuses"),
  );
  assert.ok(upsertCall?.text.includes("ON CONFLICT (user_id, attendance_date)"));
  assert.ok(upsertCall?.params.includes(user.id));
});
