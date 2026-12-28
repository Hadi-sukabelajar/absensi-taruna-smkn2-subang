// Dashboard guru/admin untuk Cloudflare Pages.
//
// Alur produksi: login NIT/NIP + password ke API (POST /auth/login),
// token disimpan di sessionStorage (hilang saat tab ditutup, tidak di
// URL dan tidak di localStorage), daftar absensi dari GET /admin/attendance,
// foto dari GET /admin/attendance/:id/photo (bucket B2 privat, di-stream
// API), pengaturan disimpan lewat PATCH /admin/settings (admin), export
// lewat GET /admin/reports/export. Alamat API dapat diatur di formulir
// login atau parameter ?api=... dan diingat di localStorage (bukan rahasia).
// Guru hanya menerima data kelasnya dari server; filter kelas di sini
// hanya menyaring tampilan. Mode demo menampilkan data contoh berlabel.

const params = new URLSearchParams(location.search);
const todayJakarta = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Jakarta",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
}).format(new Date());

const demoRecords = [
  { id: "demo-1", date: todayJakarta, nit: "2026001", userName: "Taruna Demo Satu", className: "X RPL 1", type: "masuk", status: "tepat_waktu", distanceMeters: 42, isSuspicious: false, photoKey: null },
  { id: "demo-2", date: todayJakarta, nit: "2026002", userName: "Taruna Demo Dua", className: "X RPL 1", type: "masuk", status: "terlambat", distanceMeters: 88, isSuspicious: false, photoKey: null },
  { id: "demo-3", date: todayJakarta, nit: "2026003", userName: "Taruna Demo Tiga", className: "XI RPL 1", type: "masuk", status: "perlu_verifikasi", distanceMeters: 141, isSuspicious: true, photoKey: null },
];

let records = [];
let demoMode = false;
let currentUser = null;
let photoObjectUrl = null;

const els = {
  badge: document.querySelector("#modeBadge"),
  hint: document.querySelector("#sourceHint"),
  date: document.querySelector("#filterDate"),
  classSelect: document.querySelector("#filterClass"),
  body: document.querySelector("#attendanceBody"),
  empty: document.querySelector("#emptyState"),
  statTotal: document.querySelector("#statTotal"),
  statOnTime: document.querySelector("#statOnTime"),
  statLate: document.querySelector("#statLate"),
  statSuspicious: document.querySelector("#statSuspicious"),
  loginPanel: document.querySelector("#loginPanel"),
  sessionPanel: document.querySelector("#sessionPanel"),
  sessionInfo: document.querySelector("#sessionInfo"),
  loginMessage: document.querySelector("#loginMessage"),
  apiBase: document.querySelector("#apiBase"),
  settingsMessage: document.querySelector("#settingsMessage"),
  passwordHint: document.querySelector("#passwordHint"),
  passwordMessage: document.querySelector("#passwordMessage"),
  photoDialog: document.querySelector("#photoDialog"),
  photoImage: document.querySelector("#photoImage"),
  photoTitle: document.querySelector("#photoTitle"),
  photoMessage: document.querySelector("#photoMessage"),
};

els.date.value = todayJakarta;
els.apiBase.value =
  params.get("api") ?? localStorage.getItem("absensiApiBase") ?? "";

function apiBase() {
  return els.apiBase.value.trim().replace(/\/+$/, "");
}

function token() {
  return sessionStorage.getItem("absensiToken");
}

async function apiFetch(path, init = {}) {
  const response = await fetch(`${apiBase()}${path}`, {
    ...init,
    headers: {
      ...(init.body ? { "content-type": "application/json" } : {}),
      ...(token() ? { authorization: `Bearer ${token()}` } : {}),
      ...(init.headers ?? {}),
    },
  });
  if (response.status === 401) {
    logout("Sesi berakhir, silakan login lagi.");
    throw new Error("Sesi berakhir");
  }
  return response;
}

async function apiJson(path, init = {}) {
  const response = await apiFetch(path, init);
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data?.error?.message ?? `API menjawab ${response.status}`);
  }
  return data;
}

function statusLabel(status) {
  return {
    tepat_waktu: "Tepat waktu",
    hadir: "Hadir",
    terlambat: "Terlambat",
    pulang: "Pulang",
    perlu_verifikasi: "Perlu verifikasi",
    izin: "Izin",
    sakit: "Sakit",
    alfa: "Alfa",
    belum_absen: "Belum absen",
  }[status] ?? status;
}

function render() {
  const date = els.date.value;
  const className = els.classSelect.value;
  const visible = records.filter(
    (r) => (!date || r.date === date) && (!className || r.className === className),
  );

  els.statTotal.textContent = String(visible.length);
  els.statOnTime.textContent = String(visible.filter((r) => r.status === "tepat_waktu").length);
  els.statLate.textContent = String(visible.filter((r) => r.status === "terlambat").length);
  els.statSuspicious.textContent = String(
    visible.filter((r) => r.isSuspicious || r.status === "perlu_verifikasi").length,
  );

  els.body.replaceChildren(
    ...visible.map((r) => {
      const row = document.createElement("tr");
      const cells = [
        r.date,
        r.nit,
        r.userName,
        r.className ?? "-",
        r.type === "masuk" ? "Masuk" : "Pulang",
        null,
        `${Math.round(r.distanceMeters)} m`,
        r.isSuspicious ? "Mencurigakan" : "-",
        null,
      ];
      cells.forEach((value, index) => {
        const cell = document.createElement("td");
        if (index === 5) {
          const span = document.createElement("span");
          span.className = `status ${r.status}`;
          span.textContent = statusLabel(r.status);
          cell.append(span);
        } else if (index === 8) {
          if (demoMode || !r.photoKey || r.photoDeletedAt) {
            cell.textContent = r.photoDeletedAt ? "Terhapus" : "-";
          } else {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "secondary";
            button.textContent = "Lihat foto";
            button.addEventListener("click", () => showPhoto(r));
            cell.append(button);
          }
        } else {
          cell.textContent = value;
        }
        row.append(cell);
      });
      return row;
    }),
  );
  els.empty.hidden = visible.length > 0;
}

function fillClassOptions() {
  const classes = [...new Set(records.map((r) => r.className).filter(Boolean))].sort();
  const current = els.classSelect.value;
  els.classSelect.replaceChildren(new Option("Semua kelas", ""));
  for (const name of classes) els.classSelect.append(new Option(name, name));
  els.classSelect.value = classes.includes(current) ? current : "";
}

async function showPhoto(record) {
  els.photoTitle.textContent = `Selfie ${record.userName} (${record.nit})`;
  els.photoMessage.textContent = "Memuat foto dari server…";
  els.photoImage.removeAttribute("src");
  if (!els.photoDialog.open) els.photoDialog.showModal();
  try {
    const response = await apiFetch(`/admin/attendance/${record.id}/photo`);
    if (!response.ok) {
      const data = await response.json().catch(() => ({}));
      throw new Error(data?.error?.message ?? `API menjawab ${response.status}`);
    }
    const blob = await response.blob();
    if (photoObjectUrl) URL.revokeObjectURL(photoObjectUrl);
    photoObjectUrl = URL.createObjectURL(blob);
    els.photoImage.src = photoObjectUrl;
    els.photoMessage.textContent =
      "Foto dari bucket privat lewat API terautentikasi; jangan dibagikan keluar sekolah.";
  } catch (err) {
    els.photoMessage.textContent = `Gagal memuat foto: ${err.message}`;
  }
}

async function loadSettings() {
  if (demoMode || !token()) return;
  try {
    const { settings } = await apiJson("/admin/settings");
    const form = document.querySelector("#settingsForm");
    form.elements.checkInOpensAt.value = settings.checkInOpensAt;
    form.elements.onTimeUntil.value = settings.onTimeUntil;
    form.elements.checkOutOpensAt.value = settings.checkOutOpensAt;
    form.elements.radiusMeters.value = settings.radiusMeters;
    form.elements.schoolLatitude.value = settings.schoolLatitude ?? "";
    form.elements.schoolLongitude.value = settings.schoolLongitude ?? "";
  } catch {
    // Pengaturan gagal dimuat tidak menghalangi daftar absensi.
  }
}

async function refresh() {
  if (demoMode) {
    records = demoRecords;
    els.badge.textContent = "DATA DEMO";
    els.hint.textContent = "Menampilkan data contoh, bukan data taruna asli.";
  } else if (!token()) {
    records = [];
    els.badge.textContent = "BELUM LOGIN";
    els.hint.textContent = "Login dulu untuk melihat catatan absensi dari API.";
  } else {
    try {
      const data = await apiJson(`/admin/attendance?date=${els.date.value}`);
      records = data.records;
      els.badge.textContent = currentUser?.role === "admin" ? "ADMIN" : "WALI KELAS";
      els.hint.textContent =
        `Data dari API untuk tanggal ${els.date.value}.` +
        (currentUser?.role === "guru" ? " Wali kelas hanya melihat kelasnya." : "");
    } catch (err) {
      records = [];
      els.hint.textContent = `Gagal membaca API: ${err.message}`;
    }
  }
  fillClassOptions();
  render();
}

function setLoggedIn(user) {
  currentUser = user;
  demoMode = false;
  els.loginPanel.hidden = true;
  els.sessionPanel.hidden = false;
  els.sessionInfo.textContent =
    `Login sebagai ${user.name} (${user.nit}, ${user.role}` +
    `${user.className ? `, kelas ${user.className}` : ""}) ke ${apiBase()}.`;
  els.passwordHint.textContent = user.mustChangePassword
    ? "Password awal wajib diganti sekarang. Password baru minimal 8 karakter."
    : "Password baru minimal 8 karakter.";
  els.passwordMessage.textContent = "";
}

function logout(message = "") {
  sessionStorage.removeItem("absensiToken");
  currentUser = null;
  demoMode = false;
  els.loginPanel.hidden = false;
  els.sessionPanel.hidden = true;
  els.loginMessage.textContent = message;
  refresh();
}

document.querySelector("#loginForm").addEventListener("submit", async (event) => {
  event.preventDefault();
  els.loginMessage.textContent = "Memeriksa…";
  localStorage.setItem("absensiApiBase", apiBase());
  try {
    const response = await fetch(`${apiBase()}/auth/login`, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({
        nit: document.querySelector("#loginNit").value.trim(),
        password: document.querySelector("#loginPassword").value,
      }),
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      throw new Error(data?.error?.message ?? `API menjawab ${response.status}`);
    }
    if (data.user.role === "taruna") {
      throw new Error("Akun taruna tidak dapat membuka dashboard guru/admin.");
    }
    sessionStorage.setItem("absensiToken", data.token);
    document.querySelector("#loginPassword").value = "";
    els.loginMessage.textContent = data.demoMode
      ? "Terhubung ke API MODE DEMO lokal."
      : "";
    setLoggedIn(data.user);
    await loadSettings();
    await refresh();
  } catch (err) {
    els.loginMessage.textContent = `Login gagal: ${err.message}`;
  }
});

document.querySelector("#demoButton").addEventListener("click", () => {
  demoMode = true;
  els.loginPanel.hidden = true;
  els.sessionPanel.hidden = false;
  els.sessionInfo.textContent = "Mode demo: data contoh, bukan data taruna asli.";
  refresh();
});

document.querySelector("#logoutButton").addEventListener("click", () => logout());

document.querySelector("#passwordForm").addEventListener("submit", async (event) => {
  event.preventDefault();
  if (demoMode || !token()) {
    els.passwordMessage.textContent = "Ganti password hanya tersedia setelah login ke API.";
    return;
  }
  const currentPassword = document.querySelector("#currentPassword").value;
  const newPassword = document.querySelector("#newPassword").value;
  const confirmPassword = document.querySelector("#confirmPassword").value;
  if (newPassword !== confirmPassword) {
    els.passwordMessage.textContent = "Password baru dan ulangannya tidak sama.";
    return;
  }
  els.passwordMessage.textContent = "Mengganti password…";
  try {
    await apiJson("/auth/change-password", {
      method: "POST",
      body: JSON.stringify({ currentPassword, newPassword }),
    });
    event.currentTarget.reset();
    if (currentUser) currentUser.mustChangePassword = false;
    els.passwordHint.textContent = "Password baru minimal 8 karakter.";
    els.passwordMessage.textContent = "Password berhasil diganti.";
  } catch (err) {
    els.passwordMessage.textContent = `Gagal mengganti password: ${err.message}`;
  }
});
els.date.addEventListener("change", refresh);
els.classSelect.addEventListener("change", render);
document.querySelector("#refreshButton").addEventListener("click", refresh);
document.querySelector("#photoClose").addEventListener("click", () => {
  els.photoDialog.close();
  if (photoObjectUrl) URL.revokeObjectURL(photoObjectUrl);
  photoObjectUrl = null;
});

document.querySelector("#exportButton").addEventListener("click", async () => {
  if (demoMode || !token()) {
    els.hint.textContent = "Export CSV hanya tersedia setelah login ke API.";
    return;
  }
  try {
    const response = await apiFetch(
      `/admin/reports/export?from=${els.date.value}&to=${els.date.value}`,
    );
    if (!response.ok) throw new Error(`API menjawab ${response.status}`);
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `laporan-absensi-${els.date.value}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  } catch (err) {
    els.hint.textContent = `Export gagal: ${err.message}`;
  }
});

document.querySelector("#settingsForm").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = new FormData(event.currentTarget);
  if (demoMode || !token()) {
    els.settingsMessage.textContent =
      "Demo/belum login: perubahan tidak disimpan ke server.";
    return;
  }
  const latitude = form.get("schoolLatitude");
  const longitude = form.get("schoolLongitude");
  const patch = {
    checkInOpensAt: form.get("checkInOpensAt"),
    onTimeUntil: form.get("onTimeUntil"),
    checkOutOpensAt: form.get("checkOutOpensAt"),
    radiusMeters: Number(form.get("radiusMeters")),
    ...(latitude !== "" ? { schoolLatitude: Number(latitude) } : {}),
    ...(longitude !== "" ? { schoolLongitude: Number(longitude) } : {}),
  };
  try {
    await apiJson("/admin/settings", {
      method: "PATCH",
      body: JSON.stringify(patch),
    });
    els.settingsMessage.textContent = "Pengaturan tersimpan ke server.";
  } catch (err) {
    els.settingsMessage.textContent = `Gagal menyimpan: ${err.message}`;
  }
});

// Pulihkan sesi tab ini bila token masih ada.
if (token() && apiBase()) {
  apiJson("/me")
    .then(async ({ user }) => {
      setLoggedIn(user);
      await loadSettings();
      await refresh();
    })
    .catch(() => refresh());
} else {
  refresh();
}
