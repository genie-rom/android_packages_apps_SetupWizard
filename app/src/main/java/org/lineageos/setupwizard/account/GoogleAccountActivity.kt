/*
 * SPDX-FileCopyrightText: The Genie Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.account

import android.accounts.AccountManager
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.result.ActivityResult
import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP
import org.lineageos.setupwizard.base.SubBaseActivity

/**
 * Genie: Google sign-in as one page of this wizard.
 *
 * Google's own setup wizard is not installed (Android.bp overrides it), so this
 * wizard runs the whole flow and opens Play services' sign-in screens here. The
 * page skips itself when Play services is missing (a build without Google apps)
 * or a Google account already exists. Backing out of sign-in skips it too, since
 * signing in is optional; Back from the next page steps back past this one
 * rather than reopening sign-in.
 */
class GoogleAccountActivity : SubBaseActivity() {

    override fun onStartSubactivity() {
        val accountManager = AccountManager.get(this)
        val hasAuthenticator =
            accountManager.authenticatorTypes.any { it.type == GOOGLE_ACCOUNT_TYPE }
        if (!hasAuthenticator || accountManager.getAccountsByType(GOOGLE_ACCOUNT_TYPE).isNotEmpty()) {
            finishAction(RESULT_SKIP)
            return
        }

        val options =
            Bundle().apply {
                putBoolean(KEY_FIRST_RUN, true)
                putBoolean(KEY_ALLOW_SKIP, true)
            }
        // With no activity passed, AccountManager returns Play services' sign-in
        // intent instead of starting it, so it runs as this page's subactivity.
        accountManager.addAccount(
            GOOGLE_ACCOUNT_TYPE,
            null,
            null,
            options,
            null,
            { future ->
                if (isFinishing || isDestroyed) return@addAccount
                val signIn =
                    runCatching {
                            future.result.getParcelable(AccountManager.KEY_INTENT, Intent::class.java)
                        }
                        .onFailure { Log.w(TAG, "addAccount failed", it) }
                        .getOrNull()
                if (signIn == null) finishAction(RESULT_SKIP) else startSubactivity(signIn)
            },
            null,
        )
    }

    override fun onSubactivityResult(activityResult: ActivityResult) {
        if (activityResult.resultCode == RESULT_CANCELED) {
            nextAction(RESULT_SKIP)
        } else {
            super.onSubactivityResult(activityResult)
        }
    }

    override fun onNextIntentResult(activityResult: ActivityResult) {
        if (activityResult.resultCode == RESULT_CANCELED) {
            finishAction(RESULT_CANCELED, Intent().putExtra("onBackPressed", true))
        } else {
            super.onNextIntentResult(activityResult)
        }
    }

    companion object {
        private const val TAG = "GoogleAccountActivity"
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"

        // Options Play services' sign-in reads when started from a setup wizard.
        private const val KEY_FIRST_RUN = "firstRun"
        private const val KEY_ALLOW_SKIP = "allowSkip"
    }
}
