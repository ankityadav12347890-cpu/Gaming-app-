package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "parents")
data class ParentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mobile: String,
    val address: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = ParentEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("parentId"), Index(value = ["rollNumber"], unique = true)]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rollNumber: String,
    val name: String,
    val dob: String,
    val className: String,
    val section: String = "A",
    val parentId: Long,
    val admissionStatus: String = "CONFIRMED",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fees",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("studentId")]
)
data class FeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val className: String,
    val title: String,
    val amountInr: Double,
    val dueDate: String,
    val status: String = "PENDING",
    val paymentLinkId: String? = null,
    val paymentLinkUrl: String? = null,
    val lastReminderSentDate: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = FeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["feeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ParentEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("feeId"), Index("studentId"), Index("parentId")]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feeId: Long,
    val studentId: Long,
    val parentId: Long,
    val amountInr: Double,
    val gateway: String,
    val gatewayPaymentId: String,
    val paymentLinkId: String,
    val status: String = "SUCCESS",
    val receiptSent: Boolean = false,
    val paidAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("studentId"), Index(value = ["studentId", "date"], unique = true)]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val className: String,
    val date: String,
    val status: String,
    val markedBy: String,
    val alertSent: Boolean = false,
    val markedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "results",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("studentId"), Index(value = ["rollNumber", "examName"], unique = true)]
)
data class ResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val rollNumber: String,
    val studentName: String,
    val dob: String,
    val className: String,
    val examName: String,
    val subjectMarksJson: String,
    val totalMarks: Int,
    val maxTotalMarks: Int,
    val percentage: Double,
    val grade: String,
    val publishedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sms_logs")
data class SmsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val recipientName: String,
    val mobile: String,
    val message: String,
    val provider: String,
    val status: String,
    val details: String = "",
    val sentAt: Long = System.currentTimeMillis()
)
