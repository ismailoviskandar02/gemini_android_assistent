package com.example.aiassistant.data.gmail

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.example.aiassistant.config.AppConfig
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Обёртка над Google Sign-In для получения read-only доступа к Gmail без
 * тяжёлого google-api-client (см. GmailApiService/GmailClient — прямой REST).
 *
 * Поток авторизации:
 * 1. [signInIntent] — Activity показывает системный выбор Google-аккаунта.
 * 2. Результат приходит в Activity Result API, передаётся в [handleSignInResult].
 * 3. Для каждого вызова Gmail API — [getFreshAccessToken] получает короткоживущий
 *    OAuth-токен через GoogleAuthUtil.getToken (блокирующий сетевой вызов —
 *    обязательно на Dispatchers.IO).
 *
 * ВАЖНО (ручная настройка вне кода): чтобы это заработало, в Google Cloud Console
 * нужен OAuth-клиент типа "Android" с applicationId проекта (com.example.aiassistant)
 * и SHA-1 отпечатком подписи сборки, плюс включённый Gmail API и настроенный
 * OAuth consent screen со scope gmail.readonly. Это тот же принцип "bring your own
 * credentials", что и с Gemini API-ключом — см. README.md, раздел про настройку Gmail.
 */
class GmailAuthManager(private val context: Context) {

    private val signInOptions: GoogleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestScopes(Scope(AppConfig.GMAIL_READONLY_SCOPE))
        .build()

    private val signInClient: GoogleSignInClient = GoogleSignIn.getClient(context, signInOptions)

    fun signInIntent(): Intent = signInClient.signInIntent

    fun getSignedInAccount(): GoogleSignInAccount? =
        GoogleSignIn.getLastSignedInAccount(context)?.takeIf { account ->
            GoogleSignIn.hasPermissions(account, Scope(AppConfig.GMAIL_READONLY_SCOPE))
        }

    fun isConnected(): Boolean = getSignedInAccount() != null

    /**
     * Обрабатывает Intent, полученный из ActivityResult после [signInIntent].
     * Возвращает Result.success, если аккаунт подключён и выданы нужные scope'ы,
     * иначе — Result.failure с человекочитаемым сообщением (для показа в Settings UI).
     */
    fun handleSignInResult(data: Intent?): Result<GoogleSignInAccount> {
        return try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                .getResult(ApiException::class.java)
            if (GoogleSignIn.hasPermissions(account, Scope(AppConfig.GMAIL_READONLY_SCOPE))) {
                Result.success(account)
            } else {
                Result.failure(IllegalStateException("Аккаунт выбран, но доступ к Gmail не выдан. Попробуйте снова и разрешите доступ."))
            }
        } catch (e: ApiException) {
            Result.failure(IllegalStateException("Не удалось подключить Google-аккаунт (код ${e.statusCode})."))
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        signInClient.signOut()
    }

    /**
     * Получает свежий короткоживущий access-токен для вызова Gmail REST API.
     * Возвращает null, если пользователь не подключил Gmail или отозвал доступ.
     */
    suspend fun getFreshAccessToken(): String? = withContext(Dispatchers.IO) {
        val account = getSignedInAccount()?.account ?: return@withContext null
        try {
            fetchToken(account)
        } catch (e: Exception) {
            // GoogleAuthUtil бросает UserRecoverableAuthException/IOException/GoogleAuthException —
            // на MVP трактуем любую ошибку получения токена как "нужно переподключить Gmail".
            null
        }
    }

    private fun fetchToken(account: Account): String =
        GoogleAuthUtil.getToken(context, account, "oauth2:${AppConfig.GMAIL_READONLY_SCOPE}")
}
