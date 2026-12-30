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

import android.app.Activity
import android.app.KeyguardManager
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.settings.R
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import java.util.concurrent.Executors

/**
 * Settings > Privacy > App lock: the App Lock password (separate from the screen lock) and the apps
 * that ask for it. Before a password is set the page only offers to set one; once set, the page
 * asks for it each time it opens, then shows the password rows, the relock delay and a switch per
 * app.
 * The apps are locked by AOSP's App Lock (PackageManager.setPackageAppLockEnabled, Settings being
 * the system uid).
 */
@SearchIndexable
class PcAppLockFragment : DashboardFragment() {
    private val worker = Executors.newSingleThreadExecutor()
    private var isVerified = false
    private var dialog: AppLockPasswordDialog? = null

    // A LineageOS for PCs page: no metrics category of its own.
    override fun getMetricsCategory(): Int = SettingsEnums.PAGE_UNKNOWN

    override fun getPreferenceScreenResId(): Int = R.xml.pc_app_lock_settings

    override fun getLogTag(): String = TAG

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        onClick(KEY_SET_PASSWORD) { askNewPassword(current = null) }
        onClick(KEY_CHANGE_PASSWORD) {
            askCurrentPasswordThen { current -> askNewPassword(current) }
        }
        onClick(KEY_REMOVE_PASSWORD) {
            askCurrentPasswordThen { current -> removePassword(current) }
        }
        findPreference<ListPreference>(KEY_RELOCK)?.setOnPreferenceChangeListener { _, value ->
            saveRelockDelay((value as String).toLong())
            false
        }
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    // Leaving the page (or the screen turning off) asks for the password again next time.
    override fun onStop() {
        super.onStop()
        isVerified = false
        dialog?.close()
        dialog = null
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // Without the screen lock confirmed, onStart asks for the app lock password again.
        if (requestCode != REQUEST_FORGOT || resultCode != Activity.RESULT_OK) return
        runOnWorker({ AppLockCredential.resetForgottenPassword() }) { refresh() }
    }

    // ---- State ---------------------------------------------------------------------------------

    private fun refresh() = runOnWorker({ AppLockCredential.hasPassword() }) { hasPassword ->
        when {
            hasPassword == null -> showUnavailable()
            !hasPassword -> showSetup()
            isVerified -> showManage()
            else -> askPasswordToEnter()
        }
    }

    private fun showSetup() {
        // The password may have been reset while the password dialog was open.
        dialog?.close()
        dialog = null
        setVisible(KEY_SET_PASSWORD, true)
        setManageVisible(false)
    }

    private fun showManage() {
        setVisible(KEY_SET_PASSWORD, false)
        setManageVisible(true)
        loadRelockDelay()
        loadApps()
    }

    private fun showUnavailable() {
        setVisible(KEY_SET_PASSWORD, false)
        setManageVisible(false)
        toast(getString(R.string.pc_app_lock_unavailable))
    }

    private fun setManageVisible(isVisible: Boolean) {
        for (key in MANAGE_KEYS) setVisible(key, isVisible)
    }

    // ---- Password ------------------------------------------------------------------------------

    private fun askPasswordToEnter() {
        setVisible(KEY_SET_PASSWORD, false)
        setManageVisible(false)
        if (dialog != null) return
        val prompt = AppLockPasswordDialog(requireContext(), R.string.pc_app_lock_enter_password,
            isNewPassword = false,
            onSubmit = { prompt, password ->
                submitPassword(prompt, { AppLockCredential.checkPassword(password) }, password) {
                    isVerified = true
                    showManage()
                }
            },
            onCancel = { dialog = null; activity?.finish() })
        if (isScreenLockSet()) {
            prompt.setNeutralButton(R.string.pc_app_lock_forgot) {
                dialog = null
                confirmScreenLockToReset()
            }
        }
        show(prompt)
    }

    private fun askCurrentPasswordThen(next: (ByteArray) -> Unit) {
        show(AppLockPasswordDialog(requireContext(), R.string.pc_app_lock_enter_current_password,
            isNewPassword = false,
            onSubmit = { prompt, password ->
                // Checked here so a typo shows in this dialog; the service checks it again.
                val copy = password.copyOf()
                submitPassword(prompt, { AppLockCredential.checkPassword(password) }, password,
                    onRefused = { copy.fill(0) }) { next(copy) }
            },
            onCancel = { dialog = null }))
    }

    private fun askNewPassword(current: ByteArray?) {
        show(AppLockPasswordDialog(requireContext(), R.string.pc_app_lock_new_password_title,
            isNewPassword = true,
            onSubmit = { prompt, password ->
                val call = { AppLockCredential.setPassword(current, password) }
                submitPassword(prompt, call, password) {
                    current?.fill(0)
                    isVerified = true
                    refresh()
                }
            },
            onCancel = { current?.fill(0); dialog = null }))
    }

    /** Unlocks every app first, so removing the password always means "app lock off". */
    private fun removePassword(current: ByteArray) {
        val pm = requireContext().applicationContext.packageManager
        runOnWorker({
            unlockAllApps(pm)
            AppLockCredential.removePassword(current).also { current.fill(0) }
        }) { result ->
            val refusal = AppLockCredential.describeResult(requireContext(), result)
            if (refusal != null) toast(refusal)
            isVerified = false
            refresh()
        }
    }

    private fun confirmScreenLockToReset() {
        val keyguard = requireContext().getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            getString(R.string.pc_app_lock_forgot_title),
            getString(R.string.pc_app_lock_forgot_message)) ?: return
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_FORGOT)
    }

    private fun isScreenLockSet(): Boolean =
        requireContext().getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    /**
     * Runs a password call off the main thread, then closes the dialog and calls [onAccepted], or
     * shows why it was refused in the dialog and calls [onRefused]. The password is zeroed after.
     */
    private fun submitPassword(
        prompt: AppLockPasswordDialog,
        call: () -> Long?,
        password: ByteArray,
        onRefused: () -> Unit = {},
        onAccepted: () -> Unit,
    ) = runOnWorker({ call().also { password.fill(0) } }) { result ->
        val refusal = AppLockCredential.describeResult(requireContext(), result)
        if (refusal != null) {
            onRefused()
            prompt.showError(refusal)
            return@runOnWorker
        }
        prompt.close()
        if (dialog === prompt) dialog = null
        onAccepted()
    }

    private fun show(prompt: AppLockPasswordDialog) {
        dialog?.close()
        dialog = prompt
        prompt.show()
    }

    // ---- Relock delay --------------------------------------------------------------------------

    private fun loadRelockDelay() =
        runOnWorker({ AppLockCredential.getRelockDelayMs() }) { delay ->
            val value = delay ?: return@runOnWorker
            findPreference<ListPreference>(KEY_RELOCK)?.value = value.toString()
        }

    private fun saveRelockDelay(delayMs: Long) =
        runOnWorker({ AppLockCredential.setRelockDelayMs(delayMs) }) { saved ->
            if (saved == null) return@runOnWorker toast(getString(R.string.pc_app_lock_unavailable))
            findPreference<ListPreference>(KEY_RELOCK)?.value = delayMs.toString()
        }

    // ---- Apps ----------------------------------------------------------------------------------

    private class LockableApp(
        val packageName: String,
        val label: CharSequence,
        val icon: Drawable,
        val isLocked: Boolean,
    )

    private fun loadApps() {
        val context = requireContext().applicationContext
        runOnWorker({ findLockableApps(context) }) { apps -> drawApps(apps ?: emptyList()) }
    }

    /**
     * An app already locked stays listed even when it is one of [findUnsafePackages], so the lock can
     * still be turned off.
     */
    private fun findLockableApps(context: Context): List<LockableApp> {
        val pm = context.packageManager
        val unsafe = findUnsafePackages(context)
        return pm.getInstalledApplications(APP_LOCK_INFO)
            .filter { it.isAppLockSupported && (it.isAppLockEnabled || it.packageName !in unsafe) }
            .map { info ->
                LockableApp(info.packageName, info.loadLabel(pm), info.loadIcon(pm),
                    info.isAppLockEnabled)
            }
            .sortedBy { it.label.toString().lowercase() }
    }

    /**
     * Apps whose lock would get in the way of unlocking: every keyboard (the password is typed with
     * one), every home app, SystemUI, PcLogin and Settings itself.
     */
    private fun findUnsafePackages(context: Context): Set<String> {
        val keyboards = context.getSystemService(InputMethodManager::class.java)
            ?.inputMethodList.orEmpty()
            .map { it.packageName }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = context.packageManager
            .queryIntentActivities(home, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.packageName }
        return (keyboards + launchers + ALWAYS_UNSAFE + context.packageName).toSet()
    }

    private fun drawApps(apps: List<LockableApp>) {
        val category = findPreference<PreferenceCategory>(KEY_APPS) ?: return
        val context = category.context
        category.removeAll()
        if (apps.isEmpty()) {
            category.addPreference(Preference(context).apply {
                summary = getString(R.string.pc_app_lock_no_apps)
                isSelectable = false
            })
            return
        }
        for (app in apps) {
            category.addPreference(SwitchPreferenceCompat(context).apply {
                key = APP_KEY_PREFIX + app.packageName
                title = app.label
                icon = app.icon
                isPersistent = false
                isChecked = app.isLocked
                setOnPreferenceChangeListener { preference, value ->
                    setAppLocked(preference as SwitchPreferenceCompat, app.packageName,
                        value as Boolean)
                    false
                }
            })
        }
    }

    // The switch moves only once PackageManager reports the new state.
    private fun setAppLocked(preference: SwitchPreferenceCompat, packageName: String,
            isLocked: Boolean) {
        val pm = requireContext().applicationContext.packageManager
        runOnWorker({
            pm.setPackageAppLockEnabled(packageName, isLocked)
            isAppLocked(pm, packageName)
        }) { locked -> preference.isChecked = locked ?: return@runOnWorker }
    }

    private fun unlockAllApps(pm: PackageManager) {
        pm.getInstalledApplications(APP_LOCK_INFO)
            .filter { it.isAppLockEnabled }
            .forEach { pm.setPackageAppLockEnabled(it.packageName, false) }
    }

    private fun isAppLocked(pm: PackageManager, packageName: String): Boolean? = try {
        pm.getApplicationInfo(packageName, APP_LOCK_INFO).isAppLockEnabled
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    // ---- Helpers -------------------------------------------------------------------------------

    private fun onClick(key: String, action: () -> Unit) {
        findPreference<Preference>(key)?.setOnPreferenceClickListener {
            action()
            true
        }
    }

    private fun setVisible(key: String, isVisible: Boolean) {
        findPreference<Preference>(key)?.isVisible = isVisible
    }

    private fun toast(text: CharSequence) {
        Toast.makeText(context ?: return, text, Toast.LENGTH_SHORT).show()
    }

    /**
     * Runs [call] on the worker thread and [then] on the main thread, if the page still exists;
     * [then] gets null when [call] failed.
     */
    private fun <T> runOnWorker(call: () -> T, then: (T?) -> Unit) {
        if (worker.isShutdown) return
        worker.execute {
            val result = try {
                call()
            } catch (e: RuntimeException) {
                Log.w(TAG, "App lock call failed", e)
                null
            }
            activity?.runOnUiThread {
                if (isAdded) then(result)
            }
        }
    }

    companion object {
        private const val TAG = "PcAppLockFragment"
        private const val REQUEST_FORGOT = 1
        private const val KEY_SET_PASSWORD = "pc_app_lock_set_password"
        private const val KEY_CHANGE_PASSWORD = "pc_app_lock_change_password"
        private const val KEY_REMOVE_PASSWORD = "pc_app_lock_remove_password"
        private const val KEY_RELOCK = "pc_app_lock_relock"
        private const val KEY_APPS = "pc_app_lock_apps"
        private const val APP_KEY_PREFIX = "pc_app_lock_app:"
        private val MANAGE_KEYS =
            listOf(KEY_CHANGE_PASSWORD, KEY_REMOVE_PASSWORD, KEY_RELOCK, KEY_APPS)
        private val ALWAYS_UNSAFE = listOf("com.android.systemui", "org.lineageos.pclogin")
        private val APP_LOCK_INFO =
            PackageManager.ApplicationInfoFlags.of(PackageManager.GET_APP_LOCK_INFO)

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER: BaseSearchIndexProvider =
            object : BaseSearchIndexProvider(R.xml.pc_app_lock_settings) {
                override fun isPageSearchEnabled(context: Context): Boolean =
                    AppLockCredential.isAvailable()
            }
    }
}
