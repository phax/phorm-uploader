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
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.EWizardMessageText;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The service behind the wizard "Publish XSD": an XML Schema (a single <code>.xsd</code> or a
 * <code>.zip</code> with the XML Schema and everything it includes or imports) is uploaded as
 * resource and a VES that refers to it is generated and uploaded. The target is a repository, so
 * nothing is built-in here.
 * <ul>
 * <li>{@link #plan(XsdWizardRequest)} is the check (dry run): nothing is written.</li>
 * <li>{@link #commit(XsdWizardRequest, boolean)} checks again under the write lock of the
 * repository, writes the resource first and the VES last, always through the {@link UploadService}
 * (WORM policy, content checks, audit). The write lock is held for the whole sequence.</li>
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
                                @NonNull final ICommonsList <LocalizedMessage> aErrors,
                                @NonNull final ICommonsList <LocalizedMessage> aWarnings,
                                @NonNull final ICommonsList <LocalizedMessage> aInfos,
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
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_FILE_NOT_VALID));
        WizardSupport.addAllPlain (aErrors, aDetails);
        return null;
      }
      WizardSupport.addAllPlain (aWarnings, aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to check the XSD wizard upload: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_FILE_NOT_CHECKED));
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
        aWarnings.add (LocalizedMessage.of (EWizardMessageText.XSD_MAIN_IGNORED));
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
      aErrors.add (LocalizedMessage.of (EWizardMessageText.ZIP_NOT_READ));
      return null;
    }
    if (aZip == null)
    {
      XsdReferenceChecker.addAll (aZipErrors, aErrors);
      if (aErrors.isEmpty ())
        aErrors.add (LocalizedMessage.of (EWizardMessageText.ZIP_NOT_READ));
      return null;
    }

    aXsdEntries.addAll (XsdReferenceChecker.getAllXsdEntries (aZip));
    if (aXsdEntries.isEmpty ())
    {
      aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_NONE));
      return null;
    }

    String sMain = InMemoryZipContent.getUnifiedPath (aRequest.getMain ());
    if (StringHelper.isEmpty (sMain))
    {
      if (aXsdEntries.size () != 1)
      {
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_MANY, Integer.toString (aXsdEntries.size ())));
        return null;
      }
      sMain = InMemoryZipContent.getUnifiedPath (aXsdEntries.getFirstOrNull ());
      aInfos.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_ONE, aXsdEntries.getFirstOrNull ()));
    }
    if (!aZip.containsEntry (sMain))
    {
      aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_NO_MAIN, sMain));
      return null;
    }
    if (!sMain.toLowerCase (Locale.ROOT).endsWith (".xsd"))
    {
      aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_MAIN_WRONG_EXT, sMain));
      return null;
    }

    final int nErrors = aErrors.size ();
    XsdReferenceChecker.checkZip (aZip, sMain, aErrors, aWarnings);
    if (aErrors.size () > nErrors)
      return null;
    // The unified path has a leading slash, the VES contains the path as in the ZIP
    final String sMainInVES = sMain.startsWith ("/") ? sMain.substring (1) : sMain;
    aInfos.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_INFO,
                                     Integer.toString (aZip.getEntryCount ()),
                                     Long.toString (aZip.getTotalUncompressedBytes ())));
    if (aRequest.getIgnoredZipEntryCount () > 0)
      aInfos.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_MACOSX_IGNORED,
                                       Integer.toString (aRequest.getIgnoredZipEntryCount ())));
    return sMainInVES;
  }

  @NonNull
  private static VesType _createVES (@NonNull final XsdWizardRequest aRequest,
                                     @NonNull final DVRCoordinate aVesCoord,
                                     @NonNull final DVRCoordinate aResCoord,
                                     @NonNull final String sResourceType,
                                     @Nullable final String sMain,
                                     @Nullable final DVRCoordinate aRequires,
                                     @NonNull final ICommonsList <LocalizedMessage> aErrors)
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
    final ICommonsList <LocalizedMessage> aErrors = new CommonsArrayList <> ();
    final ICommonsList <LocalizedMessage> aWarnings = new CommonsArrayList <> ();
    final ICommonsList <LocalizedMessage> aInfos = new CommonsArrayList <> ();
    final ICommonsList <String> aXsdEntries = new CommonsArrayList <> ();
    final ICommonsList <WizardPlanItem> aItems = new CommonsArrayList <> ();
    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    final String sRepoID = aEntry.getID ();

    if (aEntry.getWritable () == ERepositoryAccess.NO || !aStorage.canWrite ())
      aErrors.add (LocalizedMessage.of (EWizardMessageText.REPOSITORY_NOT_WRITABLE, sRepoID));

    // The version suggestion is also useful if the input is not yet complete
    final VersionSuggestion aSuggestion = WizardSupport.createSuggestion (aEntry,
                                                                          aRequest.getGroupID (),
                                                                          aRequest.getArtifactID ());

    // Coordinates
    final DVRCoordinate aVesCoord = WizardSupport.parseCoordinate (true,
                                                                   aRequest.getGroupID (),
                                                                   aRequest.getArtifactID (),
                                                                   aRequest.getVersion (),
                                                                   aErrors);
    final DVRCoordinate aResCoord = WizardSupport.parseCoordinate (false,
                                                                   aRequest.getGroupID (),
                                                                   aRequest.getResourceArtifactID (),
                                                                   aRequest.getResourceVersion (),
                                                                   aErrors);
    if (aRequest.getName () == null)
      aErrors.add (LocalizedMessage.of (EWizardMessageText.NAME_MISSING));
    if (aVesCoord != null && aResCoord != null && aVesCoord.getArtifactID ().equals (aResCoord.getArtifactID ()))
      aErrors.add (LocalizedMessage.of (EWizardMessageText.RES_ARTIFACT_SAME));

    // File
    final String sResourceType = aRequest.getResourceType ();
    if (aRequest.getFileName () == null)
      aErrors.add (LocalizedMessage.of (EWizardMessageText.NO_FILE_SELECTED));
    else
      if (sResourceType == null)
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_FILE_EXT));
      else
        if (aRequest.getContent ().length == 0)
          aErrors.add (LocalizedMessage.of (EWizardMessageText.FILE_EMPTY));
        else
          if (aRequest.getContent ().length > m_aUploadService.getMaxSize ())
            aErrors.add (LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                              Integer.toString (aRequest.getContent ().length),
                                              Long.toString (m_aUploadService.getMaxSize ())));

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
          aErrors.add (LocalizedMessage.of (EWizardMessageText.VES_NOT_GENERATED));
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
              aErrors.add (LocalizedMessage.of (EWizardMessageText.GENERATED_VES_NOT_VALID));
              WizardSupport.addAllPlain (aErrors, aDetails);
            }
            else
              WizardSupport.addAllPlain (aWarnings, aDetails);
          }
          catch (final IOException | RuntimeException ex)
          {
            LOGGER.warn ("Failed to check the generated VES: " + ex.getClass ().getName () + " - " + ex.getMessage ());
            aErrors.add (LocalizedMessage.of (EWizardMessageText.GENERATED_VES_NOT_CHECKED_EX,
                                              ex.getClass ().getSimpleName () +
                                                                                               (ex.getMessage () == null
                                                                                                                         ? ""
                                                                                                                         : " - " +
                                                                                                                           ex.getMessage ())));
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
                aErrors.add (LocalizedMessage.of (EWizardMessageText.COORDINATE_CONFLICT,
                                                  aItem.getCoordinate (),
                                                  aItem.getFileExt ()));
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
      return WizardSupport.createErrorPlan (LocalizedMessage.plain (ex.getMessage ()));
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the XSD wizard check: " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      return WizardSupport.createErrorPlan (LocalizedMessage.of (EWizardMessageText.UNEXPECTED_ERROR));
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
                                     LocalizedMessage.of (EWizardMessageText.COMMIT_DONE_XSD));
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
                                  LocalizedMessage.of (EWizardMessageText.COMMIT_REFUSED, ex.getMessage ()),
                                  WizardSupport.createErrorPlan (LocalizedMessage.plain (ex.getMessage ())),
                                  new CommonsArrayList <> ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the XSD wizard commit: " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      aResult = new WizardResult (EWizardOutcome.FAILED,
                                  LocalizedMessage.of (EWizardMessageText.UNEXPECTED_ERROR),
                                  WizardSupport.createErrorPlan (LocalizedMessage.of (EWizardMessageText.UNEXPECTED_ERROR)),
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
      return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_COORDINATE_INVALID,
                                                             ex.getMessage ()));
    }

    try
    {
      return m_aRegistry.withReadAccess (sRepositoryID, aEntry -> {
        final IRepoStorageReadItem aItem = aEntry.getStorage ()
                                                 .getRepoStorage ()
                                                 .read (RepoStorageKeyOfArtefact.of (aCoord, VESLoader.FILE_EXT_VES));
        if (aItem == null)
          return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_NO_VES,
                                                                 aEntry.getID (),
                                                                 aCoord.getAsSingleID ()));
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
          return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_NOT_READ));
        }
        if (aVes == null)
          return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_NOT_VALID,
                                                                 aCoord.getAsSingleID ()));
        if (aVes.getXsd () == null)
          return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_NO_XSD,
                                                                 aCoord.getAsSingleID ()));
        final VesResourceType aRes = aVes.getXsd ().getResource ();
        if (!aVes.getGroupId ().equals (aRes.getGroupId ()))
          return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_OTHER_GROUP,
                                                                 aCoord.getAsSingleID ()));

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
      return WizardPrefill.createError (LocalizedMessage.plain (ex.getMessage ()));
    }
    catch (final RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the VES for the prefill: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return WizardPrefill.createError (LocalizedMessage.of (EWizardMessageText.PREFILL_NOT_READ));
    }
  }
}
