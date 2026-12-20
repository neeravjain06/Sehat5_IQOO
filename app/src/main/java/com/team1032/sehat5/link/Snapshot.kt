package com.team1032.sehat5.link

import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MeasurementEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/** An elder's full data as sent to a family phone. Original ids are kept so the importer can remap links. */
data class Snapshot(
    val exportedAt: Long,
    val person: PersonEntity,
    val sessions: List<CheckSessionEntity>,
    val measurements: List<MeasurementEntity>,
    val resets: List<BaselineResetEntity>,
    val medicines: List<MedicineEntity>,
    val doses: List<DoseLogEntity>,
    /** "en"/"hi" when the elder sent this to show the doctor sheet: the receiving phone opens it in that language. */
    val sheetLang: String? = null,
)

fun isNewer(exportedAt: Long, lastImportedAt: Long?): Boolean = lastImportedAt == null || exportedAt > lastImportedAt

/**
 * Versioned DataOutputStream format. perfJson, rawJson and person.withdrawnAt are never written (decode as null).
 * v2 (20 Dec) appends [Snapshot.sheetLang]; v1 files still open.
 */
object SnapshotCodec {
    const val VERSION = 2

    fun encode(s: Snapshot): ByteArray {
        val bos = ByteArrayOutputStream()
        DataOutputStream(bos).run {
            writeInt(VERSION); writeLong(s.exportedAt)
            with(s.person) {
                writeLong(id); str(name); writeInt(age); str(sex); opt(heightCm) { writeInt(it) }
                opt(weightKg) { writeDouble(it) }; writeInt(chairCm); opt(consentAt) { writeLong(it) }
                opt<String>(null) { str(it) }; writeBoolean(isDemo); opt(usualPlace) { str(it) } // guardian name never leaves the elder's phone
                writeBoolean(shareNumbers); writeBoolean(alertsOptIn); writeBoolean(false) // withdrawnAt absent
                writeLong(createdAt); opt(medsConsentAt) { writeLong(it) }; opt(medsCountBand) { writeInt(it) }
            }
            list(s.sessions) {
                writeLong(it.id); writeLong(it.personId); writeLong(it.startedAt); opt(it.durationS) { v -> writeInt(v) }
                writeBoolean(false) // perfJson absent
                writeBoolean(it.isDemo); str(it.mode); writeBoolean(it.completed)
            }
            list(s.measurements) {
                writeLong(it.id); writeLong(it.personId); writeLong(it.sessionId); str(it.capacity); str(it.metric)
                writeDouble(it.value); str(it.unit); opt(it.whoFlag) { v -> writeBoolean(v) }; writeFloat(it.quality)
                writeBoolean(it.notDone); opt(it.notDoneReason) { v -> str(v) }; writeLong(it.takenAt)
                writeBoolean(false) // rawJson absent
            }
            list(s.resets) { writeLong(it.id); writeLong(it.personId); str(it.metric); writeLong(it.at) }
            list(s.medicines) {
                writeLong(it.id); writeLong(it.personId); str(it.name); writeInt(it.slots); writeBoolean(it.active)
                writeLong(it.createdAt); opt(it.expiry) { v -> writeInt(v) }
            }
            list(s.doses) { writeLong(it.id); writeLong(it.medicineId); writeInt(it.day); writeInt(it.slot); writeLong(it.takenAt) }
            opt(s.sheetLang) { str(it) }
        }
        return bos.toByteArray()
    }

    /** @throws LinkError.NotAnUpdate on a wrong version or truncated/garbled bytes. */
    fun decode(b: ByteArray): Snapshot = try {
        DataInputStream(ByteArrayInputStream(b)).run {
            val version = readInt()
            if (version !in 1..VERSION) throw LinkError.NotAnUpdate
            val at = readLong()
            val person = PersonEntity(
                id = readLong(), name = str(), age = readInt(), sex = str(), heightCm = opt { readInt() },
                weightKg = opt { readDouble() }, chairCm = readInt(), consentAt = opt { readLong() },
                guardianName = opt { str() }, isDemo = readBoolean(), usualPlace = opt { str() },
                shareNumbers = readBoolean(), alertsOptIn = readBoolean(), withdrawnAt = opt { readLong() },
                createdAt = readLong(), medsConsentAt = opt { readLong() }, medsCountBand = opt { readInt() },
            )
            val sessions = list {
                CheckSessionEntity(
                    id = readLong(), personId = readLong(), startedAt = readLong(), durationS = opt { readInt() },
                    perfJson = opt { str() }, isDemo = readBoolean(), mode = str(), completed = readBoolean(),
                )
            }
            val measurements = list {
                MeasurementEntity(
                    id = readLong(), personId = readLong(), sessionId = readLong(), capacity = str(), metric = str(),
                    value = readDouble(), unit = str(), whoFlag = opt { readBoolean() }, quality = readFloat(),
                    notDone = readBoolean(), notDoneReason = opt { str() }, takenAt = readLong(), rawJson = opt { str() },
                )
            }
            val resets = list { BaselineResetEntity(id = readLong(), personId = readLong(), metric = str(), at = readLong()) }
            val medicines = list {
                MedicineEntity(
                    id = readLong(), personId = readLong(), name = str(), slots = readInt(), active = readBoolean(),
                    createdAt = readLong(), expiry = opt { readInt() },
                )
            }
            val doses = list { DoseLogEntity(id = readLong(), medicineId = readLong(), day = readInt(), slot = readInt(), takenAt = readLong()) }
            val sheetLang = if (version >= 2) opt { str() }?.takeIf { it in SHEET_LANGS } else null
            Snapshot(at, person, sessions, measurements, resets, medicines, doses, sheetLang)
        }
    } catch (e: IOException) { // EOFException and UTFDataFormatException are IOExceptions
        throw LinkError.NotAnUpdate
    }

    val SHEET_LANGS = setOf("en", "hi")

    // writeUTF caps at 64 KB; length-prefixed UTF-8 has no such limit.
    private fun DataOutputStream.str(v: String) { val b = v.toByteArray(Charsets.UTF_8); writeInt(b.size); write(b) }

    private fun DataInputStream.str(): String {
        val n = readInt()
        if (n < 0 || n > 1_000_000) throw IOException("bad string length")
        return ByteArray(n).also { readFully(it) }.toString(Charsets.UTF_8)
    }

    private fun <T : Any> DataOutputStream.opt(v: T?, w: DataOutputStream.(T) -> Unit) {
        writeBoolean(v != null); if (v != null) w(v)
    }

    private fun <T> DataOutputStream.list(l: List<T>, w: DataOutputStream.(T) -> Unit) {
        writeInt(l.size); l.forEach { w(it) }
    }

    private inline fun <T> DataInputStream.opt(r: DataInputStream.() -> T): T? = if (readBoolean()) r() else null

    private inline fun <T> DataInputStream.list(r: DataInputStream.() -> T): List<T> {
        val n = readInt()
        if (n < 0) throw IOException("bad count") // a hostile count must not allocate; rows fail on EOF
        return buildList { repeat(n) { add(r()) } }
    }
}
