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
    @Query("SELECT COUNT(*) FROM person") suspend fun count(): Int
    @Query("DELETE FROM person WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface ContactDao {
    @Insert suspend fun insert(c: ContactEntity): Long
    @Query("DELETE FROM contact WHERE personId = :personId") suspend fun deleteFor(personId: Long)
    @Query("SELECT * FROM contact WHERE personId = :personId") suspend fun forPerson(personId: Long): List<ContactEntity>
    @Query("SELECT COUNT(*) FROM contact") suspend fun count(): Int
}

@Dao
interface CheckDao {
    @Insert suspend fun insertSession(s: CheckSessionEntity): Long
    @Query("UPDATE check_session SET durationS = :durationS, perfJson = :perfJson, completed = :completed WHERE id = :id")
    suspend fun finishSession(id: Long, durationS: Int, perfJson: String?, completed: Boolean)
    @Query("SELECT * FROM check_session WHERE personId = :personId ORDER BY startedAt")
    suspend fun sessionsFor(personId: Long): List<CheckSessionEntity>

    @Insert suspend fun insertMeasurements(m: List<MeasurementEntity>)
    @Query("SELECT * FROM measurement WHERE personId = :personId ORDER BY takenAt")
    suspend fun measurementsFor(personId: Long): List<MeasurementEntity>
    @Query("SELECT * FROM measurement WHERE personId = :personId ORDER BY takenAt")
    fun observeMeasurements(personId: Long): Flow<List<MeasurementEntity>>

    @Query("DELETE FROM check_session WHERE personId = :personId") suspend fun deleteSessionsFor(personId: Long)
    @Query("DELETE FROM check_session WHERE id IN (:ids)") suspend fun deleteSessions(ids: List<Long>)
    @Query("DELETE FROM baseline_reset WHERE personId = :personId") suspend fun deleteResetsFor(personId: Long)

    @Insert suspend fun insertReset(r: BaselineResetEntity): Long
    @Query("SELECT * FROM baseline_reset WHERE personId = :personId ORDER BY at")
    suspend fun resetsFor(personId: Long): List<BaselineResetEntity>

    @Insert suspend fun insertAlert(a: AlertLogEntity): Long
    @Query("SELECT * FROM alert_log WHERE personId = :personId ORDER BY at")
    suspend fun alertsFor(personId: Long): List<AlertLogEntity>

    // Whole-phone views: "Your data" counts and the ASHA impact card.
    @Query("SELECT * FROM check_session WHERE completed = 1 ORDER BY startedAt") suspend fun allSessions(): List<CheckSessionEntity>
    @Query("SELECT * FROM alert_log ORDER BY at") suspend fun allAlerts(): List<AlertLogEntity>
    @Query("SELECT COUNT(*) FROM check_session") suspend fun sessionCount(): Int
    @Query("SELECT COUNT(*) FROM measurement") suspend fun measurementCount(): Int
    @Query("SELECT COUNT(*) FROM alert_log WHERE kind != 'referral_done'") suspend fun sentCount(): Int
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

    @Query("DELETE FROM medicine WHERE personId = :personId") suspend fun deleteAllFor(personId: Long)

    @Insert suspend fun logDose(d: DoseLogEntity): Long
    @Query("SELECT d.* FROM dose_log d JOIN medicine m ON m.id = d.medicineId WHERE m.personId = :personId AND d.day >= :fromDay")
    fun observeDoses(personId: Long, fromDay: Int): Flow<List<DoseLogEntity>>
    @Query("SELECT d.* FROM dose_log d JOIN medicine m ON m.id = d.medicineId WHERE m.personId = :personId AND d.day >= :fromDay")
    suspend fun dosesSince(personId: Long, fromDay: Int): List<DoseLogEntity>
    @Query("SELECT COUNT(*) FROM medicine") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM dose_log") suspend fun doseCount(): Int
}

@Dao
interface LinkDao {
    @Insert suspend fun insert(l: LinkEntity)
    @Query("SELECT * FROM family_link WHERE personId = :personId AND outgoing = 1 LIMIT 1")
    suspend fun outgoingFor(personId: Long): LinkEntity?
    @Query("SELECT * FROM family_link WHERE linkId = :linkId") suspend fun get(linkId: String): LinkEntity?
    @Query("SELECT * FROM family_link WHERE outgoing = 0") suspend fun incoming(): List<LinkEntity>
    @Query("DELETE FROM family_link WHERE personId = :personId AND outgoing = 1") suspend fun deleteOutgoing(personId: Long)
    @Query("DELETE FROM family_link WHERE personId = :personId") suspend fun deleteAllFor(personId: Long)
    @Query("UPDATE family_link SET lastSentAt = :at WHERE linkId = :linkId") suspend fun setSent(linkId: String, at: Long)
    @Query("UPDATE family_link SET lastImportedAt = :at WHERE linkId = :linkId") suspend fun setImported(linkId: String, at: Long)
    @Query("SELECT COUNT(*) FROM family_link") suspend fun count(): Int
}
