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

class AuthStateManager(private val context: Context) {
    private val TAG = AuthStateManager::class.java

    companion object {
        private val STORE_NAME = "AuthState"
        private val KEY_STATE = "state"
    }

    private val INSTANCE = AtomicReference(WeakReference<AuthStateManager?>(null))
    private var prefs: SharedPreferences = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)
    private var prefsLock: ReentrantLock = ReentrantLock()
    private var currentAuthState: AtomicReference<AuthState> = AtomicReference(null)


    fun getInstance (context: Context): AuthStateManager {
        var instance = INSTANCE.get().get()
        if (instance == null) {
            instance = AuthStateManager(context)
            INSTANCE.set(WeakReference(instance))
        }
        return instance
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