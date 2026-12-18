package com.bhangarkhata.app.account

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * The family's shared khata in Firestore:
 *
 *   businesses/{id}                  name, ownerUid, members [uid], memberLabels {uid: label},
 *                                    phones ["+91…"], emails ["…"] (who may join)
 *   businesses/{id}/rows/{table~id}  t (table), i (row id), r (the row's columns), d (deleted),
 *                                    at (server time), by (uid)
 *
 * Every table goes into the one "rows" collection, so a single listener, ordered by time, brings
 * a purchase and its lines together. Firestore keeps writes on the phone until there's signal.
 */
class AndroidCloudGateway : CloudGateway {
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun business(id: String) = db.collection("businesses").document(id)

    override suspend fun findBusinesses(user: AuthUser): List<Business> {
        val col = db.collection("businesses")
        val queries = listOfNotNull(
            col.whereArrayContains("members", user.uid),
            user.phone?.let { col.whereArrayContains("phones", it) },
            user.email?.lowercase()?.let { col.whereArrayContains("emails", it) }
        )
        return queries.flatMap { q -> q.get().await().documents.mapNotNull { it.toBusiness() } }
            .distinctBy { it.id }
    }

    override suspend fun createBusiness(name: String, owner: AuthUser): Business {
        val doc = db.collection("businesses").document()
        val business = Business(
            id = doc.id,
            name = name.trim(),
            ownerUid = owner.uid,
            members = listOf(owner.uid),
            memberLabels = mapOf(owner.uid to owner.label),
            phones = listOfNotNull(owner.phone),
            emails = listOfNotNull(owner.email?.lowercase())
        )
        doc.set(
            mapOf(
                "name" to business.name,
                "ownerUid" to business.ownerUid,
                "members" to business.members,
                "memberLabels" to business.memberLabels,
                "phones" to business.phones,
                "emails" to business.emails,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        return business
    }

    override suspend fun join(businessId: String, user: AuthUser) {
        business(businessId).update(
            "members", FieldValue.arrayUnion(user.uid),
            "memberLabels.${user.uid}", user.label
        ).await()
    }

    override fun observeBusiness(businessId: String): Flow<Business?> = callbackFlow {
        val registration = business(businessId).addSnapshotListener { snap, error ->
            when {
                // The rules no longer let this person read it: the owner removed them.
                error != null -> if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) trySend(null)
                snap == null -> Unit
                snap.exists() -> trySend(snap.toBusiness())
                // Offline with nothing cached says nothing; only the server can say it's gone.
                !snap.metadata.isFromCache -> trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setInvites(businessId: String, phones: List<String>, emails: List<String>) {
        business(businessId).update(
            "phones", phones.distinct(),
            "emails", emails.map { it.trim().lowercase() }.distinct()
        ).await()
    }

    override suspend fun removeMember(businessId: String, uid: String) {
        business(businessId).update(
            "members", FieldValue.arrayRemove(uid),
            "memberLabels.$uid", FieldValue.delete()
        ).await()
    }

    override fun push(businessId: String, rows: List<CloudRow>) {
        if (rows.isEmpty()) return
        val by = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        val collection = business(businessId).collection("rows")
        // A batch holds at most 500 writes.
        rows.chunked(BATCH_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { row ->
                batch.set(
                    collection.document(docId(row.table, row.id)),
                    mapOf(
                        "t" to row.table,
                        "i" to row.id,
                        "r" to row.values,
                        "d" to (row.values == null),
                        "at" to FieldValue.serverTimestamp(),
                        "by" to by
                    )
                )
            }
            batch.commit().addOnFailureListener { Log.w(TAG, "Sync upload failed", it) }
        }
    }

    override fun observeChanges(businessId: String, sinceMillis: Long): Flow<ChangeBatch> = callbackFlow {
        var query: Query = business(businessId).collection("rows")
        if (sinceMillis > 0) query = query.whereGreaterThanOrEqualTo("at", Timestamp(Date(sinceMillis)))
        val registration = query.orderBy("at").addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val changes = snap?.documentChanges.orEmpty()
                .filter { it.type != DocumentChange.Type.REMOVED }
                .map { it.document }
                // Our own writes still on their way up: they're already in the phone's tables.
                .filterNot { it.metadata.hasPendingWrites() }
                .mapNotNull { doc ->
                    val table = doc.getString("t") ?: return@mapNotNull null
                    val id = doc.getString("i") ?: return@mapNotNull null
                    val at = doc.getTimestamp("at") ?: return@mapNotNull null
                    @Suppress("UNCHECKED_CAST")
                    val values = if (doc.getBoolean("d") == true) null else doc.get("r") as? Map<String, Any?>
                    CloudChange(table, id, values, at.toDate().time)
                }
            val fromServer = snap?.metadata?.isFromCache == false
            // Empty batches matter only as "caught up with the server"; skip the rest.
            if (changes.isNotEmpty() || fromServer) trySend(ChangeBatch(changes, fromServer))
        }
        awaitClose { registration.remove() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toBusiness(): Business? {
        if (!exists()) return null
        return Business(
            id = id,
            name = getString("name").orEmpty(),
            ownerUid = getString("ownerUid").orEmpty(),
            members = (get("members") as? List<String>).orEmpty(),
            memberLabels = (get("memberLabels") as? Map<String, String>).orEmpty(),
            phones = (get("phones") as? List<String>).orEmpty(),
            emails = (get("emails") as? List<String>).orEmpty(),
            confirmed = !metadata.isFromCache
        )
    }

    /** Firestore ids can't hold "/"; row ids are uuids, days and grade ids, so this never collides. */
    private fun docId(table: String, id: String) = "$table~${id.replace('/', '_')}"

    private companion object {
        const val TAG = "CloudSync"
        const val BATCH_SIZE = 450
    }
}
