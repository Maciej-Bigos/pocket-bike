package com.example.pocketbike.ui.addbike

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.pocketbike.R
import com.example.pocketbike.data.ImageCompressor
import com.example.pocketbike.ui.theme.BackgroundDark
import com.example.pocketbike.ui.theme.OffWhite
import com.example.pocketbike.ui.theme.OutlineMuted
import com.example.pocketbike.ui.theme.PrimaryRed
import com.example.pocketbike.ui.theme.RedContainerDark
import com.example.pocketbike.ui.theme.RedIconTint
import com.example.pocketbike.ui.theme.SurfaceBorder
import com.example.pocketbike.ui.theme.SurfaceDark
import com.example.pocketbike.ui.theme.TextMuted
import com.example.pocketbike.ui.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBikeScreen(
    onBackClick: () -> Unit,
    onBikeAdded: () -> Unit,
    viewModel: AddBikeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoSelected(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            viewModel.onPhotoSelected(capturedUri)
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onBikeAdded()
        }
    }

    BackHandler(enabled = uiState.isSubmitting) {
        // Prevent leaving the screen while photo upload / bike save is in progress
    }

    if (showPhotoSourceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceDark,
            contentColor = OffWhite
        ) {
            PhotoSourceSheetContent(
                hasSelectedPhoto = uiState.selectedPhotoUri != null,
                onPickFromGallery = {
                    showPhotoSourceSheet = false
                    try {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    } catch (_: ActivityNotFoundException) {
                        viewModel.onPhotoError("Nie znaleziono aplikacji galerii na tym urządzeniu.")
                    }
                },
                onTakePhoto = {
                    showPhotoSourceSheet = false
                    try {
                        val uri = ImageCompressor.createCameraPhotoUri(context)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    } catch (_: ActivityNotFoundException) {
                        pendingCameraUri = null
                        viewModel.onPhotoError("Brak aplikacji aparatu na tym urządzeniu.")
                    } catch (_: Exception) {
                        pendingCameraUri = null
                        viewModel.onPhotoError("Nie udało się uruchomić aparatu.")
                    }
                },
                onRemovePhoto = {
                    showPhotoSourceSheet = false
                    viewModel.onPhotoSelected(null)
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        BackToGarageButton(
            enabled = !uiState.isSubmitting,
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "DODAJ ROWER",
            color = OffWhite,
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.5).sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        PhotoPickerCard(
            selectedPhotoUri = uiState.selectedPhotoUri,
            enabled = !uiState.isSubmitting,
            onClick = { showPhotoSourceSheet = true }
        )

        if (uiState.photoError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = uiState.photoError!!,
                color = RedIconTint,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        BikeFormTextField(
            value = uiState.customName,
            onValueChange = viewModel::onCustomNameChange,
            label = "Nazwa własna",
            placeholder = "Np. Szybka Kreska",
            errorMessage = uiState.customNameError,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BikeFormTextField(
                value = uiState.brand,
                onValueChange = viewModel::onBrandChange,
                label = "Marka",
                placeholder = "Np. Trek",
                errorMessage = uiState.brandError,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                )
            )

            BikeFormTextField(
                value = uiState.model,
                onValueChange = viewModel::onModelChange,
                label = "Model",
                placeholder = "Np. Domane AL 4",
                errorMessage = uiState.modelError,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        BikeFormTextField(
            value = uiState.productionYear,
            onValueChange = viewModel::onProductionYearChange,
            label = "Rok produkcji",
            placeholder = "Np. 2024",
            errorMessage = uiState.productionYearError,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BikeFormTextField(
                value = uiState.frameSize,
                onValueChange = viewModel::onFrameSizeChange,
                label = "Rozmiar ramy",
                placeholder = "Np. 54 cm lub M",
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next
                )
            )

            BikeFormTextField(
                value = uiState.wheelSize,
                onValueChange = viewModel::onWheelSizeChange,
                label = "Rozmiar kół",
                placeholder = "Np. 28\"",
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        BikeFormTextField(
            value = uiState.frameNumber,
            onValueChange = viewModel::onFrameNumberChange,
            label = "Numer ramy",
            placeholder = "Wpisz numer z ramy",
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { focusManager.clearFocus() }
            )
        )

        if (uiState.submitError != null) {
            Spacer(modifier = Modifier.height(16.dp))
            SubmitErrorBanner(message = uiState.submitError!!)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.submit(context)
            },
            enabled = !uiState.isSubmitting,
            modifier = Modifier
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
            if (uiState.isSubmitting) {
                CircularProgressIndicator(
                    color = OffWhite,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Zapisywanie...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = "Zatwierdź",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun BackToGarageButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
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
}

@Composable
private fun PhotoPickerCard(
    selectedPhotoUri: Uri?,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedPhotoUri != null) {
                AsyncImage(
                    model = selectedPhotoUri,
                    contentDescription = "Podgląd zdjęcia roweru",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceBorder)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RedContainerDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add_photo),
                        contentDescription = null,
                        tint = RedIconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedPhotoUri != null) "Wybrano zdjęcie" else "Dodaj zdjęcie",
                    color = OffWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (selectedPhotoUri != null) {
                        "Dotknij, aby zmienić lub usunąć"
                    } else {
                        "Z galerii lub aparatu"
                    },
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            ChevronRightIcon(modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ChevronRightIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.8.dp.toPx()
        val leftX = size.width * 0.30f
        val rightX = size.width * 0.72f
        val midY = size.height * 0.50f
        val topY = size.height * 0.14f
        val bottomY = size.height * 0.86f
        drawLine(
            color = TextSecondaryLight,
            start = Offset(leftX, topY),
            end = Offset(rightX, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = TextSecondaryLight,
            start = Offset(rightX, midY),
            end = Offset(leftX, bottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PhotoSourceSheetContent(
    hasSelectedPhoto: Boolean,
    onPickFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "Zdjęcie roweru",
            color = OffWhite,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )

        HorizontalDivider(color = SurfaceBorder)

        SheetActionRow(
            title = "Wybierz z galerii",
            subtitle = "Systemowy wybór zdjęcia",
            onClick = onPickFromGallery
        )

        SheetActionRow(
            title = "Zrób zdjęcie aparatem",
            subtitle = "Wykonaj nowe zdjęcie roweru",
            onClick = onTakePhoto
        )

        if (hasSelectedPhoto) {
            HorizontalDivider(
                color = SurfaceBorder,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            SheetActionRow(
                title = "Usuń zdjęcie",
                subtitle = "Zapisz rower bez zdjęcia",
                titleColor = RedIconTint,
                onClick = onRemovePhoto
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    title: String,
    subtitle: String,
    titleColor: androidx.compose.ui.graphics.Color = OffWhite,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = TextMuted,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun BikeFormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            isError = errorMessage != null,
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            placeholder = {
                Text(
                    text = placeholder,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            shape = RoundedCornerShape(6.dp),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = OffWhite,
                unfocusedTextColor = OffWhite,
                disabledTextColor = TextMuted,
                focusedContainerColor = BackgroundDark,
                unfocusedContainerColor = BackgroundDark,
                disabledContainerColor = BackgroundDark,
                errorContainerColor = BackgroundDark,
                cursorColor = PrimaryRed,
                focusedBorderColor = OffWhite,
                unfocusedBorderColor = OutlineMuted,
                disabledBorderColor = SurfaceBorder,
                errorBorderColor = PrimaryRed,
                focusedLabelColor = OffWhite,
                unfocusedLabelColor = TextSecondaryLight,
                disabledLabelColor = TextMuted,
                errorLabelColor = RedIconTint,
                focusedPlaceholderColor = TextMuted,
                unfocusedPlaceholderColor = TextMuted
            )
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                color = RedIconTint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun SubmitErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = RedContainerDark,
        border = BorderStroke(1.dp, PrimaryRed)
    ) {
        Text(
            text = message,
            color = OffWhite,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}
