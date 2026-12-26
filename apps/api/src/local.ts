// Server demo lokal memakai Node (bukan untuk produksi).
// Jalankan dari root repo: npm run demo:api
// Koordinat demo memakai titik 0,0 agar tidak mengarang koordinat sekolah;
// absensi demo berhasil bila koordinat yang dikirim dekat 0,0.

import { createServer } from "node:http";
import { createApp } from "./app.ts";
import { InMemoryPhotoStore, createDemoStore } from "./store.ts";

const port = Number(process.env.PORT ?? 8787);
const useDemoCoordinates = process.env.DEMO_COORDINATES !== "off";

const store = await createDemoStore(
  useDemoCoordinates ? { schoolLatitude: 0, schoolLongitude: 0 } : {},
);
const app = createApp({
  store,
  photoStore: new InMemoryPhotoStore(),
  authSecret: "secret-demo-jangan-dipakai-produksi",
  demoMode: true,
  corsOrigins: ["http://localhost:5173", "http://127.0.0.1:5173"],
});

const server = createServer(async (req, res) => {
  const chunks: Buffer[] = [];
  for await (const chunk of req) chunks.push(chunk as Buffer);
  const body = Buffer.concat(chunks);
  const request = new Request(`http://${req.headers.host ?? "localhost"}${req.url ?? "/"}`, {
    method: req.method,
    headers: req.headers as Record<string, string>,
    body: body.length > 0 && req.method !== "GET" && req.method !== "HEAD" ? body : undefined,
  });
  const response = await app(request);
  const headers: Record<string, string> = {};
  response.headers.forEach((value, key) => {
    headers[key] = value;
  });
  res.writeHead(response.status, headers);
  res.end(Buffer.from(await response.arrayBuffer()));
});

server.listen(port, () => {
  console.log(`API demo absensi taruna: http://localhost:${port}/health`);
  console.log("Akun demo (password demo1234): taruna 2026001, guru guru01, admin admin01");
  if (useDemoCoordinates) {
    console.log("Koordinat demo 0,0 aktif. Matikan dengan DEMO_COORDINATES=off.");
  }
});
