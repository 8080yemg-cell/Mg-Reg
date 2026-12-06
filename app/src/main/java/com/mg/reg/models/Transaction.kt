package com.mg.reg.models

data class Transaction(
    val id: Long,
    val year: Int,
    val month: Int,
    val day: Int,
    val rowIndex: Int,
    val opType: String,
    val fromParty: String,
    val toParty: String,
    val amount: Double,
    val operationDate: String,
    val recordedAt: String
)
