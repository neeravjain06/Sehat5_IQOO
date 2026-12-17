package com.team1032.sehat5.core.model

// SHARED CONTRACT (TECH_STACK §5).

data class Person(
    val id: Long,
    val name: String,
    val age: Int,
    val sex: String,
    val heightCm: Int?,
    val weightKg: Double?,
    val chairCm: Int = 45,
    val consentAt: Long?,
    val guardianName: String? = null,
    val isDemo: Boolean = false,
)
