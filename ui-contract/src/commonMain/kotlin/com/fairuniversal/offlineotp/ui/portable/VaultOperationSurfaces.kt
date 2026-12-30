package com.fairuniversal.offlineotp.ui.portable

/** Stateless shared operation forms. Never retains drafts; callers clear secret-bearing state on close.
 * String/Compose text copies cannot be physically zeroized. No operation is authorized by rendering.
 *
 * Every word these forms show is a [VaultOperationStrings] member. A host assigns its own value to
 * [strings] to translate them; the default is the English the forms have always produced, so a host
 * that assigns nothing renders what it rendered before. Row keys, draft keys, row kinds and the codes
 * sent to the store stay here: they are schema, and a translated one would stop matching.
 */
class VaultOperationSurfaces {
    var strings: VaultOperationStrings = VaultOperationStrings()

    fun emailExport(operation: String, choices: List<PortableEmailExportChoice>, selected: String?): PortableSurfaceState {
        val text = strings
        val fairEmail = operation == "fairEmailExportSelect"
        val checklist = CredentialExportChecklist.describe(operation, false, text)
        val selection = selected?.split(',')?.mapNotNull { it.trim().toLongOrNull() }?.toSet()
        val initialSelection = CredentialExportChecklist.initialSelection(choices.size)
        return PortableSurfaceState(operation, checklist.title,
            listOf(PortableSection(checklist.message + "\n\n" +
                if (fairEmail) text.selectAccountsToExport else text.selectCredentialsToExport,
                choices.mapIndexed { index, choice ->
                    val label = CredentialExportChecklist.label(operation, choice.issuer, choice.label, text)
                    PortableRow("choice:${choice.entryIndex}",
                        label,
                        kind = "toggle", checked = selection?.contains(choice.entryIndex)
                            ?: initialSelection.contains(index))
                })), confirmLabel = checklist.confirmLabel, dismissLabel = checklist.dismissLabel,
            message = if (choices.isEmpty()) text.noEligibleCredentials else "")
    }

    fun emailAccount(draft: Map<String, String>, editing: Boolean, catalog: List<String>): PortableSurfaceState {
        val text = strings
        fun row(key: String, title: String, fallback: String = "", kind: String = PortableRow.KIND_TEXT) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = kind)
        fun encryption(raw: String?) = text.encryption(raw)
        val hint = if (editing) text.blankKeepsStored else ""
        // The mode is a row, not the title: the title is a catalogue word, and a translated one would stop
        // matching whatever host compared against it.
        val accountRows = listOf(row("name", text.displayName), row("address", text.emailAddress),
            row("thumbnail", text.artwork),
            info("thumbnailCatalog", text.catalog, catalog.joinToString(",")),
            info(editingKey, text.editEmailAccount, editing.toString()))
        return PortableSurfaceState("emailEditor", if (editing) text.editEmailAccount else text.addEmailAccount, listOf(
            PortableSection(text.accountSection, accountRows),
            PortableSection(text.incomingServerSection, listOf(
                PortableRow("emailCycleProto", text.protocol, value = if (draft["inProto"] == "1") text.pop3 else text.imap, kind = "action"),
                info("inProtoNum", text.incomingProtocolCode, draft["inProto"] ?: "0"), row("inHost", text.serverHost), row("inPort", text.port, "993"),
                PortableRow("emailCycleInEnc", text.security, value = encryption(draft["inEnc"]), kind = "action"),
                info("inEncNum", text.incomingSecurityCode, draft["inEnc"] ?: "0"), row("inAuth", text.authenticationType, "1"),
                row("inUser", text.userName), row("inPass", text.password + hint, kind = "secure"))),
            PortableSection(text.outgoingServerSection, listOf(row("outHost", text.serverHost), row("outPort", text.port, "465"),
                PortableRow("emailCycleOutEnc", text.security, value = encryption(draft["outEnc"]), kind = "action"),
                info("outEncNum", text.outgoingSecurityCode, draft["outEnc"] ?: "0"), row("outAuth", text.authenticationType, "1"),
                row("outUser", text.userName), row("outPass", text.password + hint, kind = "secure")))
        ), confirmLabel = text.save, dismissLabel = text.cancel)
    }

    fun emailSettings(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        val count = (draft["identityCount"]?.toIntOrNull() ?: 1).coerceIn(1, PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES)
        val added = (draft["addedCount"]?.toIntOrNull() ?: 0).coerceIn(0, PortableInputBounds.MAX_EMAIL_IDENTITIES)
        fun row(key: String, title: String, fallback: String = "", info: Boolean = false) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = if (info) PortableRow.KIND_INFO else PortableRow.KIND_TEXT)
        val rows = mutableListOf(row("accountName", text.accountDisplayName), row("protocol", text.protocol, "0", true),
            row("inHost", text.incomingServer), row("inPort", text.incomingPort), row("inEnc", text.incomingEncryption, "0", true),
            row("inUser", text.incomingUsername), row("inAuth", text.incomingAuth, "0"),
            info("identityCount", text.identities, count.toString()), row("removableIndices", text.removable, info = true),
            row("primaryIndex", text.primary, info = true), info("addedCount", text.added, added.toString()))
        for (i in 0 until count) rows += listOf(row("outName:$i", text.senderName), row("outAddr:$i", text.senderEmail),
            row("outHost:$i", text.outgoingServer), row("outPort:$i", text.outgoingPort),
            row("outEnc:$i", text.outgoingEncryption, "0", true), row("outUser:$i", text.outgoingUsername), row("outAuth:$i", text.outgoingAuth, "0"))
        for (i in 0 until added) rows += listOf(row("addName:$i", text.addedSenderName), row("addAddr:$i", text.addedSenderEmail),
            row("addHost:$i", text.addedOutgoingServer), row("addPort:$i", text.addedOutgoingPort, "587"),
            row("addEnc:$i", text.addedOutgoingEncryption, "1", true), row("addUser:$i", text.addedOutgoingUsername), row("addAuth:$i", text.addedOutgoingAuth, "1"))
        return form("emailSettingsEdit", text.editEmailSettings, "", rows, text.save)
    }

    fun emailEdit(initial: PortableEmailEditDraft, draft: Map<String, String>, catalog: List<String>): PortableSurfaceState {
        val text = strings
        val metadata = listOf("issuer" to (text.issuer to initial.issuer), "label" to (text.account to initial.label),
            "hiddenLabel" to (text.password to initial.hiddenLabel),
            "thumbnail" to (text.artwork to initial.thumbnail)).map { (key, field) ->
            PortableRow(key, field.first, value = draft[key] ?: field.second, kind = PortableRow.KIND_TEXT)
        } + info("thumbnailCatalog", text.catalog, catalog.joinToString(","))
        fun rows(fields: List<PortableEmailField>, rowPrefix: String, valuePrefix: String) = fields.mapIndexed { i, field ->
            PortableRow("$rowPrefix$i:${field.kind}:${field.name}", field.name,
                value = draft["$valuePrefix$i"] ?: field.value, kind = PortableRow.KIND_TEXT)
        }
        return PortableSurfaceState("emailEdit", text.editEmailEntry, listOf(
            PortableSection(text.entrySection, metadata), PortableSection(text.incomingAccountSection, rows(initial.account, "acct:", "acctVal:"))
        ) + initial.identities.mapIndexed { i, fields ->
            PortableSection(text.smtpIdentity(i + 1), rows(fields, "id:$i:", "idVal:$i:"))
        }, confirmLabel = text.save, dismissLabel = text.cancel)
    }

    fun emailPasswords(identityCount: String): PortableSurfaceState = form(
        "emailPasswordEdit", strings.changeEmailPasswords, "",
        listOf(info("identityCount", strings.identities, identityCount)), strings.save)

    fun linkImport(link: String, collecting: Boolean, imageReady: Boolean, imageFailed: Boolean,
                   cameraSupported: Boolean, migrationNotice: String?, allowAdditional: Boolean = false): PortableSurfaceState {
        val text = strings
        return form(
            "uriImport", text.importLink, text.oneLinkOrPayload, listOf(
                PortableRow("uri", text.link, value = link, kind = PortableRow.KIND_TEXT),
                info("collecting", text.collecting, collecting.toString()),
                info("allowAdditional", "", allowAdditional.toString()),
                info("imageReady", text.imageReady, imageReady.toString()),
                info("imageFailed", text.imageFailed, imageFailed.toString()),
                info("cameraSupported", text.camera, cameraSupported.toString())
            ) + if (migrationNotice == null) emptyList() else listOf(info("migrationNotice", text.migration, migrationNotice)), text.import)
    }

    /** The add-OTP QR-tool menu. OTPs are added by QR codes only; [keys] are the option keys the host can run. */
    fun addOtpMenu(keys: List<String>): PortableSurfaceState =
        PortableSurfaceState(
            key = VaultSurfaceKeys.ADD_OTP_MENU,
            title = "",
            sections = listOf(PortableSection("", listOf(
                info("otpOptions", "", keys.joinToString(",")))
            )),
            showConfirm = false,
            dismissLabel = ""
        )

    /** A separate, explicit review step for a complete Google Authenticator export batch. */
    fun migrationReview(preview: String?): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(
            key = VaultSurfaceKeys.MIGRATION_REVIEW,
            title = text.migrationReviewTitle,
            sections = if (preview == null) emptyList() else listOf(PortableSection("", listOf(
                PortableRow("migrationPreview", text.migrationReviewAccounts,
                    value = preview, kind = PortableRow.KIND_INFO)
            ))),
            confirmLabel = text.migrationReviewConfirm,
            dismissLabel = text.cancel,
            showConfirm = preview != null,
            message = if (preview == null) text.migrationReviewUnavailable else ""
        )
    }

    fun artwork(selected: String, defaultName: String, catalog: List<String>): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("thumbnailEdit", text.chooseArtwork, listOf(PortableSection("", listOf(
            info("selected", text.selected, selected), info("unchangedLabel", text.reset, text.resetTo(defaultName)),
            info("catalog", text.catalog, catalog.joinToString(","))
        ))), dismissLabel = text.close, showConfirm = false)
    }

    fun thunderbirdImport(previewCount: String?): PortableSurfaceState {
        val text = strings
        val count = previewCount?.toIntOrNull() ?: 0
        return form("thunderbirdConfirm", text.importThunderbirdCsv, "", listOf(
            info("info", text.thunderbirdQuestion(count)),
            info("previewCount", "", count.toString())
        ), text.import)
    }

    fun storage(directory: String, vaultFile: String, backupFile: String, preferencesFile: String): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("storageLocation", text.storageLocation, listOf(PortableSection("", listOf(
            info("directory", text.directory, directory), info("file:vault", vaultFile),
            info("file:backup", backupFile), info("file:preferences", preferencesFile)
        ))), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    /** Null means no current entry; rendering never authorizes deletion or invents an identity. */
    fun deleteEntry(issuer: String?, label: String): PortableSurfaceState {
        val text = strings
        if (issuer == null) return PortableSurfaceState("delete", text.delete, emptyList(), confirmLabel = text.delete)
        // The label names the entry; a blank label falls back to the issuer. This surface named the
        // issuer first, so the same entry was removed as "GitHub" here and as "alice" in the phone's
        // own prompt — `Entry.privacyTitle` has always preferred the label. The expression is spelled
        // rather than called because `:ui-contract` declares no dependencies and so cannot import the
        // entry module; a guard pins the two spellings. iOS renders this surface, so it needs none of
        // its own: the `VaultStore.displayName` copy it used to carry named no prompt at all. The
        // sentence itself is `VaultDeletePrompt.question`, which the desktop's dialog also asks.
        val name = label.ifBlank { issuer }
        return form("delete", text.deleteAccount, "", listOf(
            info("info", text.deleteQuestion(name))
        ), text.delete)
    }

    private fun info(key: String, title: String, value: String = "") =
        PortableRow(key, title, value = value, kind = PortableRow.KIND_INFO)

    companion object {
        /** The row that says whether the entry form is the edit form. A host reads this, never a title. */
        const val editingKey = "editing"
    }

    /**
     * The add/edit OTP / note / SSH-key surface: the form's fields, in the order the form shows them.
     *
     * It used to be built in `ComposeVaultHost.swift`, which is where the mode came from a *title* the
     * Swift host spelled ("Add entry" / "Edit entry") and the Kotlin host compared against. The mode is a
     * row here ([editingKey]), so no host reads display text to decide what the form offers, and the two
     * titles are this catalogue's words.
     */
    fun manualEntry(draft: Map<String, String>, editing: Boolean, catalog: List<String>, canShowQr: Boolean,
                    qrSize: Int, qrBits: String): PortableSurfaceState {
        val text = strings
        val kind = draft["type"].orEmpty().ifEmpty { "TOTP" }
        val ssh = kind == "SSH_KEY"
        val note = kind == "NOTE"
        fun field(key: String, title: String, fallback: String = "", rowKind: String = PortableRow.KIND_TEXT) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = rowKind)
        val rows = mutableListOf(
            PortableRow("type", text.type, value = kind, kind = "action"),
            field("issuer", text.issuer),
            field("label", text.account),
            field("hiddenLabel", text.password)
        )
        if (ssh) {
            rows += field("publicKey", text.publicKey)
            rows += field("privateKey", text.privateKey, rowKind = PortableRow.KIND_SECURE)
            rows += field("sshHost", text.sshHost)
            rows += field("sshPort", text.sshPort)
            rows += field("sshUsername", text.sshUsername)
            rows += field("sshPassword", text.sshPassword, rowKind = PortableRow.KIND_SECURE)
        } else {
            rows += field("secret", if (note) text.note else text.secret,
                rowKind = if (note) PortableRow.KIND_TEXT else PortableRow.KIND_SECURE)
        }
        if (!note && !ssh) rows += field("digits", text.digits, "6")
        if (kind == "TOTP" || kind == "STEAM" || kind == "HOTP") {
            rows += if (kind == "HOTP") field("counter", text.counter, "0")
            else field("period", text.period, "30")
            rows += info("algorithm", text.algorithm, draft["algorithm"] ?: "SHA1")
        }
        if (kind == "MOTP") rows += field("pin", text.pin)
        rows += info("thumbnail", text.artwork, draft["thumbnail"].orEmpty())
        rows += info("thumbnailCatalog", text.catalog, catalog.joinToString(","))
        if (editing) {
            rows += info("canShowQr", text.qr, canShowQr.toString())
            if (qrSize > 0 && qrBits.length >= qrSize * qrSize) {
                rows += info("showingQr", text.showingQr, "true")
                rows += info("qrMatrixSize", text.size, qrSize.toString())
                rows += info("qrMatrixBits", text.bits, qrBits)
            }
        }
        rows += info(editingKey, text.editEntry, editing.toString())
        return PortableSurfaceState("editor", if (editing) text.editEntry else text.addEntry,
            listOf(PortableSection("", rows)), confirmLabel = text.save, dismissLabel = text.cancel)
    }

    /**
     * The entry action sheet: what can be done with one entry, in the order the sheet offers it.
     *
     * Every row was built in `ComposeVaultHost.swift` before, labels included, so the sheet existed only
     * on iOS and its words could not be translated. The keys are the same schema they were (`copy:$index`,
     * `reveal:$index`, …), because the host dispatches them.
     */
    fun entryActions(summary: PortableEntrySummary): PortableSurfaceState {
        val text = strings
        val index = summary.index
        if (summary.kind.isEmpty()) {
            return PortableSurfaceState("more:", text.entry, emptyList(), confirmLabel = text.done,
                dismissLabel = text.close, showConfirm = false)
        }
        fun action(key: String, title: String) = PortableRow("$key:$index", title)
        val rows = mutableListOf<PortableRow>()
        if (summary.isOtp) rows += action("copy", text.copyToken)
        if (summary.accountToCopy.isNotEmpty()) rows += action("copyAccount", text.copyAccount)
        if (summary.passwordChoices.isNotEmpty()) rows += action("copyEntryPassword", text.copyPasswordRow)
        rows += action("reveal", text.revealOrHide)
        if (summary.revealed) {
            rows += action("edit", text.editEntry)
            rows += action("details", text.details)
        }
        if (!summary.isSsh && summary.kind != "PASSWORD_ARCHIVE") rows += action("thumbnail", text.changeArtwork)
        if (summary.revealed && summary.hasOtpUri) rows += action("qr", text.showQrCode)
        if (summary.kind == "HOTP") {
            rows += action("step", text.advanceCounter)
            if (summary.revealed) rows += action("counter", text.setCounter)
        }
        if (summary.kind == "MOTP") rows += action("pin", text.setPin)
        if (summary.note.isNotEmpty()) rows += action("copyNote", text.copyNote)
        com.fairuniversal.offlineotp.domain.SshCopyPolicy.fields(summary.sshPublicKey.isNotEmpty(),
            summary.canCopySshPrivateKey, summary.canCopySshPassword).forEach { choice ->
            rows += when (choice) {
                com.fairuniversal.offlineotp.domain.SshCopyField.PUBLIC_KEY -> action("copyPublic", text.copyPublicKey)
                com.fairuniversal.offlineotp.domain.SshCopyField.PRIVATE_KEY -> action("copyPrivate", text.copyPrivateKey)
                com.fairuniversal.offlineotp.domain.SshCopyField.PASSWORD -> action("copySshPassword", text.copySshPassword)
            }
        }
        if (summary.isPassword && summary.revealed && summary.exportPasswordCsvDialect.isNotEmpty()) {
            rows += action("exportPasswordCsv", text.exportPasswordCsv(summary.exportPasswordCsvDialect))
        }
        if (summary.kind == "PASSWORD_ARCHIVE") rows += action("exportArchive", text.exportArchive)
        if (summary.isEmail) {
            if (summary.emailIncomingSecret) rows += action("copyImapPassword", text.copyIncomingPassword)
            if (summary.emailOutgoingIdentities.firstOrNull() == 0) {
                rows += action("copySmtpPassword", text.copyOutgoingPassword)
            }
        }
        rows += action("delete", text.deleteEntry)
        return PortableSurfaceState("more:$index", text.entryActions, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    /** The details page: the entry's fields as information, then the actions that make sense from here. */
    fun entryDetails(summary: PortableEntrySummary, secretsVisible: Boolean): PortableSurfaceState {
        val text = strings
        val index = summary.index
        if (summary.kind.isEmpty()) {
            return PortableSurfaceState("details:$index", text.details, emptyList(), confirmLabel = text.done,
                dismissLabel = text.close, showConfirm = false)
        }
        val fields = com.fairuniversal.offlineotp.domain.EntryDetailsPresentation.metadata(
            summary.kind, summary.issuer, summary.label, summary.algorithm, summary.digits,
            summary.counter, summary.period, if (summary.revealed) summary.sshPublicKey else "",
            summary.revealed && summary.hasSshPrivateKey,
            if (summary.revealed) summary.sshDestination else "").filter {
                summary.revealed || it.label in setOf("Type", "Issuer", "Account")
            }.map { line ->
                val label = when (line.label) {
                    "Type" -> text.type; "Issuer" -> text.issuer; "Account" -> text.account
                    "Algorithm" -> text.algorithm; "Digits" -> text.digits; "Counter" -> text.counter
                    "Period" -> text.periodShort; "Destination" -> text.destination
                    "Public key" -> text.publicKey; "Private key" -> text.privateKey
                    else -> line.label
                }
                label to if (line.label == "Period") text.seconds(if (summary.kind == "MOTP") 10 else summary.period) else line.value
            }.toMutableList()
        if (summary.revealed) {
            if (summary.hiddenLabel.isNotEmpty()) fields += text.password to summary.hiddenLabel
            if (summary.note.isNotEmpty()) fields += text.note to summary.note
            if (summary.kind == "PASSWORD_ARCHIVE") fields += text.archiveSize to text.bytes(summary.archiveBytes)
        }
        // Info rows are keyed by position: the label is a word, and a word is not a key.
        val rows = fields.mapIndexedNotNull { position, (title, value) ->
            if (value.isEmpty()) null else PortableRow("info:$position", title, value = value, kind = PortableRow.KIND_INFO)
        }.toMutableList()
        if (summary.isPassword) {
            if (summary.revealed) {
                com.fairuniversal.offlineotp.domain.EntryDetailsPresentation.passwords(
                    summary.passwordColumns.map { it.name }, summary.passwordColumns.map { it.value })
                    .forEachIndexed { position, line ->
                        rows += PortableRow("pwField:$position", line.label, value = line.value, kind = PortableRow.KIND_INFO)
                    }
            }
            rows += PortableRow("copyPassword:$index", text.copyPasswordRow,
                detail = text.columnsCount(summary.passwordColumns.size))
            rows += PortableRow("copyUsername:$index", text.copyUserName)
        }
        if (summary.isEmail) {
            summary.emailDetails.forEachIndexed { position, detail ->
                if (detail.value.isNotEmpty()) {
                    rows += PortableRow("emailDetail:$position", detail.label, value = detail.value,
                        kind = PortableRow.KIND_INFO)
                }
            }
            rows += PortableRow("toggleEmailSecrets:$index",
                if (secretsVisible) text.hidePasswords else text.showPasswords,
                checked = secretsVisible, kind = "action")
        }
        rows += PortableRow("edit:$index", text.editEntry)
        rows += PortableRow("delete:$index", text.deleteEntry)
        return PortableSurfaceState("details:$index", text.details, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    /** The field picker behind "copy" when an entry could copy more than one thing. */
    fun copySelect(summary: PortableEntrySummary): PortableSurfaceState {
        val text = strings
        val index = summary.index
        if (summary.kind.isEmpty()) {
            return PortableSurfaceState("copySelect:$index", text.chooseFieldToCopy, emptyList(),
                confirmLabel = text.done, dismissLabel = text.cancel, showConfirm = false)
        }
        fun field(key: String, title: String) = PortableRow("$key:$index", title)
        val rows = mutableListOf<PortableRow>()
        when {
            summary.isSsh -> {
                com.fairuniversal.offlineotp.domain.SshCopyPolicy.fields(summary.sshPublicKey.isNotEmpty(),
                    summary.canCopySshPrivateKey, summary.canCopySshPassword).forEach { choice ->
                    rows += when (choice) {
                        com.fairuniversal.offlineotp.domain.SshCopyField.PUBLIC_KEY -> field("copyPublic", text.publicKey)
                        com.fairuniversal.offlineotp.domain.SshCopyField.PRIVATE_KEY -> field("copyPrivate", text.privateKey)
                        com.fairuniversal.offlineotp.domain.SshCopyField.PASSWORD -> field("copySshPassword", text.connectionPassword)
                    }
                }
            }
            summary.isPassword -> {
                if (summary.canCopyPassword) rows += field("copyPassword", text.password)
                if (summary.canCopyUsername) rows += field("copyUsername", text.username)
            }
            summary.isEmail -> {
                val outgoing = summary.emailOutgoingIdentities.filter { it in 0 until PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES }.toSet()
                val max = (outgoing.maxOrNull() ?: -1) + 1
                com.fairuniversal.offlineotp.domain.EmailCopyPolicy.selectors(summary.emailIncomingSecret,
                    List(max) { it in outgoing }).forEach { identity ->
                    rows += if (identity == -1) field("copyImapPassword", text.incomingPassword)
                    else if (identity == 0) field("copySmtpPassword", text.outgoingPassword)
                    else PortableRow("copySmtpPasswordIdx:$index:$identity", text.outgoingPasswordAt(identity + 1))
                }
            }
        }
        return PortableSurfaceState("copySelect:$index", text.chooseFieldToCopy, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.cancel, showConfirm = false)
    }

    /** The picker for an entry whose passwords are several distinct secrets. */
    fun copyPasswordSelect(summary: PortableEntrySummary): PortableSurfaceState {
        val text = strings
        val rows = summary.passwordChoices.mapIndexed { position, label ->
            PortableRow("copyPasswordChoice:${summary.index}:$position", label)
        }
        return PortableSurfaceState("copySelect:password:${summary.index}", text.choosePasswordToCopy,
            listOf(PortableSection("", rows)), confirmLabel = text.done, dismissLabel = text.cancel,
            showConfirm = false)
    }

    /** The password / password-archive editor, including the entry's own stored columns. */
    fun passwordEdit(draft: Map<String, String>, summary: PortableEntrySummary,
                     catalog: List<String>): PortableSurfaceState {
        val text = strings
        val index = summary.index
        if (summary.kind != "PASSWORD" && summary.kind != "PASSWORD_ARCHIVE") {
            return PortableSurfaceState("passwordEdit:$index", text.editPassword, emptyList(),
                confirmLabel = text.save, dismissLabel = text.cancel, message = text.passwordEditUnsupported)
        }
        fun field(key: String, title: String, fallback: String = "", rowKind: String = PortableRow.KIND_TEXT) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = rowKind)
        val rows = mutableListOf(
            field("issuer", text.issuer, summary.issuer),
            field("label", text.account, summary.label),
            PortableRow("thumbnail", text.artwork, value = draft["thumbnail"] ?: summary.thumbnail,
                kind = PortableRow.KIND_INFO),
            info("thumbnailCatalog", text.catalog, catalog.joinToString(",")),
            info("archiveMode", text.archiveFlag, summary.archiveMode.toString()),
            info("customColumnsMode", text.customFlag, (!summary.archiveMode && !summary.commonPasswordEdit).toString()),
            info("archiveSizeBytes", text.archiveSize, summary.archiveBytes.toString())
        )
        if (!summary.archiveMode) {
            rows += field("url", text.url, summary.column("url")?.value.orEmpty())
            rows += field("username", text.username, summary.column("username")?.value.orEmpty())
            rows += PortableRow("password", text.newPasswordKeepsStored, value = draft["password"].orEmpty(),
                kind = PortableRow.KIND_SECURE)
            val common = !summary.archiveMode && summary.commonPasswordEdit
            var position = 0
            for (column in summary.passwordColumns) {
                if (common && com.fairuniversal.offlineotp.domain.PasswordEditFieldPolicy.common(column.name)) continue
                val secret = com.fairuniversal.offlineotp.domain.PasswordEditFieldPolicy.secret(column.name)
                val tag = if (secret) "SECRET" else "TEXT"
                rows += PortableRow("pwCol:$position:$tag:${column.name}", column.name,
                    value = draft["pwColVal:$position"] ?: if (secret) "" else column.value,
                    kind = if (secret) PortableRow.KIND_SECURE else PortableRow.KIND_TEXT)
                position += 1
            }
        }
        return PortableSurfaceState("passwordEdit:$index", if (summary.archiveMode) text.editPasswordArchive
            else text.editPassword, listOf(PortableSection(text.passwordColumnsKept, rows)),
            confirmLabel = text.save, dismissLabel = text.cancel)
    }

    /** The QR overlay for one payload; the matrix is the host's, because drawing it is a platform call. */
    /**
     * A surface key this build does not answer, and the email editor's vanished-entry case: both are
     * empty surfaces with a way out, which the host used to build for itself.
     */
    fun unsupported(key: String): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(key, text.unsupportedAction, emptyList(),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    fun staleEmailEdit(): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("emailEdit", text.emailEditTitle, emptyList(),
            confirmLabel = text.save, dismissLabel = text.cancel, showConfirm = true,
            message = text.emailEditStale)
    }

    fun qr(payload: String, matrixSize: Int, matrixBits: String, key: String): PortableSurfaceState {
        val text = strings
        val rows = mutableListOf(PortableRow("info", payload, kind = PortableRow.KIND_INFO))
        if (matrixSize > 0) {
            rows += info("matrixSize", text.size, matrixSize.toString())
            rows += info("matrixBits", text.bits, matrixBits)
        }
        return PortableSurfaceState(key, text.qrCode, listOf(PortableSection(text.link, rows)),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    fun passwordCreate(draft: Map<String, String>, catalog: List<String>): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("passwordCreate", text.addPassword, listOf(PortableSection(text.websiteLoginSection, listOf(
            PortableRow("issuer", text.titleIssuer, value = draft["issuer"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("url", text.url, value = draft["url"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("username", text.username, value = draft["username"].orEmpty(), kind = PortableRow.KIND_TEXT),
            secret("password", text.password, draft),
            PortableRow("note", text.note, value = draft["note"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("thumbnail", text.artwork, value = draft["thumbnail"].orEmpty(), kind = PortableRow.KIND_TEXT),
            info("thumbnailCatalog", text.catalog, catalog.joinToString(","))
        ))), confirmLabel = text.add)
    }

    fun passwordChange(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "passwordChange", text.changeVaultPassword, text.rekeyDetail,
            listOf(secret("current", text.currentPassword, draft), secret("next", text.newPassword, draft),
                secret("confirmation", text.confirmNewPassword, draft)), text.change)
    }

    fun biometricEnable(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "biometricEnable", text.enableQuickUnlock, text.enableQuickUnlockDetail,
            listOf(secret("password", text.vaultPassword, draft)), text.enable)
    }

    fun restore(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "restore", text.restoreEncryptedBackup, text.restoreDetail,
            listOf(secret("password", text.backupPassword, draft)) + preview(draft, text.entries), text.restore)
    }

    fun fairEmailImport(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "fairEmailImport", text.importFairEmailBackup, "",
            listOf(secret("password", text.backupPasswordOptional, draft)) + preview(draft, text.accounts), text.import)
    }

    fun pin(entryIndex: Long, draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "pinEdit", text.enterMotpPin, "", listOf(
                PortableRow("entryId", text.entry, value = entryIndex.toString(), kind = PortableRow.KIND_INFO),
                secret("pin", text.pin, draft)))
    }

    fun counter(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "counterEdit", text.setHotpCounter, "", listOf(
                PortableRow("counter", text.counter, value = draft["counter"] ?: "0", kind = PortableRow.KIND_TEXT)))
    }

    fun backupExport(draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return form(
            "backupExportDialog", text.backupExport, text.backupExportDetail,
            listOf(
                PortableRow("vaultSnapshot", text.saveFullVaultCopy),
                secret("backupPassword", text.backupPassword, draft), secret("backupConfirm", text.confirmBackupPassword, draft)
            ), text.export)
    }

    private fun secret(key: String, title: String, draft: Map<String, String>) =
        PortableRow(key, title, value = draft[key].orEmpty(), kind = PortableRow.KIND_SECURE)

    private fun preview(draft: Map<String, String>, title: String): List<PortableRow> =
        draft["previewCount"]?.let { listOf(PortableRow("previewCount", title, value = it, kind = PortableRow.KIND_INFO)) }.orEmpty()

    private fun form(key: String, title: String, section: String, rows: List<PortableRow>, confirm: String = strings.save) =
        PortableSurfaceState(key, title, listOf(PortableSection(section, rows)), confirmLabel = confirm)
}
