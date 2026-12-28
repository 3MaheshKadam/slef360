package dev.focusforge.core

enum class StudyMode {
    NORMAL,
    DISCIPLINE,
    STRICT;

    /** Strict Mode has no skip button. The owner can still revoke access in Android settings. */
    val canEndInApp: Boolean get() = this != STRICT
}
