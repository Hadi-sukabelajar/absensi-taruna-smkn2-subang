// Tes tahap Neon + B2 tanpa akun asli: fake SQL, fetch mock B2,
// dan store in-memory untuk otorisasi endpoint foto.

import assert from "node:assert/strict";
import { createHash, createHmac } from "node:crypto";
import { test } from "node:test";
import { createApp } from "../src/app.ts";
import { hashPassword } from "../src/auth.ts";
import { ConfigError, resolveMode } from "../src/env.ts";
import {
  NeonStore,
  isUniqueViolation,
  mapAttendanceRow,
  mapSettingsRow,
  mapUserRow,
  type SqlExecutor,
} from "../src/neon-store.ts";
import {
  B2PhotoStore,
  B2PhotoStoreError,
  newSelfieKey,
  regionFromB2Endpoint,
  signB2Request,
} from "../src/b2-photo-store.ts";
import { runPhotoRetention } from "../src/retention.ts";
import {
  DuplicateAttendanceError,
  InMemoryPhotoStore,
  InMemoryStore,
} from "../src/store.ts";
import type { AttendanceRecord, User } from "../src/types.ts";
import { splitSqlStatements } from "../scripts/sql-split.ts";

const SCHOOL_ID = "11111111-1111-4111-8111-111111111111";
const USER_ID = "22222222-2222-4222-8222-222222222222";
const CLASS_ID = "33333333-3333-4333-8333-333333333333";
const RECORD_ID = "44444444-4444-4444-8444-444444444444";

test("pemetaan baris DB ke domain (pengguna, pengaturan, absensi)", () => {
  const user = mapUserRow({
    id: USER_ID,
    nit: "2026001",
    name: "Taruna Uji",
    role: "taruna",
    class_id: CLASS_ID,
    class_name: "X RPL 1",
    password_hash: "pbkdf2-sha256$100000$salt$hash",
    must_change_password: true,
    is_active: "t",
  });
  assert.equal(user.className, "X RPL 1");
  assert.equal(user.mustChangePassword, true);
  assert.equal(user.isActive, true);

  const settings = mapSettingsRow({
    school_name: "SMKN 2 Subang",
    timezone: "Asia/Jakarta",
    latitude: null,
    longitude: null,
    check_in_opens_at: "06:10:00",
    on_time_until: "07:30:00",
    check_out_opens_at: "15:30:00",
    radius_meters: 150,
    suspicious_accuracy_meters: 50,
    max_accuracy_meters: 100,
    selfie_retention_days: 45,
  });
  assert.equal(settings.checkInOpensAt, "06:10");
  assert.equal(settings.schoolLatitude, null);
  assert.equal(settings.radiusMeters, 150);

  const record = mapAttendanceRow({
    id: RECORD_ID,
    user_id: USER_ID,
    attendance_date: "2026-12-25",
    type: "masuk",
    recorded_at: "2026-12-24T23:15:00.000Z",
    latitude: "-6.5",
    longitude: 107.7,
    accuracy_meters: 12,
    distance_meters: "42.5",
    photo_key: "selfie/2026/12/abc.jpg",
    photo_content_type: "image/jpeg",
    photo_size_bytes: 4096,
    photo_sha256: "ab".repeat(32),
    photo_deleted_at: null,
    mock_location: false,
    status: "tepat_waktu",
    is_suspicious: false,
    suspicious_reasons: "{dekat_batas_radius}",
    note: null,
    user_name: "Taruna Uji",
    nit: "2026001",
    class_id: CLASS_ID,
    class_name: "X RPL 1",
  });
  assert.equal(record.date, "2026-12-25");
  assert.equal(record.latitude, -6.5);
  assert.equal(record.distanceMeters, 42.5);
  assert.deepEqual(record.suspiciousReasons, ["dekat_batas_radius"]);
  assert.equal(record.className, "X RPL 1");
});

test("konflik unik Neon menjadi error duplikat yang sama", async () => {
  assert.equal(isUniqueViolation({ code: "23505" }), true);
  assert.equal(isUniqueViolation(new Error("duplicate key value")), true);
  assert.equal(isUniqueViolation(new Error("koneksi putus")), false);

  const calls: Array<{ text: string; params: unknown[] }> = [];
  const fakeSql: SqlExecutor = async (text, params = []) => {
    calls.push({ text, params });
    if (text.includes("FROM schools")) return [{ id: SCHOOL_ID }];
    if (text.includes("INSERT INTO attendance_records")) {
      const err = new Error("duplicate key value violates unique constraint") as Error & {
        code: string;
      };
      err.code = "23505";
      throw err;
    }
    return [];
  };
  const store = new NeonStore(fakeSql);
  const record: AttendanceRecord = {
    id: RECORD_ID,
    userId: USER_ID,
    date: "2026-12-25",
    type: "masuk",
    recordedAt: "2026-12-24T23:15:00.000Z",
    latitude: 0,
    longitude: 0,
    accuracyMeters: 10,
    distanceMeters: 20,
    photoKey: "selfie/2026/12/abc.jpg",
    status: "tepat_waktu",
    isSuspicious: false,
    suspiciousReasons: [],
    note: null,
  };
  await assert.rejects(store.insertAttendance(record), DuplicateAttendanceError);
  // Nilai pengguna selalu parameter, tidak menempel di teks SQL.
  const insert = calls.find((c) => c.text.includes("INSERT INTO attendance_records"));
  assert.ok(insert);
  assert.ok(!insert.text.includes(USER_ID));
  assert.ok(insert.params.includes(USER_ID));
});

test("mode produksi tanpa konfigurasi lengkap gagal keras, bukan demo", () => {
  assert.equal(resolveMode({}).mode, "demo");

  assert.throws(
    () => resolveMode({ APP_ENV: "production" }),
    (err: unknown) => {
      assert.ok(err instanceof ConfigError);
      assert.ok(err.problems.some((p) => p.includes("DATABASE_URL")));
      assert.ok(err.problems.some((p) => p.includes("B2_BUCKET")));
      assert.ok(err.problems.some((p) => p.includes("B2_KEY_ID")));
      assert.ok(err.problems.some((p) => p.includes("B2_APPLICATION_KEY")));
      assert.ok(err.problems.some((p) => p.includes("B2_ENDPOINT")));
      assert.ok(err.problems.some((p) => p.includes("AUTH_SECRET")));
      assert.ok(err.problems.some((p) => p.includes("DASHBOARD_ORIGIN")));
      return true;
    },
  );

  // Konfigurasi setengah jadi juga gagal, walau APP_ENV tidak production.
  assert.throws(
    () => resolveMode({ DATABASE_URL: "postgresql://contoh" }),
    ConfigError,
  );

  // B2 setengah jadi: bucket saja tidak cukup, variabel kurang disebut.
  assert.throws(
    () =>
      resolveMode({
        APP_ENV: "production",
        DATABASE_URL: "postgresql://contoh",
        B2_BUCKET: "absensi-taruna-selfie",
        AUTH_SECRET: "x".repeat(48),
        DASHBOARD_ORIGIN: "https://dashboard.example",
      }),
    (err: unknown) => {
      assert.ok(err instanceof ConfigError);
      assert.ok(err.problems.some((p) => p.includes("B2_KEY_ID")));
      assert.ok(err.problems.some((p) => p.includes("B2_APPLICATION_KEY")));
      assert.ok(err.problems.some((p) => p.includes("B2_ENDPOINT")));
      return true;
    },
  );

  // Endpoint dan region yang tidak cocok ditolak.
  assert.throws(
    () =>
      resolveMode({
        APP_ENV: "production",
        DATABASE_URL: "postgresql://contoh",
        B2_BUCKET: "absensi-taruna-selfie",
        B2_ENDPOINT: "s3.us-west-004.backblazeb2.com",
        B2_REGION: "eu-central-003",
        B2_KEY_ID: "key-id-contoh",
        B2_APPLICATION_KEY: "application-key-contoh",
        AUTH_SECRET: "x".repeat(48),
        DASHBOARD_ORIGIN: "https://dashboard.example",
      }),
    (err: unknown) =>
      err instanceof ConfigError &&
      err.problems.some((p) => p.includes("tidak cocok")),
  );

  // Secret demo/pendek ditolak di produksi.
  const b2Env = {
    B2_BUCKET: "absensi-taruna-selfie",
    B2_ENDPOINT: "https://s3.us-west-004.backblazeb2.com/",
    B2_KEY_ID: "key-id-contoh",
    B2_APPLICATION_KEY: "application-key-contoh",
  };
  assert.throws(
    () =>
      resolveMode({
        APP_ENV: "production",
        DATABASE_URL: "postgresql://contoh",
        ...b2Env,
        AUTH_SECRET: "secret-demo-jangan-dipakai-produksi",
        DASHBOARD_ORIGIN: "https://dashboard.example",
      }),
    ConfigError,
  );

  const production = resolveMode({
    APP_ENV: "production",
    DATABASE_URL: "postgresql://contoh",
    ...b2Env,
    AUTH_SECRET: "x".repeat(48),
    DASHBOARD_ORIGIN: "https://dashboard.example/",
  });
  assert.equal(production.mode, "production");
  if (production.mode === "production") {
    assert.deepEqual(production.corsOrigins, ["https://dashboard.example"]);
    // Region diturunkan dari endpoint B2.
    assert.equal(production.b2.region, "us-west-004");
    assert.equal(production.b2.bucket, "absensi-taruna-selfie");
  }

  // B2_REGION saja (tanpa endpoint) juga sah.
  const byRegion = resolveMode({
    APP_ENV: "production",
    DATABASE_URL: "postgresql://contoh",
    B2_BUCKET: "absensi-taruna-selfie",
    B2_REGION: "eu-central-003",
    B2_KEY_ID: "key-id-contoh",
    B2_APPLICATION_KEY: "application-key-contoh",
    AUTH_SECRET: "x".repeat(48),
    DASHBOARD_ORIGIN: "https://dashboard.example",
  });
  assert.equal(byRegion.mode, "production");
  if (byRegion.mode === "production") {
    assert.equal(byRegion.b2.region, "eu-central-003");
  }
});

async function makePhotoApp() {
  const passwordHash = await hashPassword("demo1234");
  const users: User[] = [
    { id: "admin-1", nit: "admin01", name: "Admin", role: "admin", classId: null, className: null, gender: null, passwordHash, mustChangePassword: false, isActive: true },
    { id: "guru-a", nit: "guru01", name: "Guru A", role: "guru", classId: "kelas-a", className: "X RPL 1", gender: null, passwordHash, mustChangePassword: false, isActive: true },
    { id: "guru-b", nit: "guru02", name: "Guru B", role: "guru", classId: "kelas-b", className: "XI RPL 1", gender: null, passwordHash, mustChangePassword: false, isActive: true },
    { id: "taruna-1", nit: "2026001", name: "Taruna Satu", role: "taruna", classId: "kelas-a", className: "X RPL 1", gender: null, passwordHash, mustChangePassword: false, isActive: true },
  ];
  const store = new InMemoryStore(users, {
    schoolName: "SMKN 2 Subang",
    timezone: "Asia/Jakarta",
    checkInOpensAt: "06:10",
    onTimeUntil: "07:30",
    checkOutOpensAt: "15:30",
    radiusMeters: 150,
    schoolLatitude: 0,
    schoolLongitude: 0,
    suspiciousAccuracyMeters: 50,
    maxAccuracyMeters: 100,
    selfieRetentionDays: 45,
    schoolDays: [1, 2, 3, 4, 5],
  });
  const photoStore = new InMemoryPhotoStore();
  const jpeg = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0xff, 0xd9]);
  const photoKey = await photoStore.put(newSelfieKey("2026-12-25", "jpg"), jpeg, "image/jpeg");
  await store.insertAttendance({
    id: "record-1",
    userId: "taruna-1",
    date: "2026-12-25",
    type: "masuk",
    recordedAt: "2026-12-24T23:15:00.000Z",
    latitude: 0,
    longitude: 0,
    accuracyMeters: 10,
    distanceMeters: 20,
    photoKey,
    photoContentType: "image/jpeg",
    photoSizeBytes: jpeg.byteLength,
    status: "tepat_waktu",
    isSuspicious: false,
    suspiciousReasons: [],
    note: null,
  });
  const app = createApp({
    store,
    photoStore,
    authSecret: "secret-tes",
    now: () => new Date("2026-12-24T23:15:00Z"),
    demoMode: true,
    corsOrigins: ["https://dashboard.example"],
  });
  async function login(nit: string): Promise<string> {
    const response = await app(
      new Request("http://localhost/auth/login", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ nit, password: "demo1234" }),
      }),
    );
    assert.equal(response.status, 200);
    return ((await response.json()) as { token: string }).token;
  }
  return { app, store, photoStore, login, photoKey };
}

function photoRequest(token: string): Request {
  return new Request("http://localhost/admin/attendance/record-1/photo", {
    headers: { authorization: `Bearer ${token}` },
  });
}

test("otorisasi foto: taruna dan guru kelas lain ditolak, guru kelasnya dan admin boleh", async () => {
  const { app, login } = await makePhotoApp();

  const taruna = await app(photoRequest(await login("2026001")));
  assert.equal(taruna.status, 403);

  const guruLain = await app(photoRequest(await login("guru02")));
  assert.equal(guruLain.status, 403);

  const guruKelasnya = await app(photoRequest(await login("guru01")));
  assert.equal(guruKelasnya.status, 200);
  assert.equal(guruKelasnya.headers.get("content-type"), "image/jpeg");
  assert.equal(guruKelasnya.headers.get("cache-control"), "private, no-store");
  assert.equal(guruKelasnya.headers.get("x-content-type-options"), "nosniff");
  assert.equal((await guruKelasnya.arrayBuffer()).byteLength, 6);

  const admin = await app(photoRequest(await login("admin01")));
  assert.equal(admin.status, 200);
});

test("guru hanya melihat daftar kelasnya; admin membuat akun dan reset password", async () => {
  const { app, login } = await makePhotoApp();
  const guruB = await login("guru02");
  const list = await app(
    new Request("http://localhost/admin/attendance?date=2026-12-25", {
      headers: { authorization: `Bearer ${guruB}` },
    }),
  );
  assert.equal(list.status, 200);
  assert.equal(((await list.json()) as { records: unknown[] }).records.length, 0);

  const admin = await login("admin01");
  const created = await app(
    new Request("http://localhost/admin/users", {
      method: "POST",
      headers: { authorization: `Bearer ${admin}`, "content-type": "application/json" },
      body: JSON.stringify({ nit: "2026099", name: "Taruna Baru", className: "X RPL 1" }),
    }),
  );
  assert.equal(created.status, 201);
  const createdBody = (await created.json()) as {
    initialPassword: string;
    user: { mustChangePassword: boolean };
  };
  assert.equal(createdBody.initialPassword.length, 12);
  assert.equal(createdBody.user.mustChangePassword, true);

  const duplicate = await app(
    new Request("http://localhost/admin/users", {
      method: "POST",
      headers: { authorization: `Bearer ${admin}`, "content-type": "application/json" },
      body: JSON.stringify({ nit: "2026099", name: "Lagi", className: "X RPL 1" }),
    }),
  );
  assert.equal(duplicate.status, 409);

  const reset = await app(
    new Request("http://localhost/admin/users/2026001/reset-password", {
      method: "POST",
      headers: { authorization: `Bearer ${admin}`, "content-type": "application/json" },
      body: JSON.stringify({}),
    }),
  );
  assert.equal(reset.status, 200);
  const resetBody = (await reset.json()) as { initialPassword: string };
  assert.equal(resetBody.initialPassword.length, 12);
});

test("retensi hanya menghapus foto kedaluwarsa dan menandai catatan", async () => {
  const { store, photoStore } = await makePhotoApp();
  // Catatan lama (100 hari sebelum 25 Des 2026) + catatan baru dari fixture.
  const oldKey = await photoStore.put(
    newSelfieKey("2026-09-16", "jpg"),
    new Uint8Array([0xff, 0xd8, 0xff, 0xd9]),
    "image/jpeg",
  );
  await store.insertAttendance({
    id: "record-old",
    userId: "taruna-1",
    date: "2026-09-16",
    type: "masuk",
    recordedAt: "2026-09-15T23:15:00.000Z",
    latitude: 0,
    longitude: 0,
    accuracyMeters: 10,
    distanceMeters: 20,
    photoKey: oldKey,
    status: "tepat_waktu",
    isSuspicious: false,
    suspiciousReasons: [],
    note: null,
  });

  const dry = await runPhotoRetention({
    store,
    photoStore,
    retentionDays: 45,
    now: new Date("2026-12-25T00:00:00Z"),
    dryRun: true,
  });
  assert.equal(dry.candidates, 1);
  assert.equal(dry.deleted, 0);
  assert.ok(await photoStore.get(oldKey));

  const result = await runPhotoRetention({
    store,
    photoStore,
    retentionDays: 45,
    now: new Date("2026-12-25T00:00:00Z"),
  });
  assert.equal(result.deleted, 1);
  assert.equal(await photoStore.get(oldKey), null);
  const oldRecord = await store.getAttendanceById("record-old");
  assert.ok(oldRecord?.photoDeletedAt);
  const newRecord = await store.getAttendanceById("record-1");
  assert.equal(newRecord?.photoDeletedAt ?? null, null);
});

test("insert gagal menghapus kembali foto yang sudah terunggah (rollback)", async () => {
  const { store, photoStore, login } = await makePhotoApp();
  const originalInsert = store.insertAttendance.bind(store);
  store.insertAttendance = async () => {
    throw new Error("database tidak tersedia");
  };
  const app = createApp({
    store,
    photoStore,
    authSecret: "secret-tes",
    now: () => new Date("2026-12-25T08:35:00Z"), // 15.35 WIB, absensi pulang
    demoMode: true,
  });
  void originalInsert;
  const token = await login("2026001");
  const before = photoStore.objects.size;
  const response = await app(
    new Request("http://localhost/attendance/check-out", {
      method: "POST",
      headers: { authorization: `Bearer ${token}`, "content-type": "application/json" },
      body: JSON.stringify({
        latitude: 0.0005,
        longitude: 0,
        accuracyMeters: 12,
        selfie: {
          contentType: "image/jpeg",
          sizeBytes: 6,
          dataBase64: Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0xff, 0xd9]).toString("base64"),
        },
      }),
    }),
  );
  assert.equal(response.status, 500);
  assert.equal(photoStore.objects.size, before);
});

test("CORS hanya origin dashboard yang dikonfigurasi", async () => {
  const { app } = await makePhotoApp();
  const allowed = await app(
    new Request("http://localhost/health", {
      headers: { origin: "https://dashboard.example" },
    }),
  );
  assert.equal(
    allowed.headers.get("access-control-allow-origin"),
    "https://dashboard.example",
  );

  const denied = await app(
    new Request("http://localhost/health", {
      headers: { origin: "https://situs-lain.example" },
    }),
  );
  assert.equal(denied.headers.get("access-control-allow-origin"), null);

  const preflightDenied = await app(
    new Request("http://localhost/admin/attendance", {
      method: "OPTIONS",
      headers: { origin: "https://situs-lain.example" },
    }),
  );
  assert.equal(preflightDenied.status, 403);
});

test("region B2 diturunkan dari endpoint S3", () => {
  assert.equal(regionFromB2Endpoint("s3.us-west-004.backblazeb2.com"), "us-west-004");
  assert.equal(
    regionFromB2Endpoint("https://s3.eu-central-003.backblazeb2.com/"),
    "eu-central-003",
  );
  assert.equal(regionFromB2Endpoint("https://contoh.example.com"), null);
  assert.equal(regionFromB2Endpoint(""), null);
});

test("tanda tangan SigV4 B2 cocok dengan hitungan independen", async () => {
  const payload = new Uint8Array([0xff, 0xd8, 0xff, 0xd9]);
  const signed = await signB2Request({
    method: "PUT",
    region: "us-west-004",
    bucket: "absensi-taruna-selfie",
    key: "selfie/2026/12/abc.jpg",
    keyId: "key-id-contoh",
    applicationKey: "application-key-contoh",
    payload,
    contentType: "image/jpeg",
    now: new Date("2026-12-25T01:00:00Z"),
  });
  assert.equal(
    signed.url,
    "https://absensi-taruna-selfie.s3.us-west-004.backblazeb2.com/selfie/2026/12/abc.jpg",
  );
  assert.equal(signed.headers["x-amz-date"], "20261225T010000Z");
  const payloadHash = createHash("sha256").update(payload).digest("hex");
  assert.equal(signed.headers["x-amz-content-sha256"], payloadHash);

  // Hitung ulang SigV4 dari nol dengan node:crypto sebagai pembanding.
  const canonicalRequest = [
    "PUT",
    "/selfie/2026/12/abc.jpg",
    "",
    "content-type:image/jpeg\n" +
      "host:absensi-taruna-selfie.s3.us-west-004.backblazeb2.com\n" +
      `x-amz-content-sha256:${payloadHash}\n` +
      "x-amz-date:20261225T010000Z\n",
    "content-type;host;x-amz-content-sha256;x-amz-date",
    payloadHash,
  ].join("\n");
  const scope = "20261225/us-west-004/s3/aws4_request";
  const stringToSign = [
    "AWS4-HMAC-SHA256",
    "20261225T010000Z",
    scope,
    createHash("sha256").update(canonicalRequest).digest("hex"),
  ].join("\n");
  const hmac = (key: Buffer | string, msg: string) =>
    createHmac("sha256", key).update(msg).digest();
  const signingKey = hmac(
    hmac(hmac(hmac("AWS4application-key-contoh", "20261225"), "us-west-004"), "s3"),
    "aws4_request",
  );
  const expectedSignature = createHmac("sha256", signingKey)
    .update(stringToSign)
    .digest("hex");
  assert.equal(
    signed.headers.authorization,
    `AWS4-HMAC-SHA256 Credential=key-id-contoh/${scope}, ` +
      "SignedHeaders=content-type;host;x-amz-content-sha256;x-amz-date, " +
      `Signature=${expectedSignature}`,
  );
});

test("B2PhotoStore put/get/delete lewat S3 API dan error aman", async () => {
  const calls: Array<{ url: string; method: string; headers: Record<string, string> }> = [];
  const objects = new Map<string, Uint8Array>();
  const fetchFn = async (
    url: string,
    init: { method: string; headers: Record<string, string>; body?: Uint8Array },
  ): Promise<Response> => {
    calls.push({ url, method: init.method, headers: init.headers });
    if (init.method === "PUT") {
      objects.set(url, init.body as Uint8Array);
      return new Response(null, { status: 200 });
    }
    if (init.method === "GET") {
      const data = objects.get(url);
      if (!data) {
        return new Response("<Error><Code>NoSuchKey</Code></Error>", { status: 404 });
      }
      return new Response(data as BodyInit, {
        status: 200,
        headers: {
          "content-type": "image/jpeg",
          "content-length": String(data.byteLength),
        },
      });
    }
    objects.delete(url);
    return new Response(null, { status: 204 });
  };
  const store = new B2PhotoStore(
    {
      region: "us-west-004",
      bucket: "absensi-taruna-selfie",
      keyId: "key-id-contoh",
      applicationKey: "application-key-rahasia",
    },
    { fetchFn, now: () => new Date("2026-12-25T01:00:00Z") },
  );

  const key = newSelfieKey("2026-12-25", "jpg");
  assert.match(key, /^selfie\/2026\/12\/[0-9a-f-]{36}\.jpg$/);
  assert.notEqual(newSelfieKey("2026-12-25", "jpg"), key);

  await store.put(key, new Uint8Array([1, 2, 3]), "image/jpeg");
  assert.equal(calls[0]?.method, "PUT");
  assert.equal(
    calls[0]?.url,
    `https://absensi-taruna-selfie.s3.us-west-004.backblazeb2.com/${key}`,
  );
  assert.match(calls[0]?.headers.authorization ?? "", /^AWS4-HMAC-SHA256 Credential=key-id-contoh\//);
  assert.equal(calls[0]?.headers["content-type"], "image/jpeg");

  const fetched = await store.get(key);
  assert.equal(fetched?.contentType, "image/jpeg");
  assert.equal(fetched?.sizeBytes, 3);
  assert.equal(calls[1]?.method, "GET");

  await store.delete(key);
  assert.equal(calls[2]?.method, "DELETE");
  assert.equal(await store.get(key), null);

  // Error B2 diteruskan sebagai pesan umum tanpa membocorkan secret/kunci.
  const failing = new B2PhotoStore(
    {
      region: "us-west-004",
      bucket: "absensi-taruna-selfie",
      keyId: "key-id-contoh",
      applicationKey: "application-key-rahasia",
    },
    {
      fetchFn: async () =>
        new Response("<Error><Code>AccessDenied</Code></Error>", { status: 403 }),
    },
  );
  await assert.rejects(failing.put(key, new Uint8Array([1]), "image/jpeg"), (err: unknown) => {
    assert.ok(err instanceof B2PhotoStoreError);
    assert.equal(err.status, 403);
    assert.equal(err.b2Code, "AccessDenied");
    assert.ok(!err.message.includes("application-key-rahasia"));
    assert.ok(!err.message.includes(key));
    return true;
  });
});

test("splitter SQL migrasi menangani komentar, string, dan dollar-quoting", () => {
  const statements = splitSqlStatements(`
    -- komentar; dengan titik koma
    BEGIN;
    CREATE TABLE t (name TEXT DEFAULT 'a;b');
    DO $$ BEGIN RAISE NOTICE 'x;y'; END $$;
    INSERT INTO t VALUES ('it''s');
    COMMIT;
  `);
  assert.equal(statements.length, 3);
  assert.ok(statements[0]?.includes("'a;b'"));
  assert.ok(statements[1]?.startsWith("DO $$"));
  assert.ok(statements[2]?.includes("'it''s'"));
});
