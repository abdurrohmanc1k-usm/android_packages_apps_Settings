/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.privacy.applock

import android.content.Context
import android.os.RemoteException
import android.os.ServiceManager
import android.os.UserHandle
import android.util.Log
import com.android.internal.app.IAppLockCredentialService
import com.android.settings.R

/**
 * The App Lock password, kept by system_server's app_lock_credential service (frameworks/base
 * AppLockCredentialService). Every call blocks (the password check is a slow hash on purpose), so
 * call them off the main thread. A call that cannot reach the service returns null.
 */
object AppLockCredential {
    private const val TAG = "AppLockCredential"
    private const val SERVICE_NAME = "app_lock_credential"

    const val RESULT_OK = IAppLockCredentialService.RESULT_OK
    const val RESULT_WRONG = IAppLockCredentialService.RESULT_WRONG
    const val RESULT_TOO_SHORT = IAppLockCredentialService.RESULT_TOO_SHORT
    const val MIN_PASSWORD_LENGTH = IAppLockCredentialService.MIN_PASSWORD_LENGTH

    private val userId: Int
        get() = UserHandle.myUserId()

    private val service: IAppLockCredentialService?
        get() = IAppLockCredentialService.Stub.asInterface(ServiceManager.getService(SERVICE_NAME))

    /** App Lock is built in (its flags) and the password service runs. */
    fun isAvailable(): Boolean =
        android.security.Flags.appLockApis() && android.security.Flags.appLockCore() &&
            service != null

    fun hasPassword(): Boolean? = call { it.hasPassword(userId) }

    fun checkPassword(password: ByteArray): Long? = call { it.checkPassword(userId, password) }

    fun setPassword(current: ByteArray?, new: ByteArray): Long? =
        call { it.setPassword(userId, current, new) }

    fun removePassword(current: ByteArray): Long? = call { it.removePassword(userId, current) }

    fun resetForgottenPassword(): Unit? = call { it.resetForgottenPassword(userId) }

    fun getRelockDelayMs(): Long? = call { it.getRelockDelayMs(userId) }

    fun setRelockDelayMs(delayMs: Long): Unit? = call { it.setRelockDelayMs(userId, delayMs) }

    /** What a check result means for the person, null when the password was right. */
    fun describeResult(context: Context, result: Long?): CharSequence? = when {
        result == null -> context.getString(R.string.pc_app_lock_unavailable)
        result == RESULT_OK -> null
        result == RESULT_TOO_SHORT -> context.getString(R.string.pc_app_lock_password_too_short)
        result > 0 -> {
            val seconds = ((result + 999) / 1000).toInt()
            context.resources.getQuantityString(
                R.plurals.pc_app_lock_password_wait, seconds, seconds)
        }
        else -> context.getString(R.string.pc_app_lock_password_wrong)
    }

    private fun <T> call(block: (IAppLockCredentialService) -> T): T? {
        val service = service ?: return null
        return try {
            block(service)
        } catch (e: RemoteException) {
            Log.w(TAG, "App Lock password service failed", e)
            null
        }
    }
}
