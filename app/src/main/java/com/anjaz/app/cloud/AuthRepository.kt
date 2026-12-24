package com.anjaz.app.cloud

import android.content.Context
import com.anjaz.app.BrandConfig
import com.anjaz.app.data.SessionStore
import com.anjaz.app.domain.Outcome
import com.anjaz.app.domain.Profile
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

@Singleton
class CloudState @Inject constructor(@ApplicationContext private val context: Context) {
    val available: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()
}

@Singleton
class AuthRepository @Inject constructor(
    private val cloud: CloudState,
    private val store: SessionStore,
    private val local: com.anjaz.app.data.LocalData,
) {
    val session: Flow<Profile?> = store.profile

    /** سبب إنهاء الجلسة من جهة الإدارة، يظهر في شاشة الدخول. */
    val notice = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    suspend fun restore(): Profile? {
        val cached = store.profile.first()
        if (!cloud.available) return cached ?: localProfile().also { store.save(it) }
        val signedIn = FirebaseAuth.getInstance().currentUser
        return if (signedIn != null && cached?.uid == signedIn.uid) cached else null
    }

    suspend fun signIn(username: String, password: String): Outcome<Profile> {
        val user = com.anjaz.app.domain.Username.normalize(username)
        if (user.isEmpty() || password.isEmpty()) return Outcome.Failure("أدخل اسم المستخدم وكلمة المرور")
        if (!cloud.available) return Outcome.Failure("لم يُربط الخادم بعد")
        return try {
            val auth = FirebaseAuth.getInstance()
            val emails = if (user.contains('@')) listOf(user)
                else listOf("$user@${BrandConfig.ACCOUNT_DOMAIN}", com.anjaz.app.domain.Username.emailFor(user, BrandConfig.EMAIL_DOMAIN))
            val secrets = listOf(com.anjaz.app.domain.Username.authPassword(com.anjaz.app.domain.Username.cleanSecret(password)), password).distinct()
            var result: com.google.firebase.auth.AuthResult? = null
            var last: Exception? = null
            loop@ for (e in emails) for (p in secrets) {
                try { result = auth.signInWithEmailAndPassword(e, p).await(); break@loop }
                catch (x: FirebaseAuthInvalidUserException) { last = x; continue@loop }
                catch (x: FirebaseAuthInvalidCredentialsException) { last = x }
            }
            val ok = result ?: throw (last ?: FirebaseAuthInvalidCredentialsException("auth", "invalid"))
            val uid = ok.user?.uid ?: return Outcome.Failure("تعذّر تسجيل الدخول")
            val doc = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
            if (!doc.exists() || doc.getBoolean("active") != true) {
                auth.signOut()
                return Outcome.Failure("الحساب غير مفعّل")
            }
            val profile = Profile(
                uid = uid, username = doc.getString("username") ?: user,
                displayName = doc.getString("displayName") ?: user, role = doc.getString("role") ?: "FIELD_STAFF",
                regionId = doc.getString("regionId"), squareId = doc.getString("squareId"), campId = doc.getString("campId"),
            )
            // هاتف مشترك: لا يرى المستخدم الجديد بيانات سابقه ولا تُرسل عملياته باسمه
            if (store.lastUid() != uid) local.wipe()
            store.save(profile)
            notice.value = null
            Outcome.Ok(profile)
        } catch (e: FirebaseAuthInvalidUserException) {
            Outcome.Failure("بيانات الدخول غير صحيحة")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Outcome.Failure("بيانات الدخول غير صحيحة")
        } catch (e: Exception) {
            Outcome.Failure("تحقق من الاتصال بالإنترنت وأعد المحاولة")
        }
    }

    suspend fun signOut(reason: String? = null) {
        if (cloud.available) {
            // الهاتف لا يستقبل إشعارات الحساب بعد الخروج منه
            if (FirebaseAuth.getInstance().currentUser != null) com.anjaz.app.push.DeviceTokens.forget()
            FirebaseAuth.getInstance().signOut()
        }
        notice.value = reason
        store.clear()
    }

    /** يغيّر المستخدم كلمة مروره بنفسه بعد إثبات الحالية. */
    suspend fun changePassword(current: String, new: String): Outcome<Unit> {
        if (!cloud.available) return Outcome.Failure("لم يُربط الخادم بعد")
        val user = FirebaseAuth.getInstance().currentUser ?: return Outcome.Failure("سجّل الدخول من جديد")
        val email = user.email ?: return Outcome.Failure("سجّل الدخول من جديد")
        val u = com.anjaz.app.domain.Username
        val clean = u.cleanSecret(new)
        if (clean.isEmpty()) return Outcome.Failure("اكتب كلمة المرور الجديدة")
        return try {
            var proven = false
            for (p in listOf(u.authPassword(u.cleanSecret(current)), current).distinct()) {
                try { user.reauthenticate(com.google.firebase.auth.EmailAuthProvider.getCredential(email, p)).await(); proven = true; break }
                catch (e: FirebaseAuthInvalidCredentialsException) { continue }
            }
            if (!proven) return Outcome.Failure("كلمة المرور الحالية غير صحيحة")
            user.updatePassword(u.authPassword(clean)).await()
            Outcome.Ok(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.google.firebase.FirebaseTooManyRequestsException) {
            Outcome.Failure("محاولات كثيرة؛ انتظر قليلاً ثم أعد المحاولة")
        } catch (e: Exception) {
            Outcome.Failure("تحقق من الاتصال بالإنترنت وأعد المحاولة")
        }
    }

    suspend fun unsynced(): Int = local.unsynced()

    private fun localProfile() = Profile("local-admin", "admin", "المدير", "CENTRAL")
}
