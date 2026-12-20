package com.team1032.sehat5.core.data

import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode

/**
 * How an update file from an elder's phone lands on an ASHA's phone, which keeps many people and her own
 * visit checks. Pure, so the rule is unit-tested (LinkMergeTest); [HealthRepo.importUpdate] applies it.
 *
 * - **Checks:** the ASHA's own visit checks for this person (sessions saved in ASHA mode, with their
 *   measurements) always stay. Every other session of this person on her phone came from an earlier file
 *   and is replaced by the file's sessions. A file's session is never an ASHA visit on this phone, so one
 *   saved in ASHA mode on the elder's phone is stored as a self-check ([incomingSessions]); otherwise it
 *   would be kept forever and doubled by the next file.
 * - **Usual-level resets:** the union. Resets are never undone, and the ASHA may have reset one at a visit.
 * - **Medicines:** the elder's phone holds the list, so a file with medicines replaces the list here. A file
 *   with none leaves the list here alone (the elder may not use the medicines part at all).
 * - **Person:** the profile comes from the file (the elder's own), but this phone keeps its own row id,
 *   created date, guardian name, and a withdrawal made here; while that withdrawal stands nothing is added.
 */
object LinkMerge {
    fun isAshaVisit(mode: String): Boolean = mode.equals(Mode.ASHA.name, ignoreCase = true)

    /** Ids of this person's sessions on the ASHA phone that a new file replaces: all but her visits. */
    fun replacedSessions(local: List<CheckSessionEntity>): List<Long> = local.filterNot { isAshaVisit(it.mode) }.map { it.id }

    fun incomingSessions(fromFile: List<CheckSessionEntity>): List<CheckSessionEntity> =
        fromFile.map { if (isAshaVisit(it.mode)) it.copy(mode = Mode.FAMILY.name) else it }

    /** Resets from the file that this phone does not have yet (same metric at the same moment). */
    fun newResets(local: List<BaselineResetEntity>, fromFile: List<BaselineResetEntity>): List<BaselineResetEntity> {
        val have = local.map { it.metric to it.at }.toSet()
        return fromFile.filter { (it.metric to it.at) !in have }.distinctBy { it.metric to it.at }
    }

    fun replacesMedicines(fromFile: List<MedicineEntity>): Boolean = fromFile.isNotEmpty()

    fun person(local: PersonEntity, fromFile: PersonEntity): PersonEntity = fromFile.copy(
        id = local.id, createdAt = local.createdAt, guardianName = local.guardianName,
        withdrawnAt = local.withdrawnAt,
    )

    /** A finished-check count for the ASHA's impact card: her own visits, never an elder's self-check from a file. */
    fun countsAsAshaWork(s: CheckSessionEntity, linkedPeople: Set<Long>): Boolean = s.personId !in linkedPeople || isAshaVisit(s.mode)
}
