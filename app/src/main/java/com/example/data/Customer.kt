package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val businessName: String? = null,
    val balance: Double = 0.0, // Positive means customer owes us (Credit), Negative means we owe them (Advance)
    val createdAt: Long = System.currentTimeMillis(),
    val lastTransactionAt: Long = System.currentTimeMillis()
)
