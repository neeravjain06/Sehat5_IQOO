package com.team1032.sehat5.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Room tables (TECH_STACK §5). Only derived numbers and typed-in text, never camera frames or audio.

@Entity(tableName = "person")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val age: Int,
    val sex: String,
    val heightCm: Int?,
    val weightKg: Double?,
    val chairCm: Int = 45,
    val consentAt: Long?,
    val guardianName: String? = null,
    val isDemo: Boolean = false,
    /** Place the person usually does the check (orientation question), e.g. "घर". */
    val usualPlace: String? = null,
    /** Opted in to raw numbers in alerts (PRD §6 alert content). */
    val shareNumbers: Boolean = false,
    /** Separate consent toggle for sharing alerts with family or the ASHA (COMPLIANCE §1). */
    val alertsOptIn: Boolean = false,
    /** Set when the person withdraws consent: collection stops until they agree again. */
    val withdrawnAt: Long? = null,
    val createdAt: Long,
    /** DB v2: agreed to the medicines notice (names and times entered by the family; no doses checked). */
    val medsConsentAt: Long? = null,
    /** DB v2: quick count instead of a list: 0, 1 (1-2), 3 (3-4) or 5 (5+). Null = not given. */
    val medsCountBand: Int? = null,
)

@Entity(
    tableName = "contact",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val name: String,
    val phone: String,
    /** "family" | "asha" | "sos" (numbers given only for the SOS button, see sos/SosPlan) */
    val role: String,
)

@Entity(
    tableName = "check_session",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class CheckSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val startedAt: Long,
    val durationS: Int? = null,
    val perfJson: String? = null,
    val isDemo: Boolean = false,
    /** "family" | "asha" at the time of the check. */
    val mode: String,
    val completed: Boolean = false,
)

@Entity(
    tableName = "measurement",
    foreignKeys = [
        ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CheckSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("personId"), Index("sessionId"), Index(value = ["personId", "metric", "takenAt"])],
)
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val sessionId: Long,
    val capacity: String,
    val metric: String,
    val value: Double,
    val unit: String,
    val whoFlag: Boolean?,
    val quality: Float,
    val notDone: Boolean,
    val notDoneReason: String?,
    val takenAt: Long,
    val rawJson: String?,
)

@Entity(
    tableName = "baseline_reset",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class BaselineResetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val metric: String,
    val at: Long,
)

/** Alerts the user chose to share (COMPLIANCE §1: export lists alerts sent). */
@Entity(
    tableName = "alert_log",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val at: Long,
    /**
     * "family" | "asha_referral" (messages the user sent), "doctor_sheet" (a summary PDF the user shared),
     * "sos" (an SOS text or call went out), "referral_done" (the ASHA marked that the person saw a doctor; nothing was sent). See [AlertKinds].
     */
    val kind: String,
    /** Comma-separated Capacity names. */
    val capacities: String,
    val text: String,
)

object AlertKinds {
    const val FAMILY = "family"
    const val ASHA_REFERRAL = "asha_referral"
    const val DOCTOR_SHEET = "doctor_sheet"
    const val REFERRAL_DONE = "referral_done"
    const val SOS = "sos"
}

/**
 * DB v2. A medicine the family entered: a name and the times of day it is taken. Sehat5 never stores
 * a dose or gives advice on it (COMPLIANCE §2). [slots] is a bitmask of [Slots].
 */
@Entity(
    tableName = "medicine",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class MedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val name: String,
    val slots: Int,
    val active: Boolean = true,
    val createdAt: Long,
    /** Last expiry read from the strip, as yyyymm (Phase 3), else null. */
    val expiry: Int? = null,
)

/** DB v2. One reminder slot marked as taken on one day (yyyymmdd). Information only, never scored. */
@Entity(
    tableName = "dose_log",
    foreignKeys = [ForeignKey(MedicineEntity::class, ["id"], ["medicineId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("medicineId"), Index(value = ["day", "slot"])],
)
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val day: Int,
    val slot: Int,
    val takenAt: Long,
)

/** Reminder slots as bits, in the order they happen in the day. */
object Slots {
    const val MORNING = 1
    const val NOON = 2
    const val EVENING = 4
    const val NIGHT = 8
    val ALL = listOf(MORNING, NOON, EVENING, NIGHT)
}

/**
 * DB v3. One family link: the shared key for one person. [outgoing] = this phone is the elder side and seals
 * updates; false = this phone imports them. The [key] is a BLOB; equals/hashCode are not used (looked up by [linkId]).
 */
@Entity(
    tableName = "family_link",
    foreignKeys = [ForeignKey(PersonEntity::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class LinkEntity(
    @PrimaryKey val linkId: String,
    val personId: Long,
    val key: ByteArray,
    val outgoing: Boolean,
    val createdAt: Long,
    val lastSentAt: Long? = null,
    val lastImportedAt: Long? = null,
)
