import assert from "node:assert/strict";
import { test } from "node:test";
import { createApp } from "../src/app.ts";
import { InMemoryPhotoStore, createDemoStore } from "../src/store.ts";

// Jam server yang dapat digeser selama tes. Mulai 06.15 WIB 25 Des 2026.
let now = new Date("2026-12-24T23:15:00Z");

async function makeApp() {
  const store = await createDemoStore({ schoolLatitude: 0, schoolLongitude: 0 });
  const photoStore = new InMemoryPhotoStore();
  const app = createApp({
    store,
    photoStore,
    authSecret: "secret-tes",
    now: () => now,
    demoMode: true,
  });
  return { app, store, photoStore };
}

function request(path: string, init: RequestInit = {}): Request {
  return new Request(`http://localhost${path}`, init);
}

async function login(
  app: (r: Request) => Promise<Response>,
  nit: string,
  password = "demo1234",
): Promise<string> {
  const response = await app(
    request("/auth/login", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ nit, password }),
    }),
  );
  assert.equal(response.status, 200);
  const body = (await response.json()) as { token: string };
  return body.token;
}

function authHeaders(token: string): Record<string, string> {
  return { authorization: `Bearer ${token}`, "content-type": "application/json" };
}

const selfie = { contentType: "image/jpeg", sizeBytes: 120_000 };
const atSchool = { latitude: 0.0005, longitude: 0, accuracyMeters: 12, selfie };

test("health check dan login NIT", async () => {
  now = new Date("2026-12-24T23:15:00Z");
  const { app } = await makeApp();

  const health = await app(request("/health"));
  assert.equal(health.status, 200);
  const healthBody = (await health.json()) as { school: string; schoolLocationSet: boolean };
  assert.equal(healthBody.school, "SMKN 2 Subang");
  assert.equal(healthBody.schoolLocationSet, true);

  const wrong = await app(
    request("/auth/login", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ nit: "2026001", password: "salah" }),
    }),
  );
  assert.equal(wrong.status, 401);

  const token = await login(app, "2026001");
  const me = await app(request("/me", { headers: authHeaders(token) }));
  assert.equal(me.status, 200);
  const meBody = (await me.json()) as { user: { role: string; mustChangePassword: boolean } };
  assert.equal(meBody.user.role, "taruna");
  assert.equal(meBody.user.mustChangePassword, true);

  const noToken = await app(request("/me"));
  assert.equal(noToken.status, 401);
});

test("absensi masuk tepat waktu, duplikat ditolak, pulang setelah 15.30", async () => {
  now = new Date("2026-12-24T23:15:00Z"); // 06.15 WIB
  const { app } = await makeApp();
  const token = await login(app, "2026001");

  const checkIn = await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify(atSchool),
    }),
  );
  assert.equal(checkIn.status, 201);
  const checkInBody = (await checkIn.json()) as {
    record: { status: string; date: string; photoKey: string };
  };
  assert.equal(checkInBody.record.status, "tepat_waktu");
  assert.equal(checkInBody.record.date, "2026-12-25");
  // Kunci foto acak tidak tertebak: selfie/<tahun>/<bulan>/<uuid>.jpg
  assert.match(
    checkInBody.record.photoKey,
    /^selfie\/2026\/12\/[0-9a-f-]{36}\.jpg$/,
  );

  const duplicate = await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify(atSchool),
    }),
  );
  assert.equal(duplicate.status, 409);

  const earlyCheckout = await app(
    request("/attendance/check-out", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify(atSchool),
    }),
  );
  assert.equal(earlyCheckout.status, 422);

  now = new Date("2026-12-25T08:35:00Z"); // 15.35 WIB
  const checkOut = await app(
    request("/attendance/check-out", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify(atSchool),
    }),
  );
  assert.equal(checkOut.status, 201);

  const today = await app(request("/attendance/today", { headers: authHeaders(token) }));
  const todayBody = (await today.json()) as { records: unknown[] };
  assert.equal(todayBody.records.length, 2);
});

test("di luar radius dan tanpa selfie ditolak; terlambat tercatat terlambat", async () => {
  now = new Date("2026-12-25T01:00:00Z"); // 08.00 WIB, sudah terlambat
  const { app } = await makeApp();
  const token = await login(app, "2026002");

  const outside = await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify({ latitude: 0.01, longitude: 0, accuracyMeters: 10, selfie }),
    }),
  );
  assert.equal(outside.status, 422);
  const outsideBody = (await outside.json()) as { error: { code: string } };
  assert.equal(outsideBody.error.code, "OUTSIDE_RADIUS");

  const noSelfie = await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify({ latitude: 0, longitude: 0, accuracyMeters: 10 }),
    }),
  );
  assert.equal(noSelfie.status, 400);

  const late = await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify(atSchool),
    }),
  );
  assert.equal(late.status, 201);
  const lateBody = (await late.json()) as { record: { status: string } };
  assert.equal(lateBody.record.status, "terlambat");
});

test("area admin: taruna ditolak, guru melihat, admin mengubah pengaturan", async () => {
  now = new Date("2026-12-24T23:15:00Z");
  const { app } = await makeApp();
  const tarunaToken = await login(app, "2026001");
  const guruToken = await login(app, "guru01");
  const adminToken = await login(app, "admin01");

  await app(
    request("/attendance/check-in", {
      method: "POST",
      headers: authHeaders(tarunaToken),
      body: JSON.stringify(atSchool),
    }),
  );

  const forbidden = await app(
    request("/admin/attendance?date=2026-12-25", { headers: authHeaders(tarunaToken) }),
  );
  assert.equal(forbidden.status, 403);

  const list = await app(
    request("/admin/attendance?date=2026-12-25", { headers: authHeaders(guruToken) }),
  );
  assert.equal(list.status, 200);
  const listBody = (await list.json()) as { records: Array<{ nit: string }> };
  assert.equal(listBody.records.length, 1);
  assert.equal(listBody.records[0]?.nit, "2026001");

  const guruPatch = await app(
    request("/admin/settings", {
      method: "PATCH",
      headers: authHeaders(guruToken),
      body: JSON.stringify({ radiusMeters: 200 }),
    }),
  );
  assert.equal(guruPatch.status, 403);

  const adminPatch = await app(
    request("/admin/settings", {
      method: "PATCH",
      headers: authHeaders(adminToken),
      body: JSON.stringify({ radiusMeters: 200 }),
    }),
  );
  assert.equal(adminPatch.status, 200);
  const settingsBody = (await adminPatch.json()) as { settings: { radiusMeters: number } };
  assert.equal(settingsBody.settings.radiusMeters, 200);

  const exportResponse = await app(
    request("/admin/reports/export?from=2026-12-25&to=2026-12-25", {
      headers: authHeaders(guruToken),
    }),
  );
  assert.equal(exportResponse.status, 200);
  const csv = await exportResponse.text();
  assert.ok(csv.includes("2026001"));
});

test("izin/sakit dan ganti password", async () => {
  now = new Date("2026-12-24T23:15:00Z");
  const { app } = await makeApp();
  const token = await login(app, "2026001");

  const leave = await app(
    request("/leave-requests", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify({ date: "2026-12-28", kind: "sakit", reason: "Demam, surat dokter menyusul" }),
    }),
  );
  assert.equal(leave.status, 201);

  const change = await app(
    request("/auth/change-password", {
      method: "POST",
      headers: authHeaders(token),
      body: JSON.stringify({ currentPassword: "demo1234", newPassword: "password-baru-123" }),
    }),
  );
  assert.equal(change.status, 200);

  const relogin = await login(app, "2026001", "password-baru-123");
  assert.ok(relogin.length > 10);
});

function jpegBytes(size: number): Uint8Array<ArrayBuffer> {
  const bytes = new Uint8Array(size);
  bytes.set([0xff, 0xd8, 0xff, 0xe0]);
  bytes[size - 2] = 0xff;
  bytes[size - 1] = 0xd9;
  return bytes;
}

function multipartAttendance(
  token: string,
  selfie: Blob | null,
  fields: Record<string, string> = {},
): Request {
  const form = new FormData();
  form.set("latitude", fields.latitude ?? "0.0005");
  form.set("longitude", fields.longitude ?? "0");
  form.set("accuracy_m", fields.accuracy_m ?? "12");
  form.set("mock_location", fields.mock_location ?? "false");
  form.set("captured_at", fields.captured_at ?? "2026-12-24T23:15:00.000Z");
  if (selfie) form.set("selfie", selfie, "selfie.jpg");
  return request("/attendance/check-in", {
    method: "POST",
    headers: { authorization: `Bearer ${token}` },
    body: form,
  });
}

test("multipart selfie JPEG valid diterima dan metadata foto tercatat", async () => {
  now = new Date("2026-12-24T23:15:00Z"); // 06.15 WIB
  const { app, photoStore } = await makeApp();
  const token = await login(app, "2026001");

  const response = await app(
    multipartAttendance(token, new Blob([jpegBytes(4096)], { type: "image/jpeg" })),
  );
  assert.equal(response.status, 201);
  const body = (await response.json()) as {
    record: { status: string; photoKey: string };
    message: string;
  };
  assert.equal(body.record.status, "tepat_waktu");
  assert.ok(body.message.includes("tepat waktu"));

  const stored = photoStore.objects.get(body.record.photoKey);
  assert.equal(stored?.sizeBytes, 4096);
  assert.equal(stored?.contentType, "image/jpeg");
  assert.equal(stored?.sha256.length, 64);
});

test("multipart ditolak: bukan JPEG, terlalu besar, dan tanpa berkas selfie", async () => {
  now = new Date("2026-12-24T23:15:00Z");
  const { app } = await makeApp();
  const token = await login(app, "2026002");

  const notJpeg = await app(
    multipartAttendance(
      token,
      new Blob([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], { type: "image/jpeg" }),
    ),
  );
  assert.equal(notJpeg.status, 400);
  const notJpegBody = (await notJpeg.json()) as { error: { code: string } };
  assert.equal(notJpegBody.error.code, "SELFIE_NOT_JPEG");

  const wrongType = await app(
    multipartAttendance(token, new Blob([jpegBytes(1024)], { type: "image/png" })),
  );
  assert.equal(wrongType.status, 400);

  const tooLarge = await app(
    multipartAttendance(
      token,
      new Blob([jpegBytes(2 * 1024 * 1024 + 1)], { type: "image/jpeg" }),
    ),
  );
  assert.equal(tooLarge.status, 413);
  const tooLargeBody = (await tooLarge.json()) as { error: { code: string } };
  assert.equal(tooLargeBody.error.code, "SELFIE_TOO_LARGE");

  const missing = await app(multipartAttendance(token, null));
  assert.equal(missing.status, 400);
  const missingBody = (await missing.json()) as { error: { code: string } };
  assert.equal(missingBody.error.code, "SELFIE_REQUIRED");
});

test("multipart mock_location ditandai perlu verifikasi", async () => {
  now = new Date("2026-12-24T23:15:00Z");
  const { app } = await makeApp();
  const token = await login(app, "2026002");

  const response = await app(
    multipartAttendance(token, new Blob([jpegBytes(2048)], { type: "image/jpeg" }), {
      mock_location: "true",
    }),
  );
  assert.equal(response.status, 201);
  const body = (await response.json()) as {
    record: { status: string; isSuspicious: boolean };
    message: string;
  };
  assert.equal(body.record.status, "perlu_verifikasi");
  assert.equal(body.record.isSuspicious, true);
  assert.ok(body.message.includes("perlu verifikasi"));
});
