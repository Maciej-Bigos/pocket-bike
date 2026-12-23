package com.example.pocketbike.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Bike(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("custom_name") val customName: String,
    val brand: String,
    val model: String,
    @SerialName("production_year") val productionYear: Int? = null,
    @SerialName("frame_size") val frameSize: String? = null,
    @SerialName("wheel_size") val wheelSize: String? = null,
    @SerialName("frame_number") val frameNumber: String? = null,
    @SerialName("photo_path") val photoPath: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class BikeInsert(
    @SerialName("custom_name") val customName: String,
    val brand: String,
    val model: String,
    @SerialName("production_year") val productionYear: Int? = null,
    @SerialName("frame_size") val frameSize: String? = null,
    @SerialName("wheel_size") val wheelSize: String? = null,
    @SerialName("frame_number") val frameNumber: String? = null,
    @SerialName("photo_path") val photoPath: String? = null
)

@Serializable
data class Repair(
    val id: String = "",
    @SerialName("bike_id") val bikeId: String,
    @SerialName("user_id") val userId: String = "",
    @SerialName("service_name") val serviceName: String,
    @SerialName("repair_date") val repairDate: String,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class RepairInsert(
    @SerialName("bike_id") val bikeId: String,
    @SerialName("service_name") val serviceName: String,
    @SerialName("repair_date") val repairDate: String,
    val description: String? = null
)

@Serializable
data class Invoice(
    val id: String = "",
    @SerialName("bike_id") val bikeId: String,
    @SerialName("user_id") val userId: String = "",
    val title: String,
    @SerialName("issue_date") val issueDate: String,
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("pdf_path") val pdfPath: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class InvoiceInsert(
    @SerialName("bike_id") val bikeId: String,
    val title: String,
    @SerialName("issue_date") val issueDate: String,
    @SerialName("invoice_number") val invoiceNumber: String,
    @SerialName("pdf_path") val pdfPath: String
)
