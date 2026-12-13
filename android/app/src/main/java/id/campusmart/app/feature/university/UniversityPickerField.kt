package id.campusmart.app.feature.university

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.dto.UniversityDto
import id.campusmart.app.data.UniversityRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UniversityPickerField(
    universityName: String,
    universityId: Long?,
    manualMode: Boolean,
    error: String?,
    repository: UniversityRepository,
    onSelectFromCatalog: (UniversityDto) -> Unit,
    onManualModeChange: (Boolean) -> Unit,
    onManualNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (manualMode) {
            OutlinedTextField(
                value = universityName,
                onValueChange = { onManualNameChange(it.take(180)) },
                label = { Text("Nama universitas (manual)") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = {
                onManualModeChange(false)
                showSheet = true
            }) {
                Text("Cari dari katalog resmi", style = CsType.caption, color = CsColors.Subuh)
            }
        } else {
            Text("Universitas", style = CsType.caption, color = CsColors.Tinta2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CsShape.card)
                    .background(Color.White)
                    .border(1.dp, if (error != null) CsColors.Telat else CsColors.Garis, CsShape.card)
                    .clickable { showSheet = true }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.School, contentDescription = null, tint = CsColors.Subuh)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = universityName.ifBlank { "Cari nama universitas atau NPSN..." },
                        style = if (universityName.isBlank()) CsType.body else CsType.bodyStrong,
                        color = if (universityName.isBlank()) CsColors.Tinta2 else CsColors.Tinta,
                    )
                    if (universityId != null) {
                        Text("Terhubung dengan katalog resmi", style = CsType.caption, color = CsColors.Tepat)
                    } else if (universityName.isNotBlank()) {
                        Text("Tersimpan sebagai teks manual", style = CsType.caption, color = CsColors.Tinta2)
                    }
                }
                Text(
                    if (universityName.isBlank()) "Cari" else "Ganti",
                    style = CsType.caption,
                    color = CsColors.Subuh,
                )
            }
            if (error != null) {
                Text(error, style = CsType.caption, color = CsColors.Telat)
            }
            TextButton(onClick = { onManualModeChange(true) }) {
                Text("Universitas saya tidak ada di daftar", style = CsType.caption, color = CsColors.Tinta2)
            }
        }
    }

    if (showSheet) {
        UniversitySearchSheet(
            repository = repository,
            onDismiss = { showSheet = false },
            onSelect = { uni ->
                onSelectFromCatalog(uni)
                showSheet = false
            },
            onFallbackManual = { query ->
                onManualModeChange(true)
                if (query.trim().length >= 2) {
                    onManualNameChange(query.trim().take(180))
                }
                showSheet = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UniversitySearchSheet(
    repository: UniversityRepository,
    onDismiss: () -> Unit,
    onSelect: (UniversityDto) -> Unit,
    onFallbackManual: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<UniversityDto>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }

    fun runSearch(targetQuery: String, targetPage: Int, append: Boolean) {
        scope.launch {
            if (append) loadingMore = true else loading = true
            errorMessage = null
            when (val result = repository.search(targetQuery, page = targetPage, perPage = 20)) {
                is ApiResult.Success -> {
                    val data = result.data
                    items = if (append) items + data.data else data.data
                    page = data.meta.currentPage
                    lastPage = data.meta.lastPage
                    total = data.meta.total
                    searched = true
                }

                is ApiResult.HttpError -> {
                    errorMessage = result.message
                    if (!append) items = emptyList()
                }

                is ApiResult.NetworkError -> {
                    errorMessage = "Tidak ada koneksi. Kamu bisa coba lagi atau isi nama universitas manual."
                    if (!append) items = emptyList()
                }
            }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            items = emptyList()
            total = 0
            page = 1
            lastPage = 1
            errorMessage = null
            searched = false
            return@LaunchedEffect
        }
        delay(400)
        runSearch(trimmed, targetPage = 1, append = false)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CsSpacing.screen)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Pilih universitas", style = CsType.title, color = CsColors.Tinta)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(100) },
                label = { Text("Cari nama universitas atau NPSN") },
                placeholder = { Text("Contoh: UIN Bandung atau 001058") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (query.trim().length < 2) {
                Text(
                    "Ketik minimal 2 karakter nama kampus atau 6 digit NPSN untuk mencari dari katalog resmi.",
                    style = CsType.caption,
                    color = CsColors.Tinta2,
                )
            }

            if (loading) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp, color = CsColors.Subuh)
                }
            } else if (errorMessage != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(errorMessage.orEmpty(), style = CsType.body, color = CsColors.Telat)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { runSearch(query.trim(), 1, false) }) {
                            Text("Coba lagi", color = CsColors.Subuh)
                        }
                        TextButton(onClick = { onFallbackManual(query) }) {
                            Text("Isi manual saja", color = CsColors.Tinta2)
                        }
                    }
                }
            } else if (searched && items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Universitas tidak ditemukan untuk \"$query\".",
                        style = CsType.body,
                        color = CsColors.Tinta2,
                    )
                    CsSecondaryButton(
                        text = "Universitas saya tidak ada di daftar",
                        onClick = { onFallbackManual(query) },
                    )
                }
            } else if (items.isNotEmpty()) {
                Text(
                    "Menampilkan ${items.size} dari $total hasil",
                    style = CsType.caption,
                    color = CsColors.Tinta2,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(items, key = { it.id }) { uni ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(uni) }
                                .padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(uni.name, style = CsType.bodyStrong, color = CsColors.Tinta)
                            val metaLine = listOfNotNull(
                                uni.npsn?.let { "NPSN $it" },
                                uni.institutionType,
                                uni.regency,
                                uni.province,
                            ).joinToString(" · ")
                            if (metaLine.isNotBlank()) {
                                Text(metaLine, style = CsType.caption, color = CsColors.Tinta2)
                            }
                            uni.accreditationStatus?.let { accred ->
                                Surface(color = CsColors.TepatBg, shape = CsShape.chip) {
                                    Text(
                                        "Akreditasi: $accred",
                                        style = CsType.caption,
                                        color = CsColors.Tepat,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = CsColors.Garis)
                    }

                    if (page < lastPage) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                if (loadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = CsColors.Subuh)
                                } else {
                                    TextButton(onClick = { runSearch(query.trim(), page + 1, append = true) }) {
                                        Text("Muat lebih banyak", style = CsType.bodyStrong, color = CsColors.Subuh)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = { onFallbackManual(query) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Universitas saya tidak ada di daftar", style = CsType.caption, color = CsColors.Tinta2)
            }
        }
    }
}
