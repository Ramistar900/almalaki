package com.almalaki.cafe

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient

/**
 * Owner-only authentication. Uses its own Supabase client whose session is kept in
 * memory, so creating or activating an owner account never signs the device in as a
 * customer. The owner app receives the access token explicitly after activation.
 */
object OwnerSupabaseAuth {
    private class MemorySessionManager : SessionManager {
        @Volatile
        private var session: UserSession? = null

        override suspend fun saveSession(session: UserSession) {
            this.session = session
        }

        override suspend fun loadSession(): UserSession? = session

        override suspend fun deleteSession() {
            session = null
        }
    }

    private val sessionStore = MemorySessionManager()

    private val client by lazy {
        createSupabaseClient(
            supabaseUrl = RoyalSupabaseAuth.PROJECT_URL,
            supabaseKey = RoyalSupabaseAuth.PUBLISHABLE_KEY
        ) {
            install(Auth) {
                scheme = "com.almalaki"
                host = "owner-auth-callback"
                flowType = FlowType.PKCE
                sessionManager = sessionStore
            }
        }
    }

    suspend fun register(email: String, password: String) {
        require(email.isNotBlank()) { "أدخل البريد الإلكتروني." }
        require(password.length >= 8) { "يجب أن تتكون كلمة المرور من 8 أحرف على الأقل." }

        client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signIn(email: String, password: String) {
        require(email.isNotBlank()) { "أدخل البريد الإلكتروني." }
        require(password.isNotBlank()) { "أدخل كلمة المرور." }

        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    fun currentEmail(): String? = client.auth.currentUserOrNull()?.email

    fun accessTokenOrNull(): String? = client.auth.currentSessionOrNull()?.accessToken

    suspend fun signOut() {
        client.auth.signOut()
    }
}
