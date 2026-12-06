package com.nicolastorreio.logme.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.nicolastorreio.logme.R

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    LOG("log", R.string.tab_log, R.drawable.ic_edit),
    DASHBOARD("dashboard", R.string.tab_dashboard, R.drawable.ic_show_chart),
    VARIABLES("variables", R.string.tab_variables, R.drawable.ic_tune),
}
