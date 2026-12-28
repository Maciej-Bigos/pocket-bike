package com.example.pocketbike.ui.bikedetails

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pocketbike.R
import com.example.pocketbike.data.Bike
import com.example.pocketbike.data.BikePdfExportResult
import com.example.pocketbike.data.BikeWithPhoto
import com.example.pocketbike.data.Repair
import com.example.pocketbike.ui.common.DateFormatting
import com.example.pocketbike.ui.theme.AccentYellow
import com.example.pocketbike.ui.theme.BackgroundDark
import com.example.pocketbike.ui.theme.OffWhite
import com.example.pocketbike.ui.theme.OnAccentYellow
import com.example.pocketbike.ui.theme.PrimaryRed
import com.example.pocketbike.ui.theme.RedContainerDark
import com.example.pocketbike.ui.theme.RedIconTint
import com.example.pocketbike.ui.theme.SurfaceBorder
import com.example.pocketbike.ui.theme.SurfaceDark
import com.example.pocketbike.ui.theme.TextMuted
import com.example.pocketbike.ui.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BikeDetailsScreen(
    onBackClick: () -> Unit,
    onInvoicesClick: () -> Unit,
    onAddRepairClick: () -> Unit,
    onBikeDeleted: () -> Unit,
    viewModel: BikeDetailsViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showSpecsSheet by remember { mutableStateOf(false) }
    var showDeleteBikeDialog by remember { mutableStateOf(false) }
    var selectedRepairForDetails by remember { mutableStateOf<Repair?>(null) }
    var repairPendingDeletion by remember { mutableStateOf<Repair?>(null) }

    val isBlockingOperation = uiState.isDeletingBike || uiState.isExportingPdf

    LaunchedEffect(uiState.isBikeDeleted) {
        if (uiState.isBikeDeleted) {
            onBikeDeleted()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
            viewModel.onSnackbarShown()
        }
    }

    BackHandler(enabled = isBlockingOperation) {
        // Prevent navigating away while bike deletion or PDF export is running
    }

    val currentBike = (uiState.bikeState as? BikeLoadState.Success)?.bikeWithPhoto?.bike

    if (showSpecsSheet && currentBike != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSpecsSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceDark,
            contentColor = OffWhite
        ) {
            TechnicalSpecsSheetContent(
                bike = currentBike,
                onDeleteBikeClick = {
                    showSpecsSheet = false
                    showDeleteBikeDialog = true
                }
            )
        }
    }

    val detailsRepair = selectedRepairForDetails
    if (detailsRepair != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedRepairForDetails = null },
            sheetState = sheetState,
            containerColor = SurfaceDark,
            contentColor = OffWhite
        ) {
            RepairDetailsSheetContent(
                repair = detailsRepair,
                onDeleteClick = {
                    selectedRepairForDetails = null
                    repairPendingDeletion = detailsRepair
                }
            )
        }
    }

    if (showDeleteBikeDialog && currentBike != null) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isDeletingBike) showDeleteBikeDialog = false
            },
            containerColor = SurfaceDark,
            titleContentColor = OffWhite,
            textContentColor = TextSecondaryLight,
            title = {
                Text(
                    text = "Usunąć rower?",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Czy na pewno chcesz usunąć rower „${currentBike.customName}”? Zostaną również usunięte jego zdjęcie, historia napraw oraz powiązane faktury."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isDeletingBike,
                    onClick = {
                        showDeleteBikeDialog = false
                        viewModel.deleteBike()
                    }
                ) {
                    Text(
                        text = "Usuń",
                        color = RedIconTint,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isDeletingBike,
                    onClick = { showDeleteBikeDialog = false }
                ) {
                    Text(
                        text = "Anuluj",
                        color = TextSecondaryLight
                    )
                }
            }
        )
    }

    val repairToDelete = repairPendingDeletion
    if (repairToDelete != null) {
        AlertDialog(
            onDismissRequest = { repairPendingDeletion = null },
            containerColor = SurfaceDark,
            titleContentColor = OffWhite,
            textContentColor = TextSecondaryLight,
            title = {
                Text(
                    text = "Usunąć naprawę?",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Czy na pewno chcesz usunąć naprawę „${repairToDelete.serviceName}” z dnia ${DateFormatting.formatIsoToPolishDisplay(repairToDelete.repairDate)}?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = repairToDelete
                        repairPendingDeletion = null
                        viewModel.deleteRepair(target)
                    }
                ) {
                    Text(
                        text = "Usuń",
                        color = RedIconTint,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { repairPendingDeletion = null }
                ) {
                    Text(
                        text = "Anuluj",
                        color = TextSecondaryLight
                    )
                }
            }
        )
    }

    val pendingPdfExport = uiState.pendingPdfExport
    if (pendingPdfExport != null) {
        PdfExportPrivacyDialog(
            exportResult = pendingPdfExport,
            onDismiss = { viewModel.dismissPendingPdfExport() },
            onOpenClick = {
                viewModel.dismissPendingPdfExport()
                openExportedPdf(
                    context = context,
                    fileUri = pendingPdfExport.fileUri,
                    onError = { message -> viewModel.showMessage(message) }
                )
            },
            onShareClick = {
                viewModel.dismissPendingPdfExport()
                shareExportedPdf(
                    context = context,
                    fileUri = pendingPdfExport.fileUri,
                    bikeName = currentBike?.customName,
                    onError = { message -> viewModel.showMessage(message) }
                )
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BackgroundDark,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceDark,
                    contentColor = OffWhite,
                    actionColor = AccentYellow,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                BikeDetailsTopBar(
                    canDelete = currentBike != null && !isBlockingOperation,
                    isBusy = isBlockingOperation,
                    onBackClick = onBackClick,
                    onDeleteBikeClick = { showDeleteBikeDialog = true }
                )

                Spacer(modifier = Modifier.height(14.dp))

                when (val bikeState = uiState.bikeState) {
                    is BikeLoadState.Loading -> {
                        CenteredLoadingState(
                            label = "Ładowanie szczegółów roweru...",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    is BikeLoadState.NotFound -> {
                        BikeNotFoundState(
                            onBackClick = onBackClick,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    is BikeLoadState.Error -> {
                        ErrorStateCard(
                            title = "Nie udało się załadować roweru",
                            message = bikeState.message,
                            onRetry = { viewModel.loadAll() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    is BikeLoadState.Success -> {
                        BikeDetailsContent(
                            bikeWithPhoto = bikeState.bikeWithPhoto,
                            repairsState = uiState.repairsState,
                            deletingRepairId = uiState.deletingRepairId,
                            isBusy = isBlockingOperation,
                            isExportingPdf = uiState.isExportingPdf,
                            onSpecsClick = { showSpecsSheet = true },
                            onPdfClick = { viewModel.exportServiceBookPdf(context) },
                            onInvoicesClick = onInvoicesClick,
                            onRetryRepairs = { viewModel.loadRepairs() },
                            onRepairClick = { repair -> selectedRepairForDetails = repair },
                            onDeleteRepairClick = { repair -> repairPendingDeletion = repair },
                            onAddRepairClick = onAddRepairClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (uiState.isDeletingBike || uiState.isExportingPdf) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BackgroundDark.copy(alpha = 0.72f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = if (uiState.isExportingPdf) AccentYellow else PrimaryRed,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = if (uiState.isExportingPdf) {
                                "Generowanie książki serwisowej PDF..."
                            } else {
                                "Usuwanie roweru..."
                            },
                            color = OffWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BikeDetailsTopBar(
    canDelete: Boolean,
    isBusy: Boolean,
    onBackClick: () -> Unit,
    onDeleteBikeClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !isBusy, onClick = onBackClick)
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_back),
                contentDescription = "Wróć do garażu",
                tint = TextSecondaryLight,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Garaż",
                color = TextSecondaryLight,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (canDelete) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onDeleteBikeClick),
                shape = RoundedCornerShape(10.dp),
                color = RedContainerDark,
                border = BorderStroke(1.dp, PrimaryRed.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "Usuń rower",
                    color = RedIconTint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun BikeDetailsContent(
    bikeWithPhoto: BikeWithPhoto,
    repairsState: RepairsLoadState,
    deletingRepairId: String?,
    isBusy: Boolean,
    isExportingPdf: Boolean,
    onSpecsClick: () -> Unit,
    onPdfClick: () -> Unit,
    onInvoicesClick: () -> Unit,
    onRetryRepairs: () -> Unit,
    onRepairClick: (Repair) -> Unit,
    onDeleteRepairClick: (Repair) -> Unit,
    onAddRepairClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "hero_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BikeHeroPhoto(
                    photoUrl = bikeWithPhoto.photoUrl,
                    contentDescription = bikeWithPhoto.bike.customName,
                    modifier = Modifier
                        .weight(1f)
                        .height(152.dp)
                )

                TechnicalSpecsTile(
                    onClick = onSpecsClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(152.dp)
                )
            }
        }

        item(key = "actions_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isBusy, onClick = onPdfClick),
                    shape = RoundedCornerShape(16.dp),
                    color = AccentYellow
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                color = OnAccentYellow,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_pdf),
                                contentDescription = "Eksportuj książkę serwisową PDF",
                                tint = OnAccentYellow,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isBusy, onClick = onInvoicesClick),
                    shape = RoundedCornerShape(16.dp),
                    color = OffWhite
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Faktury",
                            color = BackgroundDark,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        ChevronRightIcon(
                            color = BackgroundDark,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        item(key = "repairs_header") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Naprawy",
                color = OffWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                letterSpacing = (-0.4).sp
            )
        }

        when (repairsState) {
            is RepairsLoadState.Loading -> {
                item(key = "repairs_loading") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = PrimaryRed,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Ładowanie napraw...",
                                color = TextMuted,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            is RepairsLoadState.Error -> {
                item(key = "repairs_error") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Błąd ładowania napraw",
                                color = OffWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = repairsState.message,
                                color = TextSecondaryLight,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRetryRepairs,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryRed,
                                    contentColor = OffWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "SPRÓBUJ PONOWNIE",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }
            }

            is RepairsLoadState.Success -> {
                if (repairsState.repairs.isEmpty()) {
                    item(key = "repairs_empty") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceDark,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Brak zapisanych napraw",
                                    color = OffWhite,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Dodaj pierwszą naprawę, aby budować historię serwisową tego roweru.",
                                    color = TextSecondaryLight,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = repairsState.repairs,
                        key = { it.id.ifBlank { "${it.serviceName}_${it.repairDate}" } }
                    ) { repair ->
                        RepairCard(
                            repair = repair,
                            isDeleting = deletingRepairId == repair.id,
                            onClick = { onRepairClick(repair) },
                            onDeleteClick = { onDeleteRepairClick(repair) }
                        )
                    }
                }
            }
        }

        item(key = "add_repair_button") {
            Spacer(modifier = Modifier.height(6.dp))
            AddRepairButton(
                enabled = !isBusy,
                onClick = onAddRepairClick
            )
        }
    }
}

@Composable
private fun BikeHeroPhoto(
    photoUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_add_photo),
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
private fun TechnicalSpecsTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = PrimaryRed
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_specs),
                contentDescription = "Dane techniczne",
                tint = OffWhite,
                modifier = Modifier.size(26.dp)
            )

            Text(
                text = "Dane\ntechniczne",
                color = OffWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp
            )
        }
    }
}

@Composable
private fun RepairCard(
    repair: Repair,
    isDeleting: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isDeleting, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repair.serviceName,
                    color = OffWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = DateFormatting.formatIsoToPolishDisplay(repair.repairDate),
                    color = TextMuted,
                    fontSize = 13.sp
                )
                val description = repair.description?.trim()
                if (!description.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = description,
                        color = TextSecondaryLight,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (isDeleting) {
                CircularProgressIndicator(
                    color = PrimaryRed,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = "Usuń",
                    color = RedIconTint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeleteClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AddRepairButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryRed,
            contentColor = OffWhite,
            disabledContainerColor = PrimaryRed.copy(alpha = 0.55f),
            disabledContentColor = OffWhite.copy(alpha = 0.8f)
        ),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        Text(
            text = "DODAJ",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.width(10.dp))
        PlusIcon(modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun TechnicalSpecsSheetContent(
    bike: Bike,
    onDeleteBikeClick: () -> Unit
) {
    val specs = listOf(
        "Nazwa własna" to bike.customName.displayOrDash(),
        "Marka" to bike.brand.displayOrDash(),
        "Model" to bike.model.displayOrDash(),
        "Rok produkcji" to (bike.productionYear?.toString() ?: "—"),
        "Rozmiar ramy" to bike.frameSize.displayOrDash(),
        "Rozmiar kół" to bike.wheelSize.displayOrDash(),
        "Numer ramy" to bike.frameNumber.displayOrDash()
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "Dane techniczne",
            color = OffWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(14.dp))

        specs.forEachIndexed { index, (label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = TextMuted,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = value,
                    color = OffWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End
                )
            }
            if (index < specs.lastIndex) {
                HorizontalDivider(color = SurfaceBorder)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDeleteBikeClick),
            shape = RoundedCornerShape(12.dp),
            color = RedContainerDark,
            border = BorderStroke(1.dp, PrimaryRed.copy(alpha = 0.7f))
        ) {
            Text(
                text = "Usuń rower",
                color = RedIconTint,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun RepairDetailsSheetContent(
    repair: Repair,
    onDeleteClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = repair.serviceName,
            color = OffWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = DateFormatting.formatIsoToPolishDisplay(repair.repairDate),
            color = TextMuted,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = SurfaceBorder)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Opis naprawy",
            color = TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = repair.description.displayOrDash(),
            color = OffWhite,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
        Spacer(modifier = Modifier.height(24.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDeleteClick),
            shape = RoundedCornerShape(12.dp),
            color = RedContainerDark,
            border = BorderStroke(1.dp, PrimaryRed.copy(alpha = 0.7f))
        ) {
            Text(
                text = "Usuń naprawę",
                color = RedIconTint,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun CenteredLoadingState(
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = PrimaryRed,
                strokeWidth = 3.dp
            )
            Text(
                text = label,
                color = TextMuted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun BikeNotFoundState(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, SurfaceBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Nie znaleziono roweru",
                    color = OffWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Ten rower mógł zostać wcześniej usunięty.",
                    color = TextSecondaryLight,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onBackClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryRed,
                        contentColor = OffWhite
                    )
                ) {
                    Text(
                        text = "WRÓĆ DO GARAŻU",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorStateCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, SurfaceBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = OffWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = TextSecondaryLight,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRetry,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryRed,
                        contentColor = OffWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "SPRÓBUJ PONOWNIE",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PlusIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.dp.toPx()
        val halfWidth = size.width / 2f
        val halfHeight = size.height / 2f
        drawLine(
            color = OffWhite,
            start = Offset(halfWidth, 0f),
            end = Offset(halfWidth, size.height),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = OffWhite,
            start = Offset(0f, halfHeight),
            end = Offset(size.width, halfHeight),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ChevronRightIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.8.dp.toPx()
        val leftX = size.width * 0.30f
        val rightX = size.width * 0.72f
        val midY = size.height * 0.50f
        val topY = size.height * 0.14f
        val bottomY = size.height * 0.86f
        drawLine(
            color = color,
            start = Offset(leftX, topY),
            end = Offset(rightX, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(rightX, midY),
            end = Offset(leftX, bottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PdfExportPrivacyDialog(
    exportResult: BikePdfExportResult,
    onDismiss: () -> Unit,
    onOpenClick: () -> Unit,
    onShareClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = OffWhite,
        textContentColor = TextSecondaryLight,
        title = {
            Text(
                text = "Książka serwisowa PDF gotowa",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Uwaga: wyeksportowany plik PDF zawiera dane roweru oraz załączone faktury z danymi osobowymi. Przed udostępnieniem sprawdź odbiorcę pliku.",
                    color = OffWhite,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                val summaryText = when {
                    exportResult.totalInvoicesCount == 0 ->
                        "Dokument zawiera dane techniczne i historię napraw (brak zapisanych faktur)."

                    exportResult.includedInvoicesCount == exportResult.totalInvoicesCount ->
                        "Dołączono wszystkie faktury PDF (${exportResult.includedInvoicesCount})."

                    else ->
                        "Dołączono ${exportResult.includedInvoicesCount} z ${exportResult.totalInvoicesCount} faktur PDF."
                }
                Text(
                    text = summaryText,
                    color = TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                if (exportResult.skippedInvoices.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RedContainerDark,
                        border = BorderStroke(1.dp, PrimaryRed.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pominięte faktury (${exportResult.skippedInvoices.size}):",
                                color = RedIconTint,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            exportResult.skippedInvoices.forEach { skipped ->
                                Text(
                                    text = "• ${skipped.invoice.title}: ${skipped.reason}",
                                    color = OffWhite,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Zamknij",
                    color = TextSecondaryLight
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onOpenClick) {
                    Text(
                        text = "Otwórz",
                        color = OffWhite,
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(onClick = onShareClick) {
                    Text(
                        text = "Udostępnij",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    )
}

private fun openExportedPdf(
    context: Context,
    fileUri: Uri,
    onError: (String) -> Unit
) {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(fileUri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(viewIntent)
    } catch (_: ActivityNotFoundException) {
        onError("Brak aplikacji do otwierania plików PDF na tym urządzeniu.")
    } catch (_: Exception) {
        onError("Nie udało się otworzyć wyeksportowanego pliku PDF.")
    }
}

private fun shareExportedPdf(
    context: Context,
    fileUri: Uri,
    bikeName: String?,
    onError: (String) -> Unit
) {
    val subject = bikeName?.takeIf { it.isNotBlank() }?.let {
        "Książka serwisowa roweru — $it"
    } ?: "Książka serwisowa roweru"

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, fileUri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        clipData = ClipData.newRawUri(subject, fileUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, "Udostępnij książkę serwisową PDF")
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        onError("Brak aplikacji umożliwiających udostępnienie pliku PDF.")
    } catch (_: Exception) {
        onError("Nie udało się otworzyć arkusza udostępniania.")
    }
}

private fun String?.displayOrDash(): String =
    this?.trim()?.takeIf { it.isNotEmpty() } ?: "—"
