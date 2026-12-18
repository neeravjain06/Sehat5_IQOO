package com.team1032.sehat5.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Insert suspend fun insert(p: PersonEntity): Long
    @Update suspend fun update(p: PersonEntity)
    @Query("SELECT * FROM person WHERE id = :id") suspend fun get(id: Long): PersonEntity?
    @Query("SELECT * FROM person WHERE id = :id") fun observe(id: Long): Flow<PersonEntity?>
    @Query("SELECT * FROM person ORDER BY isDemo, name") fun observeAll(): Flow<List<PersonEntity>>
    @Query("SELECT * FROM person") suspend fun all(): List<PersonEntity>
    @Query("DELETE FROM person WHERE isDemo = 1") suspend fun deleteDemo()
}

@Dao
interface ContactDao {
    @Insert suspend fun insert(c: ContactEntity): Long
    @Query("DELETE FROM contact WHERE personId = :personId") suspend fun deleteFor(personId: Long)
    @Query("SELECT * FROM contact WHERE personId = :personId") suspend fun forPerson(personId: Long): List<ContactEntity>
}

@Dao
interface CheckDao {
    @Insert suspend fun insertSession(s: CheckSessionEntity): Long
    @Query("UPDATE check_session SET durationS = :durationS, perfJson = :perfJson, completed = 1 WHERE id = :id")
    suspend fun finishSession(id: Long, durationS: Int, perfJson: String?)
    @Query("SELECT * FROM check_session WHERE personId = :personId ORDER BY startedAt")
    suspend fun sessionsFor(personId: Long): List<CheckSessionEntity>

    @Insert suspend fun insertMeasurements(m: List<MeasurementEntity>)
    @Query("SELECT * FROM measurement WHERE personId = :personId ORDER BY takenAt")
    suspend fun measurementsFor(personId: Long): List<MeasurementEntity>
    @Query("SELECT * FROM measurement WHERE personId = :personId ORDER BY takenAt")
    fun observeMeasurements(personId: Long): Flow<List<MeasurementEntity>>

    @Insert suspend fun insertReset(r: BaselineResetEntity): Long
    @Query("SELECT * FROM baseline_reset WHERE personId = :personId ORDER BY at")
    suspend fun resetsFor(personId: Long): List<BaselineResetEntity>

    @Insert suspend fun insertAlert(a: AlertLogEntity): Long
    @Query("SELECT * FROM alert_log WHERE personId = :personId ORDER BY at")
    suspend fun alertsFor(personId: Long): List<AlertLogEntity>
}

@Dao
interface MedicineDao {
    @Insert suspend fun insert(m: MedicineEntity): Long
    @Update suspend fun update(m: MedicineEntity)
    @Query("DELETE FROM medicine WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM medicine WHERE personId = :personId AND active = 1 ORDER BY createdAt")
    fun observeFor(personId: Long): Flow<List<MedicineEntity>>
    @Query("SELECT * FROM medicine WHERE personId = :personId AND active = 1 ORDER BY createdAt")
    suspend fun activeFor(personId: Long): List<MedicineEntity>
    @Query("SELECT * FROM medicine WHERE personId = :personId ORDER BY createdAt")
    suspend fun allFor(personId: Long): List<MedicineEntity>

    @Insert suspend fun logDose(d: DoseLogEntity): Long
    @Query("SELECT d.* FROM dose_log d JOIN medicine m ON m.id = d.medicineId WHERE m.personId = :personId AND d.day >= :fromDay")
    fun observeDoses(personId: Long, fromDay: Int): Flow<List<DoseLogEntity>>
    @Query("SELECT d.* FROM dose_log d JOIN medicine m ON m.id = d.medicineId WHERE m.personId = :personId AND d.day >= :fromDay")
    suspend fun dosesSince(personId: Long, fromDay: Int): List<DoseLogEntity>
}
