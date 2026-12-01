package com.shadownet.calculator.core.navigation

/**
 * Frozen navigation route identifiers for the Shadow Net single-activity app.
 *
 * All destinations live inside one NavHost hosted by `app.MainActivity`. No new
 * activities, deep links or exported components are introduced.
 *
 * Route ownership:
 * - Foundation owns this file. Changes require coordination (see
 *   docs/shadownet/submission-sprint/foundation/15_FILE_OWNERSHIP_MATRIX.md).
 * - Adding a route requires updating this file AND the integration agent's NavHost.
 */
object ShadowNetRoutes {

    /** Public calculator. Always reachable; never gated. */
    const val CALCULATOR = "calculator"

    // --- Onboarding (Agent 02) ---
    const val PIN_SETUP = "pin_setup"
    const val PIN_CONFIRM = "pin_confirm"

    // --- Authentication (Agent 02) ---
    const val AUTH = "auth"

    // --- Protected workspace (Agent 03) ---
    const val WORKSPACE = "workspace"
    const val CONTACTS = "contacts"
    const val CONTACT_EDIT = "contacts/edit"
    const val ALERT_SETUP = "alert_setup"
    const val ALERT_CONFIRM = "alert_confirm"
    const val ALERT_STATUS = "alert_status"
    const val JOURNAL = "journal"
    const val JOURNAL_DETAIL = "journal/detail"

    /**
     * Journal entry create/edit destination (Agent 06 integration extension).
     * Agent 05's handoff left the editor route to the integrator; a dedicated
     * route keeps create (`entryId` absent) and edit (`entryId` present) explicit
     * without overloading JOURNAL_DETAIL. Optional arg: [NavArgs.ENTRY_ID].
     */
    const val JOURNAL_EDITOR = "journal/editor"
    const val RESOURCES = "resources"
    const val PRIVACY = "privacy"

    // --- Evidence vault (SNET-07) ---
    const val EVIDENCE = "evidence"
    const val EVIDENCE_DETAIL = "evidence/detail"
    const val EVIDENCE_CAPTURE_PHOTO = "evidence/capture/photo"
    const val EVIDENCE_CAPTURE_VIDEO = "evidence/capture/video"
    const val EVIDENCE_RECORD_AUDIO = "evidence/record/audio"

    /** Start destination is always the public calculator. */
    const val START_DESTINATION = CALCULATOR
}

/** Optional nav arguments. Keys only; values are defined by the owning feature. */
object NavArgs {
    const val CONTACT_ID = "contactId"
    const val ENTRY_ID = "entryId"
    const val ALERT_ID = "alertId"
    const val EVIDENCE_ID = "evidenceId"

    /**
     * SNET-07.1: `"true"` opens the evidence vault's file picker once on
     * entry (workspace "Import files" action). Absent/false = normal vault.
     */
    const val AUTO_IMPORT = "autoImport"
}
