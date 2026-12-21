package com.pencere.app

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

data class Profile(val uid: String, val username: String, val friends: List<String>)

data class FriendRequest(val fromUid: String, val fromName: String)

class InboxPhoto(
    val id: String,
    val fromUid: String,
    val fromName: String,
    val bytes: ByteArray,
    val createdAt: Timestamp?,
)

/**
 * Firestore yapısı:
 *  usernames/{ad}                 -> { uid }                       (kullanıcı adı benzersizliği)
 *  users/{uid}                    -> { username, friends: [uid] }
 *  users/{uid}/requests/{fromUid} -> { fromName, createdAt }       (gelen arkadaşlık istekleri)
 *  users/{uid}/inbox/{photoId}    -> { fromUid, fromName, data(bytes), createdAt }
 *
 * Fotoğraflar küçültülüp (~640px JPEG) doğrudan Firestore'a yazılıyor, böylece
 * kredi kartı gerektiren Cloud Storage'a gerek kalmıyor.
 */
object Repo {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private val usernameRegex = Regex("^[a-z0-9_.]{3,20}$")

    val uid: String? get() = auth.currentUser?.uid

    private fun users() = db.collection("users")

    fun normalize(name: String) = name.trim().removePrefix("@").lowercase()

    // ---------- Hesap ----------

    suspend fun signUp(email: String, password: String, rawName: String) {
        val name = normalize(rawName)
        require(usernameRegex.matches(name)) {
            "Kullanıcı adı 3-20 karakter olmalı (küçük harf, rakam, _ ve .)"
        }
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val newUid = result.user?.uid ?: error("Hesap oluşturulamadı")
        val nameRef = db.collection("usernames").document(name)
        try {
            db.runTransaction { tx ->
                if (tx.get(nameRef).exists()) throw IllegalStateException("Bu kullanıcı adı alınmış")
                tx.set(nameRef, mapOf("uid" to newUid))
                tx.set(
                    users().document(newUid),
                    mapOf("username" to name, "friends" to emptyList<String>()),
                )
                true
            }.await()
        } catch (e: Exception) {
            // Kullanıcı adı kaydedilemediyse yarım kalan hesabı sil, tekrar denenebilsin.
            runCatching { result.user?.delete()?.await() }
            auth.signOut()
            throw e
        }
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    suspend fun myProfile(): Profile? {
        val me = uid ?: return null
        val doc = users().document(me).get().await()
        if (!doc.exists()) return null
        return Profile(me, doc.getString("username") ?: "", doc.stringList("friends"))
    }

    suspend fun usernames(uids: List<String>): Map<String, String> =
        uids.associateWith { u ->
            runCatching { users().document(u).get().await().getString("username") }.getOrNull() ?: "?"
        }

    // ---------- Arkadaşlık ----------

    suspend fun sendFriendRequest(rawName: String) {
        val me = myProfile() ?: error("Profil bulunamadı")
        val name = normalize(rawName)
        require(name != me.username) { "Kendini ekleyemezsin 🙂" }
        val target = db.collection("usernames").document(name).get().await().getString("uid")
            ?: throw IllegalArgumentException("@$name diye biri yok")
        require(target !in me.friends) { "Zaten arkadaşsınız" }

        // O bana zaten istek attıysa direkt kabul et.
        val theirs = users().document(me.uid).collection("requests").document(target).get().await()
        if (theirs.exists()) {
            acceptRequest(target)
            return
        }
        users().document(target).collection("requests").document(me.uid)
            .set(mapOf("fromName" to me.username, "createdAt" to FieldValue.serverTimestamp()))
            .await()
    }

    suspend fun pendingRequests(): List<FriendRequest> {
        val me = uid ?: return emptyList()
        return users().document(me).collection("requests").get().await()
            .documents.map { FriendRequest(it.id, it.getString("fromName") ?: "?") }
    }

    suspend fun acceptRequest(fromUid: String) {
        val me = uid ?: return
        val batch = db.batch()
        batch.update(users().document(me), "friends", FieldValue.arrayUnion(fromUid))
        batch.update(users().document(fromUid), "friends", FieldValue.arrayUnion(me))
        batch.delete(users().document(me).collection("requests").document(fromUid))
        batch.commit().await()
    }

    suspend fun declineRequest(fromUid: String) {
        val me = uid ?: return
        users().document(me).collection("requests").document(fromUid).delete().await()
    }

    suspend fun removeFriend(friendUid: String) {
        val me = uid ?: return
        val batch = db.batch()
        batch.update(users().document(me), "friends", FieldValue.arrayRemove(friendUid))
        batch.update(users().document(friendUid), "friends", FieldValue.arrayRemove(me))
        batch.commit().await()
    }

    // ---------- Fotoğraflar ----------

    suspend fun sendPhoto(jpeg: ByteArray, to: Collection<String>) {
        val me = myProfile() ?: error("Profil bulunamadı")
        val targets = to.filter { it in me.friends }
        require(targets.isNotEmpty()) { "Önce bir arkadaş seç" }
        val id = users().document().id
        val data = mapOf(
            "fromUid" to me.uid,
            "fromName" to me.username,
            "data" to Blob.fromBytes(jpeg),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        // Güvenlik kuralları istek başına sınırlı sayıda belge okuyabildiği için 10'arlı gönder.
        for (chunk in targets.chunked(10)) {
            val batch = db.batch()
            for (t in chunk) {
                batch.set(users().document(t).collection("inbox").document(id), data)
            }
            batch.commit().await()
        }
    }

    private fun inboxQuery(me: String, limit: Long) =
        users().document(me).collection("inbox")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)

    suspend fun inbox(limit: Long): List<InboxPhoto> {
        val me = uid ?: return emptyList()
        return inboxQuery(me, limit).get().await().documents.mapNotNull { it.toPhoto() }
    }

    fun listenInbox(limit: Long, onChange: (List<InboxPhoto>) -> Unit): ListenerRegistration? {
        val me = uid ?: return null
        return inboxQuery(me, limit).addSnapshotListener { snap, _ ->
            if (snap != null) onChange(snap.documents.mapNotNull { it.toPhoto() })
        }
    }

    suspend fun deletePhoto(id: String) {
        val me = uid ?: return
        users().document(me).collection("inbox").document(id).delete().await()
    }

    private fun DocumentSnapshot.toPhoto(): InboxPhoto? {
        val blob = getBlob("data") ?: return null
        return InboxPhoto(
            id = id,
            fromUid = getString("fromUid") ?: "",
            fromName = getString("fromName") ?: "?",
            bytes = blob.toBytes(),
            createdAt = getTimestamp("createdAt"),
        )
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> =
        (get(field) as? List<*>)?.filterIsInstance<String>() ?: emptyList()
}
