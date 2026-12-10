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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageContentByteArray;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.io.zip.ZipWalkerSettings;
import com.helger.phive.ves.engine.load.IVESRequirementResolver;
import com.helger.phive.ves.engine.load.VESLoader;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.phorm.PhormRequirementResolver;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.EUploadText;
import com.helger.phorm.uploader.text.EValidateText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.photon.audit.AuditHelper;
import com.helger.scuba.api.ScubaUploaderSettings;
import com.helger.scuba.api.repo.RepoKeyAlreadyInUseException;
import com.helger.scuba.api.repo.ScubaException;
import com.helger.scuba.api.spi.IUploadContainerContext;
import com.helger.scuba.phive.validator.VesContentValidatorSPI;
import com.helger.scuba.upload.ScubaUploader;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * Uploads a single file to a repository (or only checks that), on top of the ph-scuba library. The
 * order of the checks is the one of the ph-scuba CLI command <code>upload</code>:
 * <ol>
 * <li>size limit, coordinate, file extension, expected SHA-256 hash</li>
 * <li>the repository must be open and writable</li>
 * <li>there is a content check for the file extension</li>
 * <li>an existing artefact may only be overwritten according to the {@link WormPolicy}</li>
 * <li>the content is valid</li>
 * <li>write (unless it is a check only)</li>
 * </ol>
 * As in the CLI an existing artefact with identical content is no special case: it is a conflict
 * like any other existing artefact, unless the {@link WormPolicy} allows the overwrite.<br>
 * The write runs under the write lock of the repository, see
 * {@link RepositoryRegistry#withWriteAccess(String, long, IRepositoryAction)}. Every attempt to
 * write (also a refused one) is audited; a check only is not audited.
 *
 * @author Philip Helger
 */
public final class UploadService
{
  /** The audit action of an upload attempt */
  public static final String AUDIT_ACTION = "upload";

  private static final Logger LOGGER = LoggerFactory.getLogger (UploadService.class);

  private final RepositoryRegistry m_aRegistry;
  private final long m_nMaxSize;
  private final long m_nLockTimeoutMillis;
  private volatile IVESRequirementResolver m_aRequirementResolver;

  /**
   * Constructor
   *
   * @param aRegistry
   *        The repository registry. May not be <code>null</code>.
   * @param nMaxSize
   *        The maximum size of an uploaded file in bytes.
   * @param nLockTimeoutMillis
   *        The maximum duration in milliseconds to wait for the write lock of a repository.
   */
  public UploadService (@NonNull final RepositoryRegistry aRegistry, final long nMaxSize, final long nLockTimeoutMillis)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    m_aRegistry = aRegistry;
    m_nMaxSize = nMaxSize;
    m_nLockTimeoutMillis = nLockTimeoutMillis;
  }

  /**
   * @return A service on the global repository registry with the limits of the configuration.
   */
  @NonNull
  public static UploadService createDefault ()
  {
    final UploadService ret = new UploadService (RepositoryRegistry.getInstance (),
                                                 AppSettings.getUploadMaxSize (),
                                                 AppSettings.getUploadLockTimeoutMillis ());
    ret.setRequirementResolver (PhormService.getInstance ().getRequirementResolver ());
    return ret;
  }

  /**
   * @return The resolver for requirements of a VES that are not contained in the repository (the
   *         rule sets built into phorm) or <code>null</code> if requirements are resolved from the
   *         repository only (the default).
   */
  @Nullable
  public IVESRequirementResolver getRequirementResolver ()
  {
    return m_aRequirementResolver;
  }

  /**
   * @return The requirement resolver if it is the one backed by phorm, so that the wizards can tell
   *         whether a base VES is built into phorm. <code>null</code> if phorm is not used.
   */
  @Nullable
  public PhormRequirementResolver getBuiltInResolver ()
  {
    return m_aRequirementResolver instanceof final PhormRequirementResolver aResolver ? aResolver : null;
  }

  /**
   * Set the resolver that is used by the content check of a VES. It applies to every check and
   * upload of this service.
   *
   * @param aRequirementResolver
   *        The resolver. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public UploadService setRequirementResolver (@Nullable final IVESRequirementResolver aRequirementResolver)
  {
    m_aRequirementResolver = aRequirementResolver;
    return this;
  }

  /**
   * Set the resolver on the VES content check of the passed validator, if it has one.
   *
   * @param aValidator
   *        The validator to configure. May not be <code>null</code>.
   * @param aRequirementResolver
   *        The resolver. May be <code>null</code>.
   * @return The passed validator.
   */
  @NonNull
  static UploadContentValidator applyRequirementResolver (@NonNull final UploadContentValidator aValidator,
                                                          @Nullable final IVESRequirementResolver aRequirementResolver)
  {
    final VesContentValidatorSPI aVesValidator = aValidator.getValidatorOfClass (VesContentValidatorSPI.class);
    if (aVesValidator != null)
      aVesValidator.setRequirementResolver (aRequirementResolver);
    return aValidator;
  }

  /**
   * Create the content validator for a repository, configured with the requirement resolver of this
   * service. Use this instead of creating the validator directly.
   *
   * @param aStorage
   *        The repository (or an overlay on it) to check against. May not be <code>null</code>.
   * @return A new validator. Never <code>null</code>.
   */
  @NonNull
  public UploadContentValidator createContentValidator (@NonNull final IRepoStorageWithToc aStorage)
  {
    return applyRequirementResolver (new UploadContentValidator (aStorage, createScubaSettings (false)),
                                     m_aRequirementResolver);
  }

  /**
   * Create the settings of ph-scuba for the content check and the upload. The limits for ZIP files
   * are the ones of the configuration, they apply to this application only (not process wide). The
   * folder <code>__MACOSX/</code> of a ZIP from macOS is skipped (default of ph-scuba).
   *
   * @param bAllowOverwrite
   *        <code>true</code> to allow to overwrite an existing artefact.
   * @return New settings. Never <code>null</code>.
   */
  @NonNull
  static ScubaUploaderSettings createScubaSettings (final boolean bAllowOverwrite)
  {
    return new ScubaUploaderSettings ().setAllowOverwriteExisting (bAllowOverwrite)
                                       .setZipWalkerSettings (new ZipWalkerSettings ().setMaxEntryCount (AppSettings.getUploadZipMaxEntryCount ())
                                                                                      .setMaxTotalUncompressedBytes (AppSettings.getUploadZipMaxUnzippedSize ()));
  }

  public long getMaxSize ()
  {
    return m_nMaxSize;
  }

  @NonNull
  private static UploadResult _result (@NonNull final EUploadOutcome eOutcome,
                                       @NonNull final LocalizedMessage aMessage,
                                       @NonNull final UploadRequest aRequest,
                                       @Nullable final DVRCoordinate aCoordinate,
                                       @Nullable final String sFileExt,
                                       @Nullable final String sSha256,
                                       final boolean bOverwrite,
                                       @NonNull final ICommonsList <String> aDetails)
  {
    return new UploadResult (eOutcome,
                             aMessage,
                             aRequest.getRepositoryID (),
                             aCoordinate == null ? null : aCoordinate.getAsSingleID (),
                             sFileExt,
                             sSha256,
                             aRequest.getSize (),
                             bOverwrite,
                             aDetails);
  }

  private static void _audit (@NonNull final UploadResult aResult)
  {
    // No file content and no details (they may contain content of the file) in the audit
    final Object [] aArgs = { StringHelper.getNotNull (aResult.getRepositoryID ()),
                              StringHelper.getNotNull (aResult.getCoordinate ()),
                              StringHelper.getNotNull (aResult.getFileExt ()),
                              StringHelper.getNotNull (aResult.getSha256 ()),
                              Long.toString (aResult.getSize ()),
                              aResult.getOutcome ().name () };
    if (aResult.getOutcome () == EUploadOutcome.UPLOADED)
      AuditHelper.onAuditExecuteSuccess (AUDIT_ACTION, aArgs);
    else
      AuditHelper.onAuditExecuteFailure (AUDIT_ACTION, aArgs);
  }

  /**
   * Check the content of a file with the content check of the file extension.
   *
   * @param aValidator
   *        The validator. May not be <code>null</code>.
   * @param sFileExt
   *        The file extension. May not be <code>null</code>.
   * @param aContent
   *        The content. May not be <code>null</code>.
   * @param aDetails
   *        The list that receives the findings. May not be <code>null</code>.
   * @return <code>true</code> if the content is valid
   * @throws IOException
   *         On IO error
   */
  static boolean validateContent (@NonNull final UploadContentValidator aValidator,
                                  @NonNull @Nonempty final String sFileExt,
                                  @NonNull final byte [] aContent,
                                  @NonNull final ICommonsList <String> aDetails) throws IOException
  {
    final ErrorList aErrorList = new ErrorList ();
    final boolean bValid;
    try (final InputStream aIS = new NonBlockingByteArrayInputStream (aContent))
    {
      bValid = aValidator.validateContent ("", sFileExt, aIS, (IUploadContainerContext) null, aErrorList);
    }
    for (final IError aError : aErrorList)
      aDetails.add (aError.getAsStringLocaleIndepdent ());
    return bValid;
  }

  @NonNull
  private UploadResult _execute (@NonNull final RepositoryEntry aEntry,
                                 @NonNull final UploadRequest aRequest,
                                 @NonNull final DVRCoordinate aCoordinate,
                                 @NonNull final String sFileExt,
                                 @NonNull final byte [] aContent,
                                 @NonNull final String sSha256)
  {
    final String sRepoID = aEntry.getID ();
    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    final ICommonsList <String> aDetails = new CommonsArrayList <> ();

    if (aEntry.getWritable () == ERepositoryAccess.NO || !aStorage.canWrite ())
      return _result (EUploadOutcome.NOT_WRITABLE,
                      LocalizedMessage.of (aEntry.isWritableConfigured () ? EUploadText.MSG_NOT_WRITABLE
                                                                          : EUploadText.MSG_READ_ONLY, sRepoID),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);

    final UploadContentValidator aValidator = createContentValidator (aStorage);
    if (!aValidator.hasValidatorForExtension (sFileExt))
      return _result (EUploadOutcome.INVALID,
                      LocalizedMessage.of (EUploadText.MSG_NO_CHECK, sFileExt),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);

    final RepoStorageKeyOfArtefact aKey = RepoStorageKeyOfArtefact.of (aCoordinate, sFileExt);
    final boolean bExists = aStorage.exists (aKey);
    final boolean bOverwriteAllowed = WormPolicy.isOverwriteAllowed (aCoordinate, sFileExt);
    if (bExists && !bOverwriteAllowed)
      return _result (EUploadOutcome.REFUSED_WORM,
                      LocalizedMessage.of (EUploadText.MSG_EXISTS_WORM,
                                           aCoordinate.getAsSingleID (),
                                           sFileExt,
                                           sRepoID),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);

    try
    {
      if (!validateContent (aValidator, sFileExt, aContent, aDetails))
        return _result (EUploadOutcome.INVALID,
                        LocalizedMessage.of (EUploadText.MSG_NOT_VALID),
                        aRequest,
                        aCoordinate,
                        sFileExt,
                        sSha256,
                        false,
                        aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to check the content for upload to repository '" +
                   sRepoID +
                   "': " +
                   ex.getClass ().getName () +
                   " - " +
                   ex.getMessage ());
      return _result (EUploadOutcome.ERROR,
                      LocalizedMessage.of (EValidateText.MSG_COULD_NOT_CHECK, ex.getMessage ()),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);
    }

    if (aRequest.isDryRun ())
      return _result (EUploadOutcome.WOULD_UPLOAD,
                      LocalizedMessage.of (bExists ? EUploadText.MSG_WOULD_OVERWRITE : EUploadText.MSG_WOULD_UPLOAD),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      bExists,
                      aDetails);

    // The overwrite flag is derived from the policy and never from the user
    final ScubaUploader aUploader = new ScubaUploader (aStorage, createScubaSettings (bOverwriteAllowed));
    applyRequirementResolver (aUploader.getContentValidator (), m_aRequirementResolver);
    try
    {
      aUploader.uploadResource (aCoordinate, RepoStorageContentByteArray.of (aContent), sFileExt);
    }
    catch (final RepoKeyAlreadyInUseException ex)
    {
      // Someone else (outside of this application) wrote it in the meantime
      return _result (EUploadOutcome.REFUSED_WORM,
                      LocalizedMessage.of (EUploadText.MSG_CREATED_MEANTIME, aCoordinate.getAsSingleID ()),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);
    }
    catch (final ScubaException ex)
    {
      return _result (EUploadOutcome.INVALID,
                      LocalizedMessage.of (EUploadText.MSG_REFUSED, ex.getMessage ()),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.error ("Failed to write to repository '" +
                    sRepoID +
                    "': " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      return _result (EUploadOutcome.ERROR,
                      LocalizedMessage.of (EUploadText.MSG_WRITE_FAILED, ex.getMessage ()),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aDetails);
    }
    LOGGER.info ("Uploaded '" +
                 aCoordinate.getAsSingleID () +
                 "' with file extension '" +
                 sFileExt +
                 "' (SHA-256 " +
                 sSha256 +
                 ") to repository '" +
                 sRepoID +
                 "'");
    return _result (EUploadOutcome.UPLOADED,
                    LocalizedMessage.of (bExists ? EUploadText.MSG_OVERWRITTEN : EUploadText.MSG_UPLOADED),
                    aRequest,
                    aCoordinate,
                    sFileExt,
                    sSha256,
                    bExists,
                    aDetails);
  }

  @NonNull
  private UploadResult _upload (@NonNull final UploadRequest aRequest)
  {
    final ICommonsList <String> aNoDetails = new CommonsArrayList <> ();

    // Size first, so that nothing of a too large file is read
    if (aRequest.getSize () > m_nMaxSize)
      return _result (EUploadOutcome.TOO_LARGE,
                      LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                           Long.toString (aRequest.getSize ()),
                                           Long.toString (m_nMaxSize)),
                      aRequest,
                      null,
                      null,
                      null,
                      false,
                      aNoDetails);

    final DVRCoordinate aCoordinate;
    try
    {
      aCoordinate = UploadHelper.parseStaticCoordinate (aRequest.getCoordinate ());
    }
    catch (final IllegalArgumentException ex)
    {
      return _result (EUploadOutcome.INVALID,
                      ex instanceof final LocalizedIllegalArgumentException aLocalized ? aLocalized.getMessageObject ()
                                                                                       : LocalizedMessage.plain (ex.getMessage ()),
                      aRequest,
                      null,
                      null,
                      null,
                      false,
                      aNoDetails);
    }

    final String sFileExt = UploadHelper.getFileExt (aRequest.getFileName ());
    if (sFileExt == null)
      return _result (EUploadOutcome.INVALID,
                      LocalizedMessage.of (EUploadText.MSG_NO_EXTENSION),
                      aRequest,
                      aCoordinate,
                      null,
                      null,
                      false,
                      aNoDetails);

    // The check for these extensions exists since the VES library is used, but a VES is not
    // uploaded as
    // a raw file ("ves add FILE" is not offered) and a status is changed on its own page, where the
    // history is kept
    if (VESLoader.FILE_EXT_STATUS.equals (sFileExt) ||
        (VESLoader.FILE_EXT_VES.equals (sFileExt) && !aRequest.isAllowVESFile ()))
      return _result (EUploadOutcome.INVALID,
                      LocalizedMessage.of (EUploadText.MSG_EXT_NOT_HERE, sFileExt),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      null,
                      false,
                      aNoDetails);

    if (aRequest.getRepositoryID () == null || aRequest.getRepositoryID ().isBlank ())
      return _result (EUploadOutcome.INVALID,
                      LocalizedMessage.of (EUploadText.MSG_NO_REPOSITORY),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      null,
                      false,
                      aNoDetails);

    final byte [] aContent;
    try
    {
      aContent = aRequest.getContentSupplier ().get ();
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the file to upload: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return _result (EUploadOutcome.ERROR,
                      LocalizedMessage.of (ECommonText.FILE_NOT_READ),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      null,
                      false,
                      aNoDetails);
    }
    // Don't trust the announced size
    if (aContent.length > m_nMaxSize)
      return _result (EUploadOutcome.TOO_LARGE,
                      LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                           Integer.toString (aContent.length),
                                           Long.toString (m_nMaxSize)),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      null,
                      false,
                      aNoDetails);

    final String sSha256 = UploadHelper.getSha256Hex (aContent);
    if (!UploadHelper.isSha256Matching (sSha256, aRequest.getExpectedSha256 ()))
      return _result (EUploadOutcome.HASH_MISMATCH,
                      LocalizedMessage.of (EUploadText.MSG_HASH_MISMATCH,
                                           sSha256,
                                           aRequest.getExpectedSha256 ().trim ()),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aNoDetails);

    try
    {
      final IRepositoryAction <UploadResult> aAction = aEntry -> _execute (aEntry,
                                                                           aRequest,
                                                                           aCoordinate,
                                                                           sFileExt,
                                                                           aContent,
                                                                           sSha256);
      if (aRequest.isDryRun ())
        return m_aRegistry.withReadAccess (aRequest.getRepositoryID (), aAction);
      return m_aRegistry.withWriteAccess (aRequest.getRepositoryID (), m_nLockTimeoutMillis, aAction);
    }
    catch (final RepositoryAccessException ex)
    {
      return _result (ex.getReason () == RepositoryAccessException.EReason.BUSY ? EUploadOutcome.BUSY
                                                                                : EUploadOutcome.NOT_WRITABLE,
                      ex.getMessageObject (),
                      aRequest,
                      aCoordinate,
                      sFileExt,
                      sSha256,
                      false,
                      aNoDetails);
    }
  }

  /**
   * Upload the file or check it only, depending on {@link UploadRequest#isDryRun()}. This method
   * never throws.
   *
   * @param aRequest
   *        The request. May not be <code>null</code>.
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public UploadResult upload (@NonNull final UploadRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");

    UploadResult aResult;
    try
    {
      aResult = _upload (aRequest);
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the upload: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      aResult = _result (EUploadOutcome.ERROR,
                         LocalizedMessage.of (EUploadText.MSG_UNEXPECTED),
                         aRequest,
                         null,
                         null,
                         null,
                         false,
                         new CommonsArrayList <> ());
    }
    if (!aRequest.isDryRun ())
      _audit (aResult);
    return aResult;
  }
}
