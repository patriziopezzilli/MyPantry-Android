package com.patriziopezzilli.mypantry.services

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.patriziopezzilli.mypantry.core.CloudEntityKind
import com.patriziopezzilli.mypantry.core.CloudError
import com.patriziopezzilli.mypantry.core.CloudPreferences
import com.patriziopezzilli.mypantry.core.CloudRecordMapper
import com.patriziopezzilli.mypantry.core.CloudStreak
import com.patriziopezzilli.mypantry.core.CloudSyncing
import com.patriziopezzilli.mypantry.core.CloudWrite
import com.patriziopezzilli.mypantry.core.PantryCode
import com.patriziopezzilli.mypantry.core.RemoteBatch
import com.patriziopezzilli.mypantry.core.RemoteChange
import com.patriziopezzilli.mypantry.core.RemoteRecord
import com.patriziopezzilli.mypantry.core.ServerTimestampSentinel
import kotlinx.coroutines.tasks.await
import java.util.Date

class FirestoreCloudSync : CloudSyncing {
    private val db: FirebaseFirestore?
        get() = if (FirebaseBootstrap.isConfigured) {
            try {
                FirebaseFirestore.getInstance()
            } catch (_: Exception) {
                null
            }
        } else null

    private val auth: FirebaseAuth?
        get() = if (FirebaseBootstrap.isConfigured) {
            try {
                FirebaseAuth.getInstance()
            } catch (_: Exception) {
                null
            }
        } else null

    private var onBatch: ((RemoteBatch) -> Unit)? = null
    private var activeCode: String? = null
    private var categoriesListener: ListenerRegistration? = null
    private var listsListener: ListenerRegistration? = null
    private var streakListener: ListenerRegistration? = null
    private val contentListeners = mutableMapOf<String, List<ListenerRegistration>>()

    private fun pantry(db: FirebaseFirestore, code: String): DocumentReference =
        db.collection("pantries").document(code)

    private suspend fun signedInUserId(): String {
        val a = auth ?: throw CloudError.NotSignedIn
        a.currentUser?.let { return it.uid }
        return try {
            a.signInAnonymously().await().user?.uid ?: throw CloudError.NotSignedIn
        } catch (e: Exception) {
            throw CloudError.Network(e.message ?: "auth_failed")
        }
    }

    override suspend fun createPantry(): String {
        val firestore = db ?: throw CloudError.Network("Firebase not configured")
        val uid = signedInUserId()
        repeat(5) {
            val code = PantryCode.generate()
            val ref = pantry(firestore, code)
            val created = firestore.runTransaction { tx ->
                if (tx.get(ref).exists()) return@runTransaction false
                tx.set(
                    ref,
                    mapOf(
                        "createdAt" to FieldValue.serverTimestamp(),
                        "createdBy" to uid,
                        "members" to listOf(uid)
                    )
                )
                true
            }.await()
            if (created) return code
        }
        throw CloudError.CodeGenerationFailed
    }

    override suspend fun joinPantry(code: String) {
        val firestore = db ?: throw CloudError.Network("Firebase not configured")
        val uid = signedInUserId()
        val ref = pantry(firestore, code)
        val snap = ref.get().await()
        if (!snap.exists()) throw CloudError.PantryNotFound
        ref.update("members", FieldValue.arrayUnion(uid)).await()
    }

    override suspend fun leavePantry(code: String) {
        val firestore = db ?: return
        val uid = auth?.currentUser?.uid ?: return
        try {
            pantry(firestore, code).update("members", FieldValue.arrayRemove(uid)).await()
        } catch (_: Exception) {
        }
    }

    override fun startListening(code: String, onBatch: (RemoteBatch) -> Unit) {
        stopListening()
        val firestore = db ?: return
        this.activeCode = code
        this.onBatch = onBatch

        categoriesListener = pantry(firestore, code).collection("categories")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                this.onBatch?.invoke(
                    batchFrom(snap, CloudEntityKind.Category) { id, data ->
                        CloudRecordMapper.category(id, data)?.let { RemoteRecord.Category(it) }
                    }
                )
            }

        listsListener = pantry(firestore, code).collection("shoppingLists")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                this.onBatch?.invoke(
                    batchFrom(snap, CloudEntityKind.ShoppingList) { id, data ->
                        CloudRecordMapper.shoppingList(id, data)?.let { RemoteRecord.ShoppingList(it) }
                    }
                )
            }
    }

    override fun listenToCategoryContents(categoryId: String) {
        val code = activeCode ?: return
        val firestore = db ?: return
        if (categoryId in contentListeners) return

        val catRef = pantry(firestore, code).collection("categories").document(categoryId)
        val products = catRef.collection("products").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            onBatch?.invoke(
                batchFrom(snap, CloudEntityKind.Product(categoryId)) { id, data ->
                    CloudRecordMapper.product(id, categoryId, data)?.let { RemoteRecord.Product(it) }
                }
            )
        }
        val subcategories = catRef.collection("subcategories").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            onBatch?.invoke(
                batchFrom(snap, CloudEntityKind.Subcategory(categoryId)) { id, data ->
                    CloudRecordMapper.subcategory(id, categoryId, data)?.let { RemoteRecord.Subcategory(it) }
                }
            )
        }
        contentListeners[categoryId] = listOf(products, subcategories)
    }

    override fun stopListeningToCategoryContents(categoryId: String) {
        contentListeners.remove(categoryId)?.forEach { it.remove() }
    }

    override fun listenToStreak(code: String, onChange: (CloudStreak) -> Unit) {
        streakListener?.remove()
        val firestore = db ?: return
        streakListener = pantry(firestore, code).collection("stats").document("streak")
            .addSnapshotListener { snap, _ ->
                val data = snap?.data ?: return@addSnapshotListener
                onChange(CloudRecordMapper.streak(plainMap(data)))
            }
    }

    override fun stopListening() {
        categoriesListener?.remove()
        listsListener?.remove()
        streakListener?.remove()
        streakListener = null
        contentListeners.values.flatten().forEach { it.remove() }
        categoriesListener = null
        listsListener = null
        contentListeners.clear()
        onBatch = null
        activeCode = null
    }

    override fun write(write: CloudWrite, code: String) {
        val firestore = db ?: return
        val pRef = pantry(firestore, code)
        val categories = pRef.collection("categories")
        when (write) {
            is CloudWrite.UpsertCategory ->
                set(CloudRecordMapper.document(write.category), categories.document(write.category.id))
            is CloudWrite.UpsertSubcategory ->
                set(
                    CloudRecordMapper.document(write.subcategory),
                    categories.document(write.subcategory.categoryId).collection("subcategories").document(write.subcategory.id)
                )
            is CloudWrite.DeleteSubcategory ->
                set(
                    CloudRecordMapper.tombstone(),
                    categories.document(write.categoryId).collection("subcategories").document(write.id)
                )
            is CloudWrite.UpsertProduct ->
                set(
                    CloudRecordMapper.document(write.product),
                    categories.document(write.product.categoryId).collection("products").document(write.product.id)
                )
            is CloudWrite.UpsertShoppingList ->
                set(CloudRecordMapper.document(write.list), pRef.collection("shoppingLists").document(write.list.id))
            is CloudWrite.DeleteCategory -> {
                val catRef = categories.document(write.id)
                val refs = listOf(catRef) +
                    write.productIds.map { catRef.collection("products").document(it) } +
                    write.subcategoryIds.map { catRef.collection("subcategories").document(it) }
                for (chunk in refs.chunked(450)) {
                    val batch = firestore.batch()
                    val tomb = toFirestore(CloudRecordMapper.tombstone())
                    for (ref in chunk) batch.set(ref, tomb, SetOptions.merge())
                    batch.commit()
                }
            }
            is CloudWrite.DeleteProduct ->
                set(
                    CloudRecordMapper.tombstone(),
                    categories.document(write.categoryId).collection("products").document(write.id)
                )
            is CloudWrite.DeleteShoppingList ->
                set(CloudRecordMapper.tombstone(), pRef.collection("shoppingLists").document(write.id))
            is CloudWrite.Streak ->
                set(CloudRecordMapper.document(write.streak), pRef.collection("stats").document("streak"))
            is CloudWrite.Preferences ->
                set(CloudRecordMapper.document(write.preferences), pRef.collection("stats").document("preferences"))
        }
    }

    override suspend fun fetchStreak(code: String): CloudStreak? {
        val firestore = db ?: return null
        return try {
            val data = pantry(firestore, code).collection("stats").document("streak").get().await().data ?: return null
            CloudRecordMapper.streak(plainMap(data))
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun fetchPreferences(code: String): CloudPreferences? {
        val firestore = db ?: return null
        return try {
            val data = pantry(firestore, code).collection("stats").document("preferences").get().await().data ?: return null
            CloudRecordMapper.preferences(plainMap(data))
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun fetchSnapshot(code: String): List<RemoteBatch> {
        val firestore = db ?: throw CloudError.Network("Firebase not configured")
        signedInUserId()
        val pRef = pantry(firestore, code)
        val categories = pRef.collection("categories").get(Source.SERVER).await()
        val lists = pRef.collection("shoppingLists").get(Source.SERVER).await()
        val batches = mutableListOf(
            batchFrom(categories, CloudEntityKind.Category) { id, data ->
                CloudRecordMapper.category(id, data)?.let { RemoteRecord.Category(it) }
            },
            batchFrom(lists, CloudEntityKind.ShoppingList) { id, data ->
                CloudRecordMapper.shoppingList(id, data)?.let { RemoteRecord.ShoppingList(it) }
            }
        )
        for (doc in categories.documents) {
            if (doc.data?.get("isDeleted") as? Boolean == true) continue
            val catId = doc.id
            val subs = doc.reference.collection("subcategories").get(Source.SERVER).await()
            batches.add(
                batchFrom(subs, CloudEntityKind.Subcategory(catId)) { id, data ->
                    CloudRecordMapper.subcategory(id, catId, data)?.let { RemoteRecord.Subcategory(it) }
                }
            )
            val prods = doc.reference.collection("products").get(Source.SERVER).await()
            batches.add(
                batchFrom(prods, CloudEntityKind.Product(catId)) { id, data ->
                    CloudRecordMapper.product(id, catId, data)?.let { RemoteRecord.Product(it) }
                }
            )
        }
        return batches
    }

    private fun set(data: Map<String, Any?>, ref: DocumentReference) {
        ref.set(toFirestore(data), SetOptions.merge())
    }

    private fun batchFrom(
        snap: QuerySnapshot,
        kind: CloudEntityKind,
        map: (String, Map<String, Any?>) -> RemoteRecord?
    ): RemoteBatch {
        val changes = snap.documentChanges.mapNotNull { change ->
            val doc = change.document
            if (change.type == DocumentChange.Type.REMOVED) {
                RemoteChange.Removed(kind, doc.id)
            } else {
                map(doc.id, plainMap(doc.data))?.let {
                    RemoteChange.Upsert(it, isLocalEcho = doc.metadata.hasPendingWrites())
                }
            }
        }
        return RemoteBatch(
            kind = kind,
            changes = changes,
            isFromServer = !snap.metadata.isFromCache,
            allIds = snap.documents.map { it.id }.toSet()
        )
    }

    private fun toFirestore(data: Map<String, Any?>): Map<String, Any?> =
        data.mapValues { (_, v) -> toFirestoreValue(v) }

    private fun toFirestoreValue(v: Any?): Any? = when (v) {
        ServerTimestampSentinel -> FieldValue.serverTimestamp()
        is Long -> if (v > 1_000_000_000_000L) Timestamp(Date(v)) else v
        is Map<*, *> -> v.entries.associate { (k, valItem) -> k.toString() to toFirestoreValue(valItem) }
        is List<*> -> v.map { toFirestoreValue(it) }
        else -> v
    }

    @Suppress("UNCHECKED_CAST")
    private fun plainMap(data: Map<String, Any?>): Map<String, Any?> =
        data.mapValues { (_, v) -> plainValue(v) }

    private fun plainValue(v: Any?): Any? = when (v) {
        is Timestamp -> v.toDate().time
        is Date -> v.time
        is Map<*, *> -> v.entries.associate { (k, valItem) -> k.toString() to plainValue(valItem) }
        is List<*> -> v.map { plainValue(it) }
        else -> v
    }
}
