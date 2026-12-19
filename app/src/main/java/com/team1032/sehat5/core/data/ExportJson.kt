package com.team1032.sehat5.core.data

import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MeasurementEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity

/** Everything held about one person, for "Export my data" (DPDP right of access). */
data class PersonExport(
    val person: PersonEntity,
    val contacts: List<ContactEntity>,
    val sessions: List<CheckSessionEntity>,
    val measurements: List<MeasurementEntity>,
    val alerts: List<AlertLogEntity>,
    val medicines: List<MedicineEntity> = emptyList(),
    val doses: List<DoseLogEntity> = emptyList(),
    val resets: List<BaselineResetEntity> = emptyList(),
)

/**
 * Builds the export as readable, pretty-printed JSON. Plain Kotlin (no org.json) so it is
 * unit-testable on the JVM.
 */
object ExportJson {
    fun build(exportedAt: Long, people: List<PersonExport>): String {
        val w = Json()
        w.obj {
            field("app", "Sehat5")
            field("about", "Everything Sehat5 holds on this phone. Screening aid, not a diagnosis.")
            field("exportedAt", exportedAt)
            arr("people", people) { p ->
                obj {
                    val e = p.person
                    field("name", e.name); field("age", e.age); field("sex", e.sex)
                    field("heightCm", e.heightCm); field("weightKg", e.weightKg); field("chairCm", e.chairCm)
                    field("consentAt", e.consentAt); field("guardianName", e.guardianName)
                    field("withdrawnAt", e.withdrawnAt); field("alertsOptIn", e.alertsOptIn); field("medsConsentAt", e.medsConsentAt)
                    field("isDemo", e.isDemo); field("usualPlace", e.usualPlace)
                    arr("contacts", p.contacts) { c -> obj { field("name", c.name); field("phone", c.phone); field("role", c.role) } }
                    arr("checks", p.sessions) { s ->
                        obj {
                            field("startedAt", s.startedAt); field("durationS", s.durationS)
                            field("mode", s.mode); field("completed", s.completed); field("isDemo", s.isDemo)
                        }
                    }
                    arr("measurements", p.measurements) { m ->
                        obj {
                            field("takenAt", m.takenAt); field("capacity", m.capacity); field("metric", m.metric)
                            field("value", m.value); field("unit", m.unit); field("whoFlag", m.whoFlag)
                            field("quality", m.quality.toDouble()); field("notDone", m.notDone)
                            field("notDoneReason", m.notDoneReason)
                        }
                    }
                    arr("medicines", p.medicines) { m ->
                        obj { field("name", m.name); field("slots", m.slots); field("active", m.active); field("expiryYyyymm", m.expiry) }
                    }
                    field("medicinesCountBand", e.medsCountBand)
                    val names = p.medicines.associate { it.id to it.name }
                    arr("medicinesTaken", p.doses) { d ->
                        obj { field("medicine", names[d.medicineId]); field("day", d.day); field("slot", d.slot); field("takenAt", d.takenAt) }
                    }
                    arr("usualLevelResets", p.resets) { r -> obj { field("metric", r.metric); field("at", r.at) } }
                    arr("alertsShared", p.alerts) { a ->
                        obj { field("at", a.at); field("kind", a.kind); field("capacities", a.capacities); field("text", a.text) }
                    }
                }
            }
        }
        return w.toString()
    }

    /** Tiny pretty-printing JSON writer. */
    private class Json {
        private val sb = StringBuilder()
        private var depth = 0
        private val first = ArrayDeque<Boolean>()

        private fun sep() {
            if (first.isNotEmpty()) {
                if (!first.last()) sb.append(',')
                first[first.lastIndex] = false
                sb.append('\n').append("  ".repeat(depth))
            }
        }

        private fun key(k: String) { sep(); sb.append(quote(k)).append(": ") }

        private fun open(c: Char) { sb.append(c); depth++; first.addLast(true) }
        private fun close(c: Char) {
            val empty = first.removeLast()
            depth--
            if (!empty) sb.append('\n').append("  ".repeat(depth))
            sb.append(c)
        }

        fun obj(body: Json.() -> Unit) {
            if (first.isNotEmpty() && sb.isNotEmpty() && sb.last() != ' ') sep()
            open('{'); body(); close('}')
        }

        fun <T> arr(k: String, items: List<T>, each: Json.(T) -> Unit) {
            key(k); open('[')
            items.forEach { each(it) }
            close(']')
        }

        fun field(k: String, v: Any?) {
            key(k)
            sb.append(
                when (v) {
                    null -> "null"
                    is String -> quote(v)
                    is Boolean, is Int, is Long -> v.toString()
                    is Double -> if (v.isFinite()) v.toString() else "null"
                    else -> quote(v.toString())
                },
            )
        }

        override fun toString() = sb.toString()

        private fun quote(s: String): String {
            val out = StringBuilder("\"")
            for (ch in s) when {
                ch == '"' -> out.append("\\\"")
                ch == '\\' -> out.append("\\\\")
                ch == '\n' -> out.append("\\n")
                ch == '\r' -> out.append("\\r")
                ch == '\t' -> out.append("\\t")
                ch < ' ' -> out.append(String.format("\\u%04x", ch.code))
                else -> out.append(ch)
            }
            return out.append('"').toString()
        }
    }
}
