package com.team1032.sehat5.core.data

import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.data.db.LinkEntity
import com.team1032.sehat5.core.data.db.Sehat5Database
import com.team1032.sehat5.link.LinkCode
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.link.LinkFile
import com.team1032.sehat5.link.Snapshot
import com.team1032.sehat5.link.SnapshotCodec
import com.team1032.sehat5.link.isNewer
import androidx.room.withTransaction
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Person
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The one door to stored health data. ViewModels and the orchestrator talk to this, never to DAOs. */
sealed interface ImportResult {
    /** [sheetLang]: the elder asked this phone to open the doctor sheet, in "en" or "hi". */
    data class Imported(val personId: Long, val sheetLang: String? = null) : ImportResult
    object AlreadyHave : ImportResult
    /** ASHA phone: this person withdrew on this phone; nothing was added until they agree again. */
    data class Paused(val personId: Long) : ImportResult
}

class HealthRepo(private val db: Sehat5Database) {

    // People
    fun observePeople(): Flow<List<Person>> = db.persons().observeAll().map { l -> l.map { it.toModel() } }
    fun observePerson(id: Long): Flow<Person?> = db.persons().observe(id).map { it?.toModel() }
    fun observePersonEntity(id: Long): Flow<PersonEntity?> = db.persons().observe(id)
    suspend fun person(id: Long): PersonEntity? = db.persons().get(id)
    suspend fun addPerson(p: PersonEntity): Long = db.persons().insert(p)
    suspend fun updatePerson(p: PersonEntity) = db.persons().update(p)

    suspend fun setContacts(personId: Long, contacts: List<ContactEntity>) = db.withTransaction {
        db.contacts().deleteFor(personId)
        contacts.forEach { db.contacts().insert(it.copy(id = 0, personId = personId)) }
    }
    suspend fun contacts(personId: Long) = db.contacts().forPerson(personId)

    // Checks
    suspend fun startSession(personId: Long, mode: Mode, now: Long, isDemo: Boolean = false): Long =
        db.checks().insertSession(CheckSessionEntity(personId = personId, startedAt = now, mode = mode.name, isDemo = isDemo))

    /** [completed] is false when the check was ended before its last step. */
    suspend fun finishSession(sessionId: Long, durationS: Int, perfJson: String?, completed: Boolean = true) =
        db.checks().finishSession(sessionId, durationS, perfJson, completed)

    suspend fun saveMeasurements(m: List<Measurement>) = db.checks().insertMeasurements(m.map { it.toEntity() })

    suspend fun history(personId: Long): List<Measurement> = db.checks().measurementsFor(personId).map { it.toModel() }
    fun observeHistory(personId: Long): Flow<List<Measurement>> =
        db.checks().observeMeasurements(personId).map { l -> l.map { it.toModel() } }

    suspend fun resetBaseline(personId: Long, metric: String, now: Long) =
        db.checks().insertReset(BaselineResetEntity(personId = personId, metric = metric, at = now))
    suspend fun baselineResets(personId: Long) = db.checks().resetsFor(personId)

    suspend fun logAlert(a: AlertLogEntity) = db.checks().insertAlert(a)
    suspend fun alerts(personId: Long) = db.checks().alertsFor(personId)

    suspend fun deleteDemoData() = db.persons().deleteDemo()

    // Medicines (DB v2). Names and times only; Sehat5 never stores doses or gives advice.
    fun observeMedicines(personId: Long) = db.meds().observeFor(personId)
    suspend fun medicines(personId: Long) = db.meds().activeFor(personId)
    suspend fun addMedicine(m: MedicineEntity) = db.meds().insert(m)
    suspend fun updateMedicine(m: MedicineEntity) = db.meds().update(m)
    suspend fun removeMedicine(id: Long) = db.meds().delete(id)
    suspend fun logDose(d: DoseLogEntity) = db.meds().logDose(d)
    fun observeDoses(personId: Long, fromDay: Int) = db.meds().observeDoses(personId, fromDay)
    suspend fun dosesSince(personId: Long, fromDay: Int) = db.meds().dosesSince(personId, fromDay)

    // Whole phone (all people): the "Your data" screen and the ASHA impact card.
    suspend fun counts() = DataCounts(
        people = db.persons().count(),
        checks = db.checks().sessionCount(),
        measurements = db.checks().measurementCount(),
        medicines = db.meds().count(),
        medicineTaps = db.meds().doseCount(),
        contacts = db.contacts().count(),
        messagesSent = db.checks().sentCount(),
        links = db.links().count(),
    )
    suspend fun allSessions() = db.checks().allSessions()
    suspend fun allAlerts() = db.checks().allAlerts()
    suspend fun allPeople() = db.persons().all()

    suspend fun exportAll(): List<PersonExport> = db.persons().all().map { p ->
        PersonExport(
            person = p,
            contacts = db.contacts().forPerson(p.id),
            sessions = db.checks().sessionsFor(p.id),
            measurements = db.checks().measurementsFor(p.id),
            alerts = db.checks().alertsFor(p.id),
            medicines = db.meds().allFor(p.id),
            doses = db.meds().dosesSince(p.id, 0),
            resets = db.checks().resetsFor(p.id),
        )
    }

    // Family link (DB v3)
    suspend fun outgoingLink(personId: Long): LinkEntity? = db.links().outgoingFor(personId)

    suspend fun createLink(personId: Long, now: Long): String = db.withTransaction {
        val key = LinkCode.newKey()
        db.links().deleteOutgoing(personId)
        db.links().insert(LinkEntity(LinkFile.linkId(key), personId, key, outgoing = true, createdAt = now))
        LinkCode.format(key)
    }

    /**
     * Store a pasted code against a blank placeholder person; the first import fills it in. [single]: a family
     * phone follows one elder (everyone else is dropped); an ASHA phone (false) keeps all her people.
     */
    suspend fun connectIncoming(key: ByteArray, now: Long, single: Boolean = true): Long = db.withTransaction {
        val id = LinkFile.linkId(key)
        db.links().get(id)?.let { if (it.outgoing) throw LinkError.WrongCode else return@withTransaction it.personId } // own code
        val pid = db.persons().insert(PersonEntity(name = "", age = 0, sex = "", heightCm = null, weightKg = null, consentAt = null, createdAt = now))
        db.links().insert(LinkEntity(id, pid, key, outgoing = false, createdAt = now))
        if (single) dropOthers(pid)
        pid
    }

    /**
     * A family phone follows one elder (its home shows one person). A new code, or a file from a new code,
     * replaces the earlier copy, so no hidden copies stay behind and "Remove" really removes everything.
     */
    private suspend fun dropOthers(keep: Long) = db.persons().all().filter { it.id != keep }.forEach { db.persons().delete(it.id) }

    suspend fun incomingLink(personId: Long): LinkEntity? = db.links().incoming().firstOrNull { it.personId == personId }
    /** Every code this phone receives from (an ASHA phone has one per elder who sends from their phone). */
    suspend fun incomingLinks(): List<LinkEntity> = db.links().incoming()

    /** Viewer phone: remove a followed person; the family_link row cascades. */
    suspend fun deletePerson(id: Long) = db.persons().delete(id)

    suspend fun unlink(personId: Long) = db.links().deleteAllFor(personId)

    /** [sheetLang] non-null: the receiving phone opens the doctor sheet in that language after importing. */
    suspend fun sealUpdate(personId: Long, now: Long, sheetLang: String? = null): ByteArray = db.withTransaction {
        val link = db.links().outgoingFor(personId) ?: throw IllegalStateException("no link for person $personId")
        val person = db.persons().get(personId) ?: throw IllegalStateException("no person $personId")
        val snap = Snapshot(
            exportedAt = now,
            person = person,
            sessions = db.checks().sessionsFor(personId),
            measurements = db.checks().measurementsFor(personId),
            resets = db.checks().resetsFor(personId),
            medicines = db.meds().allFor(personId),
            doses = db.meds().dosesSince(personId, 0),
            sheetLang = sheetLang,
        )
        val sealed = LinkFile.seal(link.key, SnapshotCodec.encode(snap))
        db.links().setSent(link.linkId, now)
        sealed
    }

    suspend fun incomingKeyFor(file: ByteArray): ByteArray? {
        val id = LinkFile.peekLinkId(file) ?: return null
        return db.links().incoming().firstOrNull { it.linkId == id }?.key
    }

    /**
     * Throws [com.team1032.sehat5.link.LinkError] for a wrong code or a file that is not an update (a file this
     * phone sent itself is a wrong code). [single] = true (family phone): the file replaces everything about the
     * elder and every other person is dropped. false (ASHA phone): other people stay, and [LinkMerge] keeps her
     * own visit checks, resets made here, and a withdrawal made here.
     */
    suspend fun importUpdate(file: ByteArray, key: ByteArray, now: Long, single: Boolean = true): ImportResult {
        val snap = SnapshotCodec.decode(LinkFile.open(key, file))
        return db.withTransaction {
            val linkId = LinkFile.linkId(key)
            val link = db.links().get(linkId)
            if (link?.outgoing == true) throw LinkError.WrongCode // a file this phone sent, never an incoming one
            if (link != null && !isNewer(snap.exportedAt, link.lastImportedAt)) return@withTransaction ImportResult.AlreadyHave
            if (!single) return@withTransaction mergeForAsha(snap, link, linkId, key, now)
            val local = if (link != null) {
                db.persons().update(snap.person.copy(id = link.personId, withdrawnAt = null))
                link.personId
            } else {
                val id = db.persons().insert(snap.person.copy(id = 0, withdrawnAt = null))
                db.links().insert(LinkEntity(linkId, id, key, outgoing = false, createdAt = now))
                dropOthers(id)
                id
            }
            db.checks().deleteSessionsFor(local) // cascades measurements
            db.checks().deleteResetsFor(local)
            db.meds().deleteAllFor(local) // cascades doses
            insertChecks(local, snap.sessions, snap)
            snap.resets.forEach { db.checks().insertReset(it.copy(id = 0, personId = local)) }
            insertMedicines(local, snap)
            db.links().setImported(linkId, snap.exportedAt)
            ImportResult.Imported(local, snap.sheetLang)
        }
    }

    /** ASHA phone, inside the import transaction: the rule is in [LinkMerge]. */
    private suspend fun mergeForAsha(snap: Snapshot, link: LinkEntity?, linkId: String, key: ByteArray, now: Long): ImportResult {
        val existing = link?.let { db.persons().get(it.personId) }
        if (existing?.withdrawnAt != null) return ImportResult.Paused(existing.id)
        val local = if (existing != null) {
            db.persons().update(LinkMerge.person(existing, snap.person))
            existing.id
        } else {
            // A link row always has its person (the FK cascades), so no link here means a code typed at the file.
            val id = db.persons().insert(snap.person.copy(id = 0, withdrawnAt = null))
            db.links().insert(LinkEntity(linkId, id, key, outgoing = false, createdAt = now))
            id
        }
        LinkMerge.replacedSessions(db.checks().sessionsFor(local)).chunked(500).forEach { db.checks().deleteSessions(it) } // cascades measurements
        insertChecks(local, LinkMerge.incomingSessions(snap.sessions), snap)
        LinkMerge.newResets(db.checks().resetsFor(local), snap.resets).forEach { db.checks().insertReset(it.copy(id = 0, personId = local)) }
        if (LinkMerge.replacesMedicines(snap.medicines)) {
            db.meds().deleteAllFor(local) // cascades doses
            insertMedicines(local, snap)
        }
        db.links().setImported(linkId, snap.exportedAt)
        return ImportResult.Imported(local, snap.sheetLang)
    }

    private suspend fun insertChecks(local: Long, sessions: List<CheckSessionEntity>, snap: Snapshot) {
        val sessionMap = HashMap<Long, Long>()
        sessions.forEach { sessionMap[it.id] = db.checks().insertSession(it.copy(id = 0, personId = local)) }
            // A measurement whose session is missing would break the FK; skip it.
        db.checks().insertMeasurements(snap.measurements.mapNotNull { m ->
            sessionMap[m.sessionId]?.let { m.copy(id = 0, personId = local, sessionId = it) }
        })
    }

    private suspend fun insertMedicines(local: Long, snap: Snapshot) {
        val medMap = HashMap<Long, Long>()
        snap.medicines.forEach { medMap[it.id] = db.meds().insert(it.copy(id = 0, personId = local)) }
        snap.doses.forEach { d -> medMap[d.medicineId]?.let { db.meds().logDose(d.copy(id = 0, medicineId = it)) } }
    }
}
