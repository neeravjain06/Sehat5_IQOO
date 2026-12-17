package com.team1032.sehat5.core.model

// SHARED CONTRACT (TECH_STACK §5).

data class CapacityAssessment(
    val capacity: Capacity,
    val status: Status,
    val baseline: Double?,
    val latest: Double?,
    val deltaPct: Double?,
    val reasonKey: String,
)

data class AlertDecision(
    val familyAlert: Boolean,
    val ashaReferral: Boolean,
    val capacities: List<Capacity>,
    val reasonKeys: List<String>,
)
