#!/usr/bin/env python3
"""Fail closed if selected Compose instrumentation tests were absent, skipped or unsuccessful."""
import argparse
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

PACKAGE = "com.fairuniversal.offlineotp."
# Explicit release manifest: source regression tests require every @Test in these classes.
EXPECTED = {
    (PACKAGE + "AndroidVaultTransactionDeviceTest", "interruptedJournalSidecarsAreRetainedWithoutAtomicReadNormalization"),
    (PACKAGE + "AndroidVaultTransactionDeviceTest", "rekeyRejectsAtomicStagingDiscoveredAfterBackupBeforeReadingLiveAgain"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "synchronousPreferenceListenerCannotRecoverOrInitializeDuringMetadataCommit"),
    (PACKAGE + "AndroidVaultReadDeviceTest", "commonReadUsesNonExportableKeyAndRejectsMalformedAuthenticatedDocuments"),
    (PACKAGE + "AndroidVaultTransactionDeviceTest", "committedPromotionFailureRecoversWithFreshOwnersAndProviderKey"),
    (PACKAGE + "AndroidVaultTransactionDeviceTest", "uncommittedJournalDiscardsWithoutReplacingLiveVault"),
    (PACKAGE + "AndroidVaultTransactionDeviceTest", "resetVerifiesAtomicSidecarsBeforeAllowingFreshOwners"),
    (PACKAGE + "ComposeVaultDeviceTest", "frameReplacementUsesCurrentActionsAndClearIsTerminal"),
    (PACKAGE + "ComposeVaultDeviceTest", "disablingThumbnailsSkipsTheHostArtworkLoader"),
    (PACKAGE + "ComposeVaultDeviceTest", "concealedFramesHaveNoProtectedTextOrArtworkRequests"),
    (PACKAGE + "ComposeVaultDeviceTest", "sharedSettingsNavigationBlocksBusyAndClosedCallbacks"),
    (PACKAGE + "ComposeVaultDeviceTest", "setupWizardRendersSharedStepsAndGuardsDisposedNavigation"),
    (PACKAGE + "ComposeVaultDeviceTest", "aboutTabsRenderHostGeneratedVersionsAndFullLicenseNotices"),
    (PACKAGE + "ComposeVaultDeviceTest", "confirmedSecretShellDismissalReleasesNativeInputAndRejectsReplay"),
    (PACKAGE + "ComposeVaultDeviceTest", "settingsFeedbackReplacementKeepsCurrentDismissalAndCloseClearsText"),
    (PACKAGE + "ComposeVaultDeviceTest", "biometricOperationDisablesEntryAndPublishesRetryFailureInsideSharedForm"),
    (PACKAGE + "ComposeVaultDeviceTest", "passwordUnlockOffersExplicitBiometricOptInAndDisablesItWhileBusy"),
    (PACKAGE + "ComposeVaultDeviceTest", "setupPasswordOffersBiometricOptInWithoutStartingEnrollmentOnTap"),
    (PACKAGE + "ComposeVaultDeviceTest", "authenticationPersistentStatusIsVisibleAndClearsOnRetryAndBackground"),
    (PACKAGE + "ComposeVaultDeviceTest", "commonAuthenticationTypingDoesNotTriggerAutofillUnlockAndHandoffClears"),
    (PACKAGE + "IssuerArtworkDeviceTest", "bundledBrandsDecodeAndUnknownNamesUseTheSharedFallback"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "portableSessionAuthorityAndNativeHandoffsRejectStaleResults"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "canceledMetadataTransactionKeepsRecoverableVaultAndDiscardsOnlyUncommittedJournal"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "explicitPasswordMigrationPreservesRollbackBytesAndPortableRecovery"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "copiedPortableFileOverridesMissingOrStaleDeviceSettings"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "aCancelledUnlockPromptCannotRevealTheVault"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "theConfiguredPasswordStillUnlocksTheVault"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "aVaultStoredAsAPinStillOpensThroughThePasswordPrompt"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "aPasswordUnlockProvidesASeparatePortableBackupKey"),
    (PACKAGE + "AuthenticationFlowDeviceTest", "backgroundTimeCountsTowardsTheInactivityRelock"),
    (PACKAGE + "AutomaticBackupDeviceTest", "separatePasswordRecordsRequireTheUnlockedVaultKeyAndSurviveFailedRecovery"),
    (PACKAGE + "AutomaticBackupDeviceTest", "onlyCommittedChangesLeaveARetryMarker"),
    (PACKAGE + "AutomaticBackupDeviceTest", "automaticProviderReadbackFailuresAndCancellationCannotReportSuccess"),
    (PACKAGE + "AutomaticBackupDeviceTest", "olderOverlappingSnapshotCannotSuppressRetryOfRevertedVault"),
    (PACKAGE + "AutomaticBackupDeviceTest", "setupAndPasswordChangesReplaceTheBackupKeyWithoutBreakingOldFiles"),
    (PACKAGE + "BackupRestoreDeviceTest", "portableRestoreWorkflowRequiresPreviewConsentAndLiveAuthorityOnAndroid"),
    (PACKAGE + "BackupRestoreDeviceTest", "portableVaultProtocolCorpusAndCryptoProvidersAgreeOnAndroid"),
    (PACKAGE + "BackupRestoreDeviceTest", "portableEntryDocumentsPreserveEveryKindAndFutureNumbersOnAndroid"),
    (PACKAGE + "BackupRestoreDeviceTest", "portableVaultFileVectorsRestoreThroughTheSameAndroidTask"),
    (PACKAGE + "BackupRestoreDeviceTest", "sharedDesktopInteropVectorsRestoreThroughAndroidTask"),
    (PACKAGE + "BackupRestoreDeviceTest", "desktopPrivacyExportRestoresChoicesThroughAndroidTask"),
    (PACKAGE + "BackupRestoreDeviceTest", "desktopSshExportRestoresThroughAndroidTask"),
    (PACKAGE + "BackupRestoreDeviceTest", "desktopNoteExportRestoresThroughAndroidTask"),
    (PACKAGE + "BackupRestoreDeviceTest", "androidCryptoProviderProducesAFileReadableByTheSharedDesktopCodec"),
    (PACKAGE + "BackupRestoreDeviceTest", "currentEncryptedBackupIsRestored"),
    (PACKAGE + "BackupRestoreDeviceTest", "aHeaderlessPre063EncryptedBackupIsRejected"),
    (PACKAGE + "BackupRestoreDeviceTest", "aWrongPasswordIsRejected"),
    (PACKAGE + "BackupRestoreDeviceTest", "aTruncatedEncryptedBackupIsRejected"),
    (PACKAGE + "BackupRestoreDeviceTest", "aMissingDocumentFailsWithoutCrashing"),
    (PACKAGE + "EntryDocumentDeviceTest", "sshKeyPairRoundTripsThroughAndroidJson"),
    (PACKAGE + "EntryDocumentDeviceTest", "secureNoteRoundTripsThroughAndroidJson"),
    (PACKAGE + "EntryDocumentDeviceTest", "totpUriRoundTripsThroughTheUriStringSerializer"),
    (PACKAGE + "EntryDocumentDeviceTest", "uriCarriesNonDefaultParametersWithoutTags"),
    (PACKAGE + "EntryDocumentDeviceTest", "hotpAndSteamEntriesRoundTrip"),
    (PACKAGE + "EntryDocumentDeviceTest", "motpUriRoundTripKeepsTheSeedButNotThePin"),
    (PACKAGE + "EntryDocumentDeviceTest", "labelsWithSpacesAndColonsSurviveTheRoundTrip"),
    (PACKAGE + "EntryDocumentDeviceTest", "platformJsonParsesAndReserializesTheStoredDocument"),
    (PACKAGE + "EntryDocumentDeviceTest", "destroyedEntriesDoNotSerialize"),
    (PACKAGE + "InterchangeCodecDeviceTest", "browserCsvRoundTripRetainsUnknownColumnsAndQuotedSecrets"),
    (PACKAGE + "InterchangeCodecDeviceTest", "migrationAndOtpUseSharedValidationAndConsumeNativePendingOwnershipOnce"),
    (PACKAGE + "GoogleMigrationDeviceTest", "multipartAccountsAreSavedTogetherAndDuplicatesAreSkipped"),
    (PACKAGE + "GoogleMigrationDeviceTest", "activityRequiresConfirmationAndRelockDismissesStaleBatches"),
}


def expected_cases(suite: str = "all") -> set[tuple[str, str]]:
    if suite == "all":
        return EXPECTED
    if suite == "backups":
        return {case for case in EXPECTED if case[0] == PACKAGE + "AutomaticBackupDeviceTest"}
    raise ValueError("Unknown device suite")


def check(directory: Path, suite: str = "all") -> list[str]:
    expected = expected_cases(suite)
    errors = []
    passed = set()
    files = sorted(directory.rglob("*.xml")) if directory.is_dir() else []
    if not files:
        return ["No instrumentation XML reports found; a build/type-check is not a device-test pass."]
    for file in files:
        try:
            root = ET.parse(file).getroot()
        except (ET.ParseError, OSError):
            errors.append(f"Unreadable instrumentation report: {file.name}")
            continue
        for case in root.iter("testcase"):
            identity = (case.get("classname", ""), case.get("name", ""))
            if any(case.find(tag) is not None for tag in ("failure", "error", "skipped")):
                errors.append(f"Instrumentation case did not pass: {identity[0]}.{identity[1]}")
            elif identity in expected:
                passed.add(identity)
    for classname, method in sorted(expected - passed):
        errors.append(f"Missing passing device test: {classname}.{method}")
    return errors


def annotations(directory: Path, limit: int = 10) -> list[str]:
    """`::error` lines naming the cases that did not pass, with the exception and the first app frame.

    A failing emulator run otherwise shows only "exit code 1", and its reports are artifacts that not
    every reader of the Checks tab can download. GitHub keeps ten annotations per step.
    """
    def escape(text: str) -> str:
        return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")

    found = []
    for file in sorted(directory.rglob("*.xml")) if directory.is_dir() else []:
        try:
            root = ET.parse(file).getroot()
        except (ET.ParseError, OSError):
            continue
        for case in root.iter("testcase"):
            node = next((case.find(tag) for tag in ("failure", "error") if case.find(tag) is not None), None)
            if node is None:
                continue
            lines = [line.strip() for line in (node.get("message") or node.text or "").splitlines() if line.strip()]
            summary = lines[:1] + [line for line in lines[1:] if line.startswith("at " + PACKAGE)][:1]
            title = f"{case.get('classname', '').removeprefix(PACKAGE)}.{case.get('name', '')}"
            found.append(f"::error title={escape(title)}::{escape(' | '.join(summary) or node.tag)[:900]}")
    if not found:
        found = [f"::error title=Device tests::{escape(error)}" for error in check(directory)]
    return found[:limit]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--suite", choices=("all", "backups"), default="all")
    parser.add_argument("--annotate", action="store_true", help="publish the failing cases as annotations")
    args = parser.parse_args()
    if args.annotate:
        print("\n".join(annotations(args.directory)))
        sys.exit(0)
    errors = check(args.directory, args.suite)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        sys.exit(1)
    print(f"All {len(expected_cases(args.suite))} selected {args.suite} device tests executed successfully.")
