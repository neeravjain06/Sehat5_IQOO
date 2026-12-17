package com.team1032.sehat5.core.model

// SHARED CONTRACT (TECH_STACK §5). Change only after Sahil and Neerav agree, in its own commit,
// and log it under Decisions in SYNC.md.

enum class Mode { FAMILY, ASHA }

enum class Capacity { MOBILITY, COGNITION, HEARING, VISION, MOOD, VITALITY }

enum class Status { OK, WATCH, NEEDS_ATTENTION, NOT_DONE }
