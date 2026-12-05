package com.fairuniversal.offlineotp.Activities

import com.heinrichreimersoftware.materialintro.R as IntroResources
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.app.KeyguardManager
import android.net.Uri
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.SparseArray
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.AdapterView
import android.widget.Button
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView

import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.viewpager.widget.ViewPager

import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.heinrichreimersoftware.materialintro.app.IntroActivity
import com.heinrichreimersoftware.materialintro.app.SlideFragment
import com.heinrichreimersoftware.materialintro.slide.FragmentSlide
import com.heinrichreimersoftware.materialintro.slide.SimpleSlide

import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.AndroidSharedSetupStrings
import com.fairuniversal.offlineotp.ui.AndroidBackupDialogStrings
import com.fairuniversal.offlineotp.Tasks.FinishIntroTask
import com.fairuniversal.offlineotp.Tasks.FirstRunBackupRestoreTask
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Utilities.ConfirmedPasswordTransformationHelper
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EditorActionHelper
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.UIHelper
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.SetupCredentialsComposeView
import com.fairuniversal.offlineotp.ui.host.SetupCompletionComposeView
import com.fairuniversal.offlineotp.ui.host.SetupChoiceComposeView
import com.fairuniversal.offlineotp.ui.host.EncryptedRestorePasswordComposeView

import java.util.Arrays
import java.util.Locale

/** First-run wizard for configuring encryption, authentication, and Android backup settings. */
open class IntroScreenActivity : IntroActivity() {
    private var encryptionFragment: EncryptionFragment? = null
    private var authenticationFragment: AuthenticationFragment? = null
    private var androidSyncFragment: AndroidSyncFragment? = null
    private var introFinishedFragment: IntroFinishedFragment? = null

    private var sharedShell: com.fairuniversal.offlineotp.ui.host.SetupShellComposeView? = null
    private var setupFinished = false
    private var encryptionKey: ByteArray? = null
    private var setupGeneration: Long = VaultSession.generation()
    private var authSlideIndex = 2
    private var firstRunRestoreTask: FirstRunBackupRestoreTask? = null
    private var firstRunPasswordDialog: EncryptedRestorePasswordComposeView? = null

    private val saveSettingsCallback = IntroFinishedFragment.SaveSettingsCallback { success, key ->
        setupFinished = success
        encryptionKey?.let { Arrays.fill(it, 0) }
        encryptionKey = key?.copyOf()
        publishSetupNavigation()
    }

    private fun publishSetupNavigation(position: Int = currentSlidePosition) {
        val busy = firstRunRestoreTask != null || firstRunPasswordDialog != null ||
            introFinishedFragment?.navigationBusy() == true
        sharedShell?.render(position, busy, setupFinished)
    }

    private companion object {
        const val REQUEST_FIRST_RUN_BACKUP = 6419
        /** Saved-state key for the setup outcome; never carries key material. */
        const val STATE_SETUP_FINISHED = "intro_setup_finished"
        const val STATE_SETUP_GENERATION = "intro_setup_generation"
        const val STATE_ENCRYPTION_SELECTION = "intro_encryption_selection"
        const val STATE_AUTH_ENCRYPTION_TYPE = "intro_auth_encryption_type"
        const val STATE_AUTH_METHOD_SELECTION = "intro_auth_method_selection"
        const val STATE_AUTH_SLIDE_POS = "intro_auth_slide_pos"
    }

    internal fun createInitialVaultFromSetup(entries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null) {
        adoptDisplayedFragments()
        val finished = introFinishedFragment ?: return
        val encryption = encryptionFragment ?: return
        val authentication = authenticationFragment ?: return
        val sync = androidSyncFragment ?: return
        finished.saveSettings(encryption.getEncryptionType(), authentication.getAuthMethod(),
            authentication.getPassword(), sync.getSyncEnabled(), entries)
        authentication.clearCredentialInputs()
    }

    internal fun chooseFirstRunBackup() {
        if (firstRunRestoreTask != null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            setType("application/octet-stream")
        }
        introFinishedFragment?.showRestoreProgress()
        try { startActivityForResult(intent, REQUEST_FIRST_RUN_BACKUP) }
        catch (_: Exception) { introFinishedFragment?.showRestoreError("The backup picker could not be opened.") }
    }

    @Deprecated("The setup wizard still uses the Android document picker contract")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_FIRST_RUN_BACKUP) return
        if (resultCode != RESULT_OK || data?.data == null) {
            introFinishedFragment?.showRestoreError(getString(R.string.intro_restore_cancelled_choose))
            return
        }
        promptFirstRunBackupPassword(data.data!!)
    }

    private fun promptFirstRunBackupPassword(uri: Uri) {
        firstRunPasswordDialog?.dismiss()
        lateinit var view: EncryptedRestorePasswordComposeView
        view = EncryptedRestorePasswordComposeView(
            activity = this,
            decodeDescription = getString(R.string.compose_backup_intro_password_hint),
            strings = AndroidBackupDialogStrings.of(this),
            onDecode = { password ->
                if (firstRunPasswordDialog === view && !isFinishing() && VaultSession.isCurrent(setupGeneration)) {
                    firstRunPasswordDialog = null
                    view.dismiss()
                    readFirstRunBackup(uri, password)
                }
            },
            onDecodeSelected = { password, format, variant ->
                if (firstRunPasswordDialog === view && !isFinishing() && VaultSession.isCurrent(setupGeneration)) {
                    firstRunPasswordDialog = null; view.dismiss()
                    readFirstRunBackup(uri, password, format, variant)
                }
            },
            onDismiss = {
                if (firstRunPasswordDialog === view) {
                    firstRunPasswordDialog = null
                    introFinishedFragment?.showRestoreError(getString(R.string.intro_restore_cancelled_unchanged))
                }
                view.dismiss()
            }
        )
        firstRunPasswordDialog = view
        view.show()
    }

    private fun readFirstRunBackup(uri: Uri, backupPassword: String, format: String? = null, variant: String = "encrypted") {
        val task = FirstRunBackupRestoreTask(this, uri, backupPassword, format, variant)
        firstRunRestoreTask = task
        introFinishedFragment?.showRestoreProgress()
        task.setOutcomeCallback { outcome ->
            if (firstRunRestoreTask !== task) {
                task.disposeOutcome(outcome)
                return@setOutcomeCallback
            }
            firstRunRestoreTask = null
            if (outcome is TaskOutcome.Value) {
                val entries = outcome.value.entries
                outcome.value.entries = null // Transfer ownership to setup; disposal must not wipe it.
                if (entries == null) introFinishedFragment?.showRestoreError("The backup password was incorrect or the backup could not be read.")
                else createInitialVaultFromSetup(entries)
                task.disposeOutcome(outcome)
            } else {
                task.disposeOutcome(outcome)
                introFinishedFragment?.showRestoreError("The backup could not be restored. No vault was created.")
            }
        }
        task.execute()
    }

    public override fun onResume() {
        super.onResume()
        Tools.applyScreenshotPolicy(getWindow(), Settings(this).getScreenshotsEnabled())
    }

    public override fun onPause() {
        // Same app switcher rule as BaseActivity: shown unless the user hid the preview.
        val settings = Settings(this)
        Tools.applyAppSwitcherPolicy(getWindow(),
            settings.getScreenshotsEnabled(), settings.getHideInAppSwitcher())
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.fairuniversal.offlineotp.Utilities.ActivityContentInsets.install(this)

        // The wizard does not extend BaseActivity, so the screenshot policy has to be applied here.
        Tools.applyScreenshotPolicy(getWindow(), Settings(this).getScreenshotsEnabled())

        // The wizard is not portrait-locked any more, so it can be recreated at any slide.
        // A completed setup must stay completed: the settings and vault are already committed.
        setupFinished = savedInstanceState?.getBoolean(STATE_SETUP_FINISHED, false) == true
        if (savedInstanceState != null) {
            setupGeneration = savedInstanceState.getLong(STATE_SETUP_GENERATION, setupGeneration)
        }

        // SlideAdapter.instantiateItem returns an already-added fragment without attaching it to
        // the new pager, so a restored fragment passed in here never gets its view back. Fresh
        // instances let the adapter find the restored fragment by tag, attach it, and swap it
        // onto the slide. adoptDisplayedFragment then points the activity fields at that instance.
        val encryption = EncryptionFragment()
        val authentication = AuthenticationFragment()
        val sync = AndroidSyncFragment(encryption)
        val finished = IntroFinishedFragment(this, saveSettingsCallback)

        encryptionFragment = encryption
        authenticationFragment = authentication
        androidSyncFragment = sync
        introFinishedFragment = finished

        encryption.setEncryptionChangedCallback(EncryptionFragment.EncryptionChangedCallback { newEncryptionType ->
            authenticationFragment?.updateEncryptionType(newEncryptionType)
        })

        getSupportFragmentManager().registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
                adoptDisplayedFragment(f)
            }
        }, false)

        setButtonBackFunction(BUTTON_BACK_FUNCTION_BACK)

        addSlide(FragmentSlide.Builder()
            .background(R.color.forest_surface)
            .backgroundDark(R.color.colorPrimaryDark)
            .fragment(WelcomeFragment())
            .build()
        )

        addSlide(FragmentSlide.Builder()
            .background(R.color.forest_surface)
            .backgroundDark(R.color.colorPrimaryDark)
            .fragment(encryption)
            .build()
        )

        authSlideIndex = getSlides().size
        authentication.setSlidePos(authSlideIndex)

        addSlide(FragmentSlide.Builder()
            .background(R.color.forest_surface)
            .backgroundDark(R.color.colorPrimaryDark)
            .fragment(authentication)
            .build()
        )

        addSlide(FragmentSlide.Builder()
            .background(R.color.forest_surface)
            .backgroundDark(R.color.colorPrimaryDark)
            .fragment(sync)
            .build()
        )

        addSlide(FragmentSlide.Builder()
            .background(R.color.forest_surface)
            .backgroundDark(R.color.colorPrimaryDark)
            .fragment(finished)
            .build()
        )

        addOnNavigationBlockedListener { position, _ ->
            if (position == 2)
                authenticationFragment?.flashWarning()
        }

        // A recreation after setup completed re-binds the slides with empty inputs; the
        // successful state is restored instead of running the setup task a second time.
        if (setupFinished)
            finished.restoreCompletedSetup()

        addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageSelected(position: Int) {
                // The pager may have swapped in the restored fragments by now. Read those, not the
                // fresh instances this method created.
                adoptDisplayedFragments()
                publishSetupNavigation(position)
                // The final slide now presents an explicit choice: create an empty vault or restore
                // an encrypted backup. Do not provision an empty vault merely by swiping onto it.
            }

            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}

            override fun onPageScrollStateChanged(state: Int) {}
        })

        // Retain the pager only for fragment restoration and the established setup result contract.
        // The library's native buttons, indicator and welcome layout are not visible UI anymore.
        val pager = requireNotNull(findViewById<ViewPager>(IntroResources.id.mi_pager))
        (pager.parent as? ViewGroup)?.removeView(pager)
        val shell = com.fairuniversal.offlineotp.ui.host.SetupShellComposeView(this, pager, getCount(),
            getString(R.string.button_back), getString(R.string.button_next),
            setup = AndroidSharedSetupStrings.of(this)) { direction ->
            adoptDisplayedFragments()
            if (firstRunRestoreTask != null || firstRunPasswordDialog != null || introFinishedFragment?.navigationBusy() == true) return@SetupShellComposeView
            if (direction > 0) {
                if (currentSlidePosition < getCount() - 1 || setupFinished) goToSlide(currentSlidePosition + 1)
            } else if (currentSlidePosition > 0) goToSlide(currentSlidePosition - 1)
        }
        sharedShell = shell
        publishSetupNavigation()
        setContentView(shell)
        getWindow().decorView.post { adoptDisplayedFragments() }
    }

    /** Points the activity fields at the fragments the pager is actually showing. */
    private fun adoptDisplayedFragments() {
        for (slide in getSlides()) {
            slide.fragment?.let { adoptDisplayedFragment(it) }
        }
    }

    private fun adoptDisplayedFragment(fragment: Fragment) {
        when (fragment) {
            is EncryptionFragment -> {
                encryptionFragment = fragment
                fragment.setEncryptionChangedCallback(EncryptionFragment.EncryptionChangedCallback { newEncryptionType ->
                    authenticationFragment?.updateEncryptionType(newEncryptionType)
                })
            }
            is AuthenticationFragment -> {
                authenticationFragment = fragment
                fragment.setSlidePos(authSlideIndex)
            }
            is AndroidSyncFragment -> {
                androidSyncFragment = fragment
                encryptionFragment?.let { fragment.attachEncryptionFragment(it) }
            }
            is IntroFinishedFragment -> {
                introFinishedFragment = fragment
                fragment.attachHost(this, saveSettingsCallback)
                if (setupFinished) fragment.restoreCompletedSetup()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Only the outcome is saved: the derived key never enters a Bundle.
        outState.putBoolean(STATE_SETUP_FINISHED, setupFinished)
        outState.putLong(STATE_SETUP_GENERATION, setupGeneration)
    }

    override fun onDestroy() {
        authenticationFragment?.clearCredentialInputs()
        sharedShell?.close(); sharedShell = null
        firstRunPasswordDialog?.dismiss()
        firstRunPasswordDialog = null
        firstRunRestoreTask?.let { it.setOutcomeCallback(null); it.cancel() }
        firstRunRestoreTask = null
        encryptionKey?.let { Arrays.fill(it, 0) }
        encryptionKey = null
        super.onDestroy()
    }

    /** Returns the setup result to MainActivity and hands any derived key to [VaultSession]. */
    override fun onSendActivityResult(result: Int): Intent {
        val data = Intent()
        data.putExtra(Constants.EXTRA_INTRO_FINISHED, setupFinished)
        val key = encryptionKey
        if (key != null) {
            VaultSession.offerDerivedKey(key, setupGeneration)
            Arrays.fill(key, 0)
            encryptionKey = null
        }

        return data
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Prevent leaving the intro screen before initial setup completes.
    }

    /** Welcome copy uses the same common step body as the rest of setup. */
    open class WelcomeFragment : SlideFragment() {
        private var shared: SetupChoiceComposeView? = null
        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
            return SetupChoiceComposeView(requireNotNull(getContext())) { }.also {
                shared = it
                it.render(getString(R.string.intro_slide1_title), getString(R.string.intro_slide1_desc), emptyList(), -1, "")
            }
        }
        override fun onDestroyView() { shared?.close(); shared = null; super.onDestroyView() }
    }

    /** New vaults require password recovery; local quick unlock is configured afterward. */
    open class EncryptionFragment : SlideFragment() {
        private var encryptionChangedCallback: EncryptionChangedCallback? = null
        private var sharedStep: SetupChoiceComposeView? = null

        private fun renderSharedStep() {
            val labels = getResources().getStringArray(R.array.settings_entries_encryption).toList()
            if (labels.size != getResources().getStringArray(R.array.settings_values_encryption).size) return
            val passwordIndex = selectionMapping.indexOfValue(Constants.EncryptionType.PASSWORD)
            if (passwordIndex !in labels.indices) return
            sharedStep?.render(getString(R.string.settings_title_encryption),
                "A recovery password is required so a copied vault can be opened independently. Biometrics and security keys can be added for local quick unlock after setup.",
                listOf(labels[passwordIndex]), 0, getString(R.string.intro_slide2_desc_password))
        }

        override fun onDestroyView() {
            sharedStep?.close(); sharedStep = null
            selection = null; desc = null
            super.onDestroyView()
        }

        private var selection: Spinner? = null
        private var desc: TextView? = null
        private var selectedType: Constants.EncryptionType = Constants.EncryptionType.PASSWORD

        private var selectionMapping: SparseArray<Constants.EncryptionType> = SparseArray()

        fun setEncryptionChangedCallback(cb: EncryptionChangedCallback?) {
            encryptionChangedCallback = cb
        }

        private fun generateSelectionMapping() {
            val encValues = getResources().getStringArray(R.array.settings_values_encryption)

            selectionMapping = SparseArray()
            for (i in encValues.indices)
                selectionMapping.put(i, Constants.EncryptionType.valueOf(encValues[i].uppercase(Locale.ROOT)))
        }

        fun getEncryptionType(): Constants.EncryptionType {
            return Constants.EncryptionType.PASSWORD
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putString(STATE_ENCRYPTION_SELECTION, getEncryptionType().name)
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
                                  savedInstanceState: Bundle?): View {
            val root = inflater.inflate(R.layout.component_intro_encryption, container, false)
            savedInstanceState?.getString(STATE_ENCRYPTION_SELECTION)?.let { savedName ->
                selectedType = try {
                    Constants.EncryptionType.valueOf(savedName)
                } catch (_: IllegalArgumentException) {
                    Constants.EncryptionType.PASSWORD
                }
            }

            selectedType = Constants.EncryptionType.PASSWORD
            val spinner = requireNotNull(root.findViewById<Spinner>(R.id.introEncryptionSelection))
            selection = spinner
            val description = requireNotNull(root.findViewById<TextView>(R.id.introEncryptionDesc))
            desc = description

            generateSelectionMapping()

            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, selectedView: View?, i: Int, selectedId: Long) {
                    val encryptionType = selectionMapping.get(i)

                    if (encryptionType == Constants.EncryptionType.PASSWORD)
                        description.setText(R.string.intro_slide2_desc_password)
                    else if (encryptionType == Constants.EncryptionType.KEYSTORE)
                        description.setText(R.string.intro_slide2_desc_keystore)

                    if (encryptionType != null) {
                        selectedType = encryptionType
                        encryptionChangedCallback?.onEncryptionChanged(encryptionType)
                        renderSharedStep()
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

            spinner.setSelection(selectionMapping.indexOfValue(selectedType))
            val content = requireNotNull(root.findViewById<ViewGroup>(R.id.introEncryptionContent))
            for (i in 0 until content.childCount) content.getChildAt(i).visibility = View.GONE
            val step = SetupChoiceComposeView(requireNotNull(getContext())) { index ->
                // The hidden native selection remains a compatibility/state engine only.
                if (sharedStep != null && index == 0) spinner.setSelection(selectionMapping.indexOfValue(Constants.EncryptionType.PASSWORD))
            }
            sharedStep = step
            content.addView(step, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            renderSharedStep()
            return root
        }

        /** Notifies the other slides when the encryption choice changes. */
        fun interface EncryptionChangedCallback {
            fun onEncryptionChanged(newEncryptionType: Constants.EncryptionType)
        }
    }

    /** Last slide: saves the collected settings and shows whether the setup succeeded. */
    open class IntroFinishedFragment : SlideFragment {
        private var hostContext: Context? = null
        private var callback: SaveSettingsCallback? = null

        constructor() : super()

        constructor(context: Context, callback: SaveSettingsCallback) : super() {
            this.hostContext = context
            this.callback = callback
        }

        internal fun attachHost(context: Context, callback: SaveSettingsCallback) {
            this.hostContext = context
            this.callback = callback
        }
        private var sharedCompletion: SetupCompletionComposeView? = null
        private fun publishCompletion() {
            sharedCompletion?.render(title?.text?.toString().orEmpty(), message?.text?.toString().orEmpty(),
                createVaultButton?.text?.toString().orEmpty(), restoreBackupButton?.text?.toString().orEmpty(),
                progress?.visibility == View.VISIBLE || activeTask != null, canGoForward || completedSetupRestored)
            (hostContext as? IntroScreenActivity)?.publishSetupNavigation()
        }
        private var title: TextView? = null
        private var message: TextView? = null
        private var progress: ProgressBar? = null
        private var createVaultButton: Button? = null
        private var restoreBackupButton: Button? = null

        private var canGoForward = false
        private var activeTask: FinishIntroTask? = null
        private var completedSetupRestored = false
        internal fun navigationBusy(): Boolean = activeTask != null || progress?.visibility == View.VISIBLE

        private companion object {
            const val STATE_SETUP_COMPLETED = "intro_finished_setup_completed"
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            // The pager shows the fragment it restored, which is not the instance the activity
            // created in onCreate. This instance has to remember the outcome itself.
            if (savedInstanceState?.getBoolean(STATE_SETUP_COMPLETED, false) == true) {
                completedSetupRestored = true
                canGoForward = true
            }
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putBoolean(STATE_SETUP_COMPLETED, canGoForward || completedSetupRestored)
        }

        /**
         * Re-shows a setup that already committed before this fragment was recreated. The
         * credentials are not re-entered and the setup task is not run again.
         */
        fun restoreCompletedSetup() {
            completedSetupRestored = true
            canGoForward = true
            applyCompletedSetup()
            if (getActivity() != null) updateNavigation()
        }

        private fun applyCompletedSetup() {
            title?.setText(R.string.intro_slide4_title)
            message?.setText(R.string.intro_slide4_desc)
            progress?.visibility = View.INVISIBLE
            createVaultButton?.visibility = View.GONE
            restoreBackupButton?.visibility = View.GONE
            publishCompletion()
        }

        fun showRestoreProgress() {
            title?.setText(R.string.intro_slide4_title_progress)
            message?.setText("Checking encrypted backup…")
            progress?.visibility = View.VISIBLE
            createVaultButton?.isEnabled = false
            restoreBackupButton?.isEnabled = false
            publishCompletion()
        }

        fun showRestoreError(text: String) {
            title?.setText(R.string.intro_slide4_title_failed)
            message?.setText(text)
            progress?.visibility = View.INVISIBLE
            createVaultButton?.isEnabled = true
            restoreBackupButton?.isEnabled = true
            publishCompletion()
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
                                  savedInstanceState: Bundle?): View {
            val root = inflater.inflate(R.layout.component_intro_finished, container, false)

            title = requireNotNull(root.findViewById<TextView>(R.id.introFinishedTitle))
            message = requireNotNull(root.findViewById<TextView>(R.id.introFinishedMessage))
            progress = requireNotNull(root.findViewById<ProgressBar>(R.id.introFinishedProgress))
            createVaultButton = requireNotNull(root.findViewById<Button>(R.id.introFinishedCreateVault))
            restoreBackupButton = requireNotNull(root.findViewById<Button>(R.id.introFinishedRestoreBackup))
            createVaultButton?.setOnClickListener { (getActivity() as? IntroScreenActivity)?.createInitialVaultFromSetup() }
            restoreBackupButton?.setOnClickListener { (getActivity() as? IntroScreenActivity)?.chooseFirstRunBackup() }

            val screen = SetupCompletionComposeView(requireNotNull(getContext()),
                onCreate = { createVaultButton?.performClick() }, onRestore = { restoreBackupButton?.performClick() })
            sharedCompletion = screen
            (root as ViewGroup).addView(screen, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            if (completedSetupRestored) applyCompletedSetup()
            publishCompletion()
            return root
        }

        internal fun saveSettings(encryptionType: Constants.EncryptionType, authMethod: Constants.AuthMethod,
                                 password: String?, androidSyncEnabled: Boolean,
                                 initialEntries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null) {
            val resolvedContext = hostContext ?: getContext()
            if (resolvedContext == null ||
                    (authMethod == Constants.AuthMethod.PASSWORD &&
                            (password == null || password.isEmpty()))) {
                initialEntries?.forEach { it.destroy() }; initialEntries?.clear()
                title?.setText(R.string.intro_slide4_title_failed)
                message?.setText(R.string.intro_slide4_desc_failed)
                progress?.visibility = View.INVISIBLE
                createVaultButton?.isEnabled = true
                restoreBackupButton?.isEnabled = true
                canGoForward = false

                publishCompletion()
                callback?.onAfterSaveSettings(false, null)
                return
            }

            val task = FinishIntroTask(resolvedContext, encryptionType, authMethod, password, androidSyncEnabled, initialEntries)
            activeTask?.let {
                it.setOutcomeCallback(null)
                it.cancel()
            }
            activeTask = task
            task.setOutcomeCallback { outcome ->
                if (activeTask !== task) {
                    task.disposeOutcome(outcome)
                    return@setOutcomeCallback
                }
                activeTask = null
                if (outcome is TaskOutcome.Value) {
                    val result = outcome.value
                    try {
                        handleTaskResult(result)
                    } finally {
                        task.disposeOutcome(outcome)
                    }
                } else {
                    title?.setText(R.string.intro_slide4_title_failed)
                    message?.setText(R.string.intro_slide4_desc_failed)
                    progress?.visibility = View.INVISIBLE
                    createVaultButton?.isEnabled = true
                    restoreBackupButton?.isEnabled = true
                    canGoForward = false
                    publishCompletion()
                    callback?.onAfterSaveSettings(false, null)
                }
            }

            progress?.visibility = View.VISIBLE
            createVaultButton?.isEnabled = false
            restoreBackupButton?.isEnabled = false
            publishCompletion()
            task.execute()
        }

        override fun onDestroyView() {
            activeTask?.let {
                it.setOutcomeCallback(null)
                it.cancel()
            }
            activeTask = null
            sharedCompletion?.close(); sharedCompletion = null
            title = null; message = null; progress = null; createVaultButton = null; restoreBackupButton = null
            super.onDestroyView()
        }

        private fun handleTaskResult(result: FinishIntroTask.Result) {
            if (!VaultSession.isCurrent(result.generation)) {
                result.encryptionKey?.let { Arrays.fill(it, 0) }
                return
            }
            if (result.saveSuccessful) {
                // Publish the one-use, generation-bound handoff as soon as the vault is
                // committed: a rotation between here and onSendActivityResult must not lose
                // the only copy of the freshly derived key.
                result.encryptionKey?.let { VaultSession.offerDerivedKey(it.copyOf(), result.generation) }
                title?.setText(R.string.intro_slide4_title)
                message?.setText(R.string.intro_slide4_desc)

                canGoForward = true
            } else {
                title?.setText(R.string.intro_slide4_title_failed)
                message?.setText(R.string.intro_slide4_desc_failed)

                canGoForward = false
                createVaultButton?.isEnabled = true
                restoreBackupButton?.isEnabled = true
            }

            progress?.visibility = View.INVISIBLE

            publishCompletion()
            callback?.onAfterSaveSettings(result.saveSuccessful, result.encryptionKey)
        }

        // The retained pager's swipe path must enforce the same rules as shared buttons.
        override fun canGoBackward(): Boolean = !navigationBusy() && !canGoForward && !completedSetupRestored

        override fun canGoForward(): Boolean {
            return canGoForward && !navigationBusy()
        }

        /** Reports the outcome of the initial setup (and the new encryption key). */
        fun interface SaveSettingsCallback {
            fun onAfterSaveSettings(success: Boolean, encryptionKey: ByteArray?)
        }
    }

    /** Slide to enable the Android backup service (only useful for password encryption). */
    open class AndroidSyncFragment : SlideFragment {
        private var encryptionFragment: EncryptionFragment? = null
        private var introAndroidSync: SwitchCompat? = null
        private var sharedStep: SetupChoiceComposeView? = null

        override fun onDestroyView() {
            sharedStep?.close(); sharedStep = null; introAndroidSync = null
            super.onDestroyView()
        }

        constructor() : super()

        constructor(encryptionFragment: EncryptionFragment) : super() {
            this.encryptionFragment = encryptionFragment
        }

        internal fun attachEncryptionFragment(encryptionFragment: EncryptionFragment) {
            this.encryptionFragment = encryptionFragment
        }

        fun getSyncEnabled(): Boolean {
            return introAndroidSync?.isChecked == true
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
                                  savedInstanceState: Bundle?): View {
            val root = inflater.inflate(R.layout.component_intro_android_sync, container, false)

            val toggle = requireNotNull(root.findViewById<SwitchCompat>(R.id.introAndroidSync))
            introAndroidSync = toggle
            toggle.setOnCheckedChangeListener { compoundButton, b ->
                compoundButton.setText(if (b) R.string.settings_toast_android_sync_enabled
                else R.string.settings_toast_android_sync_disabled)
            }

            toggle.isChecked = false
            toggle.isEnabled = false
            toggle.setText(R.string.security_platform_backup_disabled)
            val content = requireNotNull(root.findViewById<ViewGroup>(R.id.introSyncContent))
            for (i in 0 until content.childCount) content.getChildAt(i).visibility = View.GONE
            val step = SetupChoiceComposeView(requireNotNull(getContext())) { }
            sharedStep = step
            step.render(getString(R.string.settings_title_enable_android_backup_service),
                getString(R.string.intro_slide_android_backup_desc), emptyList(), -1,
                getString(R.string.security_platform_backup_disabled))
            content.addView(step, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return root
        }
    }

    /** Slide to choose the auth method and enter the password. */
    open class AuthenticationFragment : SlideFragment(), TextView.OnEditorActionListener {
        private var sharedCredentials: SetupCredentialsComposeView? = null
        private fun publishCredentials() {
            if (sharedCredentials == null) return
            val labels = getResources().getStringArray(R.array.settings_entries_auth).toList()
            if (labels.size != Constants.AuthMethod.values().size) return
            val method = getAuthMethod()
            sharedCredentials?.render(getString(R.string.settings_title_auth), desc?.text?.toString().orEmpty(), labels,
                selectionMapping.indexOfValue(method), labels.indices.filter {
                    encryptionType != Constants.EncryptionType.PASSWORD || selectionMapping.get(it) == Constants.AuthMethod.PASSWORD
                }.toSet(), method == Constants.AuthMethod.PASSWORD,
                passwordInput?.text?.toString().orEmpty(), passwordConfirm?.text?.toString().orEmpty(),
                getString(R.string.settings_hint_password), getString(R.string.settings_hint_password_confirm),
                authWarnings?.text?.toString().orEmpty())
        }

        override fun onDestroyView() {
            sharedCredentials?.close(); sharedCredentials = null
            clearCredentialInputs()
            desc = null; selection = null; authWarnings = null; credentialsLayout = null
            passwordLayout = null; passwordInput = null; passwordConfirm = null
            super.onDestroyView()
        }

        private var encryptionType: Constants.EncryptionType = Constants.EncryptionType.PASSWORD
        private var selectedAuthMethod: Constants.AuthMethod = Constants.AuthMethod.PASSWORD

        private var slidePos = -1

        private var minLength = Constants.AUTH_MIN_PASSWORD_LENGTH
        private var lengthWarning = ""
        private var noPasswordWarning = ""
        private var confirmPasswordWarning = ""
        private var passwordMismatchWarning = ""

        private var desc: TextView? = null
        private var selection: Spinner? = null
        private var authWarnings: TextView? = null
        private var credentialsLayout: LinearLayout? = null
        private var passwordLayout: TextInputLayout? = null
        private var passwordInput: TextInputEditText? = null
        private var passwordConfirm: EditText? = null

        private var selectionMapping: SparseArray<Constants.AuthMethod> = SparseArray()

        fun setSlidePos(pos: Int) {
            slidePos = pos
        }

        /** Adapts the slide to the encryption choice (password encryption requires a password). */
        fun updateEncryptionType(encryptionType: Constants.EncryptionType) {
            val changed = this.encryptionType != encryptionType
            this.encryptionType = encryptionType
            if (encryptionType == Constants.EncryptionType.KEYSTORE && changed) {
                selectedAuthMethod = Constants.AuthMethod.NONE
            } else if (encryptionType == Constants.EncryptionType.PASSWORD &&
                    selectedAuthMethod != Constants.AuthMethod.PASSWORD) {
                selectedAuthMethod = Constants.AuthMethod.PASSWORD
            }

            val description = desc
            val spinner = selection
            if (description != null && spinner != null) {
                if (encryptionType == Constants.EncryptionType.KEYSTORE) {
                    description.setText(R.string.intro_slide3_desc_keystore)

                    if (changed) {
                        spinner.setSelection(selectionMapping.indexOfValue(Constants.AuthMethod.NONE))
                    }
                } else if (encryptionType == Constants.EncryptionType.PASSWORD) {
                    description.setText(R.string.intro_slide3_desc_password)

                    val selectedMethod = selectionMapping.get(spinner.selectedItemPosition)
                    if (selectedMethod != Constants.AuthMethod.PASSWORD)
                        spinner.setSelection(selectionMapping.indexOfValue(Constants.AuthMethod.PASSWORD))
                }
            }
            publishCredentials()
        }

        private fun generateSelectionMapping() {
            val authValues = Constants.AuthMethod.values()

            selectionMapping = SparseArray()
            for (i in authValues.indices)
                selectionMapping.put(i, authValues[i])
        }

        @Suppress("SameParameterValue")
        private fun updateWarning(resId: Int) {
            updateWarning(getString(resId))
        }

        private fun updateWarning(warning: String) {
            authWarnings?.setText(warning)
            publishCredentials()
        }

        private fun hideWarning() {
            authWarnings?.visibility = View.GONE
            authWarnings?.setText(null)
            publishCredentials()
        }

        /** Briefly highlights the warning text when the user tries to leave the slide. */
        fun flashWarning() {
            val warnings = authWarnings ?: return
            if (warnings.text?.toString()?.isEmpty() != false) {
                warnings.visibility = View.GONE
            } else {
                warnings.visibility = View.VISIBLE
                val animator = ObjectAnimator.ofInt(warnings, "backgroundColor",
                    Color.TRANSPARENT, getResources().getColor(R.color.forest_surface_variant), Color.TRANSPARENT)
                animator.setDuration(500)
                animator.setRepeatCount(0)
                animator.setInterpolator(AccelerateDecelerateInterpolator())
                animator.setEvaluator(ArgbEvaluator())
                animator.start()
            }
        }

        fun getAuthMethod(): Constants.AuthMethod {
            val spinner = selection ?: return selectedAuthMethod
            return selectionMapping.get(spinner.selectedItemPosition) ?: selectedAuthMethod
        }

        fun getPassword(): String? {
            return passwordInput?.text?.toString()
        }

        /** Clears credential text as soon as setup takes ownership or the fragment view is discarded. */
        fun clearCredentialInputs() {
            passwordInput?.setText("")
            passwordConfirm?.setText("")
            sharedCredentials?.clearCredentials()
            publishCredentials()
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putString(STATE_AUTH_ENCRYPTION_TYPE, encryptionType.name)
            outState.putString(STATE_AUTH_METHOD_SELECTION, getAuthMethod().name)
            outState.putInt(STATE_AUTH_SLIDE_POS, slidePos)
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
                                  savedInstanceState: Bundle?): View {
            val root = inflater.inflate(R.layout.component_intro_authentication, container, false)
            if (savedInstanceState != null) {
                slidePos = savedInstanceState.getInt(STATE_AUTH_SLIDE_POS, slidePos)
                savedInstanceState.getString(STATE_AUTH_ENCRYPTION_TYPE)?.let { savedEnc ->
                    encryptionType = try {
                        Constants.EncryptionType.valueOf(savedEnc)
                    } catch (_: IllegalArgumentException) {
                        encryptionType
                    }
                }
                savedInstanceState.getString(STATE_AUTH_METHOD_SELECTION)?.let { savedAuth ->
                    selectedAuthMethod = try {
                        Constants.AuthMethod.valueOf(savedAuth)
                    } catch (_: IllegalArgumentException) {
                        selectedAuthMethod
                    }
                }
            }

            desc = requireNotNull(root.findViewById<TextView>(R.id.introAuthDesc))
            val spinner = requireNotNull(root.findViewById<Spinner>(R.id.introAuthSelection))
            selection = spinner
            authWarnings = requireNotNull(root.findViewById<TextView>(R.id.introAuthWarnings))
            val credentials = requireNotNull(root.findViewById<LinearLayout>(R.id.introCredentialsLayout))
            credentialsLayout = credentials
            val pwdLayout = requireNotNull(root.findViewById<TextInputLayout>(R.id.introPasswordLayout))
            passwordLayout = pwdLayout
            val pwdInput = requireNotNull(root.findViewById<TextInputEditText>(R.id.introPasswordEdit))
            passwordInput = pwdInput
            pwdInput.isSaveEnabled = false
            val pwdConfirm = requireNotNull(root.findViewById<EditText>(R.id.introPasswordConfirm))
            passwordConfirm = pwdConfirm
            pwdConfirm.isSaveEnabled = false

            generateSelectionMapping()

            val authEntries = getResources().getStringArray(R.array.settings_entries_auth)
            val spinnerArrayAdapter = object : ArrayAdapter<String>(getIntroActivity()!!,
                android.R.layout.simple_spinner_item, authEntries.toMutableList()) {
                override fun isEnabled(position: Int): Boolean {
                    return encryptionType != Constants.EncryptionType.PASSWORD ||
                            position == selectionMapping.indexOfValue(Constants.AuthMethod.PASSWORD)
                }

                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getDropDownView(position, convertView, parent)
                    val tv = view as TextView

                    tv.isEnabled = encryptionType != Constants.EncryptionType.PASSWORD ||
                            position == selectionMapping.indexOfValue(Constants.AuthMethod.PASSWORD)

                    return view
                }
            }

            spinnerArrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinner.adapter = spinnerArrayAdapter

            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(adapterView: AdapterView<*>?, selectedView: View?, i: Int, selectedId: Long) {
                    val authMethod = selectionMapping.get(i)
                    if (authMethod != null) selectedAuthMethod = authMethod

                    if (authMethod == Constants.AuthMethod.PASSWORD) {
                        setupForPasswordInput()
                    } else {
                        credentials.visibility = View.INVISIBLE
                        UIHelper.hideKeyboard(getIntroActivity()!!, root)
                    }

                    pwdInput.setText(null)
                    pwdConfirm.setText(null)

                    authWarnings?.visibility = View.GONE

                    updateNavigation()
                    publishCredentials()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

            val textWatcher = object : TextWatcher {
                override fun onTextChanged(charSequence: CharSequence?, i: Int, i1: Int, i2: Int) {
                    updateNavigation()
                    publishCredentials()
                }

                override fun beforeTextChanged(charSequence: CharSequence?, i: Int, i1: Int, i2: Int) {}

                override fun afterTextChanged(editable: Editable?) {}
            }

            pwdInput.addTextChangedListener(textWatcher)
            pwdConfirm.addTextChangedListener(textWatcher)

            pwdConfirm.setOnEditorActionListener(this)

            desc?.setText(
                if (encryptionType == Constants.EncryptionType.KEYSTORE)
                    R.string.intro_slide3_desc_keystore
                else
                    R.string.intro_slide3_desc_password
            )
            if (encryptionType == Constants.EncryptionType.PASSWORD &&
                    selectedAuthMethod != Constants.AuthMethod.PASSWORD) {
                selectedAuthMethod = Constants.AuthMethod.PASSWORD
            }
            spinner.setSelection(selectionMapping.indexOfValue(selectedAuthMethod))
            val screen = SetupCredentialsComposeView(requireNotNull(getContext()),
                onSelect = { index -> spinner.setSelection(index) },
                onPassword = { pwdInput.setText(it) }, onConfirmation = { pwdConfirm.setText(it) },
                onNext = { nextSlide() })
            sharedCredentials = screen
            requireNotNull(root.findViewById<ViewGroup>(R.id.introAuthSharedContent)).addView(screen,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            publishCredentials()
            return root
        }

        private fun setupForPasswordInput() {
            credentialsLayout?.visibility = View.VISIBLE

            passwordLayout?.hint = getString(R.string.settings_hint_password)
            passwordConfirm?.hint = getString(R.string.settings_hint_password_confirm)

            passwordInput?.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            passwordConfirm?.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

            val pwdLayout = passwordLayout
            val pwdInput = passwordInput
            val pwdConfirm = passwordConfirm
            if (pwdLayout != null && pwdInput != null && pwdConfirm != null) {
                ConfirmedPasswordTransformationHelper.setup(pwdLayout, pwdInput, pwdConfirm)
            }

            minLength = Constants.AUTH_MIN_PASSWORD_LENGTH
            lengthWarning = getString(R.string.settings_label_short_password, minLength)
            noPasswordWarning = getString(R.string.intro_slide3_warn_no_password)
            confirmPasswordWarning = getString(R.string.intro_slide3_warn_confirm_password)
            passwordMismatchWarning = getString(R.string.intro_slide3_warn_password_mismatch)

            focusOnPasswordInput()
        }

        private fun focusOnPasswordInput() {
            if (sharedCredentials == null && getIntroActivity()?.currentSlidePosition == slidePos) {
                passwordInput?.requestFocus()
                UIHelper.showKeyboard(getContext()!!, passwordInput)
            }
        }

        override fun onEditorAction(v: TextView?, actionId: Int, event: KeyEvent?): Boolean {
            if (EditorActionHelper.isActionDoneOrKeyboardEnter(actionId, event)) {
                nextSlide()
                return true
            } else {
                // Ignore action up after keyboard enter. Otherwise the go-back button would be selected
                // after pressing enter with an invalid password.
                return EditorActionHelper.isActionUpKeyboardEnter(event)
            }
        }

        override fun canGoForward(): Boolean {
            val authMethod = selectionMapping.get(selection?.selectedItemPosition ?: -1)

            if (authMethod == Constants.AuthMethod.PASSWORD) {
                val password = passwordInput?.text?.toString()

                val confirm = passwordConfirm?.text?.toString() ?: ""

                if (password != null && password.isNotEmpty()) {
                    if (password.length < minLength) {
                        updateWarning(lengthWarning)
                        return false
                    } else if (password.length > com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS) {
                        updateWarning("Use at most ${com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS} characters.")
                        return false
                    } else {
                        if (confirm.isNotEmpty()) {
                            if (confirm == password) {
                                hideWarning()
                                return true
                            } else {
                                updateWarning(passwordMismatchWarning)
                                return false
                            }
                        } else {
                            updateWarning(confirmPasswordWarning)
                            return false
                        }
                    }
                } else {
                    updateWarning(noPasswordWarning)
                    return false
                }
            } else if (authMethod == Constants.AuthMethod.DEVICE) {
                val context = getContext()
                if (context == null)
                    return false

                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?

                if (km == null || !km.isKeyguardSecure()) {
                    updateWarning(R.string.settings_toast_auth_device_not_secure)
                    return false
                }

                hideWarning()
                return true
            } else {
                hideWarning()
                return true
            }
        }
    }
}
