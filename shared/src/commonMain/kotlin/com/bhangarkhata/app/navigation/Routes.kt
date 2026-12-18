package com.bhangarkhata.app.navigation

import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable data object Main : Route
    @Serializable data class PurchaseEdit(val id: String? = null, val voice: Boolean = false) : Route
    @Serializable data class PurchaseDetail(val id: String) : Route
    @Serializable data class SaleEdit(val id: String? = null, val voice: Boolean = false) : Route
    @Serializable data class SaleDetail(val id: String) : Route
    @Serializable data class TruckEdit(val id: String? = null) : Route
    @Serializable data class TruckDetail(val id: String) : Route
    @Serializable data class PartyDetail(val id: String) : Route
    @Serializable data class PartyEdit(val id: String? = null, val type: String? = null) : Route
    @Serializable data object Rates : Route
    @Serializable data object CashBook : Route
    @Serializable data object Settings : Route
    /** The slip as a picture with the shop's photo; [mode] is VoiceMode's name. */
    @Serializable data class Receipt(val mode: String, val id: String) : Route
    @Serializable data object RateCard : Route
    @Serializable data object Insights : Route
    @Serializable data object Stock : Route
    @Serializable data object Leads : Route
}

enum class MainTab { HOME, SLIPS, KHATA, MARKET, TRUCKS }
