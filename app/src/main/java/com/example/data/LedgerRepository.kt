package com.example.data

import kotlinx.coroutines.flow.Flow

class LedgerRepository(private val ledgerDao: LedgerDao) {

    val allCustomers: Flow<List<Customer>> = ledgerDao.getAllCustomers()

    fun getCustomer(customerId: Int): Flow<Customer?> = ledgerDao.getCustomerById(customerId)

    fun getTransactions(customerId: Int): Flow<List<Transaction>> =
        ledgerDao.getTransactionsForCustomer(customerId)

    suspend fun insertCustomer(customer: Customer): Long {
        return ledgerDao.insertCustomer(customer)
    }

    suspend fun updateCustomer(customer: Customer) {
        ledgerDao.updateCustomer(customer)
    }

    suspend fun deleteCustomer(customer: Customer) {
        ledgerDao.deleteCustomer(customer)
    }

    suspend fun addTransaction(transaction: Transaction) {
        // Insert transaction
        ledgerDao.insertTransaction(transaction)

        // Retrieve customer and update balance + lastTransactionAt
        val customer = ledgerDao.getCustomerByIdSync(transaction.customerId)
        if (customer != null) {
            val balanceDiff = if (transaction.type == "CREDIT") transaction.amount else -transaction.amount
            val updatedCustomer = customer.copy(
                balance = customer.balance + balanceDiff,
                lastTransactionAt = transaction.timestamp
            )
            ledgerDao.updateCustomer(updatedCustomer)
        }
    }

    suspend fun deleteTransaction(transactionId: Int) {
        val transaction = ledgerDao.getTransactionByIdSync(transactionId) ?: return
        
        // Delete transaction
        ledgerDao.deleteTransactionById(transactionId)

        // Retrieve customer and reverse balance change
        val customer = ledgerDao.getCustomerByIdSync(transaction.customerId)
        if (customer != null) {
            val balanceDiff = if (transaction.type == "CREDIT") -transaction.amount else transaction.amount
            val updatedCustomer = customer.copy(
                balance = customer.balance + balanceDiff
            )
            ledgerDao.updateCustomer(updatedCustomer)
        }
    }
}
