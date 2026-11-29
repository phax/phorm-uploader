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
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.base.version.Version;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.phive.ves.engine.load.VESLoader;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesLicenseType;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesType;
import com.helger.phive.ves.v10.VesXsdType;
import com.helger.phive.xml.zip.InMemoryZipContent;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * The service behind the wizard "Publish XSD": an XML Schema (a single <code>.xsd</code> or a
 * <code>.zip</code> with the XML Schema and everything it includes or imports) is uploaded as
 * resource and a VES that refers to it is generated and uploaded. The target is a repository, so
 * nothing is built-in here.
 * <ul>
 * <li>{@link #plan(XsdWizardRequest)} is the check (dry run): nothing is written.</li>
 * <li>{@link #commit(XsdWizardRequest, boolean)} checks again under the write lock of the
 * repository, writes the resource first and the VES last, always through the
 * {@link UploadService} (WORM policy, content checks, audit). The write lock is held for the whole
 * sequence.</li>
 * </ul>
 * There is no transaction. An artefact that already exists with identical content (same SHA-256)
 * counts as done, so a wizard run that stopped after the resource can be repeated with the same
 * input. The VES is generated from the model of phive, not from text, and its content depends on
 * the input only, so the same input always yields the same bytes.
 *
 * @author Philip Helger
 */
public final class XsdWizardService
{
  /** The audit action of a commit attempt */
  public static final String AUDIT_ACTION = "xsd-wizard";

  private static final Logger LOGGER = LoggerFactory.getLogger (XsdWizardService.class);

  private final RepositoryRegistry m_aRegistry;
  private final UploadService m_aUploadService;
  private final long m_nLockTimeoutMillis;
  private final long m_nZipMaxUnzippedSize;
  private final int m_nZipMaxEntryCount;

  /**
   * Constructor
   *
   * @param aRegistry
   *        The repository registry. May not be <code>null</code>.
   * @param aUploadService
   *        The service that writes the artefacts. It must use the same registry. May not be
   *        <code>null</code>.
   * @param nLockTimeoutMillis
   *        The maximum duration in milliseconds to wait for the write lock of a repository.
   * @param nZipMaxUnzippedSize
   *        The maximum number of bytes of all entries of an uploaded ZIP together.
   * @param nZipMaxEntryCount
   *        The maximum number of entries of an uploaded ZIP.
   */
  public XsdWizardService (@NonNull final RepositoryRegistry aRegistry,
                           @NonNull final UploadService aUploadService,
                           final long nLockTimeoutMillis,
                           final long nZipMaxUnzippedSize,
                           final int nZipMaxEntryCount)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    ValueEnforcer.notNull (aUploadService, "UploadService");
    m_aRegistry = aRegistry;
    m_aUploadService = aUploadService;
    m_nLockTimeoutMillis = nLockTimeoutMillis;
    m_nZipMaxUnzippedSize = nZipMaxUnzippedSize;
    m_nZipMaxEntryCount = nZipMaxEntryCount;
  }

  /**
   * @return A service on the global repository registry with the limits of the configuration.
   */
  @NonNull
  public static XsdWizardService createDefault ()
  {
    return new XsdWizardService (RepositoryRegistry.getInstance (),
                                 UploadService.createDefault (),
                                 AppSettings.getUploadLockTimeoutMillis (),
                                 AppSettings.getUploadZipMaxUnzippedSize (),
                                 AppSettings.getUploadZipMaxEntryCount ());
  }

  /**
   * Check the uploaded content, depending on the resource type. For a ZIP the main XML Schema is
   * determined and returned.
   *
   * @return The unified path of the main XSD in the ZIP, <code>null</code> for a single XSD or on
   *         error.
   */
  @Nullable
  private String _checkContent (@NonNull final UploadContentValidator aValidator,
                                @NonNull final XsdWizardRequest aRequest,
                                @NonNull final String sResourceType,
                                @NonNull final ICommonsList <String> aErrors,
                                @NonNull final ICommonsList <String> aWarnings,
                                @NonNull final ICommonsList <String> aInfos,
                                @NonNull final ICommonsList <String> aXsdEntries)
  {
    final byte [] aContent = aRequest.getContent ();
    final String sFileExt = aRequest.getFileExt ();

    // Same check as the upload of this file
    final ICommonsList <String> aDetails = new CommonsArrayList <> ();
    try
    {
      if (!UploadService.validateContent (aValidator, sFileExt, aContent, aDetails))
      {
        aErrors.add ("The file is not valid:");
        aErrors.addAll (aDetails);
        return null;
      }
      aWarnings.addAll (aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to check the XSD wizard upload: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      aErrors.add ("The file could not be checked");
      return null;
    }

    if ("xsd".equals (sResourceType))
    {
      // Single XSD: no references
      final int nErrors = aErrors.size ();
      XsdReferenceChecker.checkSingleXsd (aContent, aErrors);
      if (aErrors.size () > nErrors)
        return null;
      if (StringHelper.isNotEmpty (aRequest.getMain ()))
        aWarnings.add ("The main XML Schema is ignored for a single XSD");
      return null;
    }

    // ZIP
    final ErrorList aZipErrors = new ErrorList ();
    final InMemoryZipContent aZip;
    try (final InputStream aIS = new NonBlockingByteArrayInputStream (aContent))
    {
      aZip = InMemoryZipContent.readZip (aIS, m_nZipMaxUnzippedSize, m_nZipMaxEntryCount, "The ZIP", aZipErrors);
    }
    catch (final IOException | RuntimeException ex)
    {
      aErrors.add ("The ZIP could not be read");
      return null;
    }
    if (aZip == null)
    {
      XsdReferenceChecker.addAll (aZipErrors, aErrors);
      if (aErrors.isEmpty ())
        aErrors.add ("The ZIP could not be read");
      return null;
    }

    aXsdEntries.addAll (XsdReferenceChecker.getAllXsdEntries (aZip));
    if (aXsdEntries.isEmpty ())
    {
      aErrors.add ("The ZIP contains no XML Schema (file extension .xsd)");
      return null;
    }

    String sMain = InMemoryZipContent.getUnifiedPath (aRequest.getMain ());
    if (StringHelper.isEmpty (sMain))
    {
      if (aXsdEntries.size () == 1)
      {
        sMain = InMemoryZipContent.getUnifiedPath (aXsdEntries.getFirstOrNull ());
        aInfos.add ("The ZIP contains exactly one XML Schema, '" +
                    aXsdEntries.getFirstOrNull () +
                    "' is used as main XML Schema");
      }
      else
      {
        aErrors.add ("The ZIP contains " +
                     aXsdEntries.size () +
                     " XML Schemas: select the main XML Schema, the one that includes or imports the others");
        return null;
      }
    }
    if (!aZip.containsEntry (sMain))
    {
      aErrors.add ("The ZIP does not contain the main XML Schema '" + sMain + "'");
      return null;
    }
    if (!sMain.toLowerCase (Locale.ROOT).endsWith (".xsd"))
    {
      aErrors.add ("The main XML Schema '" + sMain + "' must have the file extension .xsd");
      return null;
    }

    final int nErrors = aErrors.size ();
    XsdReferenceChecker.checkZip (aZip, sMain, aErrors, aWarnings);
    if (aErrors.size () > nErrors)
      return null;
    // The unified path has a leading slash, the VES contains the path as in the ZIP
    final String sMainInVES = sMain.startsWith ("/") ? sMain.substring (1) : sMain;
    aInfos.add ("The ZIP has " +
                aZip.getEntryCount () +
                " entries, " +
                aZip.getTotalUncompressedBytes () +
                " bytes unzipped; all references of the XML Schemas are resolved inside the ZIP");
    return sMainInVES;
  }

  @NonNull
  private static VesType _createVES (@NonNull final XsdWizardRequest aRequest,
                                     @NonNull final DVRCoordinate aVesCoord,
                                     @NonNull final DVRCoordinate aResCoord,
                                     @NonNull final String sResourceType,
                                     @Nullable final String sMain,
                                     @Nullable final DVRCoordinate aRequires,
                                     @NonNull final ICommonsList <String> aErrors)
  {
    final VesType ret = WizardSupport.createVesBase (aRequest, aVesCoord, aRequires, aErrors);

    final VesResourceType aRes = new VesResourceType ();
    aRes.setGroupId (aResCoord.getGroupID ());
    aRes.setArtifactId (aResCoord.getArtifactID ());
    aRes.setVersion (WizardSupport.canonicalVersion (aResCoord));
    aRes.setType (sResourceType);
    final VesXsdType aXsd = new VesXsdType ();
    aXsd.setResource (aRes);
    if ("zip".equals (sResourceType))
      aXsd.setMain (sMain);
    ret.setXsd (aXsd);
    return ret;
  }

  @NonNull
  private WizardPlan _plan (@NonNull final RepositoryEntry aEntry, @NonNull final XsdWizardRequest aRequest)
  {
    final ICommonsList <String> aErrors = new CommonsArrayList <> ();
    final ICommonsList <String> aWarnings = new CommonsArrayList <> ();
    final ICommonsList <String> aInfos = new CommonsArrayList <> ();
    final ICommonsList <String> aXsdEntries = new CommonsArrayList <> ();
    final ICommonsList <WizardPlanItem> aItems = new CommonsArrayList <> ();
    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    final String sRepoID = aEntry.getID ();

    if (aEntry.getWritable () == ERepositoryAccess.NO || !aStorage.canWrite ())
      aErrors.add ("The repository '" + sRepoID + "' is not writable (see the page 'Repositories')");

    // The version suggestion is also useful if the input is not yet complete
    final VersionSuggestion aSuggestion = WizardSupport.createSuggestion (aEntry,
                                                                         aRequest.getGroupID (),
                                                                         aRequest.getArtifactID ());

    // Coordinates
    final DVRCoordinate aVesCoord = WizardSupport.parseCoordinate ("VES",
                                                      aRequest.getGroupID (),
                                                      aRequest.getArtifactID (),
                                                      aRequest.getVersion (),
                                                      aErrors);
    final DVRCoordinate aResCoord = WizardSupport.parseCoordinate ("resource",
                                                      aRequest.getGroupID (),
                                                      aRequest.getResourceArtifactID (),
                                                      aRequest.getResourceVersion (),
                                                      aErrors);
    if (aRequest.getName () == null)
      aErrors.add ("The name of the VES is missing");
    if (aVesCoord != null &&
        aResCoord != null &&
        aVesCoord.getArtifactID ().equals (aResCoord.getArtifactID ()))
      aErrors.add ("The artifact ID of the resource must differ from the artifact ID of the VES");

    // File
    final String sResourceType = aRequest.getResourceType ();
    if (aRequest.getFileName () == null)
      aErrors.add ("No file was selected");
    else
      if (sResourceType == null)
        aErrors.add ("The file extension must be .xsd (a single XML Schema) or .zip (XML Schemas with all the files they include or import)");
      else
        if (aRequest.getContent ().length == 0)
          aErrors.add ("The file is empty");
        else
          if (aRequest.getContent ().length > m_aUploadService.getMaxSize ())
            aErrors.add ("The file has " +
                         aRequest.getContent ().length +
                         " bytes but at most " +
                         m_aUploadService.getMaxSize () +
                         " bytes are allowed");

    // Requires: a VES of the same repository or a rule set built into phorm
    final DVRCoordinate aRequires = WizardSupport.checkRequires (aRequest,
                                                                  aVesCoord,
                                                                  aStorage,
                                                                  sRepoID,
                                                                  m_aUploadService.getBuiltInResolver (),
                                                                  aErrors,
                                                                  aInfos);

    // Content of the file
    final UploadContentValidator aValidator = m_aUploadService.createContentValidator (aStorage);
    String sMain = null;
    if (aErrors.isEmpty ())
      sMain = _checkContent (aValidator, aRequest, sResourceType, aErrors, aWarnings, aInfos, aXsdEntries);

    // The VES and its check against the repository, where the resource is not yet written
    String sVesXml = null;
    if (aErrors.isEmpty () && aVesCoord != null && aResCoord != null)
    {
      final VesType aVes = _createVES (aRequest, aVesCoord, aResCoord, sResourceType, sMain, aRequires, aErrors);
      if (aErrors.isEmpty ())
      {
        final byte [] aVesBytes = WizardSupport.marshalVES (aVes);
        if (aVesBytes == null)
          aErrors.add ("The VES could not be generated");
        else
        {
          sVesXml = new String (aVesBytes, StandardCharsets.UTF_8);
          final byte [] aVesSha256 = WizardSupport.sha256 (aVesBytes);
          final byte [] aResBytes = aRequest.getContent ();
          final byte [] aResSha256 = WizardSupport.sha256 (aResBytes);
          final String sResExt = aRequest.getFileExt ();

          // The same checks as ph-scuba runs on upload of a VES, on a view of the repository that
          // contains the resource already
          final PendingArtefactsOverlayStorage aOverlay = new PendingArtefactsOverlayStorage (aStorage).addPending (RepoStorageKeyOfArtefact.of (aResCoord,
                                                                                                                                              sResExt),
                                                                                                                    aResBytes,
                                                                                                                    aResSha256);
          final ICommonsList <String> aDetails = new CommonsArrayList <> ();
          try
          {
            if (!UploadService.validateContent (m_aUploadService.createContentValidator (aOverlay),
                                                VESLoader.FILE_EXT_VES,
                                                aVesBytes,
                                                aDetails))
            {
              aErrors.add ("The generated VES is not valid:");
              aErrors.addAll (aDetails);
            }
            else
              aWarnings.addAll (aDetails);
          }
          catch (final IOException | RuntimeException ex)
          {
            LOGGER.warn ("Failed to check the generated VES: " + ex.getClass ().getName () + " - " + ex.getMessage ());
            aErrors.add ("The generated VES could not be checked: " +
                         ex.getClass ().getSimpleName () +
                         (ex.getMessage () == null ? "" : " - " + ex.getMessage ()));
          }

          if (aErrors.isEmpty ())
          {
            // Resource first, VES last
            aItems.add (new WizardPlanItem (false,
                                               aResCoord.getAsSingleID (),
                                               sResExt,
                                               aResBytes.length,
                                               StringHex.getHexEncoded (aResSha256),
                                               WizardSupport.getState (aStorage,
                                                          aResCoord,
                                                          sResExt,
                                                          StringHex.getHexEncoded (aResSha256))));
            aItems.add (new WizardPlanItem (true,
                                               aVesCoord.getAsSingleID (),
                                               VESLoader.FILE_EXT_VES,
                                               aVesBytes.length,
                                               StringHex.getHexEncoded (aVesSha256),
                                               WizardSupport.getState (aStorage,
                                                          aVesCoord,
                                                          VESLoader.FILE_EXT_VES,
                                                          StringHex.getHexEncoded (aVesSha256))));
            for (final WizardPlanItem aItem : aItems)
              if (aItem.getState () == EWizardItemState.CONFLICT)
                aErrors.add ("'" +
                             aItem.getCoordinate () +
                             "' (" +
                             aItem.getFileExt () +
                             ") already exists in the repository with different content and cannot be overwritten: only SNAPSHOT versions may be overwritten. Choose a new version.");
          }
        }
      }
    }

    return new WizardPlan (aErrors,
                           aWarnings,
                           aInfos,
                           aItems,
                           sVesXml,
                           aErrors.isEmpty () ? aRequest.getContent () : null,
                           sMain,
                           aXsdEntries,
                           aSuggestion);
  }

  /**
   * Check the input and show what would be written. Nothing is written. This method never throws.
   *
   * @param aRequest
   *        The input. May not be <code>null</code>.
   * @return The plan. Never <code>null</code>.
   */
  @NonNull
  public WizardPlan plan (@NonNull final XsdWizardRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");
    try
    {
      return m_aRegistry.withReadAccess (aRequest.getRepositoryID (), aEntry -> _plan (aEntry, aRequest));
    }
    catch (final RepositoryAccessException ex)
    {
      return WizardSupport.createErrorPlan (ex.getMessage ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the XSD wizard check: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return WizardSupport.createErrorPlan ("An unexpected error occurred");
    }
  }

  @NonNull
  private WizardResult _commit (@NonNull final RepositoryEntry aEntry,
                                @NonNull final XsdWizardRequest aRequest,
                                final boolean bConfirmOverwrite)
  {
    return WizardSupport.commitPlan (m_aUploadService,
                                     aEntry,
                                     _plan (aEntry, aRequest),
                                     bConfirmOverwrite,
                                     "The XSD and the VES are in the repository");
  }

  /**
   * Write the resource and the VES. The input is checked again first, under the write lock of the
   * repository that is held until the VES is written. This method never throws. Every attempt is
   * audited.
   *
   * @param aRequest
   *        The input. May not be <code>null</code>.
   * @param bConfirmOverwrite
   *        <code>true</code> if the user confirmed that an existing SNAPSHOT artefact is
   *        overwritten. Without it such a plan is refused.
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public WizardResult commit (@NonNull final XsdWizardRequest aRequest, final boolean bConfirmOverwrite)
  {
    ValueEnforcer.notNull (aRequest, "Request");
    WizardResult aResult;
    try
    {
      aResult = m_aRegistry.withWriteAccess (aRequest.getRepositoryID (),
                                             m_nLockTimeoutMillis,
                                             aEntry -> _commit (aEntry, aRequest, bConfirmOverwrite));
    }
    catch (final RepositoryAccessException ex)
    {
      aResult = new WizardResult (EWizardOutcome.REFUSED,
                                     ex.getMessage () + " - nothing was written",
                                     WizardSupport.createErrorPlan (ex.getMessage ()),
                                     new CommonsArrayList <> ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the XSD wizard commit: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      aResult = new WizardResult (EWizardOutcome.FAILED,
                                     "An unexpected error occurred",
                                     WizardSupport.createErrorPlan ("An unexpected error occurred"),
                                     new CommonsArrayList <> ());
    }
    WizardSupport.audit (AUDIT_ACTION, aRequest.getRepositoryID (), aResult);
    return aResult;
  }

  /**
   * Suggest the next version of an artefact in a repository.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sGroupID
   *        The group ID. May be <code>null</code>.
   * @param sArtifactID
   *        The artifact ID. May be <code>null</code>.
   * @return <code>null</code> if the repository or the artifact is not known.
   */
  @Nullable
  public VersionSuggestion suggestVersion (@Nullable final String sRepositoryID,
                                           @Nullable final String sGroupID,
                                           @Nullable final String sArtifactID)
  {
    return WizardSupport.suggestVersion (m_aRegistry, sRepositoryID, sGroupID, sArtifactID);
  }

  /**
   * Read the values of an existing VES to prefill the form. Only a VES with an XSD (no Schematron,
   * no EDIFACT) in the selected repository can be used. This method never throws.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVesCoordinate
   *        The VES as <code>groupID:artifactID:version</code>. May be <code>null</code>.
   * @return Never <code>null</code>
   */
  @NonNull
  public WizardPrefill loadPrefill (@Nullable final String sRepositoryID, @Nullable final String sVesCoordinate)
  {
    final DVRCoordinate aCoord;
    try
    {
      aCoord = UploadHelper.parseStaticCoordinate (sVesCoordinate);
    }
    catch (final IllegalArgumentException ex)
    {
      return WizardPrefill.createError ("The VES coordinate is invalid: " + ex.getMessage ());
    }

    try
    {
      return m_aRegistry.withReadAccess (sRepositoryID, aEntry -> {
        final IRepoStorageReadItem aItem = aEntry.getStorage ()
                                                 .getRepoStorage ()
                                                 .read (RepoStorageKeyOfArtefact.of (aCoord,
                                                                                     VESLoader.FILE_EXT_VES));
        if (aItem == null)
          return WizardPrefill.createError ("The repository '" +
                                               aEntry.getID () +
                                               "' contains no VES '" +
                                               aCoord.getAsSingleID () +
                                               "'");
        final VesType aVes;
        final ErrorList aReadErrors = new ErrorList ();
        try (final InputStream aIS = aItem.getContent ().getBufferedInputStream ())
        {
          final VES1Marshaller aMarshaller = new VES1Marshaller ();
          aMarshaller.readExceptionCallbacks ().removeAll ();
          aVes = aMarshaller.setCollectErrors (aReadErrors).read (aIS);
        }
        catch (final IOException ex)
        {
          return WizardPrefill.createError ("The VES could not be read");
        }
        if (aVes == null)
          return WizardPrefill.createError ("The VES '" + aCoord.getAsSingleID () + "' is not a valid VES");
        if (aVes.getXsd () == null)
          return WizardPrefill.createError ("The VES '" +
                                               aCoord.getAsSingleID () +
                                               "' has no XSD - only a VES with an XML Schema can be used for this wizard");
        final VesResourceType aRes = aVes.getXsd ().getResource ();
        if (!aVes.getGroupId ().equals (aRes.getGroupId ()))
          return WizardPrefill.createError ("The resource of the VES '" +
                                               aCoord.getAsSingleID () +
                                               "' is in a different group - the wizard needs the VES and the resource in the same group");

        String sRequires = null;
        if (aVes.getRequires () != null)
          sRequires = aVes.getRequires ().getGroupId () +
                      ":" +
                      aVes.getRequires ().getArtifactId () +
                      ":" +
                      aVes.getRequires ().getVersion ();
        final VesLicenseType aLicense = aVes.hasLicenseEntries () ? aVes.getLicenseAtIndex (0) : null;
        return new WizardPrefill (null,
                                     aVes.getGroupId (),
                                     aVes.getArtifactId (),
                                     aVes.getVersion (),
                                     aVes.getName (),
                                     aVes.getReleased () == null ? null : aVes.getReleased ().toLocalDate ().toString (),
                                     aLicense == null ? null : aLicense.getSpdxid (),
                                     aLicense == null ? null : aLicense.getValue (),
                                     sRequires,
                                     aRes.getArtifactId (),
                                     aVes.getXsd ().getMain (),
                                     null,
                                     null);
      });
    }
    catch (final RepositoryAccessException ex)
    {
      return WizardPrefill.createError (ex.getMessage ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the VES for the prefill: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return WizardPrefill.createError ("The VES could not be read");
    }
  }
}
