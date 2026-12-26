package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.LocalSettings

// Palet persis core/theme.dart referensi Flutter.
private val SetBrand50 = Color(0xFFEEF7FF)
private val SetBrand700 = Color(0xFF0E5BBD)
private val SetBrand900 = Color(0xFF0B2E59)
private val SetSlate200 = Color(0xFFE2E8F0)
private val SetSlate500 = Color(0xFF64748B)
private val SetSlate700 = Color(0xFF334155)
private val SetSlate900 = Color(0xFF0F172A)

/**
 * Pengaturan server (tanpa padanan referensi): kepala dengan tombol
 * kembali, kartu form label kapital, dan catatan info bergaya sama
 * dengan layar lain.
 */
@Composable
fun SettingsScreen(
    initial: LocalSettings,
    onSave: (LocalSettings) -> Unit,
    onBack: () -> Unit,
) {
    var baseUrl by rememberSaveable { mutableStateOf(initial.baseUrl) }
    var latitude by rememberSaveable {
        mutableStateOf(initial.schoolLatitude?.toString() ?: "")
    }
    var longitude by rememberSaveable {
        mutableStateOf(initial.schoolLongitude?.toString() ?: "")
    }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, SetSlate200, RoundedCornerShape(12.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = SetSlate500,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Pengaturan Server",
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.7).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SetSlate900,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Alamat API yang dipakai aplikasi di HP ini.",
                    fontSize = 13.sp,
                    color = SetSlate500,
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        SetCard {
            SetSectionTitle(
                title = "Alamat API",
                description = "Server absensi yang dihubungi aplikasi.",
            )
            SetFieldLabel("Alamat API")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                placeholder = { Text("https://…", fontSize = 13.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            SetInfoNote(
                icon = Icons.Outlined.Dns,
                text = "Emulator: http://10.0.2.2:8787. HP asli saat uji lokal: " +
                    "http://IP-komputer:8787 (satu Wi-Fi, hanya build debug). " +
                    "Produksi memakai alamat HTTPS API online.",
            )
        }
        Spacer(Modifier.height(16.dp))

        SetCard {
            SetSectionTitle(
                title = "Titik Sekolah Lokal",
                description = "Opsional, hanya untuk pratinjau jarak/radius " +
                    "di HP ini. Keputusan resmi tetap dari koordinat yang " +
                    "diisi admin di server. Kosongkan bila belum tahu.",
            )
            SetFieldLabel("Latitude sekolah")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = latitude,
                onValueChange = { latitude = it },
                placeholder = { Text("Contoh: -6.548012", fontSize = 13.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            SetFieldLabel("Longitude sekolah")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = longitude,
                onValueChange = { longitude = it },
                placeholder = { Text("Contoh: 107.735445", fontSize = 13.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            SetInfoNote(
                icon = Icons.Outlined.LocationOn,
                text = "Koordinat lokal tidak mengubah radius resmi server; " +
                    "server tetap memeriksa jarak saat absensi dikirim.",
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            ErrorText(errorMessage)
        }
        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                val url = baseUrl.trim().trimEnd('/')
                val lat = latitude.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                val lng = longitude.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                errorMessage = when {
                    !url.startsWith("http://") && !url.startsWith("https://") ->
                        "Alamat API harus diawali http:// atau https://."
                    (latitude.isNotBlank() && (lat == null || lat !in -90.0..90.0)) ->
                        "Latitude harus angka antara -90 dan 90."
                    (longitude.isNotBlank() && (lng == null || lng !in -180.0..180.0)) ->
                        "Longitude harus angka antara -180 dan 180."
                    (latitude.isBlank()) != (longitude.isBlank()) ->
                        "Isi latitude dan longitude dua-duanya, atau kosongkan dua-duanya."
                    else -> null
                }
                if (errorMessage == null) {
                    onSave(LocalSettings(baseUrl = url, schoolLatitude = lat, schoolLongitude = lng))
                }
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SetBrand900,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "Simpan",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Text(
                "Kembali",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = SetSlate700,
            )
        }
        Spacer(Modifier.height(16.dp))
        SetInfoNote(
            icon = Icons.Outlined.Shield,
            text = "Perubahan alamat server berlaku untuk login dan absensi " +
                "berikutnya di HP ini.",
        )
    }
}

/** AppCard referensi: putih radius 18 border slate200 tipis, padding 20. */
@Composable
private fun SetCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x0F0B2E59),
                spotColor = Color(0x0F0B2E59),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, SetSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        content()
    }
}

@Composable
private fun SetSectionTitle(title: String, description: String? = null) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            title,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = FontWeight.ExtraBold,
            color = SetSlate900,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = SetSlate500,
            )
        }
    }
}

/** Label AppField referensi: kapital 10,5sp slate500. */
@Composable
private fun SetFieldLabel(label: String) {
    Text(
        label.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = SetSlate500,
    )
}

/** InfoNote ui.dart: ikon + teks di kotak brand50 radius 16. */
@Composable
private fun SetInfoNote(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SetBrand50)
            .border(
                1.dp,
                SetBrand700.copy(alpha = 0.14f),
                RoundedCornerShape(16.dp),
            )
            .padding(14.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = SetBrand700,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 12.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = SetBrand700,
            modifier = Modifier.weight(1f),
        )
    }
}
