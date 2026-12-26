import assert from "node:assert/strict";
import { test } from "node:test";
import { DEFAULT_SETTINGS } from "../../../packages/shared/src/index.ts";
import {
  evaluateCheckIn,
  evaluateCheckOut,
  evaluateLocation,
  findDuplicate,
  haversineMeters,
  schoolDateTime,
} from "../src/logic.ts";
import type { AttendanceRecord } from "../src/types.ts";

const settings = {
  ...DEFAULT_SETTINGS,
  schoolLatitude: 0,
  schoolLongitude: 0,
  radiusMeters: 150,
};

test("haversine: 0,001 derajat lintang kira-kira 111 meter", () => {
  const distance = haversineMeters(0, 0, 0.001, 0);
  assert.ok(Math.abs(distance - 111.19) < 1, `jarak=${distance}`);
  assert.equal(haversineMeters(0, 0, 0, 0), 0);
});

test("radius: di dalam diterima, di luar ditolak", () => {
  const inside = evaluateLocation(
    { latitude: 0.0005, longitude: 0, accuracyMeters: 10 },
    settings,
  );
  assert.equal(inside.ok, true);

  const outside = evaluateLocation(
    { latitude: 0.01, longitude: 0, accuracyMeters: 10 },
    settings,
  );
  assert.equal(outside.ok, false);
  assert.equal(outside.code, "OUTSIDE_RADIUS");
});

test("koordinat sekolah belum diisi: ditolak dengan kode jelas", () => {
  const result = evaluateLocation(
    { latitude: 0, longitude: 0, accuracyMeters: 10 },
    { ...settings, schoolLatitude: null, schoolLongitude: null },
  );
  assert.equal(result.ok, false);
  assert.equal(result.code, "SCHOOL_LOCATION_NOT_SET");
});

test("akurasi buruk ditolak, akurasi sedang ditandai mencurigakan", () => {
  const poor = evaluateLocation(
    { latitude: 0, longitude: 0, accuracyMeters: 150 },
    settings,
  );
  assert.equal(poor.ok, false);
  assert.equal(poor.code, "GPS_ACCURACY_TOO_LOW");

  const medium = evaluateLocation(
    { latitude: 0, longitude: 0, accuracyMeters: 80 },
    settings,
  );
  assert.equal(medium.ok, true);
  assert.equal(medium.isSuspicious, true);
  assert.ok(medium.suspiciousReasons.includes("akurasi_gps_rendah"));
});

test("indikator lokasi palsu ditandai mencurigakan", () => {
  const result = evaluateLocation(
    { latitude: 0, longitude: 0, accuracyMeters: 10, mockLocation: true },
    settings,
  );
  assert.equal(result.ok, true);
  assert.equal(result.isSuspicious, true);
  assert.ok(result.suspiciousReasons.includes("indikator_lokasi_palsu"));
});

// Asia/Jakarta = UTC+7. 06.10 WIB = 23.10 UTC hari sebelumnya.
test("jam masuk: sebelum 06.10 ditolak, 07.30 tepat waktu, lewat terlambat", () => {
  const tooEarly = evaluateCheckIn(new Date("2026-12-24T23:09:00Z"), settings);
  assert.equal(tooEarly.ok, false);
  assert.equal(tooEarly.code, "TOO_EARLY");
  assert.equal(tooEarly.date, "2026-12-25");

  const opens = evaluateCheckIn(new Date("2026-12-24T23:10:00Z"), settings);
  assert.equal(opens.ok, true);
  assert.equal(opens.status, "tepat_waktu");

  const onTimeEdge = evaluateCheckIn(new Date("2026-12-25T00:30:00Z"), settings);
  assert.equal(onTimeEdge.status, "tepat_waktu"); // 07.30 WIB

  const late = evaluateCheckIn(new Date("2026-12-25T00:31:00Z"), settings);
  assert.equal(late.ok, true);
  assert.equal(late.status, "terlambat"); // 07.31 WIB
});

test("jam pulang: sebelum 15.30 ditolak, 15.30 diterima", () => {
  const early = evaluateCheckOut(new Date("2026-12-25T08:29:00Z"), settings);
  assert.equal(early.ok, false);
  assert.equal(early.code, "CHECKOUT_NOT_OPEN");

  const open = evaluateCheckOut(new Date("2026-12-25T08:30:00Z"), settings);
  assert.equal(open.ok, true);
  assert.equal(open.status, "pulang");
  assert.equal(open.timeLabel, "15:30");
});

test("schoolDateTime memakai zona Asia/Jakarta", () => {
  const result = schoolDateTime(new Date("2026-12-25T17:30:00Z"), "Asia/Jakarta");
  assert.equal(result.date, "2026-12-26");
  assert.equal(result.timeLabel, "00:30");
});

test("duplikat hanya untuk pengguna+tanggal+jenis yang sama", () => {
  const record: AttendanceRecord = {
    id: "att-1",
    userId: "u1",
    date: "2026-12-25",
    type: "masuk",
    recordedAt: "2026-12-24T23:15:00.000Z",
    latitude: 0,
    longitude: 0,
    accuracyMeters: 10,
    distanceMeters: 0,
    photoKey: "selfie/x.jpg",
    status: "tepat_waktu",
    isSuspicious: false,
    suspiciousReasons: [],
    note: null,
  };
  assert.equal(findDuplicate([record], "u1", "2026-12-25", "masuk")?.id, "att-1");
  assert.equal(findDuplicate([record], "u1", "2026-12-25", "pulang"), null);
  assert.equal(findDuplicate([record], "u2", "2026-12-25", "masuk"), null);
  assert.equal(findDuplicate([record], "u1", "2026-12-26", "masuk"), null);
});
