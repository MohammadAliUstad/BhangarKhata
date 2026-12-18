package com.bhangarkhata.app.data

import com.bhangarkhata.app.ai.Auction
import com.bhangarkhata.app.ai.MarketLead
import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.database.dao.LeadDao
import com.bhangarkhata.database.entity.LeadEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class LeadKind { AUCTION, VEHICLE_SCRAPPING, FACTORY, BUYER, PROJECT, POLICY, OTHER;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: OTHER }
}

enum class LeadStatus { OPEN, WON, LOST, DROPPED;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: OPEN }
}

/** The family's follow-up list: auctions to bid in and people to call. */
class LeadRepository(private val dao: LeadDao) {
    val leads: Flow<List<LeadEntity>> = dao.observeAll()

    /** Links already on the list, so the market page can show them as saved. */
    val savedUrls: Flow<Set<String>> = dao.observeUrls().map { it.toSet() }

    suspend fun get(id: String): LeadEntity? = dao.get(id)

    suspend fun save(
        id: String?,
        title: String,
        kind: LeadKind,
        place: String,
        contact: String,
        note: String,
        url: String,
        dueDay: String,
        status: LeadStatus
    ) {
        val now = nowMillis()
        val old = id?.let { dao.get(it) }
        dao.upsert(
            LeadEntity(
                id = old?.id ?: newId(),
                title = title.trim(),
                kind = kind.name,
                place = place.trim(),
                contact = contact.trim(),
                note = note.trim(),
                url = url.trim(),
                dueDay = dueDay,
                status = status.name,
                createdAt = old?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    suspend fun saveAuction(auction: Auction, language: String) = save(
        id = null,
        title = auction.title,
        kind = LeadKind.AUCTION,
        place = auction.place,
        contact = listOf(auction.contact.name.ifBlank { auction.seller }, auction.contact.phone)
            .filter { it.isNotBlank() }.joinToString(", "),
        note = listOfNotNull(
            auction.what.pick(language),
            auction.quantity.takeIf { it.isNotBlank() }?.let { "Lot: $it" },
            auction.price.takeIf { it.isNotBlank() }?.let { "Price: $it" },
            auction.emd.takeIf { it.isNotBlank() }?.let { "EMD: $it" },
            auction.auctionId.takeIf { it.isNotBlank() }?.let { "No.: $it" },
            auction.inspection.takeIf { it.isNotBlank() }?.let { "Inspection: $it" },
            auction.contact.email.takeIf { it.isNotBlank() }
        ).filter { it.isNotBlank() }.joinToString("\n"),
        url = auction.url,
        dueDay = auction.closes,
        status = LeadStatus.OPEN
    )

    suspend fun saveMarketLead(lead: MarketLead, language: String) = save(
        id = null,
        title = lead.title,
        kind = LeadKind.of(lead.kind),
        place = lead.place,
        contact = listOf(lead.contact.name, lead.contact.phone).filter { it.isNotBlank() }.joinToString(", "),
        note = listOfNotNull(
            lead.why.pick(language),
            lead.quantity.takeIf { it.isNotBlank() }?.let { "Material: $it" },
            lead.value.takeIf { it.isNotBlank() }?.let { "Value: $it" },
            lead.contact.email.takeIf { it.isNotBlank() }
        ).filter { it.isNotBlank() }.joinToString("\n"),
        url = lead.url,
        dueDay = "",
        status = LeadStatus.OPEN
    )

    suspend fun setStatus(lead: LeadEntity, status: LeadStatus) =
        dao.upsert(lead.copy(status = status.name, updatedAt = nowMillis()))

    suspend fun delete(id: String) = dao.delete(id)
}
