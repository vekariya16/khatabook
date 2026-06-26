package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Customer
import com.example.data.Transaction
import com.example.ui.LedgerViewModel
import com.example.ui.CustomerFilter
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("main_scaffold")
                ) { innerPadding ->
                    LedgerAppScreen(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LedgerAppScreen(
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = viewModel()
) {
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val activeCustomer by viewModel.activeCustomer.collectAsStateWithLifecycle()
    val activeTransactions by viewModel.activeTransactions.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val summary by viewModel.summaryState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filterType by viewModel.filterType.collectAsStateWithLifecycle()

    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val isPinSet by viewModel.isPinSet.collectAsStateWithLifecycle()
    val savedUsername by viewModel.savedUsername.collectAsStateWithLifecycle()

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showAddTransactionDialog by remember { mutableStateOf(false) }
    var transactionDialogType by remember { mutableStateOf("CREDIT") } // CREDIT or PAYMENT

    var showDeleteCustomerConfirm by remember { mutableStateOf<Customer?>(null) }
    var showDeleteTransactionConfirm by remember { mutableStateOf<Transaction?>(null) }

    Box(modifier = modifier.background(MaterialTheme.colorScheme.background)) {
        if (!isLoggedIn) {
            LoginScreen(
                isPinSet = isPinSet,
                username = savedUsername,
                onLogin = { pin -> viewModel.verifyPin(pin) },
                onRegister = { name, pin -> viewModel.registerUser(name, pin) }
            )
        } else {
            AnimatedContent(
                targetState = selectedCustomerId,
                transitionSpec = {
                    if (targetState != null) {
                        // Slide in details from right, slide out list to left
                        slideInHorizontally { width -> width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> -width } + fadeOut()
                    } else {
                        // Slide list back from left, slide details out to right
                        slideInHorizontally { width -> -width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> width } + fadeOut()
                    }
                },
                label = "ScreenTransition"
            ) { targetId ->
                if (targetId == null) {
                    // DASHBOARD CUSTOMERS LIST
                    DashboardScreen(
                        customers = customers,
                        summary = summary,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.searchQuery.value = it },
                        currentFilter = filterType,
                        onFilterChange = { viewModel.filterType.value = it },
                        onCustomerClick = { viewModel.selectCustomer(it.id) },
                        onAddCustomerClick = { showAddCustomerDialog = true },
                        onDeleteCustomerClick = { showDeleteCustomerConfirm = it },
                        onLogoutClick = { viewModel.logout() }
                    )
                } else {
                // CUSTOMER LEDGER DETAIL VIEW
                activeCustomer?.let { customer ->
                    CustomerLedgerScreen(
                        customer = customer,
                        transactions = activeTransactions,
                        onBackClick = { viewModel.selectCustomer(null) },
                        onGaveCreditClick = {
                            transactionDialogType = "CREDIT"
                            showAddTransactionDialog = true
                        },
                        onGotPaymentClick = {
                            transactionDialogType = "PAYMENT"
                            showAddTransactionDialog = true
                        },
                        onDeleteTransactionClick = { showDeleteTransactionConfirm = it }
                    )
                } ?: Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        // Dialogs
        if (showAddCustomerDialog) {
            AddCustomerDialog(
                onDismiss = { showAddCustomerDialog = false },
                onConfirm = { name, phone, shop ->
                    viewModel.addCustomer(name, phone, shop)
                    showAddCustomerDialog = false
                }
            )
        }

        if (showAddTransactionDialog && selectedCustomerId != null) {
            AddTransactionDialog(
                type = transactionDialogType,
                onDismiss = { showAddTransactionDialog = false },
                onConfirm = { amount, description ->
                    viewModel.addTransaction(
                        customerId = selectedCustomerId!!,
                        amount = amount,
                        type = transactionDialogType,
                        description = description
                    )
                    showAddTransactionDialog = false
                }
            )
        }

        showDeleteCustomerConfirm?.let { customer ->
            AlertDialog(
                onDismissRequest = { showDeleteCustomerConfirm = null },
                icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = GeoRed) },
                title = { Text("Delete Customer?") },
                text = { Text("This will permanently delete ${customer.name} and all their transaction histories. This cannot be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteCustomer(customer)
                            showDeleteCustomerConfirm = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = GeoRed)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteCustomerConfirm = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        showDeleteTransactionConfirm?.let { transaction ->
            AlertDialog(
                onDismissRequest = { showDeleteTransactionConfirm = null },
                icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = GeoRed) },
                title = { Text("Delete Transaction?") },
                text = { Text("Are you sure you want to delete this transaction entry? This will re-adjust the customer's credit balance.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deleteTransaction(transaction.id)
                            showDeleteTransactionConfirm = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = GeoRed)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteTransactionConfirm = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
    }
}

// ----------------------------------------------------------------------------
// DASHBOARD VIEW
// ----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    customers: List<Customer>,
    summary: com.example.ui.LedgerSummary,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    currentFilter: CustomerFilter,
    onFilterChange: (CustomerFilter) -> Unit,
    onCustomerClick: (Customer) -> Unit,
    onAddCustomerClick: () -> Unit,
    onDeleteCustomerClick: (Customer) -> Unit,
    onLogoutClick: () -> Unit
) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddCustomerClick,
                containerColor = GeoSecondary,
                contentColor = GeoDarkTeal,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Customer")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Customer", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // APP HEADER BAR
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "My Business Ledger",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onLogoutClick,
                        modifier = Modifier.testTag("lock_app_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock App",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.testTag("dashboard_app_bar")
            )

            // SUMMARY SCOREBOARD CARD
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = GeoSurfaceVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NET BOOK BALANCE",
                        color = GeoMutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatCurrency(summary.netBalance),
                        color = if (summary.netBalance >= 0) GeoGreen else GeoRed,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Divider(color = GeoDivider, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "YOU'LL GIVE (ADV)",
                                color = GeoMutedText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCurrency(summary.totalAdvance),
                                color = GeoRed,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(36.dp)
                                .background(GeoDivider)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "YOU'LL GET (DUE)",
                                color = GeoMutedText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCurrency(summary.totalDue),
                                color = GeoGreen,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // SEARCH BAR CONTAINER
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search customer by name or phone...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = GeoPrimary,
                    unfocusedBorderColor = GeoBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("search_customer_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // FILTER CHIPS ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // All Customers
                val isAllSelected = currentFilter == CustomerFilter.ALL
                Box(
                    modifier = Modifier
                        .background(
                            color = if (isAllSelected) GeoPrimary else GeoBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onFilterChange(CustomerFilter.ALL) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Customers",
                        color = if (isAllSelected) Color.White else Color(0xFF49454E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Due (You Get)
                val isDueSelected = currentFilter == CustomerFilter.DUE
                Box(
                    modifier = Modifier
                        .background(
                            color = if (isDueSelected) GeoPrimary else GeoBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onFilterChange(CustomerFilter.DUE) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "You'll Get",
                        color = if (isDueSelected) Color.White else Color(0xFF49454E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Advance (You Give)
                val isAdvSelected = currentFilter == CustomerFilter.ADVANCE
                Box(
                    modifier = Modifier
                        .background(
                            color = if (isAdvSelected) GeoPrimary else GeoBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onFilterChange(CustomerFilter.ADVANCE) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "You'll Give",
                        color = if (isAdvSelected) Color.White else Color(0xFF49454E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // CUSTOMER COUNT BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${customers.size} Customer${if (customers.size == 1) "" else "s"}",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
            }

            // CLIENTS LIST OR EMPTY STATE
            if (customers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(80.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) "No customers registered yet." else "No matching customer found.",
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) "Click \"Add Customer\" below to create your first client ledger book!" else "Check your spelling or search using another keyword.",
                            fontSize = 13.sp,
                            color = Color.LightGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("customer_lazy_list")
                ) {
                    items(customers, key = { it.id }) { customer ->
                        CustomerItemCard(
                            customer = customer,
                            onClick = { onCustomerClick(customer) },
                            onDeleteClick = { onDeleteCustomerClick(customer) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerItemCard(
    customer: Customer,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick)
            .border(1.dp, GeoBorder, RoundedCornerShape(16.dp))
            .testTag("customer_card_${customer.id}"),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // CLIENT AVATAR (Geometric deep teal / soft terracotta colors)
            val firstLetter = customer.name.firstOrNull()?.toString()?.uppercase() ?: "C"
            val avatarBg = remember(customer.name) {
                val colors = listOf(
                    GeoPrimary,
                    Color(0xFF914D00), // Muted Terracotta
                    Color(0xFF7D5260), // Muted Rose
                    Color(0xFF49454E), // Slate Charcoal
                    Color(0xFF006D39)  // Deep Muted Green
                )
                colors[kotlin.math.abs(customer.name.hashCode()) % colors.size]
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(avatarBg, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = firstLetter,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // INFO
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.name,
                    fontWeight = FontWeight.Bold,
                    color = GeoOnBackground,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                customer.businessName?.let { shop ->
                    Text(
                        text = shop,
                        color = GeoPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (customer.phone.isNotEmpty()) customer.phone else "No phone info",
                    color = GeoMutedText,
                    fontSize = 12.sp
                )
            }

            // CREDIT BALANCE COLUMNS
            Column(horizontalAlignment = Alignment.End) {
                val absBalanceFormatted = formatCurrency(customer.balance)
                when {
                    customer.balance > 0 -> {
                        Text(
                            text = absBalanceFormatted,
                            color = GeoGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "You Get",
                            color = GeoGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    customer.balance < 0 -> {
                        Text(
                            text = absBalanceFormatted,
                            color = GeoRed,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "You Give",
                            color = GeoRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    else -> {
                        Text(
                            text = "₹0.00",
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Settled",
                            color = Color.Gray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // QUICK DELETE ICON
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete customer",
                    tint = Color.LightGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ----------------------------------------------------------------------------
// INDIVIDUAL CUSTOMER LEDGER VIEW
// ----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerLedgerScreen(
    customer: Customer,
    transactions: List<Transaction>,
    onBackClick: () -> Unit,
    onGaveCreditClick: () -> Unit,
    onGotPaymentClick: () -> Unit,
    onDeleteTransactionClick: (Transaction) -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = customer.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = GeoOnBackground
                        )
                        if (!customer.businessName.isNullOrBlank() || customer.phone.isNotEmpty()) {
                            Text(
                                text = listOfNotNull(customer.businessName, customer.phone).joinToString(" | "),
                                fontSize = 11.sp,
                                color = GeoMutedText
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = GeoOnBackground)
                    }
                },
                actions = {
                    if (customer.phone.isNotEmpty()) {
                        IconButton(onClick = {
                            val intent = Intent(Intent.ACTION_DIAL).apply {
                                data = Uri.parse("tel:${customer.phone}")
                            }
                            context.startActivity(intent)
                        }) {
                            Icon(Icons.Default.Phone, contentDescription = "Call customer", tint = GeoOnBackground)
                        }
                    }
                    IconButton(onClick = {
                        shareLedgerSummary(context, customer)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Reminder", tint = GeoOnBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GeoBackground,
                    titleContentColor = GeoOnBackground
                )
            )
        },
        bottomBar = {
            // CREDIT & DEBIT HUGE DOUBLE ACTION BUTTONS (The classic OkCredit layout)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                shadowElevation = 0.dp,
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onGaveCreditClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("gave_credit_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GeoRed),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "GAVE CREDIT (₹)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }

                    Button(
                        onClick = onGotPaymentClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("got_payment_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GeoGreen),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "GOT PAYMENT (₹)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // OUTSTANDING BALANCE SCORECARD
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(1.dp, GeoBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        customer.balance > 0 -> GeoGreenLight
                        customer.balance < 0 -> GeoRedLight
                        else -> GeoSurfaceVariant
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CURRENT BOOK BALANCE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = GeoMutedText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                customer.balance > 0 -> "You get: ${formatCurrency(customer.balance)}"
                                customer.balance < 0 -> "You owe: ${formatCurrency(customer.balance)}"
                                else -> "All settled (₹0.00)"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                customer.balance > 0 -> GeoGreen
                                customer.balance < 0 -> GeoRed
                                else -> GeoOnBackground
                            }
                        )
                    }
                    if (customer.balance != 0.0) {
                        Button(
                            onClick = {
                                shareReminderMessage(context, customer)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (customer.balance > 0) GeoGreen else GeoRed
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remind", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // DOUBLE-COLUMN TABLE HEADER (Classic ledger page style)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GeoBorder)
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "TRANSACTION DETAILS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeoMutedText,
                        modifier = Modifier.weight(1.8f)
                    )
                    Text(
                        text = "GAVE (CREDIT)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeoRed,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "GOT (PAYMENT)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeoGreen,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // LIST OF LEDGER TRANSACTIONS
            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Empty Ledger Book",
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Click GAVE CREDIT or GOT PAYMENT below to insert transactions for ${customer.name}.",
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("ledger_transactions_lazy_list")
                ) {
                    items(transactions, key = { it.id }) { txn ->
                        TransactionRow(
                            transaction = txn,
                            onDelete = { onDeleteTransactionClick(txn) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRow(
    transaction: Transaction,
    onDelete: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val formattedDate = remember(transaction.timestamp) { sdf.format(Date(transaction.timestamp)) }

    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, Color(0xFFF5F5F5))
            .combinedClickable(
                onClick = { showMenu = true },
                onLongClick = { onDelete() }
            )
            .background(Color.White)
            .padding(vertical = 12.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Column: Date & Note
        Column(
            modifier = Modifier.weight(1.8f)
        ) {
            Text(
                text = formattedDate,
                fontSize = 11.sp,
                color = Color.Gray,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (transaction.description.isNotBlank()) transaction.description else "No description",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (transaction.description.isNotBlank()) Color.DarkGray else Color.LightGray
            )
        }

        // Middle Column: GAVE (Credit)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (transaction.type == "CREDIT") {
                Text(
                    text = String.format("%.2f", transaction.amount),
                    color = GeoRed,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    textAlign = TextAlign.End
                )
            } else {
                Text("-", color = Color.LightGray, fontSize = 14.sp)
            }
        }

        // Right Column: GOT (Payment)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (transaction.type == "PAYMENT") {
                Text(
                    text = String.format("%.2f", transaction.amount),
                    color = GeoGreen,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    textAlign = TextAlign.End
                )
            } else {
                Text("-", color = Color.LightGray, fontSize = 14.sp)
            }
        }

        // Action Trigger for quick deletes
        Box {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove entry",
                    tint = Color.LightGray.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ----------------------------------------------------------------------------
// INTERACTIVE DIALOGS
// ----------------------------------------------------------------------------
@Composable
fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var shopName by remember { mutableStateOf("") }

    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Customer", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    isError = nameError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_customer_name_input")
                )
                if (nameError) {
                    Text("Name field is required", color = GeoRed, fontSize = 11.sp)
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_customer_phone_input")
                )

                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("Shop / Business (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_customer_business_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        onConfirm(
                            name.trim(),
                            phone.trim(),
                            if (shopName.isBlank()) null else shopName.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("submit_add_customer_button")
            ) {
                Text("Save Ledger")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    type: String, // CREDIT or PAYMENT
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var amountStr by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (type == "CREDIT") "Gave Credit (Udhaar)" else "Accept Payment (Got)",
                fontWeight = FontWeight.Bold,
                color = if (type == "CREDIT") GeoRed else GeoGreen
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = it
                        amountError = false
                    },
                    label = { Text("Amount (₹) *") },
                    singleLine = true,
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (type == "CREDIT") GeoRed else GeoGreen,
                        focusedLabelColor = if (type == "CREDIT") GeoRed else GeoGreen
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_txn_amount_input")
                )

                // OKCREDIT HIGH-SPEED PRESET CHIPS
                Text("Quick Preset Amount:", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("100", "500", "1000", "5000").forEach { preset ->
                        FilterChip(
                            selected = amountStr == preset,
                            onClick = { amountStr = preset },
                            label = { Text("₹$preset", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (type == "CREDIT") GeoRedLight else GeoGreenLight,
                                selectedLabelColor = if (type == "CREDIT") GeoRed else GeoGreen
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Note (e.g. Milk bill)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_txn_desc_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        amountError = true
                    } else {
                        onConfirm(amount, description.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == "CREDIT") GeoRed else GeoGreen
                ),
                modifier = Modifier.testTag("submit_add_txn_button")
            ) {
                Text("Confirm Transaction", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ----------------------------------------------------------------------------
// UTILITY FUNCTIONS & SHARING REMINDERS
// ----------------------------------------------------------------------------
fun formatCurrency(amount: Double): String {
    val absAmount = kotlin.math.abs(amount)
    val formatted = String.format("%.2f", absAmount)
    return if (amount < 0) "-₹$formatted" else "₹$formatted"
}

fun shareReminderMessage(context: Context, customer: Customer) {
    if (customer.balance == 0.0) return

    val message = if (customer.balance > 0) {
        "Dear ${customer.name}, your outstanding credit balance of ₹${String.format("%.2f", customer.balance)} is pending in our register. Please settle it soon. Thank you!"
    } else {
        "Dear ${customer.name}, we have recorded an advance payment of ₹${String.format("%.2f", -customer.balance)} under your account ledger. Thank you!"
    }

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Send Reminder Via"))
}

fun shareLedgerSummary(context: Context, customer: Customer) {
    val statusText = when {
        customer.balance > 0 -> "outstanding debt of ₹${String.format("%.2f", customer.balance)}"
        customer.balance < 0 -> "advance payment of ₹${String.format("%.2f", -customer.balance)}"
        else -> "settled balance (₹0.00)"
    }
    val summaryReport = """
        --- BUSINESS LEDGER REPORT ---
        Customer: ${customer.name}
        Phone: ${customer.phone.ifBlank { "N/A" }}
        Status: $statusText
        Generated At: ${SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault()).format(Date())}
        Thank you for your business!
    """.trimIndent()

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, summaryReport)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Ledger Book Summary"))
}

@Composable
fun LoginScreen(
    isPinSet: Boolean,
    username: String,
    onLogin: (String) -> Boolean,
    onRegister: (String, String) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pinVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GeoBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .background(Color.White, RoundedCornerShape(24.dp))
                .border(1.dp, GeoBorder, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Elegant Geometric Brand Icon/Logo
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(GeoSecondary, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = GeoPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Khata Master",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = GeoPrimary,
                letterSpacing = (-0.5).sp
            )

            Text(
                text = "Your Secure Digital Ledger Book",
                fontSize = 12.sp,
                color = GeoMutedText,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(32.dp))

            if (!isPinSet) {
                // REGISTRATION MODE
                Text(
                    text = "CREATE SECURE ACCOUNT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoPrimary,
                    letterSpacing = 1.sp,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it; errorMessage = null },
                    label = { Text("Business/Merchant Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = GeoMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeoPrimary,
                        unfocusedBorderColor = GeoBorder,
                        focusedLabelColor = GeoPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_name_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { 
                        if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                            pinInput = it
                            errorMessage = null
                        }
                    },
                    label = { Text("Set 4-Digit PIN") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GeoMutedText) },
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) Icons.Default.Info else Icons.Default.Lock,
                                contentDescription = "Toggle PIN visibility"
                            )
                        }
                    },
                    visualTransformation = if (pinVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeoPrimary,
                        unfocusedBorderColor = GeoBorder,
                        focusedLabelColor = GeoPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_pin_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = confirmPinInput,
                    onValueChange = { 
                        if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                            confirmPinInput = it
                            errorMessage = null
                        }
                    },
                    label = { Text("Confirm 4-Digit PIN") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GeoMutedText) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeoPrimary,
                        unfocusedBorderColor = GeoBorder,
                        focusedLabelColor = GeoPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_confirm_pin_input")
                )

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = msg, color = GeoRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (nameInput.trim().isEmpty()) {
                            errorMessage = "Please enter your business or merchant name."
                        } else if (pinInput.length != 4) {
                            errorMessage = "Security PIN must be exactly 4 digits."
                        } else if (pinInput != confirmPinInput) {
                            errorMessage = "PINs do not match."
                        } else {
                            onRegister(nameInput.trim(), pinInput)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GeoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("register_button")
                ) {
                    Text("Create Secure Ledger", fontWeight = FontWeight.Bold, color = Color.White)
                }
            } else {
                // LOGIN / UNLOCK MODE
                Text(
                    text = "SECURE UNLOCK",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoPrimary,
                    letterSpacing = 1.sp,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Welcome back, $username!",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoOnBackground,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { 
                        if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                            pinInput = it
                            errorMessage = null
                            if (it.length == 4) {
                                val success = onLogin(it)
                                if (!success) {
                                    errorMessage = "Incorrect PIN. Please try again."
                                }
                            }
                        }
                    },
                    label = { Text("Enter 4-Digit Security PIN") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = GeoMutedText) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeoPrimary,
                        unfocusedBorderColor = GeoBorder,
                        focusedLabelColor = GeoPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_pin_input")
                )

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = msg, color = GeoRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (pinInput.length != 4) {
                            errorMessage = "Please enter your 4-digit PIN."
                        } else {
                            val success = onLogin(pinInput)
                            if (!success) {
                                errorMessage = "Incorrect PIN. Please try again."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GeoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("login_button")
                ) {
                    Text("Unlock Ledger", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
