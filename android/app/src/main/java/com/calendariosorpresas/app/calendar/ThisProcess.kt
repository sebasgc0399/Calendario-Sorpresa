package com.calendariosorpresas.app.calendar

import java.util.UUID

/**
 * This app process, told apart from those before it: a random [token] made once per process. Saved
 * state (`rememberSaveable`) outlives a configuration change and a process death alike; a value
 * saved as this token is this process's own ([savedInThisProcess]), one restored after a process
 * death is not.
 */
internal object ThisProcess {
    val token: String = UUID.randomUUID().toString()
}

/**
 * Whether [saved], a token kept in saved state, was written by the [process] that reads it now: so
 * what it marks survives a configuration change but not a process death (L60, N1: the server's
 * confirmation of the ledger, after which the phone's cache may be stale again; L70, Q1: the end of
 * the page's wait for its data, for a cached debt only, [debtWaited]).
 */
internal fun savedInThisProcess(saved: String?, process: String = ThisProcess.token): Boolean =
    saved != null && saved == process
