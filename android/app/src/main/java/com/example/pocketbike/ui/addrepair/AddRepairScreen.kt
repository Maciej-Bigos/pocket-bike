package com.example.pocketbike.ui.addrepair

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pocketbike.R
import com.example.pocketbike.data.BikeWithPhoto
import com.example.pocketbike.ui.common.DateFormatting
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
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRepairScreen(
    onBackClick: () -> Unit,
    onRepairAdded: () -> Unit,
    viewModel: AddRepairViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onRepairAdded()
        }
    }

    BackHandler(enabled = uiState.isSubmitting) {
        // Prevent leaving the screen while repair is being saved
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

        BackToRepairsButton(
            enabled = !uiState.isSubmitting,
            onClick = onBackClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "DODAJ NAPRAWĘ",
            color = OffWhite,
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.5).sp
        )

        if (uiState.bikeWithPhoto != null) {
            Spacer(modifier = Modifier.height(20.dp))
            BikeSummaryCard(bikeWithPhoto = uiState.bikeWithPhoto!!)
        }

        Spacer(modifier = Modifier.height(22.dp))

        RepairTextField(
            value = uiState.serviceName,
            onValueChange = viewModel::onServiceNameChange,
            label = "Nazwa serwisu",
            placeholder = "Np. Serwis Rowerowy",
            errorMessage = uiState.serviceNameError,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        RepairDateField(
            selectedDate = uiState.selectedDate,
            errorMessage = uiState.dateError,
            enabled = !uiState.isSubmitting,
            onOpenPicker = {
                focusManager.clearFocus()
                showDatePicker = true
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        RepairDescriptionField(
            value = uiState.description,
            onValueChange = viewModel::onDescriptionChange,
            enabled = !uiState.isSubmitting
        )

        if (uiState.submitError != null) {
            Spacer(modifier = Modifier.height(16.dp))
            SubmitErrorBanner(message = uiState.submitError!!)
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.submit()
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
private fun BackToRepairsButton(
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
            contentDescription = "Wróć do napraw",
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Naprawy",
            color = TextSecondaryLight,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BikeSummaryCard(bikeWithPhoto: BikeWithPhoto) {
    val subtitle = listOf(bikeWithPhoto.bike.brand, bikeWithPhoto.bike.model)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceBorder),
                contentAlignment = Alignment.Center
            ) {
                if (!bikeWithPhoto.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = bikeWithPhoto.photoUrl,
                        contentDescription = bikeWithPhoto.bike.customName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add_photo),
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = bikeWithPhoto.bike.customName,
                    color = OffWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = TextMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RepairTextField(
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
            colors = repairTextFieldColors()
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
private fun RepairDateField(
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
                    text = "Data",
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
                        contentDescription = "Wybierz datę",
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            shape = RoundedCornerShape(6.dp),
            colors = repairTextFieldColors()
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
private fun RepairDescriptionField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
        enabled = enabled,
        singleLine = false,
        maxLines = 8,
        label = {
            Text(
                text = "Opis",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        placeholder = {
            Text(
                text = "Opisz wykonaną naprawę",
                color = TextMuted
            )
        },
        shape = RoundedCornerShape(6.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences
        ),
        colors = repairTextFieldColors()
    )
}

@Composable
private fun repairTextFieldColors() = OutlinedTextFieldDefaults.colors(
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
