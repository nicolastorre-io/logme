package com.nicolastorreio.logme.data.repository

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult

    /** Another variable / notebook already has this name (archived ones included). */
    data object NameTaken : SaveResult
}
