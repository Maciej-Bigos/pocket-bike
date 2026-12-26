package com.example.pocketbike.ui.invoices

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketbike.R
import com.example.pocketbike.data.Bike
import com.example.pocketbike.data.Invoice
import com.example.pocketbike.ui.common.DateFormatting
import com.example.pocketbike.ui.theme.AccentYellow
import com.example.pocketbike.ui.theme.BackgroundDark
import com.example.pocketbike.ui.theme.OffWhite
import com.example.pocketbike.ui.theme.OnAccentYellow
import com.example.pocketbike.ui.theme.PrimaryRed
import com.example.pocketbike.ui.theme.RedIconTint
import com.example.pocketbike.ui.theme.SurfaceBorder
import com.example.pocketbike.ui.theme.SurfaceDark
import com.example.pocketbike.ui.theme.TextMuted
import com.example.pocketbike.ui.theme.TextSecondaryLight

@Composable
fun InvoicesScreen(
    onBackClick: () -> Unit,
    onAddInvoiceClick: () -> Unit,
    viewModel: InvoicesViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var invoicePendingDeletion by remember { mutableStateOf<Invoice?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
            viewModel.onSnackbarShown()
        }
    }

    LaunchedEffect(uiState.pendingOpenUrl) {
        val url = uiState.pendingOpenUrl ?: return@LaunchedEffect
        viewModel.onOpenUrlHandled()

        val uri = Uri.parse(url)
        val pdfIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
        }
        try {
            context.startActivity(pdfIntent)
        } catch (_: ActivityNotFoundException) {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri)
            try {
                context.startActivity(fallbackIntent)
            } catch (_: ActivityNotFoundException) {
                viewModel.showMessage(
                    "Brak aplikacji do otwierania plików PDF na tym urządzeniu."
                )
            }
        } catch (_: Exception) {
            viewModel.showMessage("Nie udało się uruchomić podglądu faktury PDF.")
        }
    }

    val invoiceToDelete = invoicePendingDeletion
    if (invoiceToDelete != null) {
        AlertDialog(
            onDismissRequest = { invoicePendingDeletion = null },
            containerColor = SurfaceDark,
            titleContentColor = OffWhite,
            textContentColor = TextSecondaryLight,
            title = {
                Text(
                    text = "Usunąć fakturę?",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Czy na pewno chcesz usunąć fakturę „${invoiceToDelete.title}” (${invoiceToDelete.invoiceNumber})? Powiązany plik PDF również zostanie usunięty."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = invoiceToDelete
                        invoicePendingDeletion = null
                        viewModel.deleteInvoice(target)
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
                TextButton(onClick = { invoicePendingDeletion = null }) {
                    Text(
                        text = "Anuluj",
                        color = TextSecondaryLight
                    )
                }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            BackToBikeButton(onClick = onBackClick)

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "FAKTURY",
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

            when (val state = uiState.invoicesState) {
                is InvoicesLoadState.Loading -> {
                    CenteredLoadingState(
                        label = "Ładowanie faktur...",
                        modifier = Modifier.weight(1f)
                    )
                }

                is InvoicesLoadState.Error -> {
                    ErrorStateCard(
                        title = "Błąd ładowania faktur",
                        message = state.message,
                        onRetry = { viewModel.loadInvoices() },
                        modifier = Modifier.weight(1f)
                    )
                }

                is InvoicesLoadState.Success -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        if (state.invoices.isEmpty()) {
                            item(key = "invoices_empty") {
                                EmptyInvoicesCard()
                            }
                        } else {
                            items(
                                items = state.invoices,
                                key = { it.id.ifBlank { "${it.invoiceNumber}_${it.issueDate}" } }
                            ) { invoice ->
                                val isBusy = uiState.openingInvoiceId == invoice.id ||
                                    uiState.deletingInvoiceId == invoice.id
                                val isAnyBusy = uiState.openingInvoiceId != null ||
                                    uiState.deletingInvoiceId != null
                                InvoiceCard(
                                    invoice = invoice,
                                    isBusy = isBusy,
                                    enabled = !isAnyBusy,
                                    onClick = { viewModel.openInvoice(invoice) },
                                    onDeleteClick = { invoicePendingDeletion = invoice }
                                )
                            }
                        }

                        item(key = "add_invoice_button") {
                            Spacer(modifier = Modifier.height(6.dp))
                            AddInvoiceButton(
                                enabled = uiState.deletingInvoiceId == null && uiState.openingInvoiceId == null,
                                onClick = onAddInvoiceClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackToBikeButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_back),
            contentDescription = "Wróć do roweru",
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Rower",
            color = TextSecondaryLight,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun InvoiceCard(
    invoice: Invoice,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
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
                Text(
                    text = invoice.title,
                    color = OffWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = invoice.invoiceNumber,
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Wystawiono: ${DateFormatting.formatIsoToPolishDisplay(invoice.issueDate)}",
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (isBusy) {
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
                        .clickable(enabled = enabled, onClick = onDeleteClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyInvoicesCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Brak zapisanych faktur",
                color = OffWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Dodaj pierwszą fakturę PDF, aby przechowywać dokumenty zakupu i serwisu tego roweru.",
                color = TextSecondaryLight,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun AddInvoiceButton(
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

private fun formatBikeSubtitle(bike: Bike): String {
    val brandModel = listOf(bike.brand, bike.model)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return listOf(bike.customName, brandModel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}
