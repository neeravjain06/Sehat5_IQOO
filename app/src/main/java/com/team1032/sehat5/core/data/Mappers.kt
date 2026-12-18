package com.team1032.sehat5.core.data

import com.team1032.sehat5.core.data.db.MeasurementEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Person

fun PersonEntity.toModel() = Person(
    id = id, name = name, age = age, sex = sex, heightCm = heightCm, weightKg = weightKg,
    chairCm = chairCm, consentAt = consentAt, guardianName = guardianName, isDemo = isDemo,
)

fun MeasurementEntity.toModel() = Measurement(
    personId = personId, sessionId = sessionId, capacity = Capacity.valueOf(capacity), metric = metric,
    value = value, unit = unit, whoFlag = whoFlag, quality = quality, notDone = notDone,
    notDoneReason = notDoneReason, takenAt = takenAt, rawJson = rawJson,
)

fun Measurement.toEntity() = MeasurementEntity(
    personId = personId, sessionId = sessionId, capacity = capacity.name, metric = metric,
    value = value, unit = unit, whoFlag = whoFlag, quality = quality, notDone = notDone,
    notDoneReason = notDoneReason, takenAt = takenAt, rawJson = rawJson,
)
