// Router API absensi (fetch handler, jalan di Cloudflare Workers & Node).
//
// Absensi dari Android memakai multipart/form-data: berkas JPEG pada field
// "selfie" plus latitude, longitude, accuracy_m, mock_location, dan
// captured_at. Format JSON metadata lama
// ({ selfie: { contentType, sizeBytes, dataBase64? } }) tetap diterima
// untuk tes/demo. Berkas disimpan lewat PhotoStore (demo in-memory hanya
// mencatat ukuran/hash; produksi B2 privat) dan data lewat Store (Neon).

import {
  TOKEN_TTL_SECONDS,
  hashPassword,
  signToken,
  verifyPassword,
  verifyToken,
} from "./auth.ts";
import {
  dateDiffDays,
  evaluateCheckIn,
  evaluateCheckOut,
  evaluateLocation,
  isValidDateString,
  isValidLatitude,
  isValidLongitude,
  schoolDateTime,
} from "./logic.ts";
import {
  buildDailyEntries,
  computeStatistics,
  runMarkAlpha,
  statisticsForUser,
  type DailyEntry,
} from "./statistics.ts";
import { newSelfieKey } from "./b2-photo-store.ts";
import { runPhotoRetention } from "./retention.ts";
import {
  DuplicateAttendanceError,
  DuplicateLeaveError,
  DuplicateUserError,
  sha256Hex,
} from "./store.ts";
import type {
  AttendanceRecord,
  AttendanceType,
  DayStatus,
  Gender,
  LeaveRequest,
  LeaveStatus,
  PhotoStore,
  Role,
  SchoolSettings,
  Store,
  UpdateUserInput,
  User,
} from "./types.ts";

export interface AppOptions {
  store: Store;
  photoStore: PhotoStore;
  /** Secret penandatangan token. Produksi wajib dari environment. */
  authSecret: string;
  /** Jam server; dapat diganti saat tes. */
  now?: () => Date;
  /** true bila memakai data demo in-memory. */
  demoMode?: boolean;
  /** Origin dashboard yang diizinkan CORS; kosong = tanpa CORS browser. */
  corsOrigins?: string[];
  /** Timpa masa simpan selfie dari pengaturan (env SELFIE_RETENTION_DAYS). */
  retentionDaysOverride?: number | null;
}

const MAX_SELFIE_BYTES = 2 * 1024 * 1024;
const ALLOWED_SELFIE_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);
const LOGIN_MAX_FAILURES = 5;
const LOGIN_WINDOW_MS = 10 * 60 * 1000;

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

function error(status: number, code: string, message: string): Response {
  return json({ error: { code, message } }, status);
}

async function readJson(request: Request): Promise<Record<string, unknown> | null> {
  try {
    const value: unknown = await request.json();
    if (value && typeof value === "object" && !Array.isArray(value)) {
      return value as Record<string, unknown>;
    }
    return null;
  } catch {
    return null;
  }
}

function publicUser(user: User): Record<string, unknown> {
  return {
    id: user.id,
    nit: user.nit,
    name: user.name,
    role: user.role,
    classId: user.classId,
    className: user.className,
    gender: user.gender,
    isActive: user.isActive,
    mustChangePassword: user.mustChangePassword,
  };
}

/** ID domain adalah UUID agar sama dengan kolom UUID di Neon. */
function newId(): string {
  return crypto.randomUUID();
}

/** Password awal acak yang mudah dibacakan (tanpa karakter membingungkan). */
function generateInitialPassword(): string {
  const alphabet = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
  const bytes = new Uint8Array(12);
  crypto.getRandomValues(bytes);
  return [...bytes].map((b) => alphabet[b % alphabet.length]).join("");
}

interface AttendanceInput {
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  mockLocation: boolean;
  photoBytes: Uint8Array;
  photoContentType: string;
  photoExtension: string;
}

function isJpeg(bytes: Uint8Array): boolean {
  return bytes.length >= 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
}

function parseFormNumber(value: FormDataEntryValue | null): number {
  if (typeof value !== "string" || value.trim() === "") return Number.NaN;
  return Number(value);
}

function parseFormBoolean(value: FormDataEntryValue | null): boolean {
  return value === "true" || value === "1";
}

/**
 * Baca kiriman absensi. Jalur utama Android: multipart/form-data dengan
 * berkas JPEG asli. Jalur JSON metadata dipertahankan untuk tes/demo lama.
 * Mengembalikan Response bila kiriman tidak valid.
 */
async function readAttendanceInput(request: Request): Promise<AttendanceInput | Response> {
  const contentType = request.headers.get("content-type") ?? "";

  if (contentType.includes("multipart/form-data")) {
    let form: FormData;
    try {
      form = await request.formData();
    } catch {
      return error(400, "VALIDATION", "Formulir absensi tidak dapat dibaca.");
    }

    const latitude = parseFormNumber(form.get("latitude"));
    const longitude = parseFormNumber(form.get("longitude"));
    const accuracyMeters = parseFormNumber(
      form.get("accuracy_m") ?? form.get("accuracyMeters"),
    );
    if (!isValidLatitude(latitude) || !isValidLongitude(longitude)) {
      return error(400, "VALIDATION", "Koordinat GPS tidak valid.");
    }
    if (!Number.isFinite(accuracyMeters) || accuracyMeters < 0) {
      return error(400, "VALIDATION", "Akurasi GPS wajib diisi.");
    }

    const capturedAt = form.get("captured_at");
    if (
      capturedAt !== null &&
      (typeof capturedAt !== "string" || Number.isNaN(Date.parse(capturedAt)))
    ) {
      return error(400, "VALIDATION", "Waktu pengambilan selfie tidak valid.");
    }

    const selfie = form.get("selfie");
    if (!selfie || typeof selfie === "string") {
      return error(400, "SELFIE_REQUIRED", "Selfie dari kamera langsung wajib dilampirkan.");
    }
    if (selfie.size <= 0) {
      return error(400, "SELFIE_REQUIRED", "Berkas selfie kosong. Ambil ulang selfie.");
    }
    if (selfie.size > MAX_SELFIE_BYTES) {
      return error(413, "SELFIE_TOO_LARGE", "Selfie maksimal 2 MB. Ambil ulang selfie.");
    }
    const photoBytes = new Uint8Array(await selfie.arrayBuffer());
    if (selfie.type !== "image/jpeg" || !isJpeg(photoBytes)) {
      return error(400, "SELFIE_NOT_JPEG", "Selfie wajib berupa foto JPEG dari kamera langsung.");
    }

    return {
      latitude,
      longitude,
      accuracyMeters,
      mockLocation: parseFormBoolean(
        form.get("mock_location") ?? form.get("mockLocation"),
      ),
      photoBytes,
      photoContentType: "image/jpeg",
      photoExtension: "jpg",
    };
  }

  const body = await readJson(request);
  if (!body) {
    return error(
      400,
      "VALIDATION",
      "Kirim absensi sebagai multipart/form-data berisi selfie JPEG dan lokasi GPS.",
    );
  }
  const latitude = body.latitude;
  const longitude = body.longitude;
  const accuracyMeters = body.accuracyMeters ?? body.accuracy_m;
  if (!isValidLatitude(latitude) || !isValidLongitude(longitude)) {
    return error(400, "VALIDATION", "Koordinat GPS tidak valid.");
  }
  if (typeof accuracyMeters !== "number" || !(accuracyMeters >= 0)) {
    return error(400, "VALIDATION", "Akurasi GPS wajib diisi.");
  }
  const selfieObj =
    body.selfie && typeof body.selfie === "object"
      ? (body.selfie as Record<string, unknown>)
      : null;
  const selfieType = typeof selfieObj?.contentType === "string" ? selfieObj.contentType : "";
  const sizeBytes = typeof selfieObj?.sizeBytes === "number" ? selfieObj.sizeBytes : 0;
  if (sizeBytes > MAX_SELFIE_BYTES) {
    return error(413, "SELFIE_TOO_LARGE", "Selfie maksimal 2 MB. Ambil ulang selfie.");
  }
  if (!ALLOWED_SELFIE_TYPES.has(selfieType) || sizeBytes <= 0) {
    return error(
      400,
      "SELFIE_REQUIRED",
      "Selfie wajib berupa JPEG/PNG/WebP maksimal 2 MB dari kamera langsung.",
    );
  }

  let photoBytes = new Uint8Array(0);
  if (typeof selfieObj?.dataBase64 === "string" && selfieObj.dataBase64) {
    try {
      const binary = atob(selfieObj.dataBase64);
      photoBytes = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i++) photoBytes[i] = binary.charCodeAt(i);
    } catch {
      return error(400, "VALIDATION", "Data selfie tidak valid.");
    }
    if (photoBytes.byteLength > MAX_SELFIE_BYTES) {
      return error(413, "SELFIE_TOO_LARGE", "Selfie maksimal 2 MB. Ambil ulang selfie.");
    }
  }

  return {
    latitude,
    longitude,
    accuracyMeters,
    mockLocation: body.mockLocation === true || body.mock_location === true,
    photoBytes,
    photoContentType: selfieType,
    photoExtension:
      selfieType === "image/png" ? "png" : selfieType === "image/webp" ? "webp" : "jpg",
  };
}

export function createApp(options: AppOptions): (request: Request) => Promise<Response> {
  const now = options.now ?? (() => new Date());
  const loginFailures = new Map<string, { count: number; firstAt: number }>();

  async function requireUser(request: Request): Promise<User | Response> {
    const header = request.headers.get("authorization") ?? "";
    const token = header.startsWith("Bearer ") ? header.slice(7) : "";
    if (!token) return error(401, "UNAUTHORIZED", "Silakan login dulu.");
    const payload = await verifyToken(token, options.authSecret, now());
    if (!payload) return error(401, "UNAUTHORIZED", "Sesi berakhir, silakan login lagi.");
    const user = await options.store.getUserById(payload.sub);
    if (!user || !user.isActive) return error(401, "UNAUTHORIZED", "Akun tidak aktif.");
    return user;
  }

  function isResponse(value: User | Response): value is Response {
    return value instanceof Response;
  }

  /** Guru hanya boleh mengakses kelas tanggung jawabnya; admin semua. */
  function canAccessClass(actor: User, classId: string | null): boolean {
    return actor.role === "admin" || (actor.classId !== null && classId === actor.classId);
  }

  async function audit(
    actor: User,
    action: string,
    objectType: string,
    objectId: string,
    detail: Record<string, unknown>,
  ): Promise<void> {
    await options.store.insertAuditLog({
      id: newId(),
      actorId: actor.id,
      action,
      objectType,
      objectId,
      detail: JSON.stringify(detail),
      createdAt: now().toISOString(),
    });
  }

  /** Rentang tanggal from/to tervalidasi; bawaan bulan berjalan s.d. hari ini. */
  function parseRange(
    url: URL,
    today: string,
  ): { from: string; to: string } | Response {
    const from = url.searchParams.get("from") ?? `${today.slice(0, 7)}-01`;
    const to = url.searchParams.get("to") ?? today;
    if (!isValidDateString(from) || !isValidDateString(to)) {
      return error(400, "VALIDATION", "Format tanggal harus YYYY-MM-DD yang valid.");
    }
    if (from > to) {
      return error(400, "VALIDATION", "Tanggal awal tidak boleh setelah tanggal akhir.");
    }
    if (dateDiffDays(from, to) > 366) {
      return error(400, "VALIDATION", "Rentang tanggal maksimal 366 hari.");
    }
    return { from, to };
  }

  /**
   * Taruna sasaran statistik/riwayat: taruna hanya dirinya; guru/admin
   * boleh ?userId= (atau ?nit=) bila berwenang atas kelas taruna itu.
   */
  async function resolveTargetTaruna(
    actor: User,
    url: URL,
  ): Promise<User | Response> {
    const userId = url.searchParams.get("userId") ?? url.searchParams.get("user_id");
    const nit = url.searchParams.get("nit");
    if (!userId && !nit) {
      // Tanpa userId: data sendiri (perilaku lama riwayat tetap sama
      // untuk semua peran; guru/admin memakai ?userId= untuk taruna).
      return actor;
    }
    if (actor.role === "taruna") {
      if ((userId && userId !== actor.id) || (nit && nit !== actor.nit)) {
        return error(403, "FORBIDDEN", "Taruna hanya dapat melihat datanya sendiri.");
      }
      return actor;
    }
    const target = userId
      ? ((await options.store.getUserById(userId)) ??
        (await options.store.getUserByNit(userId)))
      : await options.store.getUserByNit(nit as string);
    if (!target) return error(404, "NOT_FOUND", "Taruna tidak ditemukan.");
    if (target.role !== "taruna") {
      return error(400, "VALIDATION", "Data ini hanya untuk taruna.");
    }
    if (!canAccessClass(actor, target.classId)) {
      return error(403, "FORBIDDEN", "Taruna ini bukan dari kelas tanggung jawab Anda.");
    }
    return target;
  }

  /** Satu hari gabungan untuk riwayat/rekap (tanpa kunci foto). */
  function dailyEntryJson(entry: DailyEntry): Record<string, unknown> {
    return {
      date: entry.date,
      status: entry.status,
      checkIn: entry.checkIn
        ? {
            id: entry.checkIn.id,
            recordedAt: entry.checkIn.recordedAt,
            status: entry.checkIn.status,
            isSuspicious: entry.checkIn.isSuspicious,
          }
        : null,
      checkOut: entry.checkOut
        ? { id: entry.checkOut.id, recordedAt: entry.checkOut.recordedAt }
        : null,
      leave: entry.leave
        ? {
            id: entry.leave.id,
            kind: entry.leave.kind,
            status: entry.leave.status,
            reason: entry.leave.reason,
          }
        : null,
      dayStatus: entry.dayStatus
        ? { status: entry.dayStatus.status, note: entry.dayStatus.note }
        : null,
    };
  }

  async function handleLogin(request: Request): Promise<Response> {
    const body = await readJson(request);
    const nit = typeof body?.nit === "string" ? body.nit.trim() : "";
    const password = typeof body?.password === "string" ? body.password : "";
    if (!nit || !password) {
      return error(400, "VALIDATION", "NIT dan password wajib diisi.");
    }

    const failure = loginFailures.get(nit);
    if (
      failure &&
      failure.count >= LOGIN_MAX_FAILURES &&
      now().getTime() - failure.firstAt < LOGIN_WINDOW_MS
    ) {
      return error(429, "RATE_LIMITED", "Terlalu banyak percobaan login. Coba lagi nanti.");
    }

    const user = await options.store.getUserByNit(nit);
    const passwordOk = user ? await verifyPassword(password, user.passwordHash) : false;
    if (!user || !user.isActive || !passwordOk) {
      const current = loginFailures.get(nit);
      if (!current || now().getTime() - current.firstAt >= LOGIN_WINDOW_MS) {
        loginFailures.set(nit, { count: 1, firstAt: now().getTime() });
      } else {
        current.count += 1;
      }
      return error(401, "INVALID_CREDENTIALS", "NIT atau password salah.");
    }

    loginFailures.delete(nit);
    const exp = Math.floor(now().getTime() / 1000) + TOKEN_TTL_SECONDS;
    const token = await signToken({ sub: user.id, role: user.role, exp }, options.authSecret);
    return json({ token, user: publicUser(user), demoMode: options.demoMode ?? false });
  }

  async function handleAttendance(
    request: Request,
    user: User,
    type: AttendanceType,
  ): Promise<Response> {
    if (user.role !== "taruna") {
      return error(403, "FORBIDDEN", "Hanya taruna yang dapat absen.");
    }
    const input = await readAttendanceInput(request);
    if (input instanceof Response) return input;
    const { latitude, longitude, accuracyMeters, mockLocation } = input;

    const settings = await options.store.getSettings();
    const time =
      type === "masuk" ? evaluateCheckIn(now(), settings) : evaluateCheckOut(now(), settings);
    if (!time.ok || !time.status) {
      return error(422, time.code ?? "TIME_NOT_ALLOWED", time.message ?? "Belum waktunya absen.");
    }

    const existing = await options.store.getAttendance(user.id, time.date, type);
    if (existing) {
      return error(
        409,
        "DUPLICATE",
        type === "masuk"
          ? "Absensi masuk hari ini sudah tercatat."
          : "Absensi pulang hari ini sudah tercatat.",
      );
    }

    const location = evaluateLocation(
      {
        latitude,
        longitude,
        accuracyMeters,
        mockLocation,
      },
      settings,
    );
    if (!location.ok || location.distanceMeters === null) {
      return error(422, location.code ?? "LOCATION_REJECTED", location.message ?? "Lokasi ditolak.");
    }

    // Urutan anti-yatim: semua validasi selesai -> unggah foto ->
    // insert catatan. Bila unggah gagal, tidak ada catatan; bila insert
    // gagal (termasuk konflik unik duplikat), foto dihapus kembali.
    const photoKey = await options.photoStore.put(
      newSelfieKey(time.date, input.photoExtension),
      input.photoBytes,
      input.photoContentType,
    );

    const record: AttendanceRecord = {
      id: newId(),
      userId: user.id,
      date: time.date,
      type,
      recordedAt: now().toISOString(),
      latitude,
      longitude,
      accuracyMeters,
      distanceMeters: Math.round(location.distanceMeters * 10) / 10,
      photoKey,
      photoContentType: input.photoContentType,
      photoSizeBytes: input.photoBytes.byteLength,
      photoSha256:
        input.photoBytes.byteLength > 0 ? await sha256Hex(input.photoBytes) : null,
      photoDeletedAt: null,
      mockLocation,
      status: location.isSuspicious && type === "masuk" ? "perlu_verifikasi" : time.status,
      isSuspicious: location.isSuspicious,
      suspiciousReasons: location.suspiciousReasons,
      note: null,
    };

    try {
      const saved = await options.store.insertAttendance(record);
      if (type === "masuk") {
        // Kehadiran nyata menimpa alfa yang terlanjur ditandai hari ini.
        try {
          await options.store.deleteDayStatus(user.id, time.date, "alfa");
        } catch (deleteErr) {
          console.error("Gagal menghapus status alfa setelah absen masuk:", deleteErr);
        }
      }
      return json(
        {
          record: saved,
          timeLabel: time.timeLabel,
          message:
            saved.status === "perlu_verifikasi"
              ? "Absensi tercatat dan perlu verifikasi wali kelas."
              : type === "masuk"
                ? saved.status === "terlambat"
                  ? "Absensi masuk tercatat (terlambat)."
                  : "Absensi masuk tercatat tepat waktu."
                : "Absensi pulang tercatat.",
        },
        201,
      );
    } catch (err) {
      // Rollback foto agar tidak ada berkas yatim di bucket privat.
      try {
        await options.photoStore.delete(photoKey);
      } catch (deleteErr) {
        console.error("Gagal menghapus foto yatim setelah insert gagal:", deleteErr);
      }
      if (err instanceof DuplicateAttendanceError) {
        return error(409, "DUPLICATE", err.message);
      }
      throw err;
    }
  }

  const handle = async (request: Request): Promise<Response> => {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const method = request.method.toUpperCase();

    try {
      if (method === "GET" && path === "/health") {
        const settings = await options.store.getSettings();
        const demoMode = options.demoMode ?? false;
        return json({
          ok: true,
          service: "absensi-taruna-api",
          school: settings.schoolName,
          mode: demoMode ? "demo" : "production",
          demoMode,
          ...(demoMode
            ? {
                warning:
                  "MODE DEMO lokal: data in-memory, bukan Neon/B2. Jangan dipakai untuk taruna asli.",
              }
            : {}),
          schoolLocationSet:
            settings.schoolLatitude !== null && settings.schoolLongitude !== null,
        });
      }

      if (method === "POST" && path === "/auth/login") return await handleLogin(request);

      const userOrError = await requireUser(request);
      if (isResponse(userOrError)) return userOrError;
      const user = userOrError;

      if (method === "GET" && path === "/me") {
        return json({ user: publicUser(user) });
      }

      if (method === "POST" && path === "/auth/change-password") {
        const body = await readJson(request);
        const current = typeof body?.currentPassword === "string" ? body.currentPassword : "";
        const next = typeof body?.newPassword === "string" ? body.newPassword : "";
        if (next.length < 8) {
          return error(400, "VALIDATION", "Password baru minimal 8 karakter.");
        }
        if (!(await verifyPassword(current, user.passwordHash))) {
          return error(401, "INVALID_CREDENTIALS", "Password saat ini salah.");
        }
        await options.store.updateUserPassword(user.id, await hashPassword(next));
        return json({ ok: true, message: "Password berhasil diganti." });
      }

      if (method === "GET" && path === "/attendance/today") {
        const settings = await options.store.getSettings();
        const { date } = schoolDateTime(now(), settings.timezone);
        const [records, dayStatuses, leaveRequests] = await Promise.all([
          options.store.listAttendance({ userId: user.id, date }),
          options.store.listDayStatuses({ userId: user.id, date }),
          options.store.listLeaveRequests(user.id),
        ]);
        return json({
          date,
          settings: publicSettings(settings),
          records,
          dayStatus: dayStatuses[0] ?? null,
          leave: leaveRequests.find((l) => l.date === date) ?? null,
        });
      }

      if (method === "POST" && path === "/attendance/check-in") {
        return await handleAttendance(request, user, "masuk");
      }
      if (method === "POST" && path === "/attendance/check-out") {
        return await handleAttendance(request, user, "pulang");
      }

      if (method === "GET" && path === "/attendance/history") {
        const settings = await options.store.getSettings();
        const { date: today } = schoolDateTime(now(), settings.timezone);
        const hasRange = url.searchParams.has("from") || url.searchParams.has("to");
        const range = parseRange(url, today);
        if (range instanceof Response) return range;
        // Tanpa from/to perilaku lama dipertahankan: seluruh riwayat.
        const from = hasRange ? range.from : undefined;
        const to = hasRange ? range.to : undefined;
        const target = await resolveTargetTaruna(user, url);
        if (target instanceof Response) return target;
        const [records, dayStatuses, leaveRequests] = await Promise.all([
          options.store.listAttendance({ userId: target.id, from, to }),
          options.store.listDayStatuses({ userId: target.id, from, to }),
          options.store.listLeaveRequests(target.id),
        ]);
        const days = buildDailyEntries({ records, dayStatuses, leaveRequests })
          .filter((entry) => (!from || entry.date >= from) && (!to || entry.date <= to))
          .reverse()
          .map(dailyEntryJson);
        return json({ records, dayStatuses, days, from: from ?? null, to: to ?? null });
      }

      // Statistik kehadiran rentang tanggal (bawaan bulan ini).
      if (method === "GET" && path === "/attendance/statistics") {
        const settings = await options.store.getSettings();
        const { date: today } = schoolDateTime(now(), settings.timezone);
        const range = parseRange(url, today);
        if (range instanceof Response) return range;
        const target = await resolveTargetTaruna(user, url);
        if (target instanceof Response) return target;
        const statistics = await statisticsForUser(
          options.store,
          target.id,
          range.from,
          range.to,
        );
        return json({ userId: target.id, nit: target.nit, ...statistics });
      }

      // Titik absen + jam untuk aplikasi (semua peran yang login).
      // Koordinat sekolah memang dibagikan ke aplikasi agar taruna dapat
      // melihat jarak/radius sebelum absen; keputusan akhir tetap server.
      if (method === "GET" && path === "/settings/location") {
        const settings = await options.store.getSettings();
        return json({
          schoolName: settings.schoolName,
          schoolLatitude: settings.schoolLatitude,
          schoolLongitude: settings.schoolLongitude,
          latitude: settings.schoolLatitude,
          longitude: settings.schoolLongitude,
          schoolLocationSet:
            settings.schoolLatitude !== null && settings.schoolLongitude !== null,
          radiusMeters: settings.radiusMeters,
          checkInOpensAt: settings.checkInOpensAt,
          onTimeUntil: settings.onTimeUntil,
          checkOutOpensAt: settings.checkOutOpensAt,
          timezone: settings.timezone,
          schoolDays: settings.schoolDays,
        });
      }

      // Ringkasan dashboard sesuai peran.
      if (method === "GET" && path === "/dashboard/summary") {
        const settings = await options.store.getSettings();
        const { date: today } = schoolDateTime(now(), settings.timezone);

        if (user.role === "taruna") {
          const [records, dayStatuses, leaveRequests] = await Promise.all([
            options.store.listAttendance({ userId: user.id, date: today }),
            options.store.listDayStatuses({ userId: user.id, date: today }),
            options.store.listLeaveRequests(user.id),
          ]);
          const leave = leaveRequests.find((l) => l.date === today) ?? null;
          const checkIn = records.find((r) => r.type === "masuk") ?? null;
          const checkOut = records.find((r) => r.type === "pulang") ?? null;
          const dayStatus = dayStatuses[0] ?? null;
          const statistics = await statisticsForUser(
            options.store,
            user.id,
            `${today.slice(0, 7)}-01`,
            today,
          );
          return json({
            role: user.role,
            date: today,
            today: {
              checkIn,
              checkOut,
              leave,
              dayStatus,
              status: checkIn
                ? checkIn.status
                : (dayStatus?.status ??
                  (leave?.status === "disetujui" ? leave.kind : null)),
            },
            statistics,
          });
        }

        // Guru dibatasi kelasnya; admin semua (boleh ?class= nama/id kelas).
        const classParam =
          url.searchParams.get("class") ?? url.searchParams.get("class_id");
        let classFilter: string | undefined;
        if (user.role === "guru") {
          if (classParam && classParam !== user.classId && classParam !== user.className) {
            return error(403, "FORBIDDEN", "Kelas ini bukan tanggung jawab Anda.");
          }
          classFilter = user.classId ?? "__tanpa_kelas__";
        } else {
          classFilter = classParam ?? undefined;
        }
        const [taruna, records, dayStatuses, pending] = await Promise.all([
          options.store.listUsers({ role: "taruna", classId: classFilter }),
          options.store.listAttendance({ date: today, classId: classFilter }),
          options.store.listDayStatuses({ date: today, classId: classFilter }),
          options.store.listAllLeaveRequests({
            status: "menunggu",
            classId: classFilter,
          }),
        ]);
        const active = taruna.filter((t) => t.isActive);
        const activeIds = new Set(active.map((t) => t.id));
        const entriesByUser = new Map<string, DailyEntry[]>();
        const approvedLeaves = await options.store.listAllLeaveRequests({
          status: "disetujui",
          classId: classFilter,
          from: today,
          to: today,
        });
        for (const tarunaUser of active) {
          entriesByUser.set(
            tarunaUser.id,
            buildDailyEntries({
              records: records.filter((r) => r.userId === tarunaUser.id),
              dayStatuses: dayStatuses.filter((d) => d.userId === tarunaUser.id),
              leaveRequests: approvedLeaves.filter((l) => l.userId === tarunaUser.id),
            }),
          );
        }
        const counts = { hadir: 0, terlambat: 0, izin: 0, sakit: 0, alfa: 0 };
        let accounted = 0;
        for (const entries of entriesByUser.values()) {
          const entry = entries.find((e) => e.date === today);
          if (!entry) continue;
          accounted += 1;
          if (entry.status === "hadir" || entry.status === "perlu_verifikasi") {
            counts.hadir += 1;
          } else {
            counts[entry.status] += 1;
          }
        }
        return json({
          role: user.role,
          date: today,
          classId: user.role === "guru" ? user.classId : (classFilter ?? null),
          className: user.role === "guru" ? user.className : (classParam ?? null),
          totalTaruna: active.length,
          ...counts,
          belumAbsen: Math.max(0, activeIds.size - accounted),
          pendingLeave: pending.length,
        });
      }

      if (method === "POST" && path === "/leave-requests") {
        if (user.role !== "taruna") {
          return error(403, "FORBIDDEN", "Pengajuan izin/sakit hanya untuk taruna.");
        }
        const body = await readJson(request);
        const date = typeof body?.date === "string" ? body.date : "";
        const kind = body?.kind === "sakit" ? "sakit" : body?.kind === "izin" ? "izin" : null;
        const reason = typeof body?.reason === "string" ? body.reason.trim() : "";
        if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || !kind || reason.length < 3) {
          return error(400, "VALIDATION", "Tanggal, jenis izin/sakit, dan keterangan wajib diisi.");
        }
        try {
          const created = await options.store.insertLeaveRequest({
            id: newId(),
            userId: user.id,
            date,
            kind,
            reason,
            status: "menunggu",
            createdAt: now().toISOString(),
            reviewedBy: null,
            reviewedAt: null,
            reviewNote: null,
          });
          return json({ leaveRequest: created }, 201);
        } catch (err) {
          if (err instanceof DuplicateLeaveError) {
            return error(409, "DUPLICATE_LEAVE", err.message);
          }
          throw err;
        }
      }

      if (method === "GET" && path === "/leave-requests") {
        return json({ leaveRequests: await options.store.listLeaveRequests(user.id) });
      }

      // --- Area guru/admin ---
      if (path.startsWith("/admin/")) {
        if (user.role === "taruna") {
          return error(403, "FORBIDDEN", "Area ini khusus wali kelas/admin.");
        }
        // Guru hanya melihat kelas tanggung jawabnya; admin melihat semua.
        // Guru tanpa kelas yang ditetapkan tidak melihat data taruna mana pun.
        const guruClassFilter =
          user.role === "guru" ? (user.classId ?? "__tanpa_kelas__") : undefined;

        if (method === "GET" && path === "/admin/attendance") {
          const date = url.searchParams.get("date") ?? undefined;
          const classId = guruClassFilter ?? url.searchParams.get("class_id") ?? undefined;
          const records = await options.store.listAttendance({ date, classId });
          return json({ records });
        }

        // Foto selfie dari bucket privat, hanya guru kelasnya/admin.
        const photoMatch = path.match(/^\/admin\/attendance\/([^/]+)\/photo$/);
        if (method === "GET" && photoMatch) {
          const record = await options.store.getAttendanceById(
            decodeURIComponent(photoMatch[1] ?? ""),
          );
          if (!record) return error(404, "NOT_FOUND", "Catatan absensi tidak ditemukan.");
          if (!canAccessClass(user, record.classId)) {
            return error(403, "FORBIDDEN", "Foto ini bukan dari kelas tanggung jawab Anda.");
          }
          if (!record.photoKey || record.photoDeletedAt) {
            return error(404, "PHOTO_GONE", "Foto selfie sudah dihapus masa simpan.");
          }
          const photo = await options.photoStore.get(record.photoKey);
          if (!photo) return error(404, "PHOTO_GONE", "Berkas foto tidak ditemukan.");
          return new Response(photo.body as BodyInit, {
            headers: {
              "content-type": photo.contentType || "image/jpeg",
              "cache-control": "private, no-store",
              "x-content-type-options": "nosniff",
              "content-disposition": "inline",
              ...(photo.sizeBytes !== null
                ? { "content-length": String(photo.sizeBytes) }
                : {}),
            },
          });
        }

        const patchMatch = path.match(/^\/admin\/attendance\/([^/]+)$/);
        if (method === "PATCH" && patchMatch) {
          const existing = await options.store.getAttendanceById(
            decodeURIComponent(patchMatch[1] ?? ""),
          );
          if (!existing) return error(404, "NOT_FOUND", "Catatan absensi tidak ditemukan.");
          if (!canAccessClass(user, existing.classId)) {
            return error(403, "FORBIDDEN", "Catatan ini bukan dari kelas tanggung jawab Anda.");
          }
          const body = await readJson(request);
          const status = body?.status;
          const note = typeof body?.note === "string" ? body.note : undefined;
          const allowed = ["tepat_waktu", "terlambat", "pulang", "perlu_verifikasi"];
          if (status !== undefined && !allowed.includes(status as string)) {
            return error(400, "VALIDATION", "Status tidak dikenal.");
          }
          const updated = await options.store.updateAttendance(existing.id, {
            ...(status !== undefined
              ? { status: status as AttendanceRecord["status"] }
              : {}),
            ...(note !== undefined ? { note } : {}),
          });
          if (!updated) return error(404, "NOT_FOUND", "Catatan absensi tidak ditemukan.");
          await options.store.insertAuditLog({
            id: newId(),
            actorId: user.id,
            action: "attendance.update",
            objectType: "attendance_record",
            objectId: updated.id,
            detail: JSON.stringify({ status, note }),
            createdAt: now().toISOString(),
          });
          return json({ record: updated });
        }

        // Daftar pengajuan izin/sakit untuk persetujuan (guru: kelasnya).
        if (method === "GET" && path === "/admin/leave-requests") {
          const statusParam = url.searchParams.get("status");
          if (
            statusParam !== null &&
            !["menunggu", "disetujui", "ditolak"].includes(statusParam)
          ) {
            return error(400, "VALIDATION", "Status pengajuan tidak dikenal.");
          }
          const classFilter =
            guruClassFilter ??
            url.searchParams.get("class") ??
            url.searchParams.get("class_id") ??
            undefined;
          const leaveRequests = await options.store.listAllLeaveRequests({
            status: (statusParam as LeaveStatus | null) ?? undefined,
            classId: classFilter,
          });
          return json({ leaveRequests });
        }

        // Setujui/tolak pengajuan. Hanya yang masih menunggu (seperti
        // referensi); persetujuan mencatat status harian izin/sakit
        // kecuali taruna ternyata sudah absen masuk hari itu.
        const leavePatchMatch = path.match(/^\/admin\/leave-requests\/([^/]+)$/);
        if (method === "PATCH" && leavePatchMatch) {
          const existing = await options.store.getLeaveRequestById(
            decodeURIComponent(leavePatchMatch[1] ?? ""),
          );
          if (!existing) {
            return error(404, "NOT_FOUND", "Pengajuan izin tidak ditemukan.");
          }
          if (!canAccessClass(user, existing.classId)) {
            return error(
              403,
              "FORBIDDEN",
              "Pengajuan ini bukan dari kelas tanggung jawab Anda.",
            );
          }
          const body = await readJson(request);
          const status = body?.status;
          if (status !== "disetujui" && status !== "ditolak") {
            return error(400, "VALIDATION", "Status harus disetujui atau ditolak.");
          }
          const note =
            typeof body?.note === "string" && body.note.trim()
              ? body.note.trim()
              : null;
          if (note && note.length > 500) {
            return error(400, "VALIDATION", "Catatan maksimal 500 karakter.");
          }
          if (existing.status !== "menunggu") {
            return error(409, "ALREADY_REVIEWED", "Pengajuan ini sudah diproses.");
          }
          const reviewedAt = now().toISOString();
          const updated = await options.store.updateLeaveRequest(existing.id, {
            status,
            reviewedBy: user.id,
            reviewedAt,
            reviewNote: note,
          });
          if (!updated) {
            return error(404, "NOT_FOUND", "Pengajuan izin tidak ditemukan.");
          }
          let dayStatus: DayStatus | null = null;
          if (status === "disetujui") {
            const checkIn = await options.store.getAttendance(
              existing.userId,
              existing.date,
              "masuk",
            );
            if (!checkIn) {
              dayStatus = await options.store.upsertDayStatus({
                userId: existing.userId,
                date: existing.date,
                status: existing.kind,
                source: "leave_approval",
                leaveRequestId: existing.id,
                note: existing.reason,
                createdBy: user.id,
                nowIso: reviewedAt,
              });
            }
          }
          await audit(
            user,
            status === "disetujui" ? "leave.approve" : "leave.reject",
            "leave_request",
            existing.id,
            {
              userId: existing.userId,
              date: existing.date,
              kind: existing.kind,
              note,
              dayStatusRecorded: dayStatus !== null,
            },
          );
          const withUser = await options.store.getLeaveRequestById(existing.id);
          return json({ leaveRequest: withUser ?? updated, dayStatus });
        }

        // Daftar akun: admin semua; guru hanya taruna kelasnya.
        if (method === "GET" && path === "/admin/users") {
          const roleParam = url.searchParams.get("role");
          if (
            roleParam !== null &&
            !["taruna", "guru", "admin"].includes(roleParam)
          ) {
            return error(400, "VALIDATION", "Peran tidak dikenal.");
          }
          const q = url.searchParams.get("q") ?? undefined;
          if (q && q.length > 100) {
            return error(400, "VALIDATION", "Kata pencarian terlalu panjang.");
          }
          const users =
            user.role === "guru"
              ? await options.store.listUsers({
                  role: "taruna",
                  classId: guruClassFilter,
                  q,
                })
              : await options.store.listUsers({
                  role: (roleParam as Role | null) ?? undefined,
                  classId:
                    url.searchParams.get("class") ??
                    url.searchParams.get("class_id") ??
                    undefined,
                  q,
                });
          return json({ users: users.map(publicUser) });
        }

        // Ubah akun: admin semua; guru hanya taruna kelasnya dan terbatas
        // (nama/jenis kelamin; tidak memindah kelas, tidak menonaktifkan).
        // :id menerima UUID pengguna atau NIT (seperti reset-password lama).
        const userPatchMatch = path.match(/^\/admin\/users\/([^/]+)$/);
        if (method === "PATCH" && userPatchMatch) {
          const key = decodeURIComponent(userPatchMatch[1] ?? "");
          const target =
            (await options.store.getUserById(key)) ??
            (await options.store.getUserByNit(key));
          if (!target) return error(404, "NOT_FOUND", "Pengguna tidak ditemukan.");
          if (user.role === "guru") {
            if (target.role !== "taruna" || !canAccessClass(user, target.classId)) {
              return error(
                403,
                "FORBIDDEN",
                "Wali kelas hanya dapat mengubah taruna kelasnya.",
              );
            }
          }
          const body = await readJson(request);
          if (!body) return error(400, "VALIDATION", "Isi permintaan harus JSON.");
          const patch: UpdateUserInput = {};
          if (body.name !== undefined) {
            if (
              typeof body.name !== "string" ||
              !body.name.trim() ||
              body.name.trim().length > 100
            ) {
              return error(400, "VALIDATION", "Nama wajib diisi, maksimal 100 karakter.");
            }
            patch.name = body.name.trim();
          }
          if (body.gender !== undefined) {
            if (body.gender !== null && body.gender !== "L" && body.gender !== "P") {
              return error(400, "VALIDATION", "Jenis kelamin harus L, P, atau kosong.");
            }
            if (target.role !== "taruna" && body.gender !== null) {
              return error(
                400,
                "VALIDATION",
                "Jenis kelamin hanya untuk taruna.",
              );
            }
            patch.gender = body.gender as Gender | null;
          }
          if (body.className !== undefined) {
            if (body.className !== null && typeof body.className !== "string") {
              return error(400, "VALIDATION", "Kelas tidak valid.");
            }
            const className =
              typeof body.className === "string" && body.className.trim()
                ? body.className.trim()
                : null;
            if (target.role === "taruna" && !className) {
              return error(400, "VALIDATION", "Kelas wajib diisi untuk taruna.");
            }
            if (target.role === "guru" && !className) {
              return error(400, "VALIDATION", "Kelas wajib diisi untuk wali kelas.");
            }
            if (target.role === "admin" && className) {
              return error(400, "VALIDATION", "Akun admin tidak memiliki kelas.");
            }
            if (user.role === "guru" && className !== user.className) {
              return error(
                403,
                "FORBIDDEN",
                "Wali kelas tidak dapat memindah taruna ke kelas lain.",
              );
            }
            patch.className = className;
          }
          if (body.isActive !== undefined) {
            if (typeof body.isActive !== "boolean") {
              return error(400, "VALIDATION", "isActive harus true atau false.");
            }
            if (user.role === "guru") {
              return error(
                403,
                "FORBIDDEN",
                "Menonaktifkan akun hanya dapat dilakukan admin.",
              );
            }
            if (target.id === user.id && body.isActive === false) {
              return error(400, "VALIDATION", "Tidak dapat menonaktifkan akun sendiri.");
            }
            patch.isActive = body.isActive;
          }
          if (Object.keys(patch).length === 0) {
            return error(400, "VALIDATION", "Tidak ada perubahan yang dikirim.");
          }
          const updated = await options.store.updateUser(target.id, patch);
          if (!updated) return error(404, "NOT_FOUND", "Pengguna tidak ditemukan.");
          await audit(user, "user.update", "user", target.id, {
            nit: target.nit,
            role: target.role,
            changed: Object.keys(patch),
            patch,
          });
          return json({ user: publicUser(updated) });
        }

        // Daftar kelas + jumlah taruna aktif (guru: kelasnya saja).
        if (method === "GET" && path === "/admin/classes") {
          const classes = await options.store.listClasses();
          const visible =
            user.role === "guru"
              ? classes.filter(
                  (c) => c.id === user.classId || c.name === user.className,
                )
              : classes;
          return json({
            classes: visible.map((c) => ({
              id: c.id,
              name: c.name,
              className: c.name,
              tarunaCount: c.tarunaCount,
              totalTaruna: c.tarunaCount,
            })),
          });
        }

        if (method === "GET" && path === "/admin/settings") {
          return json({ settings: await options.store.getSettings() });
        }

        if (method === "PATCH" && path === "/admin/settings") {
          if (user.role !== "admin") {
            return error(403, "FORBIDDEN", "Pengaturan hanya dapat diubah admin.");
          }
          const body = await readJson(request);
          if (!body) return error(400, "VALIDATION", "Isi permintaan harus JSON.");
          const patch = validateSettingsPatch(body);
          if (!patch) return error(400, "VALIDATION", "Pengaturan tidak valid.");
          const updated = await options.store.updateSettings(patch);
          await options.store.insertAuditLog({
            id: newId(),
            actorId: user.id,
            action: "settings.update",
            objectType: "attendance_settings",
            objectId: "default",
            detail: JSON.stringify(patch),
            createdAt: now().toISOString(),
          });
          return json({ settings: updated });
        }

        // Buat akun taruna/guru/admin (admin saja). Password awal acak
        // dikembalikan SEKALI di respons bila tidak ditentukan; wajib
        // diganti saat login pertama.
        if (method === "POST" && path === "/admin/users") {
          if (user.role !== "admin") {
            return error(403, "FORBIDDEN", "Membuat akun hanya dapat dilakukan admin.");
          }
          const body = await readJson(request);
          const nit = typeof body?.nit === "string" ? body.nit.trim() : "";
          const name = typeof body?.name === "string" ? body.name.trim() : "";
          const role =
            body?.role === "guru" || body?.role === "admin" ? body.role : "taruna";
          const className =
            typeof body?.className === "string" && body.className.trim()
              ? body.className.trim()
              : null;
          const givenPassword =
            typeof body?.password === "string" && body.password ? body.password : null;
          const gender =
            body?.gender === "L" || body?.gender === "P"
              ? (body.gender as Gender)
              : body?.gender === undefined || body?.gender === null
                ? null
                : "tidak-valid";
          if (!nit || !name) return error(400, "VALIDATION", "NIT dan nama wajib diisi.");
          if (role === "taruna" && !className) {
            return error(400, "VALIDATION", "Kelas wajib diisi untuk taruna.");
          }
          if (role === "guru" && !className) {
            return error(400, "VALIDATION", "Kelas wajib diisi untuk wali kelas.");
          }
          if (givenPassword && givenPassword.length < 8) {
            return error(400, "VALIDATION", "Password awal minimal 8 karakter.");
          }
          if (gender === "tidak-valid" || (role !== "taruna" && gender !== null)) {
            return error(
              400,
              "VALIDATION",
              "Jenis kelamin harus L atau P dan hanya untuk taruna.",
            );
          }
          const initialPassword = givenPassword ?? generateInitialPassword();
          try {
            const created = await options.store.createUser({
              nit,
              name,
              role,
              className,
              gender,
              passwordHash: await hashPassword(initialPassword),
              mustChangePassword: true,
            });
            await options.store.insertAuditLog({
              id: newId(),
              actorId: user.id,
              action: "user.create",
              objectType: "user",
              objectId: created.id,
              detail: JSON.stringify({ nit, role, className }),
              createdAt: now().toISOString(),
            });
            return json(
              {
                user: publicUser(created),
                ...(givenPassword ? {} : { initialPassword }),
                message:
                  "Akun dibuat. Sampaikan password awal secara langsung; wajib diganti saat login pertama.",
              },
              201,
            );
          } catch (err) {
            if (err instanceof DuplicateUserError) {
              return error(409, "DUPLICATE_USER", err.message);
            }
            throw err;
          }
        }

        // Reset password lupa: admin semua, guru hanya taruna kelasnya.
        const resetMatch = path.match(/^\/admin\/users\/([^/]+)\/reset-password$/);
        if (method === "POST" && resetMatch) {
          const target = await options.store.getUserByNit(
            decodeURIComponent(resetMatch[1] ?? ""),
          );
          if (!target) return error(404, "NOT_FOUND", "Pengguna tidak ditemukan.");
          if (user.role === "guru" && !canAccessClass(user, target.classId)) {
            return error(403, "FORBIDDEN", "Taruna ini bukan dari kelas tanggung jawab Anda.");
          }
          const body = await readJson(request);
          const givenPassword =
            typeof body?.newPassword === "string" && body.newPassword
              ? body.newPassword
              : null;
          if (givenPassword && givenPassword.length < 8) {
            return error(400, "VALIDATION", "Password baru minimal 8 karakter.");
          }
          const newPassword = givenPassword ?? generateInitialPassword();
          await options.store.updateUserPassword(
            target.id,
            await hashPassword(newPassword),
            true,
          );
          await options.store.insertAuditLog({
            id: newId(),
            actorId: user.id,
            action: "user.reset_password",
            objectType: "user",
            objectId: target.id,
            detail: JSON.stringify({ nit: target.nit }),
            createdAt: now().toISOString(),
          });
          return json({
            ok: true,
            ...(givenPassword ? {} : { initialPassword: newPassword }),
            message:
              "Password direset. Sampaikan secara langsung; wajib diganti saat login berikutnya.",
          });
        }

        // Pemicu manual retensi selfie (admin saja, terautentikasi).
        // dryRun=true hanya menghitung kandidat tanpa menghapus.
        if (method === "POST" && path === "/admin/maintenance/photo-retention") {
          if (user.role !== "admin") {
            return error(403, "FORBIDDEN", "Retensi foto hanya dapat dijalankan admin.");
          }
          const body = await readJson(request);
          const settings = await options.store.getSettings();
          const result = await runPhotoRetention({
            store: options.store,
            photoStore: options.photoStore,
            retentionDays:
              options.retentionDaysOverride ?? settings.selfieRetentionDays,
            now: now(),
            dryRun: body?.dryRun === true,
          });
          if (!result.dryRun) {
            await options.store.insertAuditLog({
              id: newId(),
              actorId: user.id,
              action: "photo.retention",
              objectType: "attendance_record",
              objectId: "batch",
              detail: JSON.stringify(result),
              createdAt: now().toISOString(),
            });
          }
          return json({ retention: result });
        }

        // Tandai alfa manual (admin saja). dryRun hanya menghitung.
        // Cron harian menjalankan hal yang sama setelah jam pulang.
        if (method === "POST" && path === "/admin/maintenance/mark-alpha") {
          if (user.role !== "admin") {
            return error(403, "FORBIDDEN", "Penandaan alfa hanya dapat dijalankan admin.");
          }
          const body = await readJson(request);
          const date =
            typeof body?.date === "string" && body.date ? body.date : undefined;
          if (date !== undefined && !isValidDateString(date)) {
            return error(400, "VALIDATION", "Format tanggal harus YYYY-MM-DD yang valid.");
          }
          const settings = await options.store.getSettings();
          const result = await runMarkAlpha({
            store: options.store,
            settings,
            date,
            now: now(),
            dryRun: body?.dryRun === true,
            force: body?.force === true,
            actorId: user.id,
          });
          if (result.skippedReason === "tanggal_masa_depan") {
            return error(400, "VALIDATION", "Tanggal alfa tidak boleh di masa depan.");
          }
          if (result.skippedReason === "belum_jam_pulang" && !result.dryRun) {
            return error(
              422,
              "TOO_EARLY",
              `Alfa hari ini ditandai setelah jam pulang (${settings.checkOutOpensAt.replace(":", ".")}).`,
            );
          }
          if (!result.dryRun && !result.skippedReason) {
            await audit(user, "attendance.mark_alpha", "attendance_day_status", result.date, {
              ...result,
            });
          }
          return json({ markAlpha: result });
        }

        // Rekap satu kelas untuk layar rekap + PDF di Android.
        if (method === "GET" && path === "/admin/reports/class") {
          const settings = await options.store.getSettings();
          const { date: today } = schoolDateTime(now(), settings.timezone);
          const range = parseRange(url, today);
          if (range instanceof Response) return range;
          const classParam =
            url.searchParams.get("class") ??
            url.searchParams.get("className") ??
            url.searchParams.get("class_id");
          if (user.role === "guru") {
            if (
              classParam &&
              classParam !== user.classId &&
              classParam !== user.className
            ) {
              return error(403, "FORBIDDEN", "Kelas ini bukan tanggung jawab Anda.");
            }
            if (!user.classId && !user.className) {
              return error(403, "FORBIDDEN", "Anda belum ditetapkan ke kelas mana pun.");
            }
          } else if (!classParam) {
            return error(400, "VALIDATION", "Sertakan class (nama atau id kelas).");
          }
          const classFilter =
            user.role === "guru" ? (user.classId ?? (user.className as string)) : (classParam as string);
          const classes = await options.store.listClasses();
          const classInfo = classes.find(
            (c) => c.id === classFilter || c.name === classFilter,
          );
          if (!classInfo) return error(404, "NOT_FOUND", "Kelas tidak ditemukan.");
          const [taruna, records, dayStatuses, approvedLeaves] = await Promise.all([
            options.store.listUsers({ role: "taruna", classId: classInfo.id }),
            options.store.listAttendance({
              from: range.from,
              to: range.to,
              classId: classInfo.id,
            }),
            options.store.listDayStatuses({
              from: range.from,
              to: range.to,
              classId: classInfo.id,
            }),
            options.store.listAllLeaveRequests({
              status: "disetujui",
              classId: classInfo.id,
              from: range.from,
              to: range.to,
            }),
          ]);
          const active = taruna
            .filter((t) => t.isActive)
            .sort((a, b) => a.name.localeCompare(b.name));
          const rows = [];
          const dailyRecords: Array<Record<string, unknown>> = [];
          for (const tarunaUser of active) {
            const entries = buildDailyEntries({
              records: records.filter((r) => r.userId === tarunaUser.id),
              dayStatuses: dayStatuses.filter((d) => d.userId === tarunaUser.id),
              leaveRequests: approvedLeaves.filter((l) => l.userId === tarunaUser.id),
            });
            const statistics = computeStatistics(entries, range.from, range.to);
            rows.push({
              userId: tarunaUser.id,
              nit: tarunaUser.nit,
              name: tarunaUser.name,
              gender: tarunaUser.gender,
              className: classInfo.name,
              hadir: statistics.hadir,
              terlambat: statistics.terlambat,
              izin: statistics.izin,
              sakit: statistics.sakit,
              alfa: statistics.alfa,
              total: statistics.total,
              percentage: statistics.percentage,
            });
            for (const entry of entries) {
              dailyRecords.push({
                userId: tarunaUser.id,
                nit: tarunaUser.nit,
                name: tarunaUser.name,
                className: classInfo.name,
                ...dailyEntryJson(entry),
              });
            }
          }
          dailyRecords.sort(
            (a, b) =>
              String(a.date).localeCompare(String(b.date)) ||
              String(a.name).localeCompare(String(b.name)),
          );
          const summary = rows.reduce(
            (acc, row) => ({
              hadir: acc.hadir + row.hadir,
              terlambat: acc.terlambat + row.terlambat,
              izin: acc.izin + row.izin,
              sakit: acc.sakit + row.sakit,
              alfa: acc.alfa + row.alfa,
              total: acc.total + row.total,
            }),
            { hadir: 0, terlambat: 0, izin: 0, sakit: 0, alfa: 0, total: 0 },
          );
          return json({
            classId: classInfo.id,
            className: classInfo.name,
            from: range.from,
            to: range.to,
            rows,
            records: dailyRecords,
            summary: {
              ...summary,
              percentage:
                summary.total > 0
                  ? Math.round(
                      ((summary.hadir + summary.terlambat) / summary.total) * 1000,
                    ) / 10
                  : 0,
            },
          });
        }

        if (method === "GET" && path === "/admin/reports/export") {
          const from = url.searchParams.get("from") ?? undefined;
          const to = url.searchParams.get("to") ?? undefined;
          const classId = guruClassFilter ?? url.searchParams.get("class_id") ?? undefined;
          const [records, dayStatuses] = await Promise.all([
            options.store.listAttendance({ from, to, classId }),
            options.store.listDayStatuses({ from, to, classId }),
          ]);
          const header = "tanggal,nit,nama,kelas,jenis,waktu_server,status,jarak_meter,mencurigakan";
          const lines = records.map((r) =>
            [
              r.date,
              r.nit,
              csvCell(r.userName),
              csvCell(r.className ?? ""),
              r.type,
              r.recordedAt,
              r.status,
              String(r.distanceMeters),
              r.isSuspicious ? "ya" : "tidak",
            ].join(","),
          );
          // Status harian izin/sakit/alfa ikut diekspor sebagai jenis
          // "harian" agar rekap CSV lengkap; header tidak berubah.
          for (const d of dayStatuses) {
            lines.push(
              [
                d.date,
                d.nit,
                csvCell(d.userName),
                csvCell(d.className ?? ""),
                "harian",
                d.updatedAt,
                d.status,
                "",
                "tidak",
              ].join(","),
            );
          }
          lines.sort();
          return new Response([header, ...lines].join("\n"), {
            headers: {
              "content-type": "text/csv; charset=utf-8",
              "content-disposition": "attachment; filename=laporan-absensi.csv",
            },
          });
        }
      }

      return error(404, "NOT_FOUND", "Endpoint tidak ditemukan.");
    } catch (err) {
      console.error(err);
      return error(500, "INTERNAL", "Terjadi kesalahan di server.");
    }
  };

  // CORS hanya untuk origin dashboard yang dikonfigurasi (bukan wildcard),
  // karena endpoint memakai token Bearer. Aplikasi Android tidak butuh CORS.
  const corsOrigins = new Set(options.corsOrigins ?? []);
  return async (request: Request): Promise<Response> => {
    const origin = request.headers.get("origin");
    const originAllowed = origin !== null && corsOrigins.has(origin);
    if (request.method.toUpperCase() === "OPTIONS") {
      if (!originAllowed) {
        return error(403, "CORS_FORBIDDEN", "Origin dashboard tidak diizinkan.");
      }
      return new Response(null, {
        status: 204,
        headers: {
          "access-control-allow-origin": origin as string,
          "access-control-allow-methods": "GET, POST, PATCH, OPTIONS",
          "access-control-allow-headers": "authorization, content-type",
          "access-control-max-age": "600",
          vary: "Origin",
        },
      });
    }
    const response = await handle(request);
    if (!originAllowed) return response;
    const headers = new Headers(response.headers);
    headers.set("access-control-allow-origin", origin as string);
    headers.set("vary", "Origin");
    return new Response(response.body, {
      status: response.status,
      statusText: response.statusText,
      headers,
    });
  };
}

function publicSettings(settings: SchoolSettings): Record<string, unknown> {
  // Koordinat sekolah tidak perlu disebar ke aplikasi taruna.
  const { schoolLatitude, schoolLongitude, ...rest } = settings;
  return {
    ...rest,
    schoolLocationSet: schoolLatitude !== null && schoolLongitude !== null,
  };
}

function csvCell(value: string): string {
  return /[",\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value;
}

function validateSettingsPatch(body: Record<string, unknown>): Partial<SchoolSettings> | null {
  const patch: Partial<SchoolSettings> = {};
  const timeFields = ["checkInOpensAt", "onTimeUntil", "checkOutOpensAt"] as const;
  for (const field of timeFields) {
    if (body[field] !== undefined) {
      if (typeof body[field] !== "string" || !/^([01]\d|2[0-3]):[0-5]\d$/.test(body[field])) {
        return null;
      }
      patch[field] = body[field];
    }
  }
  if (body.radiusMeters !== undefined) {
    if (typeof body.radiusMeters !== "number" || body.radiusMeters < 25 || body.radiusMeters > 2000) {
      return null;
    }
    patch.radiusMeters = body.radiusMeters;
  }
  if (body.schoolLatitude !== undefined) {
    if (body.schoolLatitude !== null && !isValidLatitude(body.schoolLatitude)) return null;
    patch.schoolLatitude = body.schoolLatitude as number | null;
  }
  if (body.schoolLongitude !== undefined) {
    if (body.schoolLongitude !== null && !isValidLongitude(body.schoolLongitude)) return null;
    patch.schoolLongitude = body.schoolLongitude as number | null;
  }
  if (body.schoolDays !== undefined) {
    if (
      !Array.isArray(body.schoolDays) ||
      body.schoolDays.length === 0 ||
      body.schoolDays.some(
        (day) => !Number.isInteger(day) || (day as number) < 1 || (day as number) > 7,
      )
    ) {
      return null;
    }
    patch.schoolDays = [...new Set(body.schoolDays as number[])].sort((a, b) => a - b);
  }
  if (body.selfieRetentionDays !== undefined) {
    if (
      typeof body.selfieRetentionDays !== "number" ||
      body.selfieRetentionDays < 7 ||
      body.selfieRetentionDays > 730
    ) {
      return null;
    }
    patch.selfieRetentionDays = body.selfieRetentionDays;
  }
  return patch;
}
