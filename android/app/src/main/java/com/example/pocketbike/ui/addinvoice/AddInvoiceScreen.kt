package com.example.pocketbike.ui.addinvoice

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketbike.R
import com.example.pocketbike.data.Bike
import com.example.pocketbike.data.PdfFileHelper
import com.example.pocketbike.data.SelectedPdfFile
import com.example.pocketbike.ui.common.DateFormatting
import com.example.pocketbike.ui.theme.AccentYellow
import com.example.pocketbike.ui.theme.BackgroundDark
import com.example.pocketbike.ui.theme.OffWhite
import com.example.pocketbike.ui.theme.OnAccentYellow
import com.example.pocketbike.ui.theme.OutlineMuted
import com.example.pocketbike.ui.theme.PrimaryRed
import com.example.pocketbike.ui.theme.RedContainerDark
import com.example.pocketbike.ui.theme.RedIconTint
import com.example.pocketbike.ui.theme.SurfaceBorder
import com.example.pocketbike.ui.theme.SurfaceDark
import com.example.pocketbike.ui.theme.TextMuted
import com.example.pocketbike.ui.theme.TextSecondaryLight
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddInvoiceScreen(
    onBackClick: () -> Unit,
    onInvoiceAdded: () -> Unit,
    viewModel: AddInvoiceViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var showDatePicker by remember { mutableStateOf(false) }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onPdfSelected(context, uri)
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onInvoiceAdded()
        }
    }

    BackHandler(enabled = uiState.isSubmitting) {
        // Prevent leaving the screen while invoice is being uploaded and saved
    }

    if (showDatePicker) {
        val initialMillis = DateFormatting.localDateToUtcMillis(
            uiState.selectedDate ?: LocalDate.now()
        )
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(
                containerColor = SurfaceDark
            ),
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            viewModel.onDateSelected(
                                DateFormatting.utcMillisToLocalDate(selectedMillis)
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(
                        text = "OK",
                        color = PrimaryRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(
                        text = "Anuluj",
                        color = TextSecondaryLight
                    )
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextSecondaryLight,
                    headlineContentColor = OffWhite,
                    weekdayContentColor = TextMuted,
                    subheadContentColor = TextSecondaryLight,
                    yearContentColor = OffWhite,
                    currentYearContentColor = PrimaryRed,
                    selectedYearContentColor = OffWhite,
                    selectedYearContainerColor = PrimaryRed,
                    dayContentColor = OffWhite,
                    selectedDayContentColor = OffWhite,
                    selectedDayContainerColor = PrimaryRed,
                    todayContentColor = PrimaryRed,
                    todayDateBorderColor = PrimaryRed
                )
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

        BackToInvoicesButton(
            enabled = !uiState.isSubmitting,
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "DODAJ FAKTURĘ",
            color = OffWhite,
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.5).sp
        )

        val subtitle = uiState.bike?.let(::formatBikeSubtitle)
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = TextSecondaryLight,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        InvoiceTextField(
            value = uiState.title,
            onValueChange = viewModel::onTitleChange,
            label = "Nazwa faktury",
            placeholder = "Np. Przegląd roweru",
            errorMessage = uiState.titleError,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        InvoiceDateField(
            selectedDate = uiState.selectedDate,
            errorMessage = uiState.dateError,
            enabled = !uiState.isSubmitting,
            onOpenPicker = {
                focusManager.clearFocus()
                showDatePicker = true
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        InvoiceTextField(
            value = uiState.invoiceNumber,
            onValueChange = viewModel::onInvoiceNumberChange,
            label = "Numer faktury",
            placeholder = "Np. FV/118/09/2025",
            errorMessage = uiState.invoiceNumberError,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Plik z fakturą",
            color = OffWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(12.dp))

        PdfPickerCard(
            selectedPdf = uiState.selectedPdf,
            isValidating = uiState.isValidatingPdf,
            hasError = uiState.fileError != null,
            enabled = !uiState.isSubmitting && !uiState.isValidatingPdf,
            onClick = {
                focusManager.clearFocus()
                openPdfLauncher.launch(arrayOf("application/pdf"))
            }
        )

        if (uiState.fileError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = uiState.fileError!!,
                color = RedIconTint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (uiState.submitError != null) {
            Spacer(modifier = Modifier.height(16.dp))
            SubmitErrorBanner(message = uiState.submitError!!)
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.submit(context)
            },
            enabled = !uiState.isSubmitting && !uiState.isValidatingPdf,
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
private fun BackToInvoicesButton(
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
            contentDescription = "Wróć do faktur",
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Faktury",
            color = TextSecondaryLight,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun InvoiceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    errorMessage: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
            colors = invoiceTextFieldColors()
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
private fun InvoiceDateField(
    selectedDate: LocalDate?,
    errorMessage: String?,
    enabled: Boolean,
    onOpenPicker: () -> Unit
) {
    val displayText = selectedDate?.let { DateFormatting.formatForInputField(it) } ?: ""
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource, enabled) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release && enabled) {
                onOpenPicker()
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            readOnly = true,
            singleLine = true,
            isError = errorMessage != null,
            interactionSource = interactionSource,
            label = {
                Text(
                    text = "Data wystawienia",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            placeholder = {
                Text(
                    text = "DD.MM.RRRR",
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onOpenPicker,
                    enabled = enabled
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar),
                        contentDescription = "Wybierz datę wystawienia",
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            shape = RoundedCornerShape(6.dp),
            colors = invoiceTextFieldColors()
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
private fun PdfPickerCard(
    selectedPdf: SelectedPdfFile?,
    isValidating: Boolean,
    hasError: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (hasError) PrimaryRed else SurfaceBorder

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                color = AccentYellow
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_pdf),
                        contentDescription = "Dokument PDF",
                        tint = OnAccentYellow,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (selectedPdf != null) {
                    Text(
                        text = selectedPdf.displayName,
                        color = OffWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val formattedSize = PdfFileHelper.formatFileSize(selectedPdf.sizeBytes)
                    val subtitle = if (formattedSize != null) {
                        "Dokument PDF · $formattedSize"
                    } else {
                        "Dokument PDF · kliknij, aby zmienić"
                    }
                    Text(
                        text = subtitle,
                        color = TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Wybierz plik",
                        color = OffWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Dokument PDF",
                        color = TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (isValidating) {
                CircularProgressIndicator(
                    color = PrimaryRed,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                ChevronRightIcon(
                    color = TextSecondaryLight,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun invoiceTextFieldColors() = OutlinedTextFieldDefaults.colors(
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

private fun formatBikeSubtitle(bike: Bike): String {
    val brandModel = listOf(bike.brand, bike.model)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return listOf(bike.customName, brandModel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}
