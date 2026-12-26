// Adapter produksi PhotoStore di atas Backblaze B2 (bucket PRIVAT),
// memakai S3-compatible API B2 dari Cloudflare Workers lewat fetch +
// AWS Signature V4 yang diimplementasikan dengan WebCrypto (tanpa SDK).
//
// Kenapa B2, bukan Cloudflare R2: R2 mewajibkan metode pembayaran untuk
// aktivasi walau masih kuota gratis, sedangkan B2 memberi 10 GB pertama
// gratis tanpa kartu. Workers + Pages tetap di Cloudflare (gratis tanpa
// kartu); hanya penyimpanan selfie yang pindah ke B2.
//
// Bucket TIDAK boleh publik. Foto hanya keluar lewat endpoint API
// terautentikasi guru/admin yang men-stream dari sini; tidak ada URL
// publik permanen untuk selfie taruna.
//
// Kekhasan B2 S3:
// - Endpoint regional: https://s3.<region>.backblazeb2.com, mis.
//   s3.us-west-004.backblazeb2.com; region tanda tangan SigV4 adalah
//   segmen <region> itu (mis. "us-west-004") dan harus cocok endpoint.
// - Alamat virtual-hosted: https://<bucket>.s3.<region>.backblazeb2.com/<key>
//   (B2 juga mendukung path-style; kita konsisten virtual-hosted).
// - Kredensial adalah Application Key biasa yang dibatasi ke bucket ini
//   (keyID = access key, applicationKey = secret), BUKAN master key.

import type { PhotoObject, PhotoStore } from "./types.ts";

export interface B2Config {
  /** Region B2, mis. "us-west-004" (segmen endpoint s3.<region>.backblazeb2.com). */
  region: string;
  /** Nama bucket privat, mis. "absensi-taruna-selfie". */
  bucket: string;
  /** keyID dari Application Key B2 (bukan master key). */
  keyId: string;
  /** applicationKey dari Application Key B2. Rahasia. */
  applicationKey: string;
}

export class B2PhotoStoreError extends Error {
  readonly status: number;
  readonly b2Code: string | null;
  constructor(status: number, b2Code: string | null) {
    // Pesan sengaja umum: jangan bocorkan kunci objek/kredensial ke klien/log.
    super(
      `Penyimpanan foto B2 menolak permintaan (HTTP ${status}` +
        `${b2Code ? `, kode ${b2Code}` : ""}). Periksa konfigurasi B2 di server.`,
    );
    this.status = status;
    this.b2Code = b2Code;
  }
}

/**
 * Turunkan region B2 dari endpoint "s3.<region>.backblazeb2.com"
 * (boleh dengan https:// dan garis miring akhir). Null bila tidak cocok.
 */
export function regionFromB2Endpoint(endpoint: string): string | null {
  const host = endpoint
    .trim()
    .replace(/^https?:\/\//i, "")
    .replace(/\/+$/, "")
    .toLowerCase();
  const match = /^s3\.([a-z]{2}-[a-z]+-\d{3})\.backblazeb2\.com$/.exec(host);
  return match ? (match[1] as string) : null;
}

const encoder = new TextEncoder();

function toHex(bytes: Uint8Array): string {
  return [...bytes].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function sha256Hex(data: Uint8Array | string): Promise<string> {
  const bytes = typeof data === "string" ? encoder.encode(data) : data;
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  return toHex(new Uint8Array(await crypto.subtle.digest("SHA-256", copy)));
}

async function hmac(key: Uint8Array, message: string): Promise<Uint8Array> {
  const keyCopy = new Uint8Array(key.byteLength);
  keyCopy.set(key);
  const cryptoKey = await crypto.subtle.importKey(
    "raw",
    keyCopy,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  return new Uint8Array(
    await crypto.subtle.sign("HMAC", cryptoKey, encoder.encode(message)),
  );
}

/** Encode satu segmen path sesuai aturan SigV4 (RFC 3986, tanpa encode "/"). */
function encodeSegment(segment: string): string {
  return encodeURIComponent(segment).replace(
    /[!'()*]/g,
    (c) => `%${c.charCodeAt(0).toString(16).toUpperCase()}`,
  );
}

export interface SignedS3Request {
  url: string;
  headers: Record<string, string>;
}

/**
 * Tanda tangani permintaan S3 (SigV4) untuk B2. Diekspor untuk tes.
 * Header yang ditandatangani: host, x-amz-content-sha256, x-amz-date,
 * dan content-type bila ada.
 */
export async function signB2Request(options: {
  method: string;
  region: string;
  bucket: string;
  key: string;
  keyId: string;
  applicationKey: string;
  payload: Uint8Array;
  contentType?: string;
  now?: Date;
}): Promise<SignedS3Request> {
  const now = options.now ?? new Date();
  const amzDate = now.toISOString().replace(/[:-]|\.\d{3}/g, "");
  const dateStamp = amzDate.slice(0, 8);
  const host = `${options.bucket}.s3.${options.region}.backblazeb2.com`;
  const canonicalUri = `/${options.key.split("/").map(encodeSegment).join("/")}`;
  const payloadHash = await sha256Hex(options.payload);

  const headerEntries: Array<[string, string]> = [
    ["host", host],
    ["x-amz-content-sha256", payloadHash],
    ["x-amz-date", amzDate],
  ];
  if (options.contentType) headerEntries.push(["content-type", options.contentType]);
  headerEntries.sort(([a], [b]) => (a < b ? -1 : 1));
  const canonicalHeaders =
    headerEntries.map(([name, value]) => `${name}:${value.trim()}\n`).join("");
  const signedHeaders = headerEntries.map(([name]) => name).join(";");

  const canonicalRequest = [
    options.method.toUpperCase(),
    canonicalUri,
    "", // query string kosong
    canonicalHeaders,
    signedHeaders,
    payloadHash,
  ].join("\n");

  const credentialScope = `${dateStamp}/${options.region}/s3/aws4_request`;
  const stringToSign = [
    "AWS4-HMAC-SHA256",
    amzDate,
    credentialScope,
    await sha256Hex(canonicalRequest),
  ].join("\n");

  let signingKey = await hmac(
    encoder.encode(`AWS4${options.applicationKey}`),
    dateStamp,
  );
  signingKey = await hmac(signingKey, options.region);
  signingKey = await hmac(signingKey, "s3");
  signingKey = await hmac(signingKey, "aws4_request");
  const signature = toHex(await hmac(signingKey, stringToSign));

  const headers: Record<string, string> = {
    authorization:
      `AWS4-HMAC-SHA256 Credential=${options.keyId}/${credentialScope}, ` +
      `SignedHeaders=${signedHeaders}, Signature=${signature}`,
    "x-amz-content-sha256": payloadHash,
    "x-amz-date": amzDate,
  };
  if (options.contentType) headers["content-type"] = options.contentType;

  return { url: `https://${host}${canonicalUri}`, headers };
}

type FetchLike = (
  url: string,
  init: { method: string; headers: Record<string, string>; body?: Uint8Array },
) => Promise<Response>;

export class B2PhotoStore implements PhotoStore {
  private readonly config: B2Config;
  private readonly fetchFn: FetchLike;
  private readonly now: () => Date;

  constructor(
    config: B2Config,
    options?: { fetchFn?: FetchLike; now?: () => Date },
  ) {
    this.config = config;
    this.fetchFn =
      options?.fetchFn ??
      ((url, init) => fetch(url, init as RequestInit));
    this.now = options?.now ?? (() => new Date());
  }

  private async request(
    method: string,
    key: string,
    payload: Uint8Array,
    contentType?: string,
  ): Promise<Response> {
    const signed = await signB2Request({
      method,
      region: this.config.region,
      bucket: this.config.bucket,
      key,
      keyId: this.config.keyId,
      applicationKey: this.config.applicationKey,
      payload,
      contentType,
      now: this.now(),
    });
    return this.fetchFn(signed.url, {
      method,
      headers: signed.headers,
      body: method === "PUT" ? payload : undefined,
    });
  }

  private async throwForError(response: Response): Promise<never> {
    let b2Code: string | null = null;
    try {
      const text = await response.text();
      const match = /<Code>([^<]+)<\/Code>/.exec(text);
      if (match) b2Code = match[1] as string;
    } catch {
      // Abaikan: pesan umum di bawah sudah cukup.
    }
    throw new B2PhotoStoreError(response.status, b2Code);
  }

  async put(key: string, data: Uint8Array, contentType: string): Promise<string> {
    const response = await this.request("PUT", key, data, contentType);
    if (!response.ok) await this.throwForError(response);
    return key;
  }

  async get(key: string): Promise<PhotoObject | null> {
    const response = await this.request("GET", key, new Uint8Array(0));
    if (response.status === 404) return null;
    if (!response.ok) await this.throwForError(response);
    const length = response.headers.get("content-length");
    return {
      body: response.body as ReadableStream<Uint8Array>,
      contentType: response.headers.get("content-type") ?? "image/jpeg",
      sizeBytes: length !== null && Number.isFinite(Number(length)) ? Number(length) : null,
    };
  }

  async delete(key: string): Promise<void> {
    const response = await this.request("DELETE", key, new Uint8Array(0));
    // 404 dianggap sudah terhapus (idempoten untuk retensi/rollback).
    if (!response.ok && response.status !== 404) {
      await this.throwForError(response);
    }
  }
}

/**
 * Kunci objek selfie yang tidak tertebak: selfie/<tahun>/<bulan>/<uuid>.<ext>
 * UUID acak mencegah orang menebak kunci foto taruna lain.
 */
export function newSelfieKey(date: string, extension: string): string {
  const [year, month] = date.split("-");
  return `selfie/${year}/${month}/${crypto.randomUUID()}.${extension}`;
}
