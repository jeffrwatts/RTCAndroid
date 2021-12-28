package com.jeffrwatts.rtcandroid

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.AnyThread
import androidx.core.content.edit
import net.openid.appauth.*
import org.json.JSONException
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock

object AuthStateManager {
    private const val TAG = "AuthStateManager"
    private const val STORE_NAME = "AuthState"
    private const val KEY_STATE = "state"

    private lateinit var prefs: SharedPreferences
    private lateinit var prefsLock: ReentrantLock
    private lateinit var currentAuthState: AtomicReference<AuthState>

    // Called only from Application context.
    fun initialize (context: Context) {
        prefs = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)
        prefsLock = ReentrantLock()
        currentAuthState = AtomicReference(null)
    }

    @AnyThread
    fun getCurrent(): AuthState {
        if (currentAuthState.get() != null) {
            return currentAuthState.get()
        }
        val state = readState()
        return if (currentAuthState.compareAndSet(null, state)) {
            state
        }  else {
            currentAuthState.get()
        }
    }

    @AnyThread
    fun replace(state: AuthState): AuthState {
        writeState(state)
        currentAuthState.set(state)
        return state
    }

    @AnyThread
    fun updateAfterAuthorization(response: AuthorizationResponse?, ex: AuthorizationException?): AuthState {
        val current = getCurrent()
        current.update(response, ex)
        return replace(current)
    }

    @AnyThread
    fun updateAfterTokenResponse(response: TokenResponse?, ex: AuthorizationException?): AuthState {
        val current = getCurrent()
        current.update(response, ex)
        return replace(current)
    }

    private fun readState(): AuthState {
        prefsLock.lock()
        val currentState = prefs.getString(KEY_STATE, null)
        prefsLock.unlock()
        currentState?.let {
            return try {
                AuthState.jsonDeserialize(it)
            } catch (e: JSONException) {
                AuthState()
            }
        }
        return AuthState()
    }

    private fun writeState(authState: AuthState?) {
        prefsLock.lock()
        prefs.edit {
            if (authState != null)
                putString(KEY_STATE, authState.jsonSerializeString())
            else {
                remove(KEY_STATE)
            }
        }
        prefsLock.unlock()
    }
}