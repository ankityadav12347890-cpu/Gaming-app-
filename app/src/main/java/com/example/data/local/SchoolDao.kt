package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class StudentWithParent(
    @Embedded val student: StudentEntity,
    @Relation(
        parentColumn = "parentId",
        entityColumn = "id"
    )
    val parent: ParentEntity
)

data class FeeWithStudentAndParent(
    @Embedded val fee: FeeEntity,
    @Relation(
        entity = StudentEntity::class,
        parentColumn = "studentId",
        entityColumn = "id"
    )
    val studentWithParent: StudentWithParent
)

@Dao
interface SchoolDao {

    // Parents
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParent(parent: ParentEntity): Long

    @Query("SELECT * FROM parents WHERE mobile = :mobile LIMIT 1")
    suspend fun getParentByMobile(mobile: String): ParentEntity?

    @Query("SELECT * FROM parents ORDER BY createdAt DESC")
    fun observeParents(): Flow<List<ParentEntity>>

    // Students
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Transaction
    @Query("SELECT * FROM students ORDER BY className ASC, rollNumber ASC")
    fun observeStudentsWithParents(): Flow<List<StudentWithParent>>

    @Transaction
    @Query("SELECT * FROM students WHERE className = :className ORDER BY rollNumber ASC")
    suspend fun getStudentsByClass(className: String): List<StudentWithParent>

    @Transaction
    @Query("SELECT * FROM students ORDER BY className ASC, rollNumber ASC")
    suspend fun getAllStudentsOnce(): List<StudentWithParent>

    @Transaction
    @Query("SELECT * FROM students WHERE rollNumber = :rollNumber LIMIT 1")
    suspend fun getStudentByRollNumber(rollNumber: String): StudentWithParent?

    @Transaction
    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getStudentById(studentId: Long): StudentWithParent?

    @Query("SELECT DISTINCT className FROM students ORDER BY className ASC")
    fun observeClasses(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM students")
    suspend fun getStudentCount(): Int

    // Fees
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFee(fee: FeeEntity): Long

    @Update
    suspend fun updateFee(fee: FeeEntity)

    @Transaction
    @Query("SELECT * FROM fees ORDER BY dueDate ASC, id DESC")
    fun observeFeesWithDetails(): Flow<List<FeeWithStudentAndParent>>

    @Transaction
    @Query("SELECT * FROM fees WHERE status != 'PAID'")
    suspend fun getUnpaidFeesOnce(): List<FeeWithStudentAndParent>

    @Transaction
    @Query("SELECT * FROM fees WHERE id = :feeId LIMIT 1")
    suspend fun getFeeById(feeId: Long): FeeWithStudentAndParent?

    @Transaction
    @Query("SELECT * FROM fees WHERE paymentLinkId = :paymentLinkId LIMIT 1")
    suspend fun getFeeByPaymentLinkId(paymentLinkId: String): FeeWithStudentAndParent?

    @Query("UPDATE fees SET status = :status WHERE id = :feeId")
    suspend fun updateFeeStatus(feeId: Long, status: String)

    @Query("UPDATE fees SET lastReminderSentDate = :sentDate, paymentLinkId = :linkId, paymentLinkUrl = :linkUrl WHERE id = :feeId")
    suspend fun updateFeeReminderMetadata(feeId: Long, sentDate: String, linkId: String?, linkUrl: String?)

    // Payments
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    fun observePayments(): Flow<List<PaymentEntity>>

    // Attendance
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(attendance: AttendanceEntity): Long

    @Query("SELECT * FROM attendance WHERE date = :date ORDER BY className ASC, studentId ASC")
    fun observeAttendanceForDate(date: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE date = :date AND alertSent = 0")
    suspend fun getPendingAttendanceAlerts(date: String): List<AttendanceEntity>

    @Query("UPDATE attendance SET alertSent = 1 WHERE id = :attendanceId")
    suspend fun markAttendanceAlertSent(attendanceId: Long)

    // Results
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResult(result: ResultEntity): Long

    @Query("SELECT * FROM results ORDER BY publishedAt DESC")
    fun observeAllResults(): Flow<List<ResultEntity>>

    @Query("SELECT * FROM results WHERE LOWER(TRIM(rollNumber)) = LOWER(TRIM(:rollNumber)) AND TRIM(dob) = TRIM(:dob) ORDER BY publishedAt DESC LIMIT 1")
    suspend fun lookupResultByRollAndDob(rollNumber: String, dob: String): ResultEntity?

    // SMS Logs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmsLog(log: SmsLogEntity): Long

    @Query("SELECT * FROM sms_logs ORDER BY sentAt DESC LIMIT 100")
    fun observeSmsLogs(): Flow<List<SmsLogEntity>>
}
