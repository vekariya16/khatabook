package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.Customer
import com.example.data.LedgerRepository
import com.example.data.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CustomerFilter {
    ALL, DUE, ADVANCE
}

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LedgerRepository
    private val sharedPrefs = application.getSharedPreferences("khata_prefs", android.content.Context.MODE_PRIVATE)

    // Authentication States
    val isLoggedIn = MutableStateFlow(false)
    val isPinSet = MutableStateFlow(false)
    val savedUsername = MutableStateFlow("Merchant")

    init {
        val database = AppDatabase.getDatabase(application)
        repository = LedgerRepository(database.ledgerDao())
        
        // Load initial auth states
        isPinSet.value = sharedPrefs.contains("user_pin")
        savedUsername.value = sharedPrefs.getString("user_name", "Merchant") ?: "Merchant"
    }

    fun verifyPin(pin: String): Boolean {
        val storedPin = sharedPrefs.getString("user_pin", "") ?: ""
        return if (storedPin == pin) {
            isLoggedIn.value = true
            true
        } else {
            false
        }
    }

    fun registerUser(name: String, pin: String) {
        sharedPrefs.edit()
            .putString("user_name", name.trim().ifEmpty { "Merchant" })
            .putString("user_pin", pin)
            .apply()
        
        savedUsername.value = name.trim().ifEmpty { "Merchant" }
        isPinSet.value = true
        isLoggedIn.value = true
    }

    fun logout() {
        isLoggedIn.value = false
    }

    // Search filter query
    val searchQuery = MutableStateFlow("")

    // Selected filter type (ALL, DUE, ADVANCE)
    val filterType = MutableStateFlow(CustomerFilter.ALL)

    // Selected customer ID for detailed ledger view
    val selectedCustomerId = MutableStateFlow<Int?>(null)

    // All customers reactive stream
    private val allCustomers = repository.allCustomers

    // Filtered customers list based on search query and filter type
    val customers: StateFlow<List<Customer>> = combine(allCustomers, searchQuery, filterType) { list, query, filter ->
        val searched = if (query.isBlank()) {
            list
        } else {
            list.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.phone.contains(query) ||
                (it.businessName?.contains(query, ignoreCase = true) ?: false)
            }
        }
        when (filter) {
            CustomerFilter.ALL -> searched
            CustomerFilter.DUE -> searched.filter { it.balance > 0 }
            CustomerFilter.ADVANCE -> searched.filter { it.balance < 0 }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Total summary metrics: Due to you (Credit), or Advance (We owe them)
    val summaryState: StateFlow<LedgerSummary> = allCustomers.combine(flowOf(Unit)) { list, _ ->
        var totalDue = 0.0      // Total money customers owe us (positive balance)
        var totalAdvance = 0.0  // Total advance money received (negative balance)
        for (customer in list) {
            if (customer.balance > 0) {
                totalDue += customer.balance
            } else if (customer.balance < 0) {
                totalAdvance += -customer.balance
            }
        }
        LedgerSummary(
            totalDue = totalDue,
            totalAdvance = totalAdvance,
            netBalance = totalDue - totalAdvance
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LedgerSummary()
    )

    // Active customer object reactively updated
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeCustomer: StateFlow<Customer?> = selectedCustomerId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.getCustomer(id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // Active customer's transactions list
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeTransactions: StateFlow<List<Transaction>> = selectedCustomerId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.getTransactions(id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Create a new customer
    fun addCustomer(name: String, phone: String, businessName: String?) {
        viewModelScope.launch {
            repository.insertCustomer(
                Customer(
                    name = name,
                    phone = phone,
                    businessName = if (businessName.isNullOrBlank()) null else businessName
                )
            )
        }
    }

    // Delete customer
    fun deleteCustomer(customer: Customer) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
            if (selectedCustomerId.value == customer.id) {
                selectedCustomerId.value = null
            }
        }
    }

    // Record a credit or payment transaction
    fun addTransaction(customerId: Int, amount: Double, type: String, description: String) {
        viewModelScope.launch {
            repository.addTransaction(
                Transaction(
                    customerId = customerId,
                    amount = amount,
                    type = type,
                    description = description,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    // Delete a transaction from ledger
    fun deleteTransaction(transactionId: Int) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
        }
    }

    // Select a customer for details
    fun selectCustomer(customerId: Int?) {
        selectedCustomerId.value = customerId
    }
}

data class LedgerSummary(
    val totalDue: Double = 0.0,      // You will receive (Red)
    val totalAdvance: Double = 0.0,  // You will give / got in advance (Green)
    val netBalance: Double = 0.0     // Net total book balance
)
