/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phorm.uploader.repo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.base.version.Version;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.xml.XMLOffsetDate;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.phive.ves.engine.load.VESLoader;
import com.helger.phorm.uploader.phorm.EBuiltInVESCheck;
import com.helger.phorm.uploader.phorm.PhormRequirementResolver;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesLicenseType;
import com.helger.phive.ves.v10.VesRequiresType;
import com.helger.phive.ves.v10.VesType;
import com.helger.photon.audit.AuditHelper;
import com.helger.scuba.phive.codelists.SPDXHelper;
import com.helger.security.messagedigest.EMessageDigestAlgorithm;

/**
 * Helper methods shared by the publishing wizards (XSD and Schematron/XSLT): coordinates, the state
 * of an artefact, the common part of the generated VES, and the sequence that writes the artefacts.
 *
 * @author Philip Helger
 */
final class WizardSupport
{
  private WizardSupport ()
  {}

  @NonNull
  static byte [] sha256 (@NonNull final byte [] aContent)
  {
    final MessageDigest aMD = EMessageDigestAlgorithm.SHA_256.createMessageDigest ();
    return aMD.digest (aContent);
  }

  /**
   * The canonical text of a version: all three numeric parts and an optional qualifier, so that
   * <code>1</code> and <code>1.0.0</code> lead to the same VES.
   */
  @NonNull
  static String canonicalVersion (@NonNull final DVRCoordinate aCoordinate)
  {
    final Version aVersion = aCoordinate.getVersionObj ().getStaticVersion ();
    String ret = aVersion.getAsStringMajorMinorMicro ();
    if (aVersion.hasQualifier ())
      ret += "-" + aVersion.getQualifier ();
    return ret;
  }

  @Nullable
  static DVRCoordinate parseCoordinate (@NonNull final String sLabel,
                                        @Nullable final String sGroupID,
                                        @Nullable final String sArtifactID,
                                        @Nullable final String sVersion,
                                        @NonNull final ICommonsList <String> aErrors)
  {
    boolean bValid = true;
    if (sGroupID == null)
    {
      aErrors.add ("The group ID of the " + sLabel + " is missing");
      bValid = false;
    }
    if (sArtifactID == null)
    {
      aErrors.add ("The artifact ID of the " + sLabel + " is missing");
      bValid = false;
    }
    if (sVersion == null)
    {
      aErrors.add ("The version of the " + sLabel + " is missing");
      bValid = false;
    }
    if (!bValid)
      return null;
    try
    {
      return UploadHelper.parseStaticCoordinate (sGroupID + ":" + sArtifactID + ":" + sVersion);
    }
    catch (final IllegalArgumentException ex)
    {
      aErrors.add ("The coordinate of the " + sLabel + " is invalid: " + ex.getMessage ());
      return null;
    }
  }

  /**
   * Determine the state of an artefact to write, compared to the repository.
   */
  @NonNull
  static EWizardItemState getState (@NonNull final IRepoStorageWithToc aStorage,
                                    @NonNull final DVRCoordinate aCoordinate,
                                    @NonNull final String sFileExt,
                                    @NonNull final String sSha256)
  {
    final RepoStorageKeyOfArtefact aKey = RepoStorageKeyOfArtefact.of (aCoordinate, sFileExt);
    if (!aStorage.exists (aKey))
      return EWizardItemState.NEW;

    // Same content?
    String sExistingSha256 = null;
    final byte [] aHash = aStorage.readHashValue (aKey);
    if (aHash != null)
      sExistingSha256 = StringHex.getHexEncoded (aHash);
    else
    {
      // No hash file - calculate it
      final IRepoStorageReadItem aItem = aStorage.read (aKey);
      if (aItem != null)
        try (final InputStream aIS = aItem.getContent ().getInputStream ())
        {
          sExistingSha256 = UploadHelper.getSha256Hex (aIS.readAllBytes ());
        }
        catch (final IOException ex)
        {
          // Handled like different content
        }
    }
    if (sSha256.equalsIgnoreCase (sExistingSha256))
      return EWizardItemState.IDENTICAL;
    return WormPolicy.isOverwriteAllowed (aCoordinate, sFileExt) ? EWizardItemState.OVERWRITE
                                                                 : EWizardItemState.CONFLICT;
  }

  /**
   * Check the optional base VES: it must be a static coordinate and exist either in the target
   * repository or - if phorm is connected - as a rule set built into phorm.
   *
   * @return The coordinate of the base VES or <code>null</code> if there is none or on error (then
   *         the error list contains the reason).
   */
  @Nullable
  static DVRCoordinate checkRequires (@NonNull final AbstractWizardRequest aRequest,
                                      @Nullable final DVRCoordinate aVesCoord,
                                      @NonNull final IRepoStorageWithToc aStorage,
                                      @NonNull final String sRepoID,
                                      @Nullable final PhormRequirementResolver aBuiltInResolver,
                                      @NonNull final ICommonsList <String> aErrors,
                                      @NonNull final ICommonsList <String> aInfos)
  {
    if (aRequest.getRequires () == null)
      return null;

    DVRCoordinate aRequires = null;
    try
    {
      aRequires = UploadHelper.parseStaticCoordinate (aRequest.getRequires ());
    }
    catch (final IllegalArgumentException ex)
    {
      aErrors.add ("The base VES '" +
                   aRequest.getRequires () +
                   "' is invalid - use groupID:artifactID:version (" +
                   ex.getMessage () +
                   ")");
    }
    if (aRequires != null)
    {
      if (aVesCoord != null && aRequires.getAsSingleID ().equals (aVesCoord.getAsSingleID ()))
        aErrors.add ("A VES cannot require itself");
      else
        if (aStorage.exists (RepoStorageKeyOfArtefact.of (aRequires, VESLoader.FILE_EXT_VES)))
          aInfos.add ("The base VES '" + aRequires.getAsSingleID () + "' is contained in the repository '" + sRepoID + "'");
        else
        {
          // Not in the repository: maybe a rule set built into phorm
          final EBuiltInVESCheck eBuiltIn = aBuiltInResolver == null ? null : aBuiltInResolver.check (aRequires);
          if (eBuiltIn == EBuiltInVESCheck.FOUND)
            aInfos.add ("The base VES '" + aRequires.getAsSingleID () + "' is a rule set built into phorm");
          else
            if (eBuiltIn == EBuiltInVESCheck.NOT_FOUND)
              aErrors.add ("The base VES '" +
                           aRequires.getAsSingleID () +
                           "' exists neither in the repository '" +
                           sRepoID +
                           "' nor as a rule set built into phorm");
            else
              aErrors.add ("The base VES '" +
                           aRequires.getAsSingleID () +
                           "' does not exist in the repository '" +
                           sRepoID +
                           "'. " +
                           (eBuiltIn == null ? "The connection to phorm is not configured, so the rule sets built into phorm cannot be used as base."
                                             : "The rule sets built into phorm cannot be checked right now: " +
                                               aBuiltInResolver.getUnavailableMessage ()));
        }
    }
    return aRequires;
  }

  /**
   * @return The version suggestion for an artifact of a repository, <code>null</code> if the
   *         artifact is not specified or not known.
   */
  @Nullable
  static VersionSuggestion createSuggestion (@NonNull final RepositoryEntry aEntry,
                                             @Nullable final String sGroupID,
                                             @Nullable final String sArtifactID)
  {
    if (sGroupID == null || sArtifactID == null)
      return null;
    try
    {
      return VersionSuggestion.create (RepositoryBrowser.getVersions (aEntry, sGroupID, sArtifactID));
    }
    catch (final RepositoryBrowseException | IllegalArgumentException ex)
    {
      return null;
    }
  }

  /**
   * Suggest the next version of an artefact in a repository.
   *
   * @return <code>null</code> if the repository or the artifact is not known.
   */
  @Nullable
  static VersionSuggestion suggestVersion (@NonNull final RepositoryRegistry aRegistry,
                                           @Nullable final String sRepositoryID,
                                           @Nullable final String sGroupID,
                                           @Nullable final String sArtifactID)
  {
    if (StringHelper.isEmpty (sGroupID) || StringHelper.isEmpty (sArtifactID))
      return null;
    try
    {
      return aRegistry.withReadAccess (sRepositoryID,
                                       aEntry -> VersionSuggestion.create (RepositoryBrowser.getVersions (aEntry,
                                                                                                         sGroupID,
                                                                                                         sArtifactID)));
    }
    catch (final RepositoryAccessException | RepositoryBrowseException | IllegalArgumentException ex)
    {
      return null;
    }
  }

  @NonNull
  static WizardPlan createErrorPlan (@NonNull final String sError)
  {
    final ICommonsList <String> aErrors = new CommonsArrayList <> ();
    aErrors.add (sError);
    return new WizardPlan (aErrors,
                           new CommonsArrayList <> (),
                           new CommonsArrayList <> (),
                           new CommonsArrayList <> (),
                           null,
                           null,
                           null,
                           new CommonsArrayList <> (),
                           null);
  }

  @NonNull
  static String describe (@NonNull final UploadResult aResult)
  {
    final StringBuilder aSB = new StringBuilder (aResult.getOutcome ().getDisplayText ()).append (": ")
                                                                                         .append (aResult.getMessage ());
    for (final String sDetail : aResult.getAllDetails ())
      aSB.append (" - ").append (sDetail);
    return aSB.toString ();
  }

  /**
   * Create the common part of the VES: coordinate, name, release date, license and the base VES.
   * The type specific part (XSD or Schematron) is added by the caller.
   */
  @NonNull
  static VesType createVesBase (@NonNull final AbstractWizardRequest aRequest,
                                @NonNull final DVRCoordinate aVesCoord,
                                @Nullable final DVRCoordinate aRequires,
                                @NonNull final ICommonsList <String> aErrors)
  {
    final VesType ret = new VesType ();
    ret.setGroupId (aVesCoord.getGroupID ());
    ret.setArtifactId (aVesCoord.getArtifactID ());
    ret.setVersion (canonicalVersion (aVesCoord));
    ret.setName (aRequest.getName ());

    if (aRequest.getReleased () != null)
    {
      try
      {
        ret.setReleased (XMLOffsetDate.of (LocalDate.parse (aRequest.getReleased ())));
      }
      catch (final DateTimeParseException ex)
      {
        aErrors.add ("The release date '" + aRequest.getReleased () + "' is invalid - use the format yyyy-MM-dd");
      }
    }

    String sLicenseName = aRequest.getLicenseName ();
    final String sLicenseSpdxID = aRequest.getLicenseSpdxID ();
    if (sLicenseSpdxID != null && sLicenseName == null)
    {
      sLicenseName = SPDXHelper.getSpdxNameOfID (sLicenseSpdxID);
      if (sLicenseName == null)
        aErrors.add ("The license SPDX ID '" +
                     sLicenseSpdxID +
                     "' is not contained in the SPDX list version " +
                     SPDXHelper.getListVersion ());
    }
    if (sLicenseName != null)
    {
      final VesLicenseType aLicense = new VesLicenseType ();
      aLicense.setValue (sLicenseName);
      aLicense.setSpdxid (sLicenseSpdxID);
      ret.addLicense (aLicense);
    }

    if (aRequires != null)
    {
      final VesRequiresType aReq = new VesRequiresType ();
      aReq.setGroupId (aRequires.getGroupID ());
      aReq.setArtifactId (aRequires.getArtifactID ());
      aReq.setVersion (canonicalVersion (aRequires));
      ret.setRequires (aReq);
    }
    return ret;
  }

  /**
   * @return The VES as formatted XML in UTF-8, <code>null</code> if it could not be serialised.
   */
  static byte @Nullable [] marshalVES (@NonNull final VesType aVes)
  {
    final VES1Marshaller aMarshaller = new VES1Marshaller ();
    aMarshaller.setFormattedOutput (true);
    return aMarshaller.getAsBytes (aVes);
  }

  /**
   * Write the artefacts of a plan: the resource first, the VES last, always through the upload
   * service (WORM policy, content checks, audit). Identical artefacts count as done. The caller
   * must hold the write lock of the repository.
   *
   * @param aUploadService
   *        The service that writes. May not be <code>null</code>.
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param aPlan
   *        The plan that was created under the same lock. May not be <code>null</code>.
   * @param bConfirmOverwrite
   *        <code>true</code> if the user confirmed the overwrite of SNAPSHOT artefacts.
   * @param sDoneMessage
   *        The message if everything is in the repository. May not be <code>null</code>.
   * @return Never <code>null</code>.
   */
  @NonNull
  static WizardResult commitPlan (@NonNull final UploadService aUploadService,
                                  @NonNull final RepositoryEntry aEntry,
                                  @NonNull final WizardPlan aPlan,
                                  final boolean bConfirmOverwrite,
                                  @NonNull final String sDoneMessage)
  {
    final ICommonsList <WizardStepResult> aSteps = new CommonsArrayList <> ();
    if (!aPlan.isOK ())
      return new WizardResult (EWizardOutcome.REFUSED, "The checks failed - nothing was written", aPlan, aSteps);
    if (aPlan.isOverwriteConfirmationNeeded () && !bConfirmOverwrite)
      return new WizardResult (EWizardOutcome.REFUSED,
                               "An existing SNAPSHOT artefact would be overwritten: confirm that - nothing was written",
                               aPlan,
                               aSteps);

    final ICommonsList <WizardPlanItem> aItems = aPlan.getAllItems ();
    boolean bAnyWritten = false;
    boolean bFailed = false;
    for (final WizardPlanItem aItem : aItems)
    {
      if (bFailed)
      {
        aSteps.add (new WizardStepResult (aItem, EWizardStepState.SKIPPED, "A previous step failed"));
        continue;
      }
      if (aItem.getState () == EWizardItemState.IDENTICAL)
      {
        aSteps.add (new WizardStepResult (aItem, EWizardStepState.ALREADY_PRESENT, null));
        continue;
      }

      final byte [] aContent = aItem.isVES () ? aPlan.getVesXml ().getBytes (StandardCharsets.UTF_8)
                                              : aPlan.getResourceBytes ();
      // The upload service checks the size, hash, WORM policy and content again and audits
      final UploadResult aResult = aUploadService.upload (new UploadRequest (aEntry.getID (),
                                                                             aItem.getCoordinate (),
                                                                             "artefact" + aItem.getFileExt (),
                                                                             aContent.length,
                                                                             () -> aContent,
                                                                             aItem.getSha256 (),
                                                                             false,
                                                                             aItem.isVES ()));
      if (aResult.getOutcome () == EUploadOutcome.UPLOADED)
      {
        bAnyWritten = true;
        aSteps.add (new WizardStepResult (aItem, EWizardStepState.DONE, aResult.getMessage ()));
      }
      else
      {
        bFailed = true;
        aSteps.add (new WizardStepResult (aItem, EWizardStepState.FAILED, describe (aResult)));
      }
    }

    if (!bFailed)
      return new WizardResult (EWizardOutcome.COMPLETED,
                               aPlan.isNothingToDo () ? "Everything was already present - nothing was written"
                                                      : sDoneMessage,
                               aPlan,
                               aSteps);
    if (bAnyWritten)
      return new WizardResult (EWizardOutcome.PARTIAL,
                               "The resource was written but not everything. Run the wizard again with the same input to complete it",
                               aPlan,
                               aSteps);
    return new WizardResult (EWizardOutcome.FAILED, "Nothing was written", aPlan, aSteps);
  }

  /**
   * Audit a commit attempt. No content, no texts of the user except the coordinates.
   *
   * @param sAction
   *        The audit action. May not be <code>null</code>.
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @param aExtraArgs
   *        Additional audit arguments, e.g. the hash of the original input.
   */
  static void audit (@NonNull final String sAction,
                     @Nullable final String sRepositoryID,
                     @NonNull final WizardResult aResult,
                     @NonNull final Object... aExtraArgs)
  {
    final ICommonsList <WizardPlanItem> aItems = aResult.getPlan ().getAllItems ();
    final Object [] aArgs = new Object [3 + aExtraArgs.length];
    aArgs[0] = sRepositoryID == null ? "" : sRepositoryID;
    aArgs[1] = aItems.isEmpty () ? "" : aItems.getLastOrNull ().getCoordinate ();
    aArgs[2] = aResult.getOutcome ().name ();
    System.arraycopy (aExtraArgs, 0, aArgs, 3, aExtraArgs.length);
    if (aResult.getOutcome ().isSuccess ())
      AuditHelper.onAuditExecuteSuccess (sAction, aArgs);
    else
      AuditHelper.onAuditExecuteFailure (sAction, aArgs);
  }
}
